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
package games.stendhal.server.entity.item;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.client.entity.BreakableRing;
import games.stendhal.client.entity.IEntity;
import games.stendhal.client.entity.factory.EntityFactory;
import games.stendhal.client.gui.j2d.entity.Entity2DView;
import games.stendhal.client.gui.j2d.entity.EntityView;
import games.stendhal.client.gui.j2d.entity.EntityViewFactory;
import games.stendhal.client.sprite.Sprite;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.engine.StendhalRPWorld;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.core.events.TurnListener;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.game.DetailLevel;
import marauroa.common.game.Perception;
import marauroa.common.game.RPObject;
import marauroa.common.net.InputSerializer;
import marauroa.common.net.OutputSerializer;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class RingOfTeleportationTest {
	private static final String[] BLOCKED_ZONES = {
		"int_zakopane_mill_0", "int_zakopane_mill_1",
		"6_zakopane_clouds", "alt_6_zakopane_clouds"
	};

	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		MockStendlRPWorld.get();
		ItemTestHelper.generateRPClasses();
		PlayerTestHelper.generatePlayerRPClasses();
	}

	@Test
	public void blocksOzoLabyrinth() {
		assertTrue(RingOfTeleportation.isForbiddenReturnZone(new StendhalRPZone("7_labirynt")));
	}

	@Test
	public void blocksHaizenMazeByReadableName() {
		final StendhalRPZone zone = new StendhalRPZone("instance_daily_player_12345");
		zone.getAttributes().put("readable_name", "Labirynt Haizena");

		assertTrue(RingOfTeleportation.isForbiddenReturnZone(zone));
	}

	@Test
	public void blocksLegacyMazeNames() {
		assertTrue(RingOfTeleportation.isForbiddenReturnZone(new StendhalRPZone("player_daily_maze")));
	}

	@Test
	public void leavesOrdinaryZonesAvailable() {
		assertFalse(RingOfTeleportation.isForbiddenReturnZone(new StendhalRPZone("0_semos_plains_n")));
		assertFalse(RingOfTeleportation.isForbiddenReturnZone(new StendhalRPZone("7_kikareukin_clouds")));
		assertFalse(RingOfTeleportation.isForbiddenReturnZone(new StendhalRPZone("0_zakopane_se")));
	}

	@Test
	public void blocksZakopaneMillAndCloudDestinations() {
		for (final String name : BLOCKED_ZONES) {
			assertTrue(name, RingOfTeleportation.isForbiddenReturnZone(new StendhalRPZone(name)));
		}
	}

	@Test
	public void cannotSaveOrActivateRingInZakopaneMillAndClouds() throws Exception {
		for (final String name : BLOCKED_ZONES) {
			final StendhalRPWorld world = MockStendlRPWorld.get();
			final StendhalRPZone zone = new StendhalRPZone(name, 30, 30);
			world.addRPZone(zone);
			final Player player = PlayerTestHelper.createPlayer("blocked-ring-test");
			final RingOfTeleportation ring = new RingOfTeleportation();
			player.getSlot("bag").add(ring);
			player.setPosition(2, 3);
			zone.add(player);
			try {
				assertFalse("Must not save " + name, ring.onUsed(player));
				assertTrue(ring.isUsed());
				assertNull(ring.getItemData());
				ring.setItemData("0_semos_plains_n 10 20");
				ring.activeRing();
				assertFalse("Must not return from " + name, ring.onUsed(player));
				assertEquals("0_semos_plains_n 10 20", ring.getItemData());
				assertFalse(ring.isUsed());
				assertFalse(ring.has("frequency"));
				assertEquals(zone, player.getZone());
				assertEquals(2, player.getX());
				assertEquals(3, player.getY());
			} finally {
				zone.remove(player);
				world.removeRPZone(zone.getID());
			}
		}
	}

	@Test
	public void staleBlockedDestinationIsClearedOnUseEvenDuringCooldown() throws Exception {
		final StendhalRPWorld world = MockStendlRPWorld.get();
		final StendhalRPZone zone = new StendhalRPZone("blocked-ring-source", 30, 30);
		world.addRPZone(zone);
		final Player player = PlayerTestHelper.createPlayer("stale-ring-test");
		final RingOfTeleportation ring = new RingOfTeleportation();
		player.getSlot("bag").add(ring);
		player.setPosition(2, 3);
		zone.add(player);
		try {
			for (final String name : BLOCKED_ZONES) {
				ring.setItemData(name + " 10 20");
				ring.activeRing();
				ring.put("frequency", (int) (System.currentTimeMillis() / 1000));
				assertFalse(ring.onUsed(player));
				assertNull(name, ring.getItemData());
				assertTrue(ring.isUsed());
				assertEquals(0, ring.getInt("state"));
				assertEquals("", ring.getSavedPositionForTooltip());
				assertEquals(zone, player.getZone());
			}
		} finally {
			zone.remove(player);
			world.removeRPZone(zone.getID());
		}
	}

	@Test
	public void completedReturnClearsSavedPositionAndDimsRing() {
		final RingOfTeleportation ring = new RingOfTeleportation();
		final Player player = PlayerTestHelper.createPlayer("return-ring-test");
		ring.activeRing();
		ring.setItemData("0_semos_plains_n 10 20");

		assertFalse(ring.isUsed());
		assertEquals(1, ring.getInt("state"));

		ring.completeSuccessfulReturn(player);

		assertTrue(ring.isUsed());
		assertEquals(0, ring.getInt("state"));
		assertNull(ring.getItemData());
		assertTrue(ring.has("frequency"));
	}

	@Test
	public void returnToAnotherMapPublishesDimmedRingAfterTransfer() {
		assertReturnPublishesDimmedRing(false, "bag");
	}

	@Test
	public void returnWithinSameMapPublishesDimmedEquippedRing() {
		assertReturnPublishesDimmedRing(true, "finger");
	}

	@Test
	public void clearedDestinationRemainsEmptyAfterPersistenceAndCanBeSavedAgain() throws IOException {
		final RingOfTeleportation ring = new RingOfTeleportation();
		ring.setItemData("0_semos_plains_n 10 20");
		ring.setItemData(null);
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		ring.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		final RPObject stored = new RPObject();
		stored.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
		final RingOfTeleportation restored = new RingOfTeleportation();
		restored.fill(stored);
		assertNull(restored.getItemData());
		assertTrue(restored.isUsed());
		restored.setItemData("0_semos_plains_n 5 6");
		restored.activeRing();
		assertEquals("0_semos_plains_n 5 6", restored.getItemData());
		assertFalse(restored.isUsed());
	}

	private void assertReturnPublishesDimmedRing(final boolean sameZone, final String slot) {
		final StendhalRPWorld world = MockStendlRPWorld.get();
		final StendhalRPZone source = new StendhalRPZone("return_ring_source_" + slot, 30, 30);
		final StendhalRPZone destination = sameZone ? source
				: new StendhalRPZone("return_ring_destination_" + slot, 30, 30);
		world.addRPZone(source);
		if (!sameZone) {
			world.addRPZone(destination);
		}
		final Player player = PlayerTestHelper.createPlayer("return-ring-perception-test");
		final RingOfTeleportation ring = new RingOfTeleportation();
		final TurnNotifier notifier = TurnNotifier.get();
		final int transferTurn = notifier.getCurrentTurnForDebugging() + 1;
		TurnListener completion = null;
		EntityView<IEntity> clientView = null;
		try {
			player.setPosition(2, 3);
			if ("bag".equals(slot)) {
				player.getSlot(slot).add(new Item("before ring", "ring", "gold-ring", null));
			}
			player.getSlot(slot).add(ring);
			if ("bag".equals(slot)) {
				player.getSlot(slot).add(new Item("after ring", "ring", "silver-ring", null));
			}
			source.add(player);
			player.setKeyedSlot("!visited", destination.getName(), "visited");
			ring.activeRing();
			ring.setItemData(destination.getName() + " 10 20");
			source.nextTurn();
			if (!sameZone) {
				destination.nextTurn();
			}

			assertTrue(ring.onUsed(player));
			assertEquals(destination, player.getZone());
			assertEquals(10, player.getX());
			assertFalse("Repeated use must not start another teleport", ring.onUsed(player));
			for (final Map.Entry<Integer, Set<TurnListener>> entry
					: notifier.getEventListForDebugging().entrySet()) {
				for (final TurnListener listener : entry.getValue()) {
					if (listener.getClass().getEnclosingClass() == RingOfTeleportation.class) {
						completion = listener;
						assertEquals("Complete after the teleport perception, not in its turn",
								transferTurn + 1, entry.getKey().intValue());
					}
				}
			}
			assertNotNull("Successful return must schedule the state update", completion);

			// Actions run before endTurn. A zero-turn callback would run here,
			// before the transfer perception has been sent and its deltas reset.
			assertFalse("Do not mutate the ring in the teleport perception", ring.isUsed());
			destination.getPerception(player, Perception.SYNC);
			final RPObject clientPlayer = clientCopy(player);
			final RPObject.ID ringId = ring.getID();
			final List<Integer> originalOrder = itemOrder(clientPlayer, slot);
			final RPObject clientRing = clientPlayer.getSlot(slot).get(ringId);
			final BreakableRing clientEntity = (BreakableRing) EntityFactory.createEntity(clientRing);
			clientView = EntityViewFactory.create(clientEntity);
			assertNotNull(clientView);
			clientView.setContained(true);
			clientView.applyChanges();
			final Sprite glowingSprite = ((Entity2DView<?>) clientView).getSprite();
			assertNotNull(glowingSprite);
			assertTrue(clientEntity.isWorking());
			destination.nextTurn();

			// The immediately following perception must contain the dimmed state,
			// without requiring any further movement, use action or map change.
			// Invoke only this return's callback, leaving other tests' timers alone.
			completion.onTurnReached(transferTurn + 1);
			final Perception delta = destination.getPerception(player, Perception.DELTA);
			assertEquals(1, delta.modifiedAddedList.size());
			final RPObject added = delta.modifiedAddedList.get(0);
			assertTrue("Clearing the hidden destination must not delete the contained item",
					delta.modifiedDeletedList.isEmpty());
			assertEquals(0, added.getSlot(slot).get(ringId).getInt("amount"));
			assertEquals(0, added.getSlot(slot).get(ringId).getInt("state"));
			assertWebRingDelta(added, slot);
			final RPObject received = clientCopy(added);
			clientEntity.onChangedAdded(clientRing, received.getSlot(slot).get(ringId));
			clientPlayer.applyDifferences(received, null);
			clientView.applyChanges();
			assertFalse(clientEntity.isWorking());
			assertNotSame("The Java view must switch sprites without a map reload",
					glowingSprite, ((Entity2DView<?>) clientView).getSprite());
			assertEquals(0, clientPlayer.getSlot(slot).get(ringId).getInt("amount"));
			assertEquals("pierścień powrotu", clientPlayer.getSlot(slot).get(ringId).get("name"));
			assertEquals("State deltas must not remove or reorder inventory items", originalOrder,
					itemOrder(clientPlayer, slot));
			assertNull(ring.getItemData());
			assertTrue(ring.has("frequency"));
		} finally {
			if (clientView != null) {
				clientView.release();
			}
			if (completion != null) {
				notifier.dontNotify(completion);
			}
			if (player.getZone() != null) {
				player.getZone().remove(player);
			}
			world.removeZone(source);
			if (!sameZone) {
				world.removeZone(destination);
			}
		}
	}

	private List<Integer> itemOrder(final RPObject player, final String slot) {
		final List<Integer> ids = new ArrayList<Integer>();
		for (final RPObject item : player.getSlot(slot)) {
			ids.add(item.getInt("id"));
		}
		return ids;
	}

	private RPObject clientCopy(final RPObject object) {
		try {
			final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			object.writeObject(new OutputSerializer(bytes), DetailLevel.PRIVATE);
			final RPObject copy = new RPObject();
			copy.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
			return copy;
		} catch (final IOException e) {
			throw new AssertionError(e);
		}
	}

	private void assertWebRingDelta(final RPObject added, final String slot) {
		final StringBuilder json = new StringBuilder();
		added.writeToJson(json, DetailLevel.PRIVATE);
		try {
			final Map<?, ?> packet = (Map<?, ?>) new JSONParser().parse("{" + json + "}");
			final Map<?, ?> slots = (Map<?, ?>) packet.get("s");
			final List<?> items = (List<?>) slots.get(slot);
			final Map<?, ?> item = (Map<?, ?>) items.get(0);
			final Map<?, ?> attributes = (Map<?, ?>) item.get("a");
			assertEquals("0", String.valueOf(attributes.get("amount")));
			assertEquals("0", String.valueOf(attributes.get("state")));
			assertFalse("The saved destination stays server-only", attributes.containsKey("itemdata"));
		} catch (final ParseException e) {
			throw new AssertionError(e);
		}
	}
}
