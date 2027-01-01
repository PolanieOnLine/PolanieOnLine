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

import java.util.Map;

import org.junit.*;
import org.junit.Test;

import games.stendhal.common.Level;
import games.stendhal.common.QuestMarker;
import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rp.achievement.Achievement;
import games.stendhal.server.core.rp.achievement.factory.CiupagaAchievementFactory;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import games.stendhal.server.core.rule.rarity.ItemCreationContext;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.NPCList;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.condition.TimePassedCondition;
import games.stendhal.server.entity.npc.fsm.Engine;
import games.stendhal.server.entity.npc.quest.BuiltQuest;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.player.QuestMarkerService;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;
import utilities.SpeakerNPCTestHelper;

public class CiupagaUpgradeQuestTest {
	private int stage;
	private Player player;
	private AbstractQuest quest;
	private String slot;
	private SpeakerNPC giver, smith;
	private String sourceName, targetName;
	private int hours, xp, karma;

	@BeforeClass public static void initialize() throws Exception { QuestHelper.setUpBeforeClass(); }
	private void setUpRepeat() {
		StendhalRPZone zone = new StendhalRPZone("repeat_ciupaga", 30, 30);
		for (String name : new String[] {"Władca Smoków", "Krasnolud", "Hadrin"}) {
			SpeakerNPC npc = SpeakerNPCTestHelper.createSpeakerNPC(name);
			npc.addGreeting("Witaj."); npc.addGoodbye(); zone.add(npc);
		}
		quest = stage == 2 ? new ZlotaCiupagaDwaWasy() {
			@Override public boolean removeFromWorld() { return true; }
		} : new ZlotaCiupagaTrzyWasy() {
			@Override public boolean removeFromWorld() { return true; }
		};
		SingletonRepository.getStendhalQuestSystem().loadQuest(quest);
		slot = quest.getSlotName();
		giver = SingletonRepository.getNPCList().get(stage == 2 ? "Władca Smoków" : "Hadrin");
		smith = SingletonRepository.getNPCList().get(stage == 2 ? "Krasnolud" : "Hadrin");
		sourceName = stage == 2 ? "złota ciupaga z wąsem" : "złota ciupaga z dwoma wąsami";
		targetName = stage == 2 ? "złota ciupaga z dwoma wąsami" : "złota ciupaga z trzema wąsami";
		hours = stage == 2 ? 12 : 24; xp = stage == 2 ? 500000 : 1000000; karma = stage == 2 ? 100 : 200;
		player = PlayerTestHelper.createPlayer("repeat_ciupaga_player");
		player.setXP(Level.getXP(500)); player.setLevel(500); player.addKarma(5000); zone.add(player);
		for (String prerequisite : new String[] {"krasnolud", "goralski_kolekcjoner3", "belts_collector", "gloves_collector", "krolewski_plaszcz"}) {
			player.setQuest(prerequisite, "done");
		}
		player.setSoloKill("serafin"); player.setSoloKill("azazel");
	}
	private void cleanUpRepeat() {
		SingletonRepository.getStendhalQuestSystem().unloadQuest(quest);
		for (String name : new String[] {"Władca Smoków", "Krasnolud", "Hadrin"}) {
			SingletonRepository.getNPCList().remove(name);
		}
		PlayerTestHelper.removeAllPlayers();
	}
	private String say(final SpeakerNPC npc, final String text) {
		npc.getEngine().setCurrentState(ConversationStates.ATTENDING);
		npc.getEngine().step(player, text);
		return getReply(npc);
	}
	private void supply(final String name, final int count) {
		Item item = SingletonRepository.getEntityManager().getItem(name);
		if (item instanceof StackableItem) { ((StackableItem) item).setQuantity(count); }
		player.getSlot("bag").add(item);
	}
	private Item supplyAll(final int cycle) {
		Item source = SingletonRepository.getEntityManager().getItem(sourceName, ItemCreationContext
				.builder(ItemCreationContext.Source.QUEST).withRarity(ItemRarity.LEGENDARY).withAffixSeed(70L + cycle).build());
		source.setBoundTo(player.getName()); player.getSlot("bag").add(source);
		supply("money", stage == 2 ? 1200000 : 2500000);
		supply("sztabka złota", stage == 2 ? 150 : 240);
		supply("polano", stage == 2 ? 10 : 70);
		if (stage == 2) {
			supply("pazur zielonego smoka", 1); supply("pazur czerwonego smoka", 1); supply("pióro serafina", 2);
		} else {
			for (String color : new String[] {"arktycznego", "niebieskiego", "czarnego", "złotego"}) {
				supply("pazur " + color + " smoka", 1);
			}
			supply("pióro azazela", 3); supply("magiczna krew", 10); supply("smocza krew", 5);
			supply("cudowna krew", 1); supply("wywar wąsatych smoków", 1);
		}
		return source;
	}
	@Test public void legacyCompletionCanBeRepeatedTwiceWithFullRewardsAndInheritedAffixes() {
		forEachRepeatableStage(() -> {
			player.setQuest(slot, "done");
			assertTrue(quest.isRepeatable(player));
			for (int cycle = 1; cycle <= 2; cycle++) {
				int beforeXP = player.getXP(); double beforeKarma = player.getKarma();
				assertNotNull(say(giver, "task"));
				assertEquals(ConversationStates.QUEST_OFFERED, giver.getEngine().getCurrentState());
				giver.getEngine().step(player, "tak");
				assertEquals("start", player.getQuest(slot, 0));
				assertEquals(cycle, quest.getCompletedCount(player));
				Item source = supplyAll(cycle);
				Map<String, String> affixes = ItemAffixState.getValues(source);
				say(smith, "przedmioty");
				assertEquals("forging", player.getQuest(slot, 0));
				assertEquals(0, player.getNumberOfEquipped(sourceName));
				say(smith, "nagroda");
				assertEquals("forging", player.getQuest(slot, 0));
				assertEquals(beforeXP, player.getXP());
				player.setQuest(slot, 1, "0");
				say(smith, "nagroda");
				assertTrue(player.isQuestCompleted(slot));
				assertEquals(cycle + 1, quest.getCompletedCount(player));
				assertEquals(beforeXP + xp, player.getXP());
				assertEquals(beforeKarma + 10 + karma, player.getKarma(), 0.0001);
				assertEquals(cycle, player.getNumberOfEquipped(targetName));
				Item result = player.getAllEquipped(targetName).get(cycle - 1);
				assertEquals(ItemRarity.LEGENDARY, result.getRarity());
				assertEquals(affixes, ItemAffixState.getValues(result));
				assertEquals(player.getName(), result.getBoundTo());
				say(smith, "nagroda");
				assertEquals(beforeXP + xp, player.getXP());
				assertEquals(cycle, player.getNumberOfEquipped(targetName));
			}
		});
	}
	@Test public void askingAgainDuringForgingCannotResetTheOrderOrGrantAcceptanceKarma() {
		forEachRepeatableStage(() -> {
			player.setQuest(slot, "forging;123456;1;snapshot");
			double before = player.getKarma();
			say(giver, "task");
			giver.getEngine().step(player, "tak");
			assertEquals("forging;123456;1;snapshot", player.getQuest(slot));
			assertEquals(before, player.getKarma(), 0.0001);
			say(giver, "task");
			giver.getEngine().step(player, "nie");
			assertEquals("forging;123456;1;snapshot", player.getQuest(slot));
		});
	}
	@Test public void acceptanceStillChecksRequirementsIfTheyChangeDuringTheOffer() {
		forEachRepeatableStage(() -> {
			player.setQuest(slot, "done");
			say(giver, "task");
			player.setLevel(1);
			double before = player.getKarma();
			giver.getEngine().step(player, "tak");
			assertEquals("done", player.getQuest(slot));
			assertEquals(before, player.getKarma(), 0.0001);
		});
	}
	@Test public void oldTimestampedCompletionsAndDecliningARepeatKeepCompletionCredit() {
		forEachRepeatableStage(() -> {
			player.setQuest(slot, "done;123456");
			say(giver, "task");
			assertEquals(ConversationStates.QUEST_OFFERED, giver.getEngine().getCurrentState());
			giver.getEngine().step(player, "nie");
			assertTrue(player.isQuestCompleted(slot));
			assertEquals(1, quest.getCompletedCount(player));
		});
	}
	@Test public void journalWaitsForHoursRatherThanMinutes() {
		forEachRepeatableStage(() -> {
			player.setQuest(slot, "forging;" + (System.currentTimeMillis() - 60L * 60 * 1000));
			String history = String.join(" ", quest.getHistory(player));
			assertTrue(history, history.contains(stage == 2 ? "dwanaście" : "dwadzieścia cztery"));
			player.setQuest(slot, 1, Long.toString(System.currentTimeMillis() - hours * 60L * 60 * 1000 - 1000));
			assertTrue(String.join(" ", quest.getHistory(player)).contains("już ucichła"));
		});
	}
	@Test public void repeatedThirdStageStillQualifiesForEarnedCiupagaAchievements() {
		forEachRepeatableStage(() -> {
			player.setQuest("ciupaga_trzy_wasy", "start;;1");
			for (Achievement achievement : new CiupagaAchievementFactory().createAchievements()) {
				assertTrue(achievement.isFulfilled(player));
			}
		});
	}
	@Test public void completedQuestOffersARepeatMarkerWithoutStartingIt() {
		forEachRepeatableStage(() -> {
			player.setQuest(slot, "done");
			assertEquals(QuestMarker.REPEATABLE, QuestMarkerService.getMarker(player, giver));
			assertEquals("done", player.getQuest(slot));
			player.setLevel(1);
			assertEquals(QuestMarker.NONE, QuestMarkerService.getMarker(player, giver));
		});
	}

	private void forEachRepeatableStage(final Runnable check) {
		for (final int upgrade : new int[] { 2, 3 }) {
			stage = upgrade;
			try {
				setUpRepeat();
				check.run();
			} finally {
				cleanUpRepeat();
			}
		}
	}

	private static final String[] QUESTS = {"zlota_ciupaga", "zlota_ciupaga_was", "ciupaga_dwa_wasy", "ciupaga_trzy_wasy"};
	private static final String[] NPCS = {"Kowal Andrzej", "Józek", "Krasnolud", "Hadrin"};
	private static final String[] ITEMS = {"ciupaga", "złota ciupaga", "złota ciupaga z wąsem",
			"złota ciupaga z dwoma wąsami", "złota ciupaga z trzema wąsami"};

	private void setUpInheritance() {
		PlayerTestHelper.createPlayer("ciupaga_setup");
		NPCList.get().clear();
		for (final String name : new String[] {"Kowal Andrzej", "Józek", "Krasnolud", "Hadrin", "Władca Smoków"}) {
			final SpeakerNPC npc = SpeakerNPCTestHelper.createSpeakerNPC(name);
			npc.addGreeting("Witaj.");
			npc.addGoodbye("Do widzenia.");
			NPCList.get().add(npc);
		}
		new BuiltQuest(new ZlotaCiupaga().story()).addToWorld();
		new BuiltQuest(new ZlotaCiupagaJedenWas().story()).addToWorld();
		new ZlotaCiupagaDwaWasy().addToWorld();
		new ZlotaCiupagaTrzyWasy().addToWorld();
	}

	private void clearInheritanceNpcs() {
		NPCList.get().clear();
	}

	private void supply(final Player player, final String name, final int quantity) {
		final Item item = SingletonRepository.getEntityManager().getItem(name);
		if (item instanceof StackableItem) {
			((StackableItem) item).setQuantity(quantity);
		}
		player.getSlot("bag").add(item);
	}

	private void upgradeChain(final ItemRarity startingRarity) {
		final Player player = PlayerTestHelper.createPlayer("ciupaga_quest_player");
		player.setLevel(500);
		player.addKarma(5000);
		player.setQuest("kill_herszt_basehp", "done");
		player.setQuest("help_wielkolud_basehp", "done");
		player.setSoloKill("złota śmierć");
		Item source = SingletonRepository.getEntityManager().getItem(ITEMS[0], ItemCreationContext
				.builder(ItemCreationContext.Source.QUEST).withRarity(startingRarity).withAffixSeed(131L).build());
		source.setBoundTo(player.getName());
		player.getSlot("bag").add(source);
		for (int stage = 0; stage < QUESTS.length; stage++) {
			player.setLevel(500);
			final Map<String, String> previous = ItemAffixState.getValues(source);
			player.setQuest(QUESTS[stage], "start");
			final int[] money = {50000, 120000, 1200000, 2500000};
			final int[] wood = {5, 4, 10, 70};
			final int[] gold = {25, 70, 150, 240};
			supply(player, "money", money[stage]);
			supply(player, "polano", wood[stage]);
			supply(player, "sztabka złota", gold[stage]);
			if (stage == 1) {
				supply(player, "złoty róg", 1);
			} else if (stage == 2) {
				supply(player, "pazur zielonego smoka", 1);
				supply(player, "pazur czerwonego smoka", 1);
				supply(player, "pióro serafina", 2);
			} else if (stage == 3) {
				for (final String color : new String[] {"arktycznego", "niebieskiego", "czarnego", "złotego"}) {
					supply(player, "pazur " + color + " smoka", 1);
				}
				supply(player, "pióro azazela", 3);
				supply(player, "magiczna krew", 10);
				supply(player, "smocza krew", 5);
				supply(player, "cudowna krew", 1);
				supply(player, "wywar wąsatych smoków", 1);
			}
			final Engine engine = NPCList.get().get(NPCS[stage]).getEngine();
			assertTrue(engine.step(player, "hi"));
			final long before = System.currentTimeMillis();
			assertTrue("Crafting stage " + stage, engine.step(player, stage < 2 ? "forge" : "przedmioty"));
			assertEquals("forging", player.getQuest(QUESTS[stage], 0));
			assertTrue(Long.parseLong(player.getQuest(QUESTS[stage], 1)) >= before);
			assertFalse(new TimePassedCondition(QUESTS[stage], 1, 60).fire(player, null, null));
			assertEquals(0, player.getNumberOfEquipped(ITEMS[stage]));
			player.setQuest(QUESTS[stage], 1, "0");
			engine.step(player, "bye");
			assertTrue(engine.step(player, "hi"));
			if (stage >= 2) {
				assertTrue(engine.step(player, "nagroda"));
			}
			source = player.getFirstEquipped(ITEMS[stage + 1]);
			assertNotNull(source);
			assertEquals(startingRarity == ItemRarity.LEGENDARY ? ItemRarity.LEGENDARY : ItemRarity.EPIC, source.getRarity());
			assertTrue(ItemAffixState.getValues(source).entrySet().containsAll(previous.entrySet()));
			assertEquals(startingRarity == ItemRarity.LEGENDARY ? 4 : 2, ItemAffixState.getValues(source).size());
			assertEquals(player.getName(), source.getBoundTo());
			assertTrue(player.isQuestCompleted(QUESTS[stage]));
		}
	}

	@Test
	public void legendaryInputKeepsItsTierAndAllAffixesAtEveryBlacksmith() {
		try {
			setUpInheritance();
			upgradeChain(ItemRarity.LEGENDARY);
		} finally {
			clearInheritanceNpcs();
		}
	}

	@Test
	public void rareInputGainsOneAffixThenKeepsItsTwoEpicAffixesAtEveryBlacksmith() {
		try {
			setUpInheritance();
			upgradeChain(ItemRarity.RARE);
		} finally {
			clearInheritanceNpcs();
		}
	}
}
