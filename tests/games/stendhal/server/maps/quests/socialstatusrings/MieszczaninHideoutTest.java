/***************************************************************************
 *                 (C) Copyright 2018-2026 - PolanieOnLine                 *
 ***************************************************************************/
package games.stendhal.server.maps.quests.socialstatusrings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.tiled.LayerDefinition;
import games.stendhal.common.tiled.StendhalMapStructure;
import games.stendhal.server.entity.player.Player;
import utilities.PlayerTestHelper;

public class MieszczaninHideoutTest {
	@Test
	public void existingHideoutBanditsAreRaisedAboveQuestEntryLevel() {
		assertEquals(165, MieszczaninQuestBandit.challengeLevel(130));
		assertEquals(170, MieszczaninQuestBandit.challengeLevel(135));
		assertEquals(175, MieszczaninQuestBandit.challengeLevel(140));

		assertEquals(1480, MieszczaninQuestBandit.challengeAtk(130, 740));
		assertEquals(1425, MieszczaninQuestBandit.challengeAtk(135, 500));
		assertEquals(1650, MieszczaninQuestBandit.challengeAtk(140, 800));

		assertEquals(85, MieszczaninQuestBandit.challengeDef(130, 27));
		assertEquals(97, MieszczaninQuestBandit.challengeDef(135, 32));
		assertEquals(112, MieszczaninQuestBandit.challengeDef(140, 57));

		assertEquals(2800, MieszczaninQuestBandit.challengeHP(130, 800));
		assertEquals(4000, MieszczaninQuestBandit.challengeHP(135, 1200));
		assertEquals(5200, MieszczaninQuestBandit.challengeHP(140, 1100));
		assertTrue(MieszczaninQuestBandit.minimumSpeed() >= 0.9);
	}

	@Test
	public void fixedHideoutMapKeepsSafeEntranceAndSolidBoundary() {
		final StendhalMapStructure map = MieszczaninHideoutInstanceFactory.createMapStructure();
		final LayerDefinition floor = map.getLayer("0_floor");
		final LayerDefinition terrain = map.getLayer("1_terrain");
		final LayerDefinition collision = map.getLayer("collision");

		assertEquals(1, collision.getTileAt(0, 0));
		assertEquals(1, collision.getTileAt(MieszczaninHideoutInstanceFactory.WIDTH - 1,
				MieszczaninHideoutInstanceFactory.HEIGHT - 1));
		assertEquals(0, collision.getTileAt(MieszczaninHideoutInstanceFactory.START_X,
				MieszczaninHideoutInstanceFactory.START_Y));
		assertEquals(59, floor.getTileAt(MieszczaninHideoutInstanceFactory.EXIT_X,
				MieszczaninHideoutInstanceFactory.EXIT_Y));

		// Wall faces must point into the room on every side.
		assertEquals(16, terrain.getTileAt(1, 0));
		assertEquals(19, terrain.getTileAt(1,
				MieszczaninHideoutInstanceFactory.HEIGHT - 1));
		assertEquals(15, terrain.getTileAt(0, 1));
		assertEquals(20, terrain.getTileAt(MieszczaninHideoutInstanceFactory.WIDTH - 1, 1));
	}

	@BeforeClass
	public static void beforeClass() {
		PlayerTestHelper.generatePlayerRPClasses();
	}

	@Test
	public void progressSurvivesAsMonotonicInternalStages() {
		final Player player = PlayerTestHelper.createPlayer("Tracker");

		assertFalse(MieszczaninHideoutProgress.isCleared(player));
		MieszczaninHideoutProgress.markCleared(player);
		assertTrue(MieszczaninHideoutProgress.isCleared(player));
		assertFalse(MieszczaninHideoutProgress.isMessengerFreed(player));

		MieszczaninHideoutProgress.markMessengerFreed(player);
		assertTrue(MieszczaninHideoutProgress.isMessengerFreed(player));
		assertFalse(MieszczaninHideoutProgress.areToolsRecovered(player));

		MieszczaninHideoutProgress.markToolsRecovered(player);
		MieszczaninHideoutProgress.markCleared(player);
		MieszczaninHideoutProgress.markMessengerFreed(player);
		assertTrue(MieszczaninHideoutProgress.areToolsRecovered(player));
		assertTrue(player.isQuestInState(MieszczaninHideoutProgress.SLOT,
				MieszczaninHideoutProgress.TOOLS_RECOVERED));

		MieszczaninHideoutProgress.clear(player);
		assertFalse(player.hasQuest(MieszczaninHideoutProgress.SLOT));
	}
}
