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
package games.stendhal.server.entity.mapstuff.source;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.entity.mapstuff.useable.FishSource;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.Log4J;
import utilities.PlayerTestHelper;
import utilities.RPClass.FishSourceTestHelper;

public class FishSourceTest {
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		Log4J.init();
		MockStendhalRPRuleProcessor.get();

		MockStendlRPWorld.get();
		FishSourceTestHelper.generateRPClasses();
	}

	/**
	 * Tests for onUsed.
	 */
	@Test
	public void testOnUsed() {
		final StendhalRPZone zone = new StendhalRPZone("fishing", 10, 10);
		final FishSource fs = new FishSource("płotka");
		final Player player = PlayerTestHelper.createPlayer("bob");
		zone.add(fs);
		zone.add(player);

		fs.onUsed(player);
		assertEquals("Potrzebujesz wędki do łowienia ryb.",
				player.events().get(0).get("text"));
		player.clearEvents();
		PlayerTestHelper.equipWithItem(player, "wędka");
		assertTrue(player.isEquipped("wędka"));
		fs.onUsed(player);
		assertEquals("Rozpocząłeś łowienie ryb.", player.events().get(0).get("text"));
		player.clearEvents();
		fs.onUsed(player);
		assertFalse(player.has("private_text"));
		// Moving the cast to another tile must not start a second attempt.
		final FishSource other = new FishSource("okoń");
		zone.add(other);
		other.onUsed(player);
		assertTrue(player.events().isEmpty());
		other.cancelPendingActivities();
		fs.onUsed(player);
		assertTrue(player.events().isEmpty());
		final Player player2 = PlayerTestHelper.createPlayer("alice");
		zone.add(player2);

		PlayerTestHelper.equipWithItem(player2, "wędka");
		fs.onUsed(player2);
		assertEquals("Rozpocząłeś łowienie ryb.", player2.events().get(0).get("text"));
		finishFishing();
	}

	@Test
	public void changingMapsCancelsTheCatchEvenAtTheSameCoordinates() {
		final StendhalRPZone bank = new StendhalRPZone("bank", 10, 10);
		final StendhalRPZone other = new StendhalRPZone("other", 10, 10);
		final FishSource water = new FishSource("płotka");
		water.setPosition(4, 5);
		bank.add(water);
		final Player player = PlayerTestHelper.createPlayer("angler");
		player.setPosition(4, 4);
		bank.add(player);
		PlayerTestHelper.equipWithItem(player, "wędka");
		player.setSkill("fishing", "1.0");

		assertTrue(water.onUsed(player));
		bank.remove(player);
		other.add(player);
		player.setPosition(4, 4);
		finishFishing();
		assertFalse(player.isEquipped("płotka"));

		other.remove(player);
		bank.add(player);
		player.setPosition(4, 4);
		assertTrue(water.onUsed(player));
		finishFishing();
		assertTrue(player.isEquipped("płotka"));
	}

	@Test
	public void removingTheRodBeforeCompletionCancelsTheCatch() {
		final StendhalRPZone bank = new StendhalRPZone("river", 10, 10);
		final FishSource water = new FishSource("płotka");
		bank.add(water);
		final Player player = PlayerTestHelper.createPlayer("fisher");
		bank.add(player);
		player.setSkill("fishing", "1.0");
		PlayerTestHelper.equipWithItem(player, "wędka");

		assertTrue(water.onUsed(player));
		assertTrue(player.drop("wędka"));
		player.clearEvents();
		finishFishing();
		assertFalse(player.isEquipped("płotka"));
		assertEquals("Potrzebujesz wędki do łowienia ryb.", player.events().get(0).get("text"));
	}

	private void finishFishing() {
		final TurnNotifier timer = SingletonRepository.getTurnNotifier();
		final int end = timer.getCurrentTurnForDebugging() + SingletonRepository.getRPWorld().getTurnsInSeconds(10);
		while (timer.getCurrentTurnForDebugging() < end) {
			timer.logic(timer.getCurrentTurnForDebugging() + 1);
		}
	}
}
