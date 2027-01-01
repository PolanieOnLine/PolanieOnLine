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

import java.util.List;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Direction;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.pathfinder.Node;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.mapstuff.quest.PlayerPrivateQuestProp;
import games.stendhal.server.entity.npc.ConversationPhrases;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.action.SetQuestAction;
import games.stendhal.server.entity.npc.condition.AndCondition;
import games.stendhal.server.entity.npc.condition.QuestInStateCondition;
import games.stendhal.server.entity.npc.fsm.Engine;
import games.stendhal.server.entity.player.Player;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;
import utilities.RPClass.BlockTestHelper;

public class MieszczaninRepairTest {
	@BeforeClass
	public static void beforeClass() throws Exception {
		QuestHelper.setUpBeforeClass();
		BlockTestHelper.generateRPClasses();
		PlayerTestHelper.generatePlayerRPClasses();
	}

	@Test
	public void toolsLeadThroughInteractiveRepairAndCommunityApproval() {
		final StendhalRPZone zone = new StendhalRPZone(MieszczaninRoadScene.ZONE_NAME, 128, 128);
		final SpeakerNPC dobrawa = new SpeakerNPC("Dobrawa test");
		final SpeakerNPC stach = new SpeakerNPC("Stach test");
		final SpeakerNPC zywia = new SpeakerNPC("Żywia test");
		final SpeakerNPC milost = new SpeakerNPC("Miłost test");
		MieszczaninRepairStage.attach(zone, dobrawa, stach, zywia, milost);

		// Simulate the older main-quest transition being registered after the
		// settlement configurator but before the first player enters the zone.
		stach.add(ConversationStates.IDLE,
				ConversationPhrases.GREETING_MESSAGES,
				new AndCondition(
						new QuestInStateCondition(PierscienMieszczanina.QUEST_SLOT,
								PierscienMieszczanina.STATE_TRACKS),
						new QuestInStateCondition(MieszczaninHideoutProgress.SLOT,
								MieszczaninHideoutProgress.TOOLS_RECOVERED)),
				ConversationStates.ATTENDING,
				"Stary, niejednoznaczny tekst.",
				new SetQuestAction(PierscienMieszczanina.QUEST_SLOT,
						PierscienMieszczanina.STATE_REPAIR));

		final Player player = PlayerTestHelper.createPlayer("Alice");
		player.setQuest(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_TRACKS);
		MieszczaninHideoutProgress.markToolsRecovered(player);
		player.setPosition(70, 67);
		zone.add(player);

		greet(stach, player);
		final String stachReply = getReply(stach);
		assertEquals(ConversationStates.INFORMATION_9, stach.getEngine().getCurrentState());
		assertTrue(stachReply.contains("#naprawa"));
		assertFalse(stachReply.contains("niejednoznaczny"));
		assertTrue(player.isQuestInState(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_TRACKS));
		assertTrue(player.hasQuest(MieszczaninHideoutProgress.SLOT));
		assertFalse(hasRepairSite(zone, player));

		step(stach, player, "naprawa");
		assertTrue(player.isQuestInState(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_REPAIR));
		assertFalse(player.hasQuest(MieszczaninHideoutProgress.SLOT));
		assertTrue(hasRepairSite(zone, player));
		assertTrue(hasRepairBeam(zone, player));

		MieszczaninRepairProgress.markRepaired(player);
		MieszczaninRepairStage.syncRepairSite(zone, player);
		assertFalse(hasRepairSite(zone, player));
		assertFalse(hasRepairBeam(zone, player));

		greet(stach, player);
		assertEquals(ConversationStates.INFORMATION_9, stach.getEngine().getCurrentState());
		assertTrue(getReply(stach).contains("#belki"));
		assertFalse(MieszczaninRepairProgress.isStachConfirmed(player));
		step(stach, player, "belki");
		assertTrue(MieszczaninRepairProgress.isStachConfirmed(player));

		greet(dobrawa, player);
		assertEquals(ConversationStates.INFORMATION_8, dobrawa.getEngine().getCurrentState());
		assertTrue(getReply(dobrawa).contains("#pomoc"));
		assertFalse(MieszczaninRepairProgress.isCommunityApproved(player));
		step(dobrawa, player, "pomoc");
		assertEquals(ConversationStates.INFORMATION_9, dobrawa.getEngine().getCurrentState());
		assertTrue(getReply(dobrawa).contains("#Marianek"));
		assertFalse(MieszczaninRepairProgress.isCommunityApproved(player));
		step(dobrawa, player, "Marianek");
		assertTrue(MieszczaninRepairProgress.isCommunityApproved(player));
	}

	private static void greet(final SpeakerNPC npc, final Player player) {
		final Engine engine = npc.getEngine();
		engine.setCurrentState(ConversationStates.IDLE);
		engine.step(player, "hi");
	}

	private static void step(final SpeakerNPC npc, final Player player, final String text) {
		npc.getEngine().step(player, text);
	}

	private static boolean hasRepairSite(final StendhalRPZone zone, final Player owner) {
		for (final Entity entity : zone.getEntitiesOfClass(MieszczaninRepairSite.class)) {
			if (((MieszczaninRepairSite) entity).isOwnedBy(owner)) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasRepairBeam(final StendhalRPZone zone, final Player owner) {
		for (final Entity entity : zone.getEntitiesOfClass(MieszczaninRepairBeam.class)) {
			if (((MieszczaninRepairBeam) entity).isOwnedBy(owner)) {
				return true;
			}
		}
		return false;
	}

	@Test
	public void ownerRepairsCrossingDuringRepairStage() {
		final Player player = PlayerTestHelper.createPlayer("Alice");
		player.setPosition(10, 10);
		player.setQuest(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_REPAIR);

		final MieszczaninRepairSite site = new MieszczaninRepairSite(player);
		site.setPosition(11, 10);

		assertTrue(site.onUsed(player));
		assertTrue(MieszczaninRepairProgress.isRepaired(player));
	}

	@Test
	public void repairSiteDoesNotAdvanceOtherStages() {
		final Player player = PlayerTestHelper.createPlayer("Alice");
		player.setPosition(10, 10);
		player.setQuest(PierscienMieszczanina.QUEST_SLOT,
				PierscienMieszczanina.STATE_TRACKS);

		final MieszczaninRepairSite site = new MieszczaninRepairSite(player);
		site.setPosition(11, 10);

		assertFalse(site.onUsed(player));
		assertFalse(MieszczaninRepairProgress.isRepaired(player));
	}

	@Test
	public void witomirPathKeepsDesignedWaypoints() {
		final List<Node> path = MieszczaninRoadScene.createWitomirPath();

		assertEquals(40, path.size());
		assertEquals(MieszczaninRoadScene.WITOMIR_START_X, path.get(0).getX());
		assertEquals(MieszczaninRoadScene.WITOMIR_START_Y, path.get(0).getY());
		assertEquals(119, path.get(21).getX());
		assertEquals(57, path.get(21).getY());
		assertEquals(MieszczaninRoadScene.WITOMIR_END_X, path.get(path.size() - 1).getX());
		assertEquals(MieszczaninRoadScene.WITOMIR_END_Y, path.get(path.size() - 1).getY());
		assertEquals(Direction.DOWN, MieszczaninRoadScene.finalDirection());
	}

	@Test
	public void trackPropsUseQuestTrailWithDescriptionsAndClearEntrance() {
		final StendhalRPZone zone = new StendhalRPZone(MieszczaninRoadScene.ZONE_NAME, 128, 128);
		final Player owner = PlayerTestHelper.createPlayer("Tracker");

		MieszczaninRoadScene.ensureTrackProps(zone, owner);
		MieszczaninRoadScene.ensureTrackProps(zone, owner);

		int count = 0;
		for (final Entity entity : zone.getEntitiesOfClass(PlayerPrivateQuestProp.class)) {
			final PlayerPrivateQuestProp prop = (PlayerPrivateQuestProp) entity;
			assertEquals("Tracker", prop.getOwnerName());
			assertEquals(MieszczaninRoadScene.TRACK_TILESET,
					prop.get(PlayerPrivateQuestProp.TILESET_ATTRIBUTE));
			assertEquals(MieszczaninRoadScene.TRACK_TILESET_COLUMNS,
					prop.getInt(PlayerPrivateQuestProp.TILESET_COLUMNS_ATTRIBUTE));
			assertEquals(MieszczaninRoadScene.TRACK_Z_ORDER, prop.getInt("z"));
			assertTrue(prop.hasDescription());
			assertFalse(prop.isObstacle(owner));

			if (prop.getX() == 44 && prop.getY() == 54) {
				assertEquals(0, prop.getInt(PlayerPrivateQuestProp.TILE_INDEX_ATTRIBUTE));
			} else if (prop.getX() == 35 && prop.getY() == 72) {
				assertEquals(1, prop.getInt(PlayerPrivateQuestProp.TILE_INDEX_ATTRIBUTE));
			} else if (prop.getX() == 31 && prop.getY() == 92) {
				assertEquals(2, prop.getInt(PlayerPrivateQuestProp.TILE_INDEX_ATTRIBUTE));
			} else if (prop.getX() == 27 && prop.getY() == 94) {
				assertEquals(3, prop.getInt(PlayerPrivateQuestProp.TILE_INDEX_ATTRIBUTE));
			} else if (prop.getX() == MieszczaninRoadScene.TRACK_ENTRANCE_X
					&& prop.getY() == MieszczaninRoadScene.TRACK_ENTRANCE_Y) {
				assertEquals(4, prop.getInt(PlayerPrivateQuestProp.TILE_INDEX_ATTRIBUTE));
				assertTrue(prop instanceof MieszczaninHideoutEntrance);
				assertEquals("Wejdź|use", prop.get("menu"));
				assertTrue(prop.getDescription().contains("wejście do kryjówki"));
			}
			count++;
		}
		assertEquals(15, count);

		MieszczaninRoadScene.removeTrackProps(zone, owner);
		assertEquals(0, zone.getEntitiesOfClass(PlayerPrivateQuestProp.class).size());
	}

	@Test
	public void wreckPropsHaveIndividualDescriptions() {
		final StendhalRPZone zone = new StendhalRPZone(MieszczaninRoadScene.ZONE_NAME, 128, 128);
		final Player owner = PlayerTestHelper.createPlayer("Witness");
		owner.setQuest(PierscienMieszczanina.QUEST_SLOT, PierscienMieszczanina.STATE_ROAD);

		MieszczaninRoadScene.ensureWreckProps(zone, owner);

		int count = 0;
		for (final Entity entity : zone.getEntitiesOfClass(PlayerPrivateQuestProp.class)) {
			final PlayerPrivateQuestProp prop = (PlayerPrivateQuestProp) entity;
			if (prop.isOwnedBy(owner)) {
				assertTrue(prop.hasDescription());
				assertFalse(prop.getDescription().contains("prywatnej sceny zadania"));
				count++;
			}
		}
		assertEquals(7, count);
	}
}
