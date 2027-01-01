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
package games.stendhal.server.maps;

import static org.junit.Assert.*;

import java.util.Collections;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.core.config.ZoneConfigurator;
import games.stendhal.server.core.config.zone.TMXLoader;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.gdansk.ship.GdanskFerry;
import games.stendhal.server.maps.krakow.ship.KrakowFerry;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;
import utilities.SpeakerNPCTestHelper;

/** Exercise disembarking against the actual port maps, including collision. */
public class FerryTest {
	private static StendhalRPZone warsaw;
	private static StendhalRPZone krakow;
	private static StendhalRPZone gdansk;

	@BeforeClass
	public static void initialize() throws Exception {
		QuestHelper.setUpBeforeClass();
		warsaw = load("0_warszawa_c", "Level 0/warszawa/c.tmx");
		load("0_warszawa_ne", "Level 0/warszawa/ne.tmx");
		krakow = load("0_krakow_wisla_e", "Level 0/krakow/wisla_e.tmx");
		gdansk = load("0_gdansk_city_nw", "Level 0/gdansk/city_nw.tmx");
	}

	@Test
	public void krakowFerryDisembarksAtBothPorts() {
		final StendhalRPZone ship = new StendhalRPZone("krakow_arrival_test", 128, 128);
		MockStendlRPWorld.get().addRPZone(ship);
		SingletonRepository.getNPCList().remove("Maryna");
		new games.stendhal.server.maps.krakow.ship.CoastConveyerNPC().configureZone(ship, Collections.emptyMap());
		final SpeakerNPC npc = SingletonRepository.getNPCList().get("Maryna");
		final KrakowFerry ferry = SingletonRepository.getKrakowFerry();
		do {
			ferry.onTurnReached(0);
		} while (ferry.getState() != KrakowFerry.Status.ANCHORED_AT_WARSZAWA);
		arrive(ship, npc, warsaw, 3, 63, "krakow_to_warsaw");
		do {
			ferry.onTurnReached(0);
		} while (ferry.getState() != KrakowFerry.Status.ANCHORED_AT_KRAKOW);
		arrive(ship, npc, krakow, 12, 94, "warsaw_to_krakow");
		SingletonRepository.getNPCList().remove("Maryna");
	}

	@Test
	public void gdanskFerryDisembarksAtBothPorts() {
		final StendhalRPZone ship = new StendhalRPZone("gdansk_arrival_test", 128, 128);
		MockStendlRPWorld.get().addRPZone(ship);
		SingletonRepository.getNPCList().remove("Basia");
		new games.stendhal.server.maps.gdansk.ship.CoastConveyerNPC().configureZone(ship, Collections.emptyMap());
		final SpeakerNPC npc = SingletonRepository.getNPCList().get("Basia");
		final GdanskFerry ferry = SingletonRepository.getGdanskFerry();
		do {
			ferry.onTurnReached(0);
		} while (ferry.getState() != GdanskFerry.Status.ANCHORED_AT_WARSZAWA);
		arrive(ship, npc, warsaw, 24, 92, "gdansk_to_warsaw");
		do {
			ferry.onTurnReached(0);
		} while (ferry.getState() != GdanskFerry.Status.ANCHORED_AT_GDANSK);
		arrive(ship, npc, gdansk, 71, 37, "warsaw_to_gdansk");
		SingletonRepository.getNPCList().remove("Basia");
	}

	private void arrive(final StendhalRPZone ship, final SpeakerNPC npc,
			final StendhalRPZone destination, final int x, final int y, final String name) {
		final Player player = PlayerTestHelper.createPlayer(name);
		ship.add(player);
		player.setPosition(27, 34);
		try {
			npc.getEngine().stepTest(player, "hi");
			npc.getEngine().stepTest(player, "zejdź");
			npc.getEngine().stepTest(player, "tak");
			assertSame("Disembarking must reach the map containing the port", destination, player.getZone());
			assertEquals(x, player.getX());
			assertEquals(y, player.getY());
		} finally {
			player.getZone().remove(player);
		}
	}

	private static StendhalRPZone load(final String id, final String map) throws Exception {
		final StendhalRPZone zone = new StendhalRPZone(id);
		zone.addCollisionLayer(id + ".collision", TMXLoader.load("data/maps/" + map).getLayer("collision"));
		MockStendlRPWorld.get().addRPZone(zone);
		return zone;
	}

	@Test
	public void ferryCrewsUnderstandThePolishWordForFerry() throws Exception {
		for (final String[] entry : new String[][] {
			{"krakow.ship.FerryConveyerNPC", "Janek"}, {"warszawa.ship.FerryConveyerNPC", "Franek"},
			{"warszawa.ship.FerryConveyerGdanskNPC", "Władek"}, {"gdansk.ship.FerryConveyerNPC", "Staszek"},
			{"gdansk.ship.FerryConveyerPirateIslandNPC", "Roko"}, {"pirate_island.ship.FerryConveyerNPC", "Odwagard"},
			{"athor.holiday_area.FerryConveyerNPC", "Jessica"}, {"ados.coast.FerryConveyerNPC", "Eliza"}
		}) {
			final SpeakerNPC npc = create(entry[0], entry[1]);
			final Player player = PlayerTestHelper.createPlayer("ferry_dialogue");
			player.setLanguage("pl");
			npc.getEngine().stepTest(player, "hi");
			SpeakerNPCTestHelper.getReply(npc);
			npc.getEngine().stepTest(player, "prom");
			final String reply = SpeakerNPCTestHelper.getReply(npc);
			assertNotNull(entry[1] + " must recognize prom", reply);
			assertTrue(entry[1] + ": " + reply, reply.startsWith("Prom "));
			SingletonRepository.getNPCList().remove(entry[1]);
		}
	}

	@Test
	public void elizaUnderstandsThePolishIslandKeyword() throws Exception {
		final SpeakerNPC npc = create("ados.coast.FerryConveyerNPC", "Eliza");
		final Player player = PlayerTestHelper.createPlayer("ferry_island");
		player.setLanguage("pl");
		npc.getEngine().stepTest(player, "hi");
		SpeakerNPCTestHelper.getReply(npc);
		npc.getEngine().stepTest(player, "wyspa");
		assertNotNull("The displayed Polish island word must have a reply", SpeakerNPCTestHelper.getReply(npc));
		SingletonRepository.getNPCList().remove("Eliza");
	}

	private SpeakerNPC create(final String className, final String name) throws Exception {
		SingletonRepository.getNPCList().remove(name);
		final StendhalRPZone zone = new StendhalRPZone("ferry_dialogue_test", 128, 128);
		((ZoneConfigurator) Class.forName("games.stendhal.server.maps." + className).getDeclaredConstructor().newInstance())
				.configureZone(zone, Collections.emptyMap());
		return SingletonRepository.getNPCList().get(name);
	}
}
