/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.client;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Random;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.client.GameObjects.GameObjectListener;
import games.stendhal.client.entity.IEntity;
import games.stendhal.client.gui.stats.StatsPanelController;
import games.stendhal.client.gui.wt.core.WtWindowManager;
import games.stendhal.client.listener.RPObjectChangeListener;
import games.stendhal.common.constants.CurrencyReform;
import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.core.rule.rarity.ItemAffixDefinition;
import games.stendhal.server.core.rule.rarity.ItemAffixRerollService;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import games.stendhal.server.entity.item.Container;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.Log4J;
import marauroa.common.game.Definition;
import marauroa.common.game.DetailLevel;
import marauroa.common.game.RPClass;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;
import marauroa.common.net.InputSerializer;
import marauroa.common.net.OutputSerializer;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

/** Exercises the real perception handler, including the ordering of private slot updates. */
public class ClientPerceptionTest {
	@Test public void combatStatsUseMergedPrivatePerceptionsAndClearOnLogout() throws Exception {
		Field preferences = WtWindowManager.class.getDeclaredField("properties");
		preferences.setAccessible(true);
		Object originalPreferences = preferences.get(WtWindowManager.getInstance());
		preferences.set(WtWindowManager.getInstance(), new Properties());
		try {
			RPClass schema = new RPClass("combat_stats_perception_test");
			schema.addAttribute("combat_stats", Definition.Type.MAP);
			player.setRPClass(schema);
			player.put("combat_stats", "resist_bleeding", "35");
			player.put("combat_stats", "resist_bleeding.limit", "60");
			perception.onPerceptionEnd((byte) 0, 1);
			SwingUtilities.invokeAndWait(() -> {});
			assertEquals("Odporność na krwawienie: 35%", combatText());
			RPObject changes = new RPObject();
			changes.setRPClass(schema);
			changes.setID(player.getID());
			changes.put("combat_stats", "resist_bleeding", "0");
			perception.onMyRPObject(changes, null);
			perception.onPerceptionEnd((byte) 0, 2);
			SwingUtilities.invokeAndWait(() -> {});
			assertEquals("Odporność na krwawienie: 0%", combatText());
			perception.onClear();
			SwingUtilities.invokeAndWait(() -> {});
			assertEquals("", combatText());
		} finally {
			preferences.set(WtWindowManager.getInstance(), originalPreferences);
		}
	}

	private String combatText() throws Exception {
		Object root = stats.getComponent();
		Field combat = root.getClass().getDeclaredField("combatStatsPanel");
		combat.setAccessible(true);
		Object view = combat.get(root);
		Field rows = view.getClass().getDeclaredField("rows"); rows.setAccessible(true);
		JPanel grid = (JPanel) rows.get(view);
		if (grid.getComponentCount() == 0) return "";
		return ((JLabel) grid.getComponent(0)).getText() + " " + ((JLabel) grid.getComponent(1)).getText();
	}
	private StatsPanelController stats;
	private UserContext context;
	private Map<RPObject.ID, RPObject> world;
	private StendhalPerceptionListener perception;
	private RPObject player;

	@Before
	public void setUp() throws Exception {
		Constructor<UserContext> constructor = UserContext.class.getDeclaredConstructor();
		constructor.setAccessible(true);
		context = constructor.newInstance();
		world = new HashMap<>();
		RPObjectChangeListener noOp = new NoOpListener();
		perception = new StendhalPerceptionListener(new PerceptionDispatcher(),
				new RPObjectChangeDispatcher(noOp, noOp), context, world);
		stats = StatsPanelController.get();
		stats.updateCarriedMoney(null);
		player = new RPObject();
		player.setID(new RPObject.ID(1, "money-test"));
		player.put("name", "test-player");
		player.addSlot("bag");
		player.addSlot("pouch");
		world.put(player.getID(), player);
		context.setPlayer(player);
	}

	private RPObject coins(int id, int quantity) {
		RPObject coins = new RPObject();
		coins.put("id", id);
		coins.put("name", "money");
		coins.put("quantity", quantity);
		return coins;
	}

	private RPObject update(String slot, RPObject item) {
		RPObject changes = new RPObject();
		changes.setID(player.getID());
		changes.addSlot(slot);
		changes.getSlot(slot).addPreservingId(item);
		return changes;
	}

	private void finishAndAssert(long amount) throws Exception {
		perception.onPerceptionEnd((byte) 0, 1);
		SwingUtilities.invokeAndWait(() -> {});
		Object statsPanel = stats.getComponent();
		Field money = statsPanel.getClass().getDeclaredField("moneyPanel");
		money.setAccessible(true);
		Object panel = money.get(statsPanel);
		Field label = panel.getClass().getDeclaredField(CurrencyReform.useReformedCurrency() ? "copperLabel" : "legacyLabel");
		label.setAccessible(true);
		assertEquals(Long.toString(amount), ((JLabel) label.get(panel)).getText());
	}

	@Test
	public void purchaseAndSaleReadTheMergedQuantityInsteadOfThePreviousPacket() throws Exception {
		player.getSlot("bag").addPreservingId(coins(7, 992550648));
		finishAndAssert(992550648);
		RPObject quantity = new RPObject();
		quantity.put("id", 7);
		quantity.put("quantity", 992550348);
		perception.onMyRPObject(update("bag", quantity), null);
		assertEquals(992550348, player.getSlot("bag").iterator().next().getInt("quantity"));
		finishAndAssert(992550348);
		quantity = new RPObject();
		quantity.put("id", 7);
		quantity.put("quantity", 992550548);
		perception.onMyRPObject(update("bag", quantity), null);
		finishAndAssert(992550548);
	}

	@Test
	public void movementToPouchUsesTheCompletedInventoryAndDroppingItShowsZero() throws Exception {
		player.getSlot("bag").addPreservingId(coins(7, 201));
		finishAndAssert(201);
		RPObject removed = new RPObject();
		removed.put("id", 7);
		perception.onMyRPObject(update("pouch", coins(3, 201)), update("bag", removed));
		assertEquals(0, player.getSlot("bag").size());
		finishAndAssert(201);
		removed = new RPObject();
		removed.put("id", 3);
		perception.onModifiedDeleted(player, update("pouch", removed));
		finishAndAssert(0);
	}

	@Test
	public void mapReplacementAndPlayerRemovalCannotLeaveThePreviousStacks() throws Exception {
		player.getSlot("bag").addPreservingId(coins(7, 992550648));
		finishAndAssert(992550648);
		perception.onClear();
		RPObject replacement = new RPObject();
		replacement.setID(player.getID());
		replacement.put("name", "test-player");
		replacement.addSlot("bag");
		replacement.getSlot("bag").addPreservingId(coins(25, 992550648));
		world.put(replacement.getID(), replacement);
		context.setPlayer(replacement);
		player = replacement;
		finishAndAssert(992550648);
		world.clear();
		finishAndAssert(0);
	}

	private static class NoOpListener implements RPObjectChangeListener {
		@Override public void onAdded(RPObject object) {}
		@Override public void onChangedAdded(RPObject object, RPObject changes) {}
		@Override public void onChangedRemoved(RPObject object, RPObject changes) {}
		@Override public void onRemoved(RPObject object) {}
		@Override public void onSlotAdded(RPObject object, String slot, RPObject item) {}
		@Override public void onSlotChangedAdded(RPObject object, String slot, RPObject item, RPObject changes) {}
		@Override public void onSlotChangedRemoved(RPObject object, String slot, RPObject item, RPObject changes) {}
		@Override public void onSlotRemoved(RPObject object, String slot, RPObject item) {}
	}

	@BeforeClass public static void setup() {
		Log4J.init();
		MockStendlRPWorld.get();
		ItemTestHelper.generateRPClasses();
	}

	@Test public void rerollOfferAcceptanceAndKeepPreserveInventoryIdentity() throws Exception {
		for (final String affix : new String[] {"accuracy_bonus", "legendary_deep_wounds"}) {
			for (final boolean accept : new boolean[] {false, true}) {
				for (final boolean nested : new boolean[] {false, true}) {
					verifyReroll(affix, accept, nested);
				}
			}
		}
	}

	private void verifyReroll(final String affix, final boolean accept, final boolean nested) throws Exception {
		final Player player = PlayerTestHelper.createPlayer("reroll_perception");
		player.setID(new RPObject.ID(1, "reroll_perception"));
		final Item item = new Item("test reroll sword", "sword", "test", Collections.singletonMap("atk", "12"));
		item.setRarity(ItemRarity.LEGENDARY);
		final ItemAffixDefinition definition = ItemAffixRerollService.definition(affix);
		assertTrue(definition.apply(item, new Random(2)));
		ItemAffixState.record(item, definition);
		final Item bag = new Container("test bag", "container", "bag", null);
		if (nested) {
			player.getSlot("bag").add(bag);
			bag.getSlot("content").add(item);
		} else {
			player.getSlot("bag").add(item);
		}
		final StackableItem stones = new StackableItem(ItemAffixRerollService.STONE, "resource", "transformation_stone", null);
		stones.setQuantity(3);
		player.getSlot("bag").add(stones);
		final RPObject clientOwner = clientCopy(player);
		// The owner view is irrelevant; the real dispatcher still walks its complete inventory tree.
		clientOwner.setRPClass(RPClass.getBaseRPObjectDefault());
		final Constructor<GameObjects> constructor = GameObjects.class.getDeclaredConstructor(StaticGameLayers.class);
		constructor.setAccessible(true);
		final GameObjects objects = constructor.newInstance((StaticGameLayers) null);
		final RPObjectChangeDispatcher dispatcher = new RPObjectChangeDispatcher(objects, new games.stendhal.client.entity.Item());
		dispatcher.dispatchAdded(clientOwner);
		final RPSlot clientSlot = nested
				? clientOwner.getSlot("bag").get(bag.getID()).getSlot("content") : clientOwner.getSlot("bag");
		final RPObject original = clientSlot.get(item.getID());
		final IEntity originalEntity = objects.get(original);
		assertNotNull(originalEntity);
		player.resetAddedAndDeleted();
		final ItemAffixRerollService service = new ItemAffixRerollService(new Random(42));
		assertEquals("OFFER", service.roll(player, item, affix, service.select(player, item, affix)));
		perceive(player, clientOwner, dispatcher);
		assertIdentity(clientSlot, item, original, objects, originalEntity);
		assertEquals(accept ? "ACCEPTED" : "KEPT", service.finish(player, item,
				ItemAffixRerollService.state(item).get("token"), accept));
		perceive(player, clientOwner, dispatcher);
		assertIdentity(clientSlot, item, original, objects, originalEntity);
		assertEquals(item.getMap("tooltip_stats"), original.getMap("tooltip_stats"));
		item.getContainerSlot().remove(item.getID());
		perceive(player, clientOwner, dispatcher);
		assertNull("An actual inventory removal must still remove the item", clientSlot.get(item.getID()));
		assertNull(objects.get(original));
	}

	private void assertIdentity(final RPSlot slot, final Item item, final RPObject original,
			final GameObjects objects, final IEntity originalEntity) {
		assertSame("A map delta must not remove and recreate the carried item", original, slot.get(item.getID()));
		assertSame(originalEntity, objects.get(original));
		assertEquals("test reroll sword", originalEntity.getName());
		assertEquals("sword", originalEntity.getEntityClass());
		assertEquals("test", originalEntity.getEntitySubclass());
		assertEquals("legendary", original.get("rarity_id"));
	}

	private void perceive(final Player player, final RPObject owner, final RPObjectChangeDispatcher dispatcher) throws Exception {
		final RPObject added = new RPObject();
		final RPObject removed = new RPObject();
		player.getDifferences(added, removed);
		dispatcher.dispatchModifyRemoved(owner, clientCopy(removed));
		dispatcher.dispatchModifyAdded(owner, clientCopy(added));
		player.resetAddedAndDeleted();
	}

	private RPObject clientCopy(final RPObject object) throws Exception {
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		object.writeObject(new OutputSerializer(bytes), DetailLevel.PRIVATE);
		final RPObject copy = new RPObject();
		copy.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
		return copy;
	}

	private GameObjects gameObjects;
	private TrackingListener listener;

	private void setUpCharacterSession() {
		gameObjects = GameObjects.createInstance(null);
		gameObjects.clear();
		listener = new TrackingListener();
		gameObjects.addGameObjectListener(listener);
	}

	@After
	public void tearDown() {
		if (gameObjects == null) {
			return;
		}
		gameObjects.removeGameObjectListener(listener);
		gameObjects.clear();
	}

	@Test
	public void testClearAndNotifyListenersRemovesEntityViews() {
		setUpCharacterSession();
		gameObjects.onAdded(createGroundItem());

		assertEquals(1, listener.added);
		assertTrue(gameObjects.iterator().hasNext());

		gameObjects.clearAndNotifyListeners();

		assertEquals(1, listener.removed);
		assertFalse(gameObjects.iterator().hasNext());
	}

	@Test
	public void testPlainClearDoesNotDuplicateRemovalNotifications() {
		setUpCharacterSession();
		gameObjects.onAdded(createGroundItem());

		gameObjects.clear();

		assertEquals(0, listener.removed);
		assertFalse(gameObjects.iterator().hasNext());
	}

	private RPObject createGroundItem() {
		RPObject object = new RPObject();
		object.setID(new RPObject.ID(12345, "zone"));
		object.setRPClass("item");
		object.put("class", "misc");
		object.put("subclass", "seed");
		object.put("x", 1);
		object.put("y", 1);
		return object;
	}

	private static final class TrackingListener implements GameObjectListener {
		private int added;
		private int removed;

		@Override
		public void addEntity(final IEntity entity) {
			added++;
		}

		@Override
		public void removeEntity(final IEntity entity) {
			removed++;
		}
	}
}
