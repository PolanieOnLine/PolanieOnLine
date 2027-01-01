/***************************************************************************
 *                 (C) Copyright 2018-2026 - PolanieOnLine                 *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.maps.quests.socialstatusrings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static utilities.SpeakerNPCTestHelper.getReply;

import java.lang.reflect.Method;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.QuestMarker;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.npc.ConversationPhrases;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.PlayerPrivateSpeakerNPC;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.fsm.Engine;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.player.QuestMarkerService;
import games.stendhal.server.util.TimeUtil;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class PierscienMieszczaninaTest {
	private static SpeakerNPC marianek;
	private static SpeakerNPC dobrawa;
	private static SpeakerNPC zywia;
	private static SpeakerNPC stach;
	private static SpeakerNPC milost;

	@Test
	public void questMarkerRespectsPrerequisitesAndForgingWithoutGrantingRewards() {
		final PierscienMieszczanina quest = new PierscienMieszczanina();
		final Player player = PlayerTestHelper.createPlayer("MarkerMieszczanin");
		player.setLevel(150);
		player.setQuest(PierscienMieszczanina.ZLOTA_CIUPAGA_QUEST_SLOT, "done");
		assertEquals(QuestMarker.AVAILABLE, QuestMarkerService.getMarkerForQuest(
				player, marianek, quest, java.util.Collections.emptyList()));
		final Player locked = PlayerTestHelper.createPlayer("MarkerLocked");
		assertEquals(QuestMarker.NONE, QuestMarkerService.getMarkerForQuest(
				locked, marianek, quest, java.util.Collections.emptyList()));
		player.setQuest(PierscienMieszczanina.QUEST_SLOT, "forging;" + System.currentTimeMillis());
		assertEquals(QuestMarker.IN_PROGRESS, QuestMarkerService.getMarkerForQuest(
				player, marianek, quest, java.util.Collections.emptyList()));
		player.setQuest(PierscienMieszczanina.QUEST_SLOT, "forging;0");
		assertEquals(QuestMarker.READY, QuestMarkerService.getMarkerForQuest(
				player, marianek, quest, java.util.Collections.emptyList()));
		assertEquals("forging;0", player.getQuest(PierscienMieszczanina.QUEST_SLOT));
		player.setQuest(PierscienMieszczanina.QUEST_SLOT, "done");
		assertEquals(QuestMarker.NONE, QuestMarkerService.getMarkerForQuest(
				player, marianek, quest, java.util.Collections.emptyList()));
	}

	@BeforeClass
	public static void beforeClass() throws Exception {
		QuestHelper.setUpBeforeClass();

		marianek = addNpc("Marianek");
		dobrawa = addNpc("Dobrawa");
		zywia = addNpc("Żywia");
		stach = addNpc("Stach");
		milost = addNpc("Miłost");

		new PierscienMieszczanina().addToWorld();
	}

	@AfterClass
	public static void afterClass() {
		SingletonRepository.getNPCList().clear();
	}

	private static SpeakerNPC addNpc(final String name) {
		final SpeakerNPC npc = new SpeakerNPC(name);
		SingletonRepository.getNPCList().add(npc);
		return npc;
	}

	@Test
	public void newTrialRequiresCompletedGoldenCiupagaQuestAndInteractiveIntroduction() {
		final Player player = PlayerTestHelper.createPlayer("CraftGate");
		player.setLevel(150);
		final Engine engine = marianek.getEngine();

		engine.setCurrentState(ConversationStates.ATTENDING);
		engine.step(player, "zadanie");
		assertEquals(ConversationStates.ATTENDING, engine.getCurrentState());
		assertFalse(player.hasQuest(PierscienMieszczanina.QUEST_SLOT));
		assertTrue(getReply(marianek).contains("Andrzeja"));

		player.setQuest(PierscienMieszczanina.ZLOTA_CIUPAGA_QUEST_SLOT, "done");
		engine.setCurrentState(ConversationStates.ATTENDING);
		engine.step(player, "zadanie");
		assertEquals(ConversationStates.INFORMATION_7, engine.getCurrentState());
		assertFalse(player.hasQuest(PierscienMieszczanina.QUEST_SLOT));
		assertTrue(getReply(marianek).contains("#rzemiosła"));

		engine.step(player, "rzemiosła");
		assertEquals(ConversationStates.INFORMATION_8, engine.getCurrentState());
		assertTrue(getReply(marianek).contains("#zwyczaj"));

		engine.step(player, "zwyczaj");
		assertEquals(ConversationStates.INFORMATION_9, engine.getCurrentState());
		assertTrue(getReply(marianek).contains("#Witomir"));

		engine.step(player, "Witomir");
		assertEquals(ConversationStates.QUEST_OFFERED, engine.getCurrentState());
		assertFalse(player.hasQuest(PierscienMieszczanina.QUEST_SLOT));
	}

	@Test
	public void settlementConversationsRequireFollowUpKeywordsBeforeAdvancing() {
		final Player player = PlayerTestHelper.createPlayer("Alice");
		player.setQuest(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_MEDICINE_FOUND);

		stepGreeting(dobrawa, player);
		assertEquals(PierscienMieszczanina.STATE_MEDICINE_FOUND,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));
		assertEquals(ConversationStates.INFORMATION_6, dobrawa.getEngine().getCurrentState());
		assertTrue(getReply(dobrawa).contains("#ranny"));
		step(dobrawa, player, "ranny");
		assertEquals(PierscienMieszczanina.STATE_MEDICINE_TO_ZYWIA,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));

		stepGreeting(zywia, player);
		assertEquals(PierscienMieszczanina.STATE_MEDICINE_TO_ZYWIA,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));
		assertTrue(getReply(zywia).contains("#ranę"));
		step(zywia, player, "ranę");
		assertEquals(PierscienMieszczanina.STATE_SETTLEMENT,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));

		stepGreeting(dobrawa, player);
		assertEquals(PierscienMieszczanina.STATE_SETTLEMENT,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));
		assertTrue(getReply(dobrawa).contains("#dostawy"));
		step(dobrawa, player, "dostawy");
		assertEquals(PierscienMieszczanina.STATE_SETTLEMENT,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));
		assertTrue(getReply(dobrawa).contains("#objazd"));
		step(dobrawa, player, "objazd");
		assertEquals(PierscienMieszczanina.STATE_STACH,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));

		stepGreeting(stach, player);
		assertEquals(PierscienMieszczanina.STATE_STACH,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));
		assertTrue(getReply(stach).contains("#objazd"));
		step(stach, player, "objazd");
		assertTrue(getReply(stach).contains("#narzędzia"));
		step(stach, player, "narzędzia");
		assertTrue(getReply(stach).contains("#Radomir"));
		step(stach, player, "Radomir");
		assertEquals(PierscienMieszczanina.STATE_TRACKS,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));
	}

	@Test
	public void witomirExplainsAttackInStepsBeforeStartingJourney() throws Exception {
		final Player player = PlayerTestHelper.createPlayer("WitomirTester");
		player.setQuest(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_ROAD);
		final StendhalRPZone zone = new StendhalRPZone(MieszczaninRoadScene.ZONE_NAME, 128, 128);
		player.setPosition(MieszczaninRoadScene.WITOMIR_START_X,
				MieszczaninRoadScene.WITOMIR_START_Y + 1);
		zone.add(player);
		final PierscienMieszczanina quest = new PierscienMieszczanina();

		final Method sync = PierscienMieszczanina.class.getDeclaredMethod(
				"syncPrivateRoadScene", Player.class, StendhalRPZone.class);
		sync.setAccessible(true);
		sync.invoke(quest, player, zone);

		PlayerPrivateSpeakerNPC witomir = null;
		for (final Entity entity : zone.getEntitiesOfClass(PlayerPrivateSpeakerNPC.class)) {
			final PlayerPrivateSpeakerNPC candidate = (PlayerPrivateSpeakerNPC) entity;
			if (candidate.isOwnedBy(player) && "Witomir".equals(candidate.getTitle())) {
				witomir = candidate;
				break;
			}
		}
		assertTrue(witomir != null);

		final Engine engine = witomir.getEngine();
		engine.setCurrentState(ConversationStates.IDLE);
		engine.step(player, "hi");
		assertEquals(PierscienMieszczanina.STATE_ROAD,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));
		assertFalse(witomir.hasPath());
		assertTrue(getReply(witomir).contains("#napad"));

		engine.step(player, "napad");
		assertEquals(ConversationStates.INFORMATION_1, engine.getCurrentState());
		assertTrue(getReply(witomir).contains("#ładunek"));
		assertFalse(witomir.hasPath());

		engine.step(player, "ładunek");
		assertEquals(ConversationStates.INFORMATION_2, engine.getCurrentState());
		assertTrue(getReply(witomir).contains("#lekarstwo"));
		assertFalse(witomir.hasPath());

		engine.step(player, "lekarstwo");
		assertEquals(ConversationStates.QUEST_OFFERED, engine.getCurrentState());
		assertEquals(PierscienMieszczanina.STATE_ROAD,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));
		assertFalse(witomir.hasPath());

		engine.step(player, "yes");
		assertEquals(PierscienMieszczanina.STATE_MEDICINE,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));
		assertEquals(ConversationStates.IDLE, engine.getCurrentState());
		assertTrue(witomir.hasPath());

		int crates = 0;
		for (final Entity entity : zone.getEntitiesOfClass(MieszczaninMedicineCrate.class)) {
			if (((MieszczaninMedicineCrate) entity).isOwnedBy(player)) {
				crates++;
			}
		}
		assertEquals(1, crates);
	}

	@Test
	public void recoveredToolsMoveQuestToRepairStage() {
		final Player player = PlayerTestHelper.createPlayer("Repairer");
		player.setQuest(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_TRACKS);
		MieszczaninHideoutProgress.markToolsRecovered(player);

		stepGreeting(stach, player);

		assertEquals(PierscienMieszczanina.STATE_REPAIR,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));
		assertFalse(player.hasQuest(MieszczaninHideoutProgress.SLOT));
	}

	@Test
	public void legacyStartMovesToNewRoadStoryWithoutGoldenCiupagaGate() {
		final Player player = PlayerTestHelper.createPlayer("Legacy");
		player.setQuest(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_LEGACY_START);

		final Engine engine = marianek.getEngine();
		engine.setCurrentState(ConversationStates.ATTENDING);
		engine.step(player, "zadanie");

		assertEquals(PierscienMieszczanina.STATE_ROAD,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));
	}

	@Test
	public void milostDoesNotAdvanceQuest() {
		final Player player = PlayerTestHelper.createPlayer("Listener");
		player.setQuest(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_SETTLEMENT);

		stepGreeting(milost, player);
		assertEquals(PierscienMieszczanina.STATE_SETTLEMENT,
				player.getQuest(PierscienMieszczanina.QUEST_SLOT));
	}

	private static void stepGreeting(final SpeakerNPC npc, final Player player) {
		final Engine engine = npc.getEngine();
		engine.setCurrentState(ConversationStates.IDLE);
		engine.step(player, "hi");
	}

	private static void step(final SpeakerNPC npc, final Player player, final String text) {
		npc.getEngine().step(player, text);
	}

	@Test
	public void approvedPlayerHandsMaterialsToMarianekBeforeForgingStarts() {
		final SpeakerNPC marianek = new SpeakerNPC("Marianek test");
		MieszczaninFinale.attach(marianek);

		final Player player = PlayerTestHelper.createPlayer("Alice");
		player.setQuest(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_REPAIR);
		MieszczaninRepairProgress.markCommunityApproved(player);
		PlayerTestHelper.equipWithStackableItem(player, "sztabka srebra", 2);
		PlayerTestHelper.equipWithStackableItem(player, "sztabka miedzi", 1);
		PlayerTestHelper.equipWithStackableItem(player, "węgiel drzewny", 3);

		final Engine engine = marianek.getEngine();
		askQuest(marianek, player);
		assertEquals(ConversationStates.INFORMATION_7, engine.getCurrentState());
		final String opening = getReply(marianek);
		assertTrue(opening.contains("#polegać"));
		assertFalse(opening.contains("ciupag"));
		assertFalse(player.isEquipped("pierścień mieszczanina"));

		engine.step(player, "polegać");
		assertEquals(ConversationStates.INFORMATION_8, engine.getCurrentState());
		assertTrue(getReply(marianek).contains("#materiały"));

		engine.step(player, "materiały");
		assertEquals(ConversationStates.QUEST_ITEM_QUESTION, engine.getCurrentState());
		assertTrue(getReply(marianek).contains("2 sztabki srebra"));

		engine.step(player, ConversationPhrases.YES_MESSAGES.get(0));
		assertTrue(player.getQuest(PierscienMieszczanina.QUEST_SLOT).startsWith("forging;"));
		assertFalse(player.isEquipped("sztabka srebra"));
		assertFalse(player.isEquipped("sztabka miedzi"));
		assertFalse(player.isEquipped("węgiel drzewny"));
		assertFalse(player.isEquipped("pierścień mieszczanina"));
		assertTrue(player.hasQuest(MieszczaninRepairProgress.SLOT));
	}

	@Test
	public void forgingDoesNotFinishBeforeOneHourPasses() {
		final SpeakerNPC marianek = new SpeakerNPC("Marianek waiting test");
		MieszczaninFinale.attach(marianek);

		final Player player = PlayerTestHelper.createPlayer("Bob");
		player.setQuest(PierscienMieszczanina.QUEST_SLOT,
				"forging;" + System.currentTimeMillis());

		askQuest(marianek, player);

		assertFalse(player.isEquipped("pierścień mieszczanina"));
		assertTrue(player.getQuest(PierscienMieszczanina.QUEST_SLOT).startsWith("forging;"));
		assertTrue(getReply(marianek).contains("Jeszcze nie"));
	}

	@Test
	public void playerReceivesRingAfterForgingTimePasses() {
		final SpeakerNPC marianek = new SpeakerNPC("Marianek ready test");
		MieszczaninFinale.attach(marianek);

		final Player player = PlayerTestHelper.createPlayer("Celina");
		MieszczaninRepairProgress.markCommunityApproved(player);
		MieszczaninHideoutProgress.markCleared(player);
		final long oldTimestamp = System.currentTimeMillis()
				- 61L * TimeUtil.MILLISECONDS_IN_MINUTE;
		player.setQuest(PierscienMieszczanina.QUEST_SLOT,
				"forging;" + oldTimestamp);

		askQuest(marianek, player);
		assertEquals(ConversationStates.INFORMATION_9,
				marianek.getEngine().getCurrentState());
		assertTrue(getReply(marianek).contains("#pierścień"));
		assertFalse(player.isEquipped("pierścień mieszczanina"));

		marianek.getEngine().step(player, "pierścień");
		assertTrue(player.isQuestInState(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_DONE));
		assertTrue(player.isEquipped("pierścień mieszczanina"));
		assertFalse(player.hasQuest(MieszczaninRepairProgress.SLOT));
		assertFalse(player.hasQuest(MieszczaninHideoutProgress.SLOT));
	}

	@Test
	public void missingMaterialsDoNotAdvanceOrConsumeAnything() {
		final SpeakerNPC marianek = new SpeakerNPC("Marianek materials test");
		MieszczaninFinale.attach(marianek);

		final Player player = PlayerTestHelper.createPlayer("Daria");
		player.setQuest(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_REPAIR);
		MieszczaninRepairProgress.markCommunityApproved(player);
		PlayerTestHelper.equipWithStackableItem(player, "sztabka srebra", 2);

		final Engine engine = marianek.getEngine();
		askQuest(marianek, player);
		engine.step(player, "polegać");
		engine.step(player, "materiały");
		engine.step(player, ConversationPhrases.YES_MESSAGES.get(0));

		assertTrue(player.isQuestInState(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_REPAIR));
		assertTrue(player.isEquipped("sztabka srebra", 2));
		assertFalse(player.isEquipped("pierścień mieszczanina"));
		assertTrue(getReply(marianek).contains("Brakuje"));
	}

	@Test
	public void malformedForgingTimestampDoesNotPermanentlyTrapPlayer() {
		final SpeakerNPC marianek = new SpeakerNPC("Marianek recovery test");
		MieszczaninFinale.attach(marianek);

		final Player player = PlayerTestHelper.createPlayer("Eryk");
		player.setQuest(PierscienMieszczanina.QUEST_SLOT, "forging;broken");

		askQuest(marianek, player);
		assertEquals(ConversationStates.INFORMATION_9,
				marianek.getEngine().getCurrentState());
		marianek.getEngine().step(player, "pierścień");
		assertTrue(player.isQuestInState(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_DONE));
		assertTrue(player.isEquipped("pierścień mieszczanina"));
	}

	@Test
	public void finaleDoesNotAdvanceBeforeCommunityApproval() {
		final SpeakerNPC marianek = new SpeakerNPC("Marianek reminder test");
		MieszczaninFinale.attach(marianek);

		final Player player = PlayerTestHelper.createPlayer("Filip");
		player.setQuest(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_REPAIR);

		askQuest(marianek, player);

		assertTrue(player.isQuestInState(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_REPAIR));
		assertFalse(player.isEquipped("pierścień mieszczanina"));
	}

	private static void askQuest(final SpeakerNPC npc, final Player player) {
		final Engine engine = npc.getEngine();
		engine.setCurrentState(ConversationStates.ATTENDING);
		engine.step(player, ConversationPhrases.QUEST_MESSAGES.get(0));
	}
}
