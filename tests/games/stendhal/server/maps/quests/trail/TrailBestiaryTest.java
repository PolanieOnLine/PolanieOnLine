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
package games.stendhal.server.maps.quests.trail;

import static org.junit.Assert.*;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.RPEntity;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.item.Corpse;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.events.BestiaryEvent;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.Log4J;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class TrailBestiaryTest {
	private static final List<String> OPPONENTS = Arrays.asList(
			"strażnik składu", "człowiek Radana", "strażnik więźnia",
			"zbrojny Radana", "wspólnik Radana", "wartownik buntowników",
			"zarządca Radomir", "rabuś wybrzeża", "herszt nadbrzeżnych rabusiów",
			"niszczyciel sygnałów", "strażnik milczącego dzwonu", "echo strażnika",
			"łącznik duergarów", "wysłannik duergarów", "dowódca duergarów",
			"żywiołak solanki", "strażnik warowni", "strażnik łowców jaj",
			"herszt łowców jaj", "solny szlam", "poległy wartownik",
			"strażnik dawnej chorągwi");

	@BeforeClass
	public static void init() throws Exception {
		Log4J.init();
		MockStendlRPWorld.get();
		ItemTestHelper.generateRPClasses();
		MockStendhalRPRuleProcessor.get();
	}

	@After
	public void clearPlayers() {
		MockStendhalRPRuleProcessor.get().clearPlayers();
	}

	@Test
	public void storyOpponentsAppearOnceAsAbnormalUnderTheirOwnNames() {
		Player player = PlayerTestHelper.createPlayer("bestiary-catalog");
		for (String name : OPPONENTS) {
			player.setSoloKill(name);
		}
		List<String> entries = entries(player);
		for (String name : OPPONENTS) {
			assertEquals(name, 1, entries.stream()
					.filter(entry -> entry.startsWith(name + " (anormalny),")).count());
			assertTrue(name, entries.contains(name + " (anormalny),true,false"));
		}
	}

	@Test
	public void aPlayerWithoutKillsCanSeeUndiscoveredStoryEntries() {
		Player player = PlayerTestHelper.createPlayer("bestiary-empty");
		long nativeUnknown = SingletonRepository.getEntityManager().getCreatures()
				.stream().filter(creature -> !creature.isImmortal()
						&& !creature.isRare() && creature.isAbnormal()).count();
		assertEquals(nativeUnknown + 22, entries(player).stream()
				.filter(entry -> entry.equals("??? (anormalny),false,false")).count());
	}

	@Test
	public void anExistingEmptyKillSlotStillShowsUndiscoveredStoryEntries() {
		Player player = PlayerTestHelper.createPlayer("bestiary-empty-slot");
		player.setSoloKill("strażnik składu");
		player.getSlot("!kills").clear();
		assertTrue(player.hasSlot("!kills"));
		assertEquals(0, player.getSlot("!kills").size());
		long nativeUnknown = SingletonRepository.getEntityManager().getCreatures()
				.stream().filter(creature -> !creature.isImmortal()
						&& !creature.isRare() && creature.isAbnormal()).count();
		List<String> entries = entries(player);
		assertEquals(nativeUnknown + 22, entries.stream()
				.filter(entry -> entry.equals("??? (anormalny),false,false")).count());
		assertFalse(entries.stream().anyMatch(entry -> entry.startsWith("strażnik składu")));
	}

	@Test
	public void undiscoveredStoryOpponentsHaveHiddenNames() {
		Player player = PlayerTestHelper.createPlayer("bestiary-unknown");
		player.setSoloKill("bandyta");
		long nativeUnknown = SingletonRepository.getEntityManager().getCreatures()
				.stream().filter(creature -> !creature.isImmortal()
						&& !creature.isRare() && creature.isAbnormal()).count();
		List<String> entries = entries(player);
		assertEquals(nativeUnknown + 22, entries.stream()
				.filter(entry -> entry.equals("??? (anormalny),false,false")).count());
		for (String name : OPPONENTS) {
			assertFalse(name, entries.stream().anyMatch(entry -> entry.startsWith(name + " ")));
		}
		assertTrue(entries.contains("bandyta,true,false"));
	}

	@Test
	public void excludingAbnormalOpponentsKeepsNativeCreaturesAndOmitsStoryNpcs() {
		Player player = PlayerTestHelper.createPlayer("bestiary-filter");
		player.setSoloKill("bandyta");
		player.setSoloKill("strażnik składu");
		player.setSoloKill("Agrypin");
		player.setSoloKill("Seweryn");
		String filtered = new BestiaryEvent(player, false, false).get("enemies");
		assertTrue(filtered.contains("bandyta,true,false"));
		assertFalse(filtered.contains("strażnik składu"));
		String complete = new BestiaryEvent(player).get("enemies");
		assertFalse(complete.contains("Agrypin"));
		assertFalse(complete.contains("Seweryn"));
	}

	@Test
	public void soloAndSharedCombatCreditRevealOnlyTheActualVariant() throws Exception {
		Player first = PlayerTestHelper.createPlayer("bestiary-first");
		Player second = PlayerTestHelper.createPlayer("bestiary-second");
		StendhalRPZone zone = new StendhalRPZone("bestiary-combat", 32, 32);
		MockStendlRPWorld.get().addRPZone(zone);
		zone.add(first);
		zone.add(second);
		MockStendhalRPRuleProcessor.get().addPlayer(first);
		MockStendhalRPRuleProcessor.get().addPlayer(second);
		Creature solo = TrailCreatureVariants.create("strażnik składu");
		zone.add(solo);
		solo.onHealthDamaged(first, 1);
		rewardKillers(solo);
		assertEquals(1, first.getSoloKill("strażnik składu"));
		assertEquals(0, first.getSharedKill("strażnik składu"));
		assertTrue(entries(first).contains("strażnik składu (anormalny),true,false"));
		Creature shared = TrailCreatureVariants.create("strażnik składu");
		zone.add(shared);
		shared.onHealthDamaged(first, 1);
		shared.onHealthDamaged(second, 1);
		rewardKillers(shared);
		assertEquals(1, first.getSoloKill("strażnik składu"));
		assertEquals(1, first.getSharedKill("strażnik składu"));
		assertEquals(0, second.getSoloKill("strażnik składu"));
		assertEquals(1, second.getSharedKill("strażnik składu"));
		assertTrue(entries(first).contains("strażnik składu (anormalny),true,true"));
		assertTrue(entries(second).contains("strażnik składu (anormalny),false,true"));
		for (Player player : Arrays.asList(first, second)) {
			assertEquals(0, player.getSoloKill("bandyta"));
			assertEquals(0, player.getSharedKill("bandyta"));
			assertFalse(new BestiaryEvent(player).get("enemies").contains("bandyta,"));
			assertFalse(new BestiaryEvent(player).get("enemies").contains("strażnik więźnia "));
		}
	}

	@Test
	@SuppressWarnings("unchecked")
	public void aStoryNameAlreadyPresentInTheNativeCacheHasOneAbnormalEntry() throws Exception {
		Object manager = SingletonRepository.getEntityManager();
		Field field = manager.getClass().getDeclaredField("createdCreature");
		field.setAccessible(true);
		Map<String, Creature> cache = (Map<String, Creature>) field.get(manager);
		String key = "bestiary-duplicate-probe";
		Creature duplicate = SingletonRepository.getEntityManager().getCreature("bandyta");
		duplicate.setName("strażnik składu");
		Creature previous = cache.put(key, duplicate);
		try {
			Player player = PlayerTestHelper.createPlayer("bestiary-duplicate");
			player.setSoloKill("strażnik składu");
			List<String> entries = entries(player);
			assertEquals(1, entries.stream()
					.filter(entry -> entry.startsWith("strażnik składu")).count());
			assertTrue(entries.contains("strażnik składu (anormalny),true,false"));
		} finally {
			if (previous == null) {
				cache.remove(key);
			} else {
				cache.put(key, previous);
			}
		}
	}

	@Test
	public void readingTheBestiaryDoesNotChangeEncounterOrNativeTemplates() {
		Creature nativeBefore = SingletonRepository.getEntityManager().getCreature("bandyta");
		Creature storyBefore = TrailCreatureVariants.create("strażnik składu");
		Map<String, String> nativeProfiles = new HashMap<>(nativeBefore.getAIProfiles());
		Map<String, String> storyProfiles = new HashMap<>(storyBefore.getAIProfiles());
		Player player = PlayerTestHelper.createPlayer("bestiary-detached");
		player.setSoloKill("strażnik składu");
		entries(player);
		Creature nativeAfter = SingletonRepository.getEntityManager().getCreature("bandyta");
		Creature storyAfter = TrailCreatureVariants.create("strażnik składu");
		assertEquals(nativeProfiles, nativeAfter.getAIProfiles());
		assertEquals(storyProfiles, storyAfter.getAIProfiles());
		assertEquals(nativeBefore.getBaseHP(), nativeAfter.getBaseHP());
		assertEquals(nativeBefore.getAtk(), nativeAfter.getAtk());
		assertEquals(storyBefore.getBaseHP(), storyAfter.getBaseHP());
		assertEquals(storyBefore.getAtk(), storyAfter.getAtk());
		assertNull(SingletonRepository.getEntityManager().getDefaultCreature("strażnik składu"));
	}

	private static List<String> entries(Player player) {
		return Arrays.asList(new BestiaryEvent(player).get("enemies").split(";"));
	}

	private static void rewardKillers(Creature creature) throws Exception {
		Method reward = RPEntity.class.getDeclaredMethod("rewardKillers", int.class);
		reward.setAccessible(true);
		reward.invoke(creature, 0);
	}

	private static Map<String, Supplier<Creature>> lootlessEncounters() {
		final Map<String, Supplier<Creature>> encounters = new LinkedHashMap<>();
		encounters.put("mountain", () -> new MountainTrailGuard(
				TrailCreatureVariants.create("wspólnik Radana"), MountainTrailProgress.Encounter.MEETING_HUMAN));
		encounters.put("keep", () -> new AdosKeepGuardian(TrailCreatureVariants.create("strażnik warowni")));
		encounters.put("oath", () -> new OathTrailGuard(
				TrailCreatureVariants.create("poległy wartownik"), OathTrailProgress.Encounter.WATCH));
		encounters.put("warsaw", () -> new WarsawFortressGuard(
				TrailCreatureVariants.create("wartownik buntowników"), WarsawFortressProgress.Encounter.GATE));
		encounters.put("coast", () -> new CoastTrailGuard(
				TrailCreatureVariants.create("rabuś wybrzeża"), CoastTrailProgress.Encounter.BEACH));
		encounters.put("salt", () -> new SaltMineGuard(
				TrailCreatureVariants.create("solny szlam"), SaltMineProgress.Encounter.SEEP));
		encounters.put("dragon", () -> new DragonTrailGuard(
				TrailCreatureVariants.create("strażnik łowców jaj"), DragonTrailProgress.Encounter.CAPTOR));
		encounters.put("bell", () -> new BellTrailGuard(
				TrailCreatureVariants.create("strażnik milczącego dzwonu"), BellTrailProgress.Encounter.WARDEN));
		encounters.put("radan", () -> new RadanDungeonScene(PlayerTestHelper.createPlayer("loot-owner"),
				new StendhalRPZone("loot-scene", 40, 28)).new Fighter(
						TrailCreatureVariants.create("człowiek Radana"), 1));
		return encounters;
	}

	@Test
	public void scriptedFightsLeaveNoCarriedOrGeneratedLootDuringMineTown() throws Exception {
		for (final Map.Entry<String, Supplier<Creature>> encounter : lootlessEncounters().entrySet()) {
			assertNoLoot(encounter.getKey(), encounter.getValue());
		}
	}

	private void assertNoLoot(final String encounter, final Supplier<Creature> factory) throws Exception {
		String previous = System.getProperty("stendhal.minetown");
		try {
			System.setProperty("stendhal.minetown", "true");
			final Creature guard = factory.get();
			guard.addDropItem(
					SingletonRepository.getEntityManager().getItem("miecz"));
			guard.addDropItem("money", 100.0, 10);
			Corpse corpse = new Corpse(guard, "loot-owner");
			Method drop = Creature.class.getDeclaredMethod("dropItemsOn",
					Corpse.class);
			drop.setAccessible(true);
			drop.invoke(guard, corpse);
			assertEquals(encounter, 0, corpse.size());
		} finally {
			if (previous == null) {
				System.clearProperty("stendhal.minetown");
			} else {
				System.setProperty("stendhal.minetown", previous);
			}
		}
	}
}
