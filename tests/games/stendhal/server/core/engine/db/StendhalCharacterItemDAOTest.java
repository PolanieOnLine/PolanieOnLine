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
package games.stendhal.server.core.engine.db;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.Map;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.core.rule.glyph.GlyphProgressionService;
import games.stendhal.server.core.rule.rarity.ItemAffixRerollService;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import games.stendhal.server.entity.item.BreakableWeapon;
import games.stendhal.server.entity.item.Glyph;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.player.Player;
import marauroa.common.Log4J;
import marauroa.server.db.DBTransaction;
import marauroa.server.db.TransactionPool;
import marauroa.server.game.db.DatabaseFactory;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class StendhalCharacterItemDAOTest {
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		Log4J.init();
		new DatabaseFactory().initializeDatabase();
		PlayerTestHelper.generatePlayerRPClasses();
		ItemTestHelper.generateRPClasses();
	}

	@Test
	public void testInventorySnapshotStoresRarityUpgradeStatsAndModifiers() throws Exception {
		final DBTransaction transaction = TransactionPool.get().beginWork();
		try {
			final Player player = PlayerTestHelper.createPlayerWithOutFit("inventory_snapshot_player");
			final Item item = new Item("test sword", "sword", "test", null);
			item.put(StendhalItemDAO.ATTR_ITEM_LOGID, 12345);
			item.put(Item.RARITY_ID, "epic");
			item.put(Item.UPGRADE_LEVEL_ATTRIBUTE, 2);
			item.put(Item.MAX_UPGRADE_LEVEL_ATTRIBUTE, 5);
			item.put("atk", 12);
			item.put("ratk", 4);
			item.put("def", 3);
			item.put("damage_min", 8);
			item.put("damage_max", 16);
			item.put("accuracy_bonus", 0.15);
			item.put("rate", 4);
			item.put(Item.VALUE, 500);
			item.put("lifesteal", 0.10);
			item.put(Item.RARITY_MODIFIERS, "atk", "1.20");
			item.put(ItemAffixState.ATTRIBUTE, "critical_chance", "0.05");
			player.getSlot("bag").add(item);

			final StendhalCharacterItemDAO dao = new StendhalCharacterItemDAO();
			dao.replaceInventorySnapshot(transaction, player,
					new Timestamp(System.currentTimeMillis()));

			final ResultSet result = transaction.query(
					"SELECT slot_name, itemid, item_name, item_class, item_subclass,"
					+ " quantity, rarity_id, upgrade_level, max_upgrade_level,"
					+ " atk, ratk, def, damage_min, damage_max, accuracy_bonus,"
					+ " attack_rate, item_value, lifesteal"
					+ " FROM character_items WHERE charname='inventory_snapshot_player'", null);
			try {
				assertTrue(result.next());
				assertEquals("bag", result.getString("slot_name"));
				assertEquals(12345, result.getInt("itemid"));
				assertEquals("test sword", result.getString("item_name"));
				assertEquals("sword", result.getString("item_class"));
				assertEquals("test", result.getString("item_subclass"));
				assertEquals(1, result.getInt("quantity"));
				assertEquals("epic", result.getString("rarity_id"));
				assertEquals(2, result.getInt("upgrade_level"));
				assertEquals(5, result.getInt("max_upgrade_level"));
				assertEquals(14, result.getInt("atk"));
				assertEquals(6, result.getInt("ratk"));
				assertEquals(5, result.getInt("def"));
				assertEquals(10, result.getInt("damage_min"));
				assertEquals(18, result.getInt("damage_max"));
				assertEquals(0.15, result.getDouble("accuracy_bonus"), 0.0001);
				assertEquals(4, result.getInt("attack_rate"));
				assertEquals(500, result.getInt("item_value"));
				assertEquals(0.10, result.getDouble("lifesteal"), 0.0001);
				assertFalse(result.next());
			} finally {
				result.close();
			}

			final ResultSet rarityModifier = transaction.query(
					"SELECT modifier_value FROM character_item_modifiers"
					+ " WHERE charname='inventory_snapshot_player'"
					+ " AND modifier_source='rarity' AND modifier_name='atk'", null);
			try {
				assertTrue(rarityModifier.next());
				assertEquals("1.20", rarityModifier.getString("modifier_value"));
			} finally {
				rarityModifier.close();
			}

			final ResultSet affix = transaction.query(
					"SELECT modifier_value FROM character_item_modifiers"
					+ " WHERE charname='inventory_snapshot_player'"
					+ " AND modifier_source='affix' AND modifier_name='critical_chance'", null);
			try {
				assertTrue(affix.next());
				assertEquals("0.05", affix.getString("modifier_value"));
			} finally {
				affix.close();
			}

			player.getSlot("bag").clear();
			dao.replaceInventorySnapshot(transaction, player,
					new Timestamp(System.currentTimeMillis()));
			assertEquals(0, transaction.querySingleCellInt(
					"SELECT count(*) FROM character_items"
					+ " WHERE charname='inventory_snapshot_player'", null));
			assertEquals(0, transaction.querySingleCellInt(
					"SELECT count(*) FROM character_item_modifiers"
					+ " WHERE charname='inventory_snapshot_player'", null));

			TransactionPool.get().rollback(transaction);
		} catch (final Exception e) {
			TransactionPool.get().rollback(transaction);
			throw e;
		}
	}

	@Test
	public void testLegacyItemDefaultsToCommonAndNoUpgrade() throws Exception {
		final DBTransaction transaction = TransactionPool.get().beginWork();
		try {
			final Player player = PlayerTestHelper.createPlayerWithOutFit("inventory_legacy_player");
			player.getSlot("bag").add(new Item("legacy sword", "sword", "test", null));

			new StendhalCharacterItemDAO().replaceInventorySnapshot(transaction, player,
					new Timestamp(System.currentTimeMillis()));

			final ResultSet result = transaction.query(
					"SELECT rarity_id, upgrade_level, max_upgrade_level"
					+ " FROM character_items WHERE charname='inventory_legacy_player'", null);
			try {
				assertTrue(result.next());
				assertEquals("common", result.getString("rarity_id"));
				assertEquals(0, result.getInt("upgrade_level"));
				assertEquals(0, result.getInt("max_upgrade_level"));
			} finally {
				result.close();
			}

			TransactionPool.get().rollback(transaction);
		} catch (final Exception e) {
			TransactionPool.get().rollback(transaction);
			throw e;
		}
	}

	private Field schemaReady;
	private boolean previousSchemaReady;

	private void isolateSchemaState() throws Exception {
		// Do not let this transaction-free row test change its global readiness.
		schemaReady = StendhalCharacterItemDAO.class.getDeclaredField("schemaReady");
		schemaReady.setAccessible(true);
		previousSchemaReady = schemaReady.getBoolean(null);
		schemaReady.setBoolean(null, true);
	}

	@After
	public void restoreSchemaState() throws Exception {
		if (schemaReady != null) {
			schemaReady.setBoolean(null, previousSchemaReady);
		}
	}

	@Test
	public void exportsOnlyPublicWeaponPropertiesAndCurrentRerolledAffix() throws Exception{
		isolateSchemaState();
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("durability", "1000");
		attributes.put("uses", "173");
		final Item item = new BreakableWeapon("test sword", "sword", "test", attributes);
		item.setBoundTo("private_character_name");
		item.put(StendhalItemDAO.ATTR_ITEM_LOGID, 12345);
		item.put(ItemAffixState.ATTRIBUTE, "critical_chance", "0.05");
		item.put(ItemAffixRerollService.ATTRIBUTE, "locked", "critical_chance");
		item.put(ItemAffixRerollService.ATTRIBUTE, "owner", "private_character_name");
		item.put(ItemAffixRerollService.ATTRIBUTE, "token", "private_offer_token");
		item.put(ItemAffixRerollService.ATTRIBUTE, "location", "private_bag_identity");

		final RecordingTransaction transaction = save(item);
		final Map<String, String> expected = defaults("true");
		expected.put("durability", "1000");
		expected.put("uses", "173");
		expected.put("rerolled_affix", "critical_chance");
		assertEquals(expected, transaction.presentation);
		assertEquals("bag[0]", transaction.slotPath);
		assertEquals(Integer.valueOf(12345), transaction.itemId);
		assertFalse(transaction.presentation.containsValue("private_character_name"));
	}

	@Test
	public void exportsGenuineGlyphIdentityAndProgressionLevel() throws Exception{
		isolateSchemaState();
		final Glyph glyph = new Glyph("glif siły", "glyph", "strength", null);
		GlyphProgressionService.applyLevel(glyph, 2);
		final Map<String, String> expected = defaults("false");
		expected.put("glyph_name", "glif siły");
		expected.put("glyph_key", "strength");
		expected.put("glyph_level", "2");
		assertEquals(expected, save(glyph).presentation);
	}

	@Test
	public void nonProgressionGlyphDoesNotInventLevel() throws Exception{
		isolateSchemaState();
		final Glyph glyph = new Glyph("glif wiedzy", "glyph", "knowledge", null);
		final Map<String, String> expected = defaults("false");
		expected.put("glyph_name", "glif wiedzy");
		expected.put("glyph_key", "knowledge");
		assertEquals(expected, save(glyph).presentation);
	}

	@Test
	public void legacyItemDoesNotAcquireGlyphDurabilityOrRetiredAffix() throws Exception{
		isolateSchemaState();
		final Item item = new Item("legacy sword", "sword", "test", null);
		item.put(ItemAffixRerollService.ATTRIBUTE, "locked", "retired");
		// A stray glyph-level attribute does not make a weapon a glyph.
		item.put(GlyphProgressionService.LEVEL_ATTRIBUTE, 3);
		assertEquals(defaults("false"), save(item).presentation);
	}

	@Test
	public void resavingReflectsRepairAndClearedBinding() throws Exception{
		isolateSchemaState();
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("durability", "1000");
		attributes.put("uses", "1001");
		final BreakableWeapon item = new BreakableWeapon("test sword", "sword", "test", attributes);
		item.setBoundTo("private_character_name");
		assertEquals("1001", save(item).presentation.get("uses"));
		item.repair();
		item.setBoundTo(null);
		final Map<String, String> expected = defaults("false");
		expected.put("durability", "1000");
		expected.put("uses", "0");
		assertEquals(expected, save(item).presentation);
	}

	private static Map<String, String> defaults(final String bound) {
		final Map<String, String> expected = new HashMap<String, String>();
		expected.put("snapshot_version", "1");
		expected.put("bound", bound);
		return expected;
	}

	private static RecordingTransaction save(final Item item) throws Exception {
		final Player player = PlayerTestHelper.createPlayerWithOutFit("presentation_test_player");
		// Each snapshot uses the same item instance after removing its prior container.
		if (item.getContainerSlot() != null) {
			item.getContainerSlot().remove(item.getID());
		}
		player.getSlot("bag").add(item);
		final RecordingTransaction transaction = new RecordingTransaction();
		new StendhalCharacterItemDAO().replaceInventorySnapshot(transaction, player,
				new Timestamp(123456789L));
		return transaction;
	}

	/** Captures the real DAO's prepared row values at the storage boundary. */
	private static final class RecordingTransaction extends DBTransaction {
		private final Map<String, String> presentation = new HashMap<String, String>();
		private String slotPath;
		private Integer itemId;

		RecordingTransaction() {
			super(null);
		}

		@Override
		public int execute(final String sql, final Map<String, Object> params) {
			if (params != null && "presentation".equals(params.get("modifier_source"))) {
				assertEquals("presentation_test_player", params.get("charname"));
				assertEquals(new Timestamp(123456789L), params.get("timedate"));
				slotPath = (String) params.get("slot_path");
				itemId = (Integer) params.get("itemid");
				presentation.put((String) params.get("modifier_name"),
						(String) params.get("modifier_value"));
			}
			return 1;
		}
	}
}
