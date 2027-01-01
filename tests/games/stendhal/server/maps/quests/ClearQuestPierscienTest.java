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

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.core.IsEqual.equalTo;
import static org.junit.Assert.*;
import static utilities.SpeakerNPCTestHelper.getReply;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Translation;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.money.MoneyUtils;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.NPCList;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.fsm.Engine;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.dragon.cave.eFuRNPC;
import games.stendhal.server.maps.wieliczka.blacksmith.KowalWincentyNPC;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;
import utilities.RPClass.ItemTestHelper;

public class ClearQuestPierscienTest {
	private static final String SERVICE_SLOT = "clear_questy_pierscieni";
	private static final String CLOAK_SLOT = "mithril_cloak";

	private Player player;
	private SpeakerNPC npc;
	private Engine engine;

	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		QuestHelper.setUpBeforeClass();
		MockStendlRPWorld.get();
		final StendhalRPZone zone = new StendhalRPZone("test_efur_reset");
		new eFuRNPC().configureZone(zone, null);
		new ClearQuestPierscien().addToWorld();
	}

	@Before
	public void setUp() {
		player = PlayerTestHelper.createPlayer("resetter");
		player.setLevel(150);
		npc = SingletonRepository.getNPCList().get("eFuR");
		engine = npc.getEngine();
	}

	@Test
	public void activeCloakCanBePreparedButOrdinaryYesDoesNotResetIt() {
		player.setQuest(CLOAK_SLOT, "machine;olejek=1");

		engine.step(player, "hi");
		engine.step(player, "zadanie");
		engine.step(player, "płaszcz");

		assertThat(player.getQuest(SERVICE_SLOT), equalTo("confirm:plaszcz"));
		assertThat(getReply(npc), containsString("potwierdzam"));

		engine.step(player, "tak");
		assertThat(player.getQuest(CLOAK_SLOT), equalTo("machine;olejek=1"));
		assertThat(player.getQuest(SERVICE_SLOT), equalTo("confirm:plaszcz"));
	}

	@Test
	public void confirmationResetsCloakWithoutAwardingExperience() {
		player.setQuest(CLOAK_SLOT, "machine;olejek=1");
		final Item money = ItemTestHelper.createItem("money", 2000000);
		player.getSlot("bag").add(money);
		final int xp = player.getXP();

		engine.step(player, "hi");
		engine.step(player, "płaszcz");
		engine.step(player, "potwierdzam");

		assertFalse(player.hasQuest(CLOAK_SLOT));
		assertFalse(player.hasQuest(SERVICE_SLOT));
		assertThat(player.getXP(), equalTo(xp));
		assertThat(player.getNumberOfEquipped("money"), equalTo(0));

		player.setQuest(CLOAK_SLOT, "machine;olejek=1");
		player.getSlot("bag").add(ItemTestHelper.createItem("money", 1500000000));
		player.getSlot("bag").add(ItemTestHelper.createItem("money", 1500000000));
		engine.step(player, "płaszcz");
		engine.step(player, "potwierdzam");

		assertFalse(player.hasQuest(CLOAK_SLOT));
		assertFalse(player.hasQuest(SERVICE_SLOT));
		assertThat(player.getXP(), equalTo(xp));
		assertThat(MoneyUtils.getTotalMoneyInCopper(player), equalTo(2998000000L));
	}

	@Test
	public void incompletePaymentDoesNotConsumeAnythingOrResetQuest() {
		player.setQuest(CLOAK_SLOT, "machine;olejek=1");
		final Item money = ItemTestHelper.createItem("money", 1000000);
		player.getSlot("bag").add(money);

		engine.step(player, "hi");
		engine.step(player, "płaszcz");
		engine.step(player, "potwierdzam");

		assertTrue(player.hasQuest(CLOAK_SLOT));
		assertThat(player.getQuest(CLOAK_SLOT), equalTo("machine;olejek=1"));
		assertThat(player.getNumberOfEquipped("money"), equalTo(1000000));
		assertThat(player.getQuest(SERVICE_SLOT), equalTo("confirm:plaszcz"));
	}

	@Test
	public void oldPendingSelectionStillRequiresExplicitConfirmation() {
		player.setQuest(CLOAK_SLOT, "machine;olejek=1");
		player.setQuest(SERVICE_SLOT, "plaszcz");

		engine.step(player, "hi");
		engine.step(player, "zadanie");

		assertThat(getReply(npc), containsString("potwierdzam"));
		assertTrue(player.hasQuest(CLOAK_SLOT));
	}

	@Test public void englishRingAndPolishPierscienBothCollectTheCanonicalReward() {
		final SpeakerNPC previousSmith = NPCList.get().remove("Kowal Wincenty");
		try {
			for (String word : new String[] {"ring", "pierścień"}) {
			NPCList.get().remove("Kowal Wincenty");
			new KowalWincentyNPC().configureZone(new StendhalRPZone("gold_ring_translation_test"), null);
			SpeakerNPC npc = NPCList.get().get("Kowal Wincenty");
			new ZlotyPierscien().addToWorld();
			Player player = PlayerTestHelper.createPlayer("GoldRing" + word.length());
			player.setLanguage(word.equals("ring") ? "en" : "pl");
			player.setQuest("zloty_pierscien", "forging;0");
			npc.getEngine().setCurrentState(ConversationStates.ATTENDING);
			assertTrue(word, npc.getEngine().step(player, word));
			assertEquals(word, "done", player.getQuest("zloty_pierscien"));
			assertEquals(1, player.getNumberOfEquipped("złoty pierścień"));
			assertEquals(player.getName(), player.getFirstEquipped("złoty pierścień").getBoundTo());
			}
		} finally {
			NPCList.get().remove("Kowal Wincenty");
			if (previousSmith != null) {
				NPCList.get().add(previousSmith);
			}
		}
	}

	@Test public void englishInstructionsAndHistoryUseTheAcceptedEnglishKeyword() {
		String source = "Widzę, że masz wszystko o co cię prosiłem. Wróć za 1 godzinę, a złoty pierścień będzie gotowy. Przypomnij mi mówiąc #pierścień.";
		String english = "I see you have everything I asked for. Return in 1 hour, and the golden ring will be ready. Remind me by saying #ring.";
		assertEquals(english, Translation.getText("en", source));
		assertEquals(source, Translation.getText("pl", source));
		assertEquals("pierścień", Translation.getOriginalKeyword("en", "ring", english));
		assertEquals("Apparently Wincenty the blacksmith finished his work. Password: ring.", Translation.getText("en", "Podobno Kowal Wincenty skończył swoją robotę. Hasło: pierścień."));
		assertEquals("I must collect the ring in 1 hour. Password: ring.", Translation.getText("en", "Po pierścień mam zgłosić się za 1 godzinę. Hasło: pierścień."));
	}
}
