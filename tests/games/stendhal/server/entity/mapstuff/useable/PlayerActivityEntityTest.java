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
package games.stendhal.server.entity.mapstuff.useable;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import utilities.PlayerTestHelper;

public class PlayerActivityEntityTest {
	@Test
	public void logoutLeavesTheLastCoalForOtherPlayers() {
		MockStendhalRPRuleProcessor.get();
		MockStendlRPWorld.get();
		final StendhalRPZone mine = new StendhalRPZone("logout-mine", 10, 10);
		final CoalSource coal = new CoalSource();
		coal.setState(1);
		coal.setPosition(4, 5);
		mine.add(coal);

		final Player miner = PlayerTestHelper.createPlayer("miner");
		miner.setPosition(4, 4);
		mine.add(miner);
		miner.setSkill("mining", "0.2");
		assertTrue(PlayerTestHelper.equipWithItem(miner, "kilof"));
		final int experience = miner.getMiningXP();
		assertTrue(coal.onUsed(miner));
		final TurnNotifier timer = TurnNotifier.get();
		final int remaining = timer.getRemainingTurns(coal.new Activity(miner));
		assertTrue(remaining > 0);
		Player.destroy(miner);
		assertTrue(miner.isDisconnected());

		timer.logic(timer.getCurrentTurnForDebugging() + remaining);
		assertEquals(1, coal.getState());
		assertFalse(miner.isEquipped("węgiel"));
		assertEquals(experience, miner.getMiningXP());
	}
}
