/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                    *
 ***************************************************************************/
package games.stendhal.server.core.engine.db;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.lang.reflect.Field;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.core.rule.glyph.GlyphProgressionService;
import games.stendhal.server.core.rule.rarity.ItemAffixRerollService;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import games.stendhal.server.entity.item.BreakableWeapon;
import games.stendhal.server.entity.item.Glyph;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.player.Player;
import marauroa.server.db.DBTransaction;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

/** Exercises the public snapshot path without opening a game database. */
public class StendhalCharacterItemPresentationTest {
	private Field schemaReady;
	private boolean previousSchemaReady;

	@BeforeClass
	public static void setUpBeforeClass() {
		PlayerTestHelper.generatePlayerRPClasses();
		ItemTestHelper.generateRPClasses();
	}

	@Before
	public void isolateSchemaState() throws Exception {
		// Schema integration is covered by StendhalCharacterItemDAOTest.
		// Do not let this transaction-free row test change its global readiness.
		schemaReady = StendhalCharacterItemDAO.class.getDeclaredField("schemaReady");
		schemaReady.setAccessible(true);
		previousSchemaReady = schemaReady.getBoolean(null);
		schemaReady.setBoolean(null, true);
	}

	@After
	public void restoreSchemaState() throws Exception {
		schemaReady.setBoolean(null, previousSchemaReady);
	}

	@Test
	public void exportsOnlyPublicWeaponPropertiesAndCurrentRerolledAffix() throws Exception {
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
	public void exportsGenuineGlyphIdentityAndProgressionLevel() throws Exception {
		final Glyph glyph = new Glyph("glif siły", "glyph", "strength", null);
		GlyphProgressionService.applyLevel(glyph, 2);
		final Map<String, String> expected = defaults("false");
		expected.put("glyph_name", "glif siły");
		expected.put("glyph_key", "strength");
		expected.put("glyph_level", "2");
		assertEquals(expected, save(glyph).presentation);
	}

	@Test
	public void nonProgressionGlyphDoesNotInventLevel() throws Exception {
		final Glyph glyph = new Glyph("glif wiedzy", "glyph", "knowledge", null);
		final Map<String, String> expected = defaults("false");
		expected.put("glyph_name", "glif wiedzy");
		expected.put("glyph_key", "knowledge");
		assertEquals(expected, save(glyph).presentation);
	}

	@Test
	public void legacyItemDoesNotAcquireGlyphDurabilityOrRetiredAffix() throws Exception {
		final Item item = new Item("legacy sword", "sword", "test", null);
		item.put(ItemAffixRerollService.ATTRIBUTE, "locked", "retired");
		// A stray glyph-level attribute does not make a weapon a glyph.
		item.put(GlyphProgressionService.LEVEL_ATTRIBUTE, 3);
		assertEquals(defaults("false"), save(item).presentation);
	}

	@Test
	public void resavingReflectsRepairAndClearedBinding() throws Exception {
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
