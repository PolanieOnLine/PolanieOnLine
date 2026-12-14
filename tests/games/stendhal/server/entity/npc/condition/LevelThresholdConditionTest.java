/* $Id$ */
/***************************************************************************
 *                   (C) Copyright 2003-2010 - Stendhal                    *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.entity.npc.condition;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.Log4J;
import utilities.PlayerTestHelper;

public class LevelThresholdConditionTest {

	@BeforeClass
	public static void setUpWorld() {
		Log4J.init();
		MockStendlRPWorld.get();
	}

	@AfterClass
	public static void tearDownWorld() {
		MockStendlRPWorld.reset();
	}

	@Test
	public void checksStrictLevelThresholds() {
		final Player player = PlayerTestHelper.createPlayer("player");
		player.setLevel(100);

		assertTrue(new LevelGreaterThanCondition(99).fire(player, null, null));
		assertFalse(new LevelGreaterThanCondition(100).fire(player, null, null));
		assertFalse(new LevelGreaterThanCondition(101).fire(player, null, null));

		assertFalse(new LevelLessThanCondition(99).fire(player, null, null));
		assertFalse(new LevelLessThanCondition(100).fire(player, null, null));
		assertTrue(new LevelLessThanCondition(101).fire(player, null, null));
	}

	@Test
	public void describesTheComparison() {
		assertEquals("level > 0 ", new LevelGreaterThanCondition(0).toString());
		assertEquals("level < 0 ", new LevelLessThanCondition(0).toString());
	}

	@Test
	public void equalityAndHashCodeUseTheThreshold() {
		assertThresholdEquality(new LevelGreaterThanCondition(101), new LevelGreaterThanCondition(101),
				new LevelGreaterThanCondition(102));
		assertThresholdEquality(new LevelLessThanCondition(101), new LevelLessThanCondition(101),
				new LevelLessThanCondition(102));
	}

	private static void assertThresholdEquality(final ChatCondition condition, final ChatCondition same,
			final ChatCondition different) {
		assertEquals(condition, same);
		assertEquals(condition.hashCode(), same.hashCode());
		assertFalse(condition.equals(different));
		assertFalse(different.equals(condition));
	}
}
