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
package games.stendhal.server.core.events.seasonal;

import static org.junit.Assert.*;

import java.awt.Point;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.CollisionDetection;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.engine.transformer.PlayerTransformer;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.entity.item.Corpse;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.mapstuff.portal.Portal;
import games.stendhal.server.entity.mapstuff.spawner.PassiveEntityRespawnPoint;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.slot.Banks;
import marauroa.common.game.DetailLevel;
import marauroa.common.game.IRPZone;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;
import marauroa.common.net.InputSerializer;
import marauroa.common.net.OutputSerializer;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class MineTownSeasonalEventTest {
	private String previousProperty;
	private final List<StendhalRPZone> zones = new ArrayList<StendhalRPZone>();
	private final Map<StendhalRPZone, Boolean> accessible = new IdentityHashMap<StendhalRPZone, Boolean>();
	private MineTownLanternSpawns spawns;

	@BeforeClass
	public static void initialize() throws Exception {
		QuestHelper.setUpBeforeClass();
	}

	@Before
	public void setup() {
		previousProperty = System.getProperty("stendhal.minetown");
		System.setProperty("stendhal.minetown", "true");
	}

	private void prepareSpawns() {
		for (final IRPZone raw : SingletonRepository.getRPWorld()) {
			final StendhalRPZone zone = (StendhalRPZone) raw;
			accessible.put(zone, zone.isPublicAccessible());
			zone.setPublicAccessible(false);
		}
		spawns = new MineTownLanternSpawns();
	}

	@After
	public void cleanup() throws Exception {
		if (spawns != null) {
			spawns.stop();
		}
		for (final StendhalRPZone zone : zones) {
			SingletonRepository.getRPWorld().removeRPZone(zone.getID());
		}
		for (final Map.Entry<StendhalRPZone, Boolean> entry : accessible.entrySet()) {
			entry.getKey().setPublicAccessible(entry.getValue());
		}
		if (previousProperty == null) { System.clearProperty("stendhal.minetown"); }
		else { System.setProperty("stendhal.minetown", previousProperty); }
		PlayerTestHelper.removeAllPlayers();
	}

	private StendhalRPZone zone(final String name) {
		final StendhalRPZone zone = new StendhalRPZone(name, 32, 32);
		zone.secretMap.init(32, 32);
		zone.setPosition(0, 0, 0);
		zone.setPublicAccessible(true);
		SingletonRepository.getRPWorld().addRPZone(zone);
		zones.add(zone);
		return zone;
	}

	private int count(final List<StendhalRPZone> list) {
		int count = 0;
		for (final StendhalRPZone zone : list) {
			for (final RPObject object : zone) {
				if (object instanceof Item && MineTownLanternSpawns.LANTERN_NAME.equals(((Item) object).getName())) {
					assertEquals(MineTownLanternSpawns.itemData(), ((Item) object).getItemData());
					assertTrue(object instanceof StackableItem);
					count++;
				}
			}
		}
		return count;
	}

	@Test
	public void oneOrTwoLanternsPerThreeMapsWithoutAnyPlayerQuest() {
		prepareSpawns();
		for (int i = 0; i < 12; i++) { zone("lantern_test_" + String.format("%02d", i)); }
		spawns.start();
		for (int i = 0; i < 12; i += 3) {
			final int count = count(zones.subList(i, i + 3));
			assertTrue("Count per three maps: " + count, count >= 1 && count <= 2);
		}
		spawns.start(); // Restarting replaces the population; it does not accumulate.
		assertTrue(count(zones) >= 4 && count(zones) <= 8);
		spawns.stop();
		assertEquals(0, count(zones));
		for (final StendhalRPZone zone : zones) { assertTrue(zone.getPlantGrowers().isEmpty()); }
	}

	@Test
	public void pickupSchedulesExactlyOneHourAndStopKeepsCollectedLantern() {
		prepareSpawns();
		final StendhalRPZone zone = zone("lantern_pickup_test");
		spawns.start();
		final PassiveEntityRespawnPoint point = zone.getPlantGrowers().get(0);
		Item collected = null;
		for (final RPObject object : zone) {
			if (object instanceof Item) { collected = (Item) object; }
		}
		assertNotNull(collected);
		final Point previousPosition = new Point(collected.getX(), collected.getY());
		point.onFruitPicked(collected);
		zone.remove(collected);
		final Player player = PlayerTestHelper.createPlayer("lantern_collector");
		assertTrue(player.equipToInventoryOnly(collected));
		assertEquals(3600, TurnNotifier.get().getRemainingSeconds(point));
		assertEquals(0, count(zones));
		TurnNotifier.get().dontNotify(point);
		point.onTurnReached(1);
		assertEquals(1, count(zones));
		assertFalse(previousPosition.equals(new Point(point.getX(), point.getY())));
		assertEquals(1, player.getNumberOfEquipped(MineTownLanternSpawns.LANTERN_NAME));
		spawns.stop();
		assertEquals(0, count(zones));
		assertEquals(1, player.getNumberOfEquipped(MineTownLanternSpawns.LANTERN_NAME));
		assertNull(collected.getPlantGrower());
		// A stale callback after unloading cannot repopulate the world.
		point.onTurnReached(2);
		assertEquals(0, count(zones));
	}

	@Test
	public void inactiveEventDoesNotCreateLanternsOrRegrowThem() {
		prepareSpawns();
		final StendhalRPZone zone = zone("lantern_event_off_test");
		System.clearProperty("stendhal.minetown");
		spawns.start();
		assertEquals(0, count(zones));
		System.setProperty("stendhal.minetown", "true");
		spawns.start();
		final PassiveEntityRespawnPoint point = zone.getPlantGrowers().get(0);
		Item item = null;
		for (final RPObject object : zone) { if (object instanceof Item) { item = (Item) object; } }
		point.onFruitPicked(item);
		zone.remove(item);
		System.clearProperty("stendhal.minetown");
		point.onTurnReached(1);
		assertEquals(0, count(zones));
	}

	@Test
	public void skipsPrivateAdministrativeSmallAndArenaMaps() {
		prepareSpawns();
		final StendhalRPZone privateZone = zone("lantern_private_test");
		privateZone.setPublicAccessible(false);
		assertFalse(MineTownLanternSpawns.isEligible(privateZone));
		assertFalse(MineTownLanternSpawns.isEligible(zone("int_admin_lantern_test")));
		assertFalse(MineTownLanternSpawns.isEligible(zone("lantern_arena_test")));
		assertFalse(MineTownLanternSpawns.isEligible(new StendhalRPZone("small", 8, 8)));
		assertFalse(MineTownLanternSpawns.isEligible(zone("int_ados_house_71")));
		assertFalse(MineTownLanternSpawns.isEligible(zone("int_nalwor_house1_basement")));
		assertFalse(MineTownLanternSpawns.isEligible(zone("int_deniran_bank_blue_roof")));
		assertFalse(MineTownLanternSpawns.isEligible(zone("int_zakopane_home_-1")));
		spawns.start();
		assertEquals(0, count(zones));
	}

	@Test
	public void rejectsSecretAndEnclosedTilesButAllowsConnectedGround() {
		prepareSpawns();
		final StendhalRPZone zone = zone("lantern_reachability_test");
		assertTrue(MineTownLanternSpawns.isReachable(zone, new Point(20, 20)));
		for (int i = 7; i <= 13; i++) {
			zone.collisionMap.setCollide(7, i);
			zone.collisionMap.setCollide(13, i);
			zone.collisionMap.setCollide(i, 7);
			zone.collisionMap.setCollide(i, 13);
		}
		assertFalse(MineTownLanternSpawns.isReachable(zone, new Point(10, 10)));
		zone.secretMap.setCollide(20, 20);
		assertFalse(MineTownLanternSpawns.isReachable(zone, new Point(20, 20)));
	}

	@Test
	public void mapsWithoutOptionalSecretLayerCanSpawnLanterns() {
		prepareSpawns();
		final StendhalRPZone zone = zone("lantern_no_secret_layer_test");
		zone.secretMap = new CollisionDetection();
		spawns.start();
		assertEquals(1, count(zones));
	}

	@Test
	public void interiorNeedsReachablePortalNotJustAnEmptyTile() {
		prepareSpawns();
		final StendhalRPZone zone = zone("lantern_interior_test");
		zone.setPosition();
		assertFalse(MineTownLanternSpawns.isReachable(zone, new Point(10, 10)));
		final Portal portal = new Portal();
		portal.setPosition(5, 5);
		zone.add(portal);
		assertTrue(MineTownLanternSpawns.isReachable(zone, new Point(10, 10)));
	}

	private Item item(final String name) { return SingletonRepository.getEntityManager().getItem(name); }
	private Player player() { return PlayerTestHelper.createPlayer("event_cleanup_collector"); }

	@Test
	public void identifiesOnlyFestivalItemsIncludingLegacyLanterns() {
		assertTrue(MineTownItemCleanup.isEventItem(item("straszna dynia")));
		assertTrue(MineTownItemCleanup.isEventItem(item(MineTownLanternSpawns.LANTERN_NAME)));
		final Item legacy = item("latarenka");
		assertFalse(MineTownItemCleanup.isEventItem(legacy));
		legacy.setItemData("another_quest");
		assertFalse(MineTownItemCleanup.isEventItem(legacy));
		legacy.setItemData(MineTownLanternSpawns.itemData());
		assertTrue(MineTownItemCleanup.isEventItem(legacy));
		legacy.remove("itemdata");
		legacy.put("infostring", "minetown_lantern_26");
		assertTrue(MineTownItemCleanup.isEventItem(legacy));
		assertFalse(MineTownItemCleanup.isEventItem(item("dynia")));
		final RPObject unrelated = new RPObject();
		unrelated.put("name", "straszna dynia");
		assertFalse(MineTownItemCleanup.isEventItem(unrelated));
	}

	@Test
	public void removesWholeStacksFromBagAllBanksAndOtherSlotsButKeepsRewardsAndQuestState() {
		final Player player = player();
		final StackableItem pumpkins = (StackableItem) item("straszna dynia");
		pumpkins.setQuantity(100);
		player.getSlot("bag").add(pumpkins);
		for (final Banks bank : Banks.values()) {
			player.getSlot(bank.getSlotName()).add(item(MineTownLanternSpawns.LANTERN_NAME));
		}
		player.getSlot("magicbag").add(item("straszna dynia"));
		player.getSlot("rhand_set").add(item(MineTownLanternSpawns.LANTERN_NAME));
		final Item ordinary = item("latarenka");
		final Item pumpkin = item("dynia");
		final Item reward = item("złota skrzynia");
		player.getSlot("bag").add(ordinary);
		player.getSlot("bag").add(pumpkin);
		player.getSlot("bag").add(reward);
		player.setQuest("minetown_ritual_26", "done;123;1");
		assertEquals(Banks.values().length + 3, MineTownItemCleanup.cleanupPlayer(player, 1, false));
		assertSame(ordinary, player.getSlot("bag").get(ordinary.getID()));
		assertSame(pumpkin, player.getSlot("bag").get(pumpkin.getID()));
		assertSame(reward, player.getSlot("bag").get(reward.getID()));
		assertEquals("done;123;1", player.getQuest("minetown_ritual_26"));
		assertEquals(0, MineTownItemCleanup.cleanupPlayer(player, 1, false));
	}

	@Test
	public void recursivelyCleansContainersWithoutDeletingTheirOtherContents() {
		final Player player = player();
		final Item container = item("latarenka");
		container.setID(new RPObject.ID(902, "cleanup_container_test"));
		final RPSlot nested = new RPSlot("test_contents");
		nested.setCapacity(10);
		container.addSlot(nested);
		final Item kept = item("dynia");
		container.getSlot("test_contents").add(kept);
		container.getSlot("test_contents").add(item("straszna dynia"));
		player.getSlot("bag").add(container);
		assertEquals(1, MineTownItemCleanup.cleanupPlayer(player, 1, false));
		assertEquals(1, player.getSlot("bag").size());
		assertEquals(1, container.getSlot("test_contents").size());
		assertSame(kept, container.getSlot("test_contents").get(kept.getID()));
	}

	@Test
	public void activeEventPreservesCurrentInventory() {
		final Player player = player();
		player.setQuest(MineTownItemCleanup.PLAYER_MARKER, "3");
		player.getSlot("bag").add(item("straszna dynia"));
		player.getSlot("bag").add(item(MineTownLanternSpawns.LANTERN_NAME));
		assertEquals(0, MineTownItemCleanup.cleanupPlayer(player, 3, true));
		assertEquals(2, player.getSlot("bag").size());
	}

	@Test
	public void offlinePlayerCannotBringOldItemsIntoAReactivatedEvent() {
		final Player player = player();
		player.setQuest(MineTownItemCleanup.PLAYER_MARKER, "2");
		player.getSlot("bag").add(item("straszna dynia"));
		player.getSlot(Banks.values()[0].getSlotName()).add(item(MineTownLanternSpawns.LANTERN_NAME));
		assertEquals(2, MineTownItemCleanup.cleanupPlayer(player, 3, true));
		assertEquals("3", player.getQuest(MineTownItemCleanup.PLAYER_MARKER));
		player.getSlot("bag").add(item("straszna dynia"));
		assertEquals(0, MineTownItemCleanup.cleanupPlayer(player, 3, true));
	}

	@Test
	public void missingOrMalformedMarkersCannotBypassARecordedEventEnd() {
		for (final String marker : new String[] { null, "bad", "-1", "99" }) {
			final Player player = player();
			if (marker == null) { player.removeQuest(MineTownItemCleanup.PLAYER_MARKER); }
			else { player.setQuest(MineTownItemCleanup.PLAYER_MARKER, marker); }
			player.getSlot("bag").add(item("straszna dynia"));
			assertEquals(1, MineTownItemCleanup.cleanupPlayer(player, 3, true));
		}
	}

	@Test
	public void loginRestorationCleansOfflineInventoryWhenEventIsOff() throws Exception {
		final Player player = player();
		player.setID(new RPObject.ID(901, "cleanup_restore_test"));
		player.getSlot("bag").add(item("straszna dynia"));
		player.getSlot("bag").add(item("latarenka"));
		player.getSlot(Banks.values()[0].getSlotName()).add(item(MineTownLanternSpawns.LANTERN_NAME));
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		player.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		final RPObject saved = new RPObject();
		saved.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
		System.clearProperty("stendhal.minetown");
		final Player restored = new PlayerTransformer().create(saved);
		assertEquals(1, restored.getSlot("bag").size());
		assertEquals("latarenka", restored.getSlot("bag").getFirst().get("name"));
		assertEquals(0, restored.getSlot(Banks.values()[0].getSlotName()).size());
	}

	@Test
	public void restartWithInactiveEventCleansTheWorldAndInvalidatesOfflineInventory() throws Exception {
		final Player offline = player();
		offline.getSlot("bag").add(item("straszna dynia"));
		System.clearProperty("stendhal.minetown");
		MineTownItemCleanup.initialize();
		System.setProperty("stendhal.minetown", "true");
		MineTownItemCleanup.initialize();
		assertEquals(1, MineTownItemCleanup.onLogin(offline));
		offline.getSlot("bag").add(item("straszna dynia"));
		assertEquals(0, MineTownItemCleanup.onLogin(offline));
	}

	@Test
	public void endCleansOnlinePlayersGroundCorpsesAndHouseContainers() throws Exception {
		final StendhalRPZone zone = new StendhalRPZone("cleanup_world_test", 32, 32);
		SingletonRepository.getRPWorld().addRPZone(zone);
		zones.add(zone);
		final Player player = player();
		PlayerTestHelper.registerPlayer(player, zone);
		player.getSlot("bag").add(item("straszna dynia"));
		final Item ground = item(MineTownLanternSpawns.LANTERN_NAME);
		zone.add(ground, false);
		final Item chest = item("latarenka");
		chest.setID(new RPObject.ID(903, "cleanup_world_test"));
		final RPSlot content = new RPSlot("content");
		content.setCapacity(10);
		chest.addSlot(content);
		chest.getSlot("content").add(item("straszna dynia"));
		final Item kept = item("dynia");
		chest.getSlot("content").add(kept);
		zone.add(chest, false);
		final Corpse corpse = new Corpse("rat", 3, 3);
		corpse.add(item("straszna dynia"));
		corpse.add(item("dynia"));
		zone.add(corpse);
		System.clearProperty("stendhal.minetown");
		MineTownItemCleanup.finishEvent();
		assertEquals(0, player.getSlot("bag").size());
		assertFalse(zone.has(ground.getID()));
		assertTrue(zone.has(chest.getID()));
		assertEquals(1, chest.getSlot("content").size());
		assertSame(kept, chest.getSlot("content").get(kept.getID()));
		assertEquals(1, corpse.getSlot("content").size());
		assertEquals("dynia", corpse.getSlot("content").getFirst().get("name"));
		final String marker = player.getQuest(MineTownItemCleanup.PLAYER_MARKER);
		System.setProperty("stendhal.minetown", "true");
		MineTownItemCleanup.initialize(); // Reloads the durable marker like a server restart.
		assertEquals(marker, player.getQuest(MineTownItemCleanup.PLAYER_MARKER));
		player.getSlot("bag").add(item("straszna dynia"));
		assertEquals(0, MineTownItemCleanup.onLogin(player));
		final Player offline = player();
		offline.removeQuest(MineTownItemCleanup.PLAYER_MARKER);
		offline.getSlot("bag").add(item("straszna dynia"));
		assertEquals(1, MineTownItemCleanup.onLogin(offline));
	}
}
