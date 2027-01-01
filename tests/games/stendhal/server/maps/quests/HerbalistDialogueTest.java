/***************************************************************************
 *                    (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.maps.quests;

import static org.junit.Assert.*;
import static utilities.SpeakerNPCTestHelper.getReply;

import java.util.Arrays;

import org.junit.*;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Level;
import games.stendhal.common.QuestMarker;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.fsm.Engine;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.semos.city.HealerNPC;
import games.stendhal.server.maps.zakopane.hospital.GazdzinaJadzkaNPC;
import games.stendhal.server.maps.zakopane.hospital.JadzkaAntidoteProduction;
import games.stendhal.server.util.ItemCollection;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class HerbalistDialogueTest {
	private String name;
	private Player player;
	private SpeakerNPC npc;
	private Engine engine;
	private String slot;
	private AbstractQuest quest;

	@BeforeClass
	public static void initialize() throws Exception {
		QuestHelper.setUpBeforeClass();
	}

	private void setUpHerbalist() {
		StendhalRPZone zone = new StendhalRPZone("herbalist_dialogue_test", 80, 80);
		if ("Carmen".equals(name)) {
			new HealerNPC().configureZone(zone, null);
			quest = new HerbsForCarmen() {
				@Override public boolean removeFromWorld() { return true; }
			};
		} else {
			new GazdzinaJadzkaNPC().configureZone(zone, null);
			quest = new HerbsForJadzka() {
				@Override public boolean removeFromWorld() { return true; }
			};
		}
		npc = SingletonRepository.getNPCList().get(name);
		engine = npc.getEngine();
		SingletonRepository.getStendhalQuestSystem().loadQuest(quest);
		assertTrue(SingletonRepository.getStendhalQuestSystem().isLoaded(quest));
		slot = quest.getSlotName();
		player = PlayerTestHelper.createPlayer("herbalist_visitor");
		player.setLevel(10);
		zone.add(player);
	}

	private void cleanUpHerbalist() {
		SingletonRepository.getStendhalQuestSystem().unloadQuest(quest);
		SingletonRepository.getNPCList().remove(name);
		PlayerTestHelper.removeAllPlayers();
	}

	private String say(final String text) {
		engine.step(player, text);
		return getReply(npc);
	}

	private void startActiveQuest() {
		player.setQuest(slot, HerbsForCarmen.NEEDED_ITEMS);
		assertNotNull(say("hi"));
	}

	@Test
	public void advertisedIngredientKeywordsAndDoneExplainHowToHandItemsIn() {
		forEachHerbalist(() -> {
			startActiveQuest();
			for (String keyword : Arrays.asList("składniki", "skladniki", "zapasy", "ingredients", "done")) {
				engine.setCurrentState(ConversationStates.ATTENDING);
				String reply = say(keyword);
				assertNotNull(keyword + " must be understood", reply);
				assertEquals(ConversationStates.QUESTION_2, engine.getCurrentState());
				assertTrue(reply, reply.contains("arandul"));
				assertTrue("The player needs an explicit instruction: " + reply, reply.contains("nazw"));
			}
			assertEquals(HerbsForCarmen.NEEDED_ITEMS, player.getQuest(slot));
		});
	}

	@Test
	public void namesWorkImmediatelyAfterGreetingAndFinishExactlyOnce() {
		forEachHerbalist(() -> {
			startActiveQuest();
			ItemCollection ingredients = new ItemCollection();
			ingredients.addFromQuestStateString(HerbsForCarmen.NEEDED_ITEMS);
			for (String item : ingredients.keySet()) {
				PlayerTestHelper.equipWithStackableItem(player, item, ingredients.get(item));
			}
			int xp = player.getXP();
			String reply = say("arandula");
			assertEquals(0, player.getNumberOfEquipped("arandula"));
			assertEquals(ConversationStates.QUESTION_2, engine.getCurrentState());
			assertTrue(reply, reply.contains("Brakuje mi jeszcze"));
			assertFalse(reply, reply.contains("arandul"));
			for (String item : Arrays.asList("borowik", "jabłko", "pieczarka", "polano")) {
				reply = say(item);
			}
			assertEquals("done", player.getQuest(slot));
			assertEquals(xp + 500, player.getXP());
			assertTrue(reply, reply.contains("Dziękuję"));
			String reward = "Carmen".equals(name) ? "mały eliksir" : "antidotum";
			int quantity = "Carmen".equals(name) ? 5 : 7;
			assertEquals(quantity, player.getNumberOfEquipped(reward));
			for (String keyword : Arrays.asList("składniki", "done", "tak", "arandula")) {
				say(keyword);
				assertEquals("done", player.getQuest(slot));
				assertEquals(xp + 500, player.getXP());
				assertEquals(quantity, player.getNumberOfEquipped(reward));
				assertEquals(ConversationStates.ATTENDING, engine.getCurrentState());
			}
		});
	}

	@Test
	public void partialDeliveriesSurviveLeavingAndOnlyTakeTheNamedIngredient() {
		forEachHerbalist(() -> {
			startActiveQuest();
			PlayerTestHelper.equipWithStackableItem(player, "arandula", 2);
			PlayerTestHelper.equipWithStackableItem(player, "polano", 4);
			say("arandula");
			assertEquals(0, player.getNumberOfEquipped("arandula"));
			assertEquals(4, player.getNumberOfEquipped("polano"));
			ItemCollection remaining = new ItemCollection();
			remaining.addFromQuestStateString(player.getQuest(slot));
			assertEquals(Integer.valueOf(3), remaining.get("arandula"));
			String progress = player.getQuest(slot);
			assertTrue(say("arandula").contains("Nie masz"));
			assertEquals(progress, player.getQuest(slot));
			say("bye");
			say("hi");
			assertTrue(say("składniki").contains("arandul"));
			say("polano");
			assertEquals(2, player.getNumberOfEquipped("polano"));
			progress = player.getQuest(slot);
			assertNotNull(say("polano"));
			assertEquals(progress, player.getQuest(slot));
			assertEquals(2, player.getNumberOfEquipped("polano"));
		});
	}

	@Test
	public void ingredientNamesShownInTheListCanBeUsedForDelivery() {
		forEachHerbalist(() -> {
			startActiveQuest();
			ItemCollection ingredients = new ItemCollection();
			ingredients.addFromQuestStateString(HerbsForCarmen.NEEDED_ITEMS);
			for (String item : ingredients.keySet()) {
				PlayerTestHelper.equipWithStackableItem(player, item, ingredients.get(item));
			}
			say("składniki");
			for (String word : Arrays.asList("arandule", "borowik", "jabłka", "pieczarka", "polana")) {
				assertNotNull(word, say(word));
			}
			assertEquals("done", player.getQuest(slot));
		});
	}

	@Test
	public void yesCannotEnterTheCollectionBeforeAcceptingTheQuest() {
		forEachHerbalist(() -> {
			say("hi");
			say("tak");
			assertEquals(ConversationStates.ATTENDING, engine.getCurrentState());
			assertFalse(player.hasQuest(slot));
			if ("Gaździna Jadźka".equals(name)) {
				say("składniki");
				assertEquals(ConversationStates.ATTENDING, engine.getCurrentState());
				assertFalse("Retired ingredient quest must not be offered to new players", player.hasQuest(slot));
				return;
			}
			assertNotNull(say("składniki"));
			assertEquals(ConversationStates.QUEST_OFFERED, engine.getCurrentState());
			String reply = say("tak");
			assertEquals(HerbsForCarmen.NEEDED_ITEMS, player.getQuest(slot));
			assertTrue(reply, reply.contains("nazw"));
		});
	}

	private void forEachHerbalist(final Runnable check) {
		for (final String healer : new String[] { "Carmen", "Gaździna Jadźka" }) {
			name = healer;
			try {
				setUpHerbalist();
				check.run();
			} finally {
				cleanUpHerbalist();
			}
		}
	}

	private HerbalOrdersForJadzka orders;
	private StendhalRPZone zone;
	private long time = 2000000000000L;

	private void setUpHerbalOrders() {
		SingletonRepository.getNPCList().remove("Gaździna Jadźka");
		zone = new StendhalRPZone("int_zakopane_hospital", 64, 64);
		MockStendlRPWorld.get().addRPZone(zone);
		new GazdzinaJadzkaNPC().configureZone(zone, null);
		npc = SingletonRepository.getNPCList().get("Gaździna Jadźka"); engine = npc.getEngine();
		new HerbsForJadzka().addToWorld();
		orders = new HerbalOrdersForJadzka() { @Override protected long now() { return time; } };
		orders.addToWorld();
		player = PlayerTestHelper.createPlayer("herbal_order_visitor"); player.setXP(Level.getXP(10)); player.setLevel(10);
		zone.add(player); player.setPosition(19,10);
		orderReply("hi");
	}
	@After
	public void cleanUpHerbalOrders() {
		if (zone == null) {
			return;
		}
		SingletonRepository.getNPCList().remove("Gaździna Jadźka");
		MockStendlRPWorld.get().removeZone(zone);
	}
	private String orderReply(String words) { engine.stepTest(player, words); return getReply(npc); }
	private void accept() {
		orderReply("zamówienie"); assertEquals(ConversationStates.QUEST_OFFERED, engine.getCurrentState());
		orderReply("tak"); assertTrue(player.hasQuest(HerbalOrdersForJadzka.SLOT));
	}
	private void equipOrder() {
		ItemCollection items = new ItemCollection(); items.addFromQuestStateString(player.getQuest(HerbalOrdersForJadzka.SLOT));
		for (String name : items.keySet()) PlayerTestHelper.equipWithStackableItem(player,name,items.get(name));
	}
	@Test public void freshPlayersReceiveHerbsInsteadOfTheDuplicateFruitQuest() {
		setUpHerbalOrders();
		orderReply("zadanie"); orderReply("nie");
		assertFalse(player.hasQuest(HerbsForJadzka.QUEST_SLOT));
		assertFalse(player.hasQuest(HerbalOrdersForJadzka.SLOT));
		accept();
		String order=player.getQuest(HerbalOrdersForJadzka.SLOT);
		assertTrue(order,order.contains("mięta=")); assertTrue(order,order.contains("babka lekarska="));
		assertFalse(order,order.contains("jabłko")); assertFalse(order,order.contains("borowik"));
		assertFalse(player.isQuestCompleted(JadzkaAntidoteProduction.UNLOCK));
	}
	@Test public void partialDeliveriesPersistAndFinalTurnInRewardsAndUnlocksOnce() {
		setUpHerbalOrders();
		accept(); PlayerTestHelper.equipWithStackableItem(player,"mięta",1);
		String before=player.getQuest(HerbalOrdersForJadzka.SLOT);
		orderReply("mięta");
		assertEquals(0,player.getNumberOfEquipped("mięta"));
		assertNotEquals(before,player.getQuest(HerbalOrdersForJadzka.SLOT));
		String progress=player.getQuest(HerbalOrdersForJadzka.SLOT); orderReply("bye"); orderReply("hi");
		assertEquals(progress,player.getQuest(HerbalOrdersForJadzka.SLOT));
		assertEquals(QuestMarker.IN_PROGRESS,orders.getNPCQuestMarker(player,npc));
		equipOrder(); assertEquals(QuestMarker.READY,orders.getNPCQuestMarker(player,npc));
		int xp=player.getXP(); orderReply("gotowe");
		assertTrue(orders.isCompleted(player)); assertEquals(xp+500,player.getXP());
		assertEquals(300,player.getNumberOfEquipped("money"));
		assertTrue(player.isQuestCompleted(JadzkaAntidoteProduction.UNLOCK));
		orderReply("gotowe"); orderReply("tak"); orderReply("mięta");
		assertEquals(xp+500,player.getXP()); assertEquals(300,player.getNumberOfEquipped("money"));
	}
	@Test public void dailyCooldownDoesNotExpireAcceptedOrdersOrRelockProduction() {
		setUpHerbalOrders();
		accept(); equipOrder(); orderReply("gotowe");
		assertFalse(orders.isRepeatable(player)); assertEquals(QuestMarker.NONE,orders.getNPCQuestMarker(player,npc));
		time+=24L*60*60*1000-1; orderReply("zamówienie");
		assertTrue(orders.isCompleted(player)); time++;
		assertTrue(orders.isRepeatable(player)); assertEquals(QuestMarker.AVAILABLE,orders.getNPCQuestMarker(player,npc));
		accept(); String order=player.getQuest(HerbalOrdersForJadzka.SLOT);
		time+=7L*24*60*60*1000; orderReply("bye"); orderReply("hi"); orderReply("zamówienie");
		assertEquals(order,player.getQuest(HerbalOrdersForJadzka.SLOT));
		assertTrue(player.isQuestCompleted(JadzkaAntidoteProduction.UNLOCK));
	}
	@Test public void oldActiveListsCanBeFinishedWithoutResettingPartialProgress() {
		setUpHerbalOrders();
		player.setQuest(HerbsForJadzka.QUEST_SLOT,"arandula=2");
		orderReply("zamówieniu"); orderReply("tak");
		assertFalse(player.hasQuest(HerbalOrdersForJadzka.SLOT));
		PlayerTestHelper.equipWithStackableItem(player,"arandula",2); orderReply("arandula");
		assertTrue(player.isQuestCompleted(HerbsForJadzka.QUEST_SLOT));
		assertEquals(7,player.getNumberOfEquipped("antidotum"));
		assertFalse(player.isQuestCompleted(JadzkaAntidoteProduction.UNLOCK));
		accept();
	}
	@Test public void oldCompletionDoesNotSkipTheNewHerbalOrder() {
		setUpHerbalOrders();
		player.setQuest(HerbsForJadzka.QUEST_SLOT,"done");
		orderReply("uwarz 1 antidotum"); orderReply("tak");
		assertFalse(player.hasQuest(JadzkaAntidoteProduction.SLOT));
		accept(); equipOrder(); orderReply("gotowe");
		assertTrue(player.isQuestCompleted(JadzkaAntidoteProduction.UNLOCK));
	}
	@Test public void journalCompassAndTwoPlayersDoNotMutateOrShareOrders() {
		setUpHerbalOrders();
		assertEquals(300,orders.getQuestInfo(player).getRewards().coins);
		accept(); String state=player.getQuest(HerbalOrdersForJadzka.SLOT);
		assertTrue(orders.getHistory(player).toString().contains("mięt"));
		assertNull(orders.getCompassTarget(player));
		assertEquals(state,player.getQuest(HerbalOrdersForJadzka.SLOT));
		Player other=PlayerTestHelper.createPlayer("second_herbalist"); other.setLevel(10);
		engine.setCurrentState(ConversationStates.IDLE); engine.stepTest(other,"hi"); engine.stepTest(other,"zamówienie"); engine.stepTest(other,"tak");
		PlayerTestHelper.equipWithStackableItem(player,"mięta",2); engine.setCurrentState(ConversationStates.ATTENDING); orderReply("mięta");
		assertEquals(state,other.getQuest(HerbalOrdersForJadzka.SLOT));
		assertNotEquals(state,player.getQuest(HerbalOrdersForJadzka.SLOT));
	}
	@Test public void productionIsLockedThenUsesExactBatchIngredientsAndSurvivesReturn() {
		setUpHerbalOrders();
		orderReply("uwarz 2 antidotum"); orderReply("tak"); assertFalse(player.hasQuest(JadzkaAntidoteProduction.SLOT));
		accept(); equipOrder(); orderReply("gotowe");
		PlayerTestHelper.equipWithStackableItem(player,"mięta",2);
		PlayerTestHelper.equipWithStackableItem(player,"babka lekarska",2);
		PlayerTestHelper.equipWithStackableItem(player,"buteleczka wody",2);
		orderReply("uwarz 2 antidotum"); assertEquals(ConversationStates.PRODUCTION_OFFERED,engine.getCurrentState());
		orderReply("tak"); assertEquals(0,player.getNumberOfEquipped("mięta")); assertEquals(0,player.getNumberOfEquipped("babka lekarska"));
		String order=player.getQuest(JadzkaAntidoteProduction.SLOT); assertTrue(order,order.startsWith("2;antidotum;"));
		orderReply("bye"); orderReply("hi"); assertEquals(order,player.getQuest(JadzkaAntidoteProduction.SLOT));
		player.setQuest(JadzkaAntidoteProduction.SLOT,"2;antidotum;"+(System.currentTimeMillis()-61000));
		orderReply("bye"); orderReply("hi"); assertEquals(2,player.getNumberOfEquipped("antidotum"));
		assertTrue(player.isQuestCompleted(JadzkaAntidoteProduction.SLOT)); orderReply("bye"); orderReply("hi"); assertEquals(2,player.getNumberOfEquipped("antidotum"));
	}
	@Test public void missingProductionIngredientConsumesNothingAndUiRecipeIsLocked() {
		setUpHerbalOrders();
		games.stendhal.server.entity.npc.behaviour.ProductionRecipe recipe = games.stendhal.server.entity.npc.behaviour.ProductionRecipe.forNPC(npc).get(0);
		assertFalse(recipe.unavailableReason(player).isEmpty());
		player.setQuest(JadzkaAntidoteProduction.UNLOCK,"done");
		assertEquals("",recipe.unavailableReason(player)); assertEquals(60,recipe.getProductionTime(2));
		PlayerTestHelper.equipWithStackableItem(player,"mięta",2);
		PlayerTestHelper.equipWithStackableItem(player,"babka lekarska",2);
		orderReply("uwarz 2 antidotum"); orderReply("tak");
		assertFalse(player.hasQuest(JadzkaAntidoteProduction.SLOT));
		assertEquals(2,player.getNumberOfEquipped("mięta")); assertEquals(2,player.getNumberOfEquipped("babka lekarska"));
	}
	@Test public void finishedProductionWaitsForInventorySpace() {
		setUpHerbalOrders();
		player.setQuest(JadzkaAntidoteProduction.UNLOCK,"done");
		String order="2;antidotum;"+(System.currentTimeMillis()-61000);
		player.setQuest(JadzkaAntidoteProduction.SLOT,order);
		for (String slot : new String[] {"bag","lhand","rhand"}) {
			while (!player.getSlot(slot).isFull()) player.getSlot(slot).add(SingletonRepository.getEntityManager().getItem("ciupaga"));
		}
		orderReply("bye"); String message=orderReply("hi");
		assertEquals(order,player.getQuest(JadzkaAntidoteProduction.SLOT));
		assertEquals(0,player.getNumberOfEquipped("antidotum"));
		assertTrue(message,message.contains("miejsce"));
		player.drop("ciupaga",1); orderReply("bye"); orderReply("hi");
		assertTrue(player.isQuestCompleted(JadzkaAntidoteProduction.SLOT));
		assertEquals(2,player.getNumberOfEquipped("antidotum"));
	}
	@Test public void newDialogueAndProgressTranslateWithoutChangingTheOrder() {
		setUpHerbalOrders();
		assertEquals("Herbal Order",games.stendhal.common.Translation.getText("en",orders.getName()));
		assertEquals("Encargo de hierbas",games.stendhal.common.Translation.getText("es",orders.getName()));
		accept();
		String state=player.getQuest(HerbalOrdersForJadzka.SLOT);
		for (String line : orders.getHistory(player)) {
			assertNotEquals(line,games.stendhal.common.Translation.getText("en",line));
			assertNotEquals(line,games.stendhal.common.Translation.getText("es",line));
		}
		assertEquals(state,player.getQuest(HerbalOrdersForJadzka.SLOT));
	}
}
