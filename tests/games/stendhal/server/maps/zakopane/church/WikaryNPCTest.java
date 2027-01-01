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
package games.stendhal.server.maps.zakopane.church;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static utilities.SpeakerNPCTestHelper.getReply;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.entity.npc.SpeakerNPC;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;
import utilities.ZonePlayerAndNPCTestImpl;

public class WikaryNPCTest extends ZonePlayerAndNPCTestImpl {
	private static final String ZONE = "wikary_test";

	@BeforeClass
	public static void prepareWorld() throws Exception {
		QuestHelper.setUpBeforeClass();
		setupZone(ZONE);
	}

	public WikaryNPCTest() {
		setNpcNames("Wikary");
		setZoneForPlayer(ZONE);
		addZoneConfigurator(new WikaryNPC(), ZONE);
	}

	@Test
	public void donationBuysPotionAndLeavesTheMarkInPlace() {
		player.put("last_player_kill_time", System.currentTimeMillis());
		PlayerTestHelper.equipWithMoney(player, 100_000);
		assertTrue(ask("hi").contains("zdejmij 100000 money"));
		assertTrue(ask("datek").contains("gigantyczny eliksir"));

		ask("datek 100000 money");

		assertTrue(player.isBadBoy());
		assertEquals(0, player.getNumberOfEquipped("money"));
		assertTrue(player.isEquipped("gigantyczny eliksir"));
	}

	@Test
	public void markRemovalChargesOnlyWhileThePlayerHasTheMark() {
		PlayerTestHelper.equipWithMoney(player, 200_000);
		ask("hi");
		assertEquals("Nie masz piętna zabójcy.", ask("zdejmij 100000 money"));
		assertEquals(200_000, player.getNumberOfEquipped("money"));

		player.put("last_player_kill_time", System.currentTimeMillis());
		assertTrue(ask("zdejmij 99999 money").contains("zdejmij 100000 money"));
		assertTrue(player.isBadBoy());
		assertEquals(200_000, player.getNumberOfEquipped("money"));

		assertTrue(ask("zdejmij 100000 money").contains("Zdjąłem"));
		assertFalse(player.isBadBoy());
		assertEquals(100_000, player.getNumberOfEquipped("money"));
		assertEquals("Nie masz piętna zabójcy.", ask("zdejmij 100000 money"));
		assertEquals(100_000, player.getNumberOfEquipped("money"));
	}

	private String ask(final String text) {
		final SpeakerNPC npc = getNPC("Wikary");
		assertTrue(text, npc.getEngine().step(player, text));
		return getReply(npc);
	}
}
