/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.server.entity.item;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.util.HashMap;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.ItemTooltip;
import games.stendhal.server.core.rule.damage.WallOfGordService;
import games.stendhal.server.core.rule.damage.WeaponAffixCombatService;
import games.stendhal.server.core.rule.rarity.EquipmentUtilityAffixDefinition;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import utilities.RPClass.ItemTestHelper;

public class ItemTooltipStatTest {
	@BeforeClass
	public static void setUpBeforeClass() {
		ItemTestHelper.generateRPClasses();
	}

	@Test
	public void utilityRollsReachTheTooltipWithTheirOriginalUnits() {
		for (final EquipmentUtilityAffixDefinition affix : EquipmentUtilityAffixDefinition.values()) {
			final Item item = new Item("test", "armor", "test", null);
			final String roll = affix == EquipmentUtilityAffixDefinition.KILL_RECOVERY ? "75.0" : "0.05";
			item.put(ItemAffixState.ATTRIBUTE, affix.getId(), roll);
			ItemTooltipService.update(item);
			assertEquals(roll, stat(item, affix.getId()));
			assertEquals(roll, ItemAffixState.getValues(item).get(affix.getId()));
		}
	}

	@Test
	public void accessoryCoreAttackExcludesRegularAndLegendaryFlatAffixes() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "9");
		attributes.put(ItemTooltip.FLAT_ATTACK_BONUS, "1");
		attributes.put(ItemTooltip.LEGENDARY_RELIC_POWER, "5");
		final Item item = new Item("mithril ring", "ring", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals("3", stat(item, ItemTooltip.ATTACK));
		assertEquals("1", stat(item, ItemTooltip.AFFIX_FLAT_ATTACK_BONUS));
		assertEquals("5", stat(item, ItemTooltip.LEGENDARY_RELIC_POWER));
		assertFalse(item.getMap(ItemTooltip.ATTRIBUTE).containsKey(
				ItemTooltip.FLAT_ATTACK_BONUS));
		assertEquals(9, item.getInt("atk"));
	}

	@Test
	public void armourCoreDefenseExcludesRegularAndLegendaryFlatAffixes() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("def", "42");
		attributes.put(ItemTooltip.FLAT_DEFENSE_BONUS, "4");
		attributes.put(ItemTooltip.LEGENDARY_BASTION_BONUS, "10");
		final Item item = new Item("legendary armour", "armor", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals("28", stat(item, ItemTooltip.DEFENSE));
		assertEquals("4", stat(item, ItemTooltip.AFFIX_FLAT_DEFENSE_BONUS));
		assertEquals("10", stat(item, ItemTooltip.LEGENDARY_BASTION_BONUS));
		assertFalse(item.getMap(ItemTooltip.ATTRIBUTE).containsKey(
				ItemTooltip.FLAT_DEFENSE_BONUS));
		assertEquals(42, item.getInt("def"));
	}

	private String stat(final Item item, final String key) {
		return item.getMap(ItemTooltip.ATTRIBUTE).get(key);
	}

	private static final String[] MARKERS = {
		ItemTooltip.LEGENDARY_CLEAVE,
		ItemTooltip.LEGENDARY_TENACITY,
		ItemTooltip.LEGENDARY_BREACH,
		ItemTooltip.LEGENDARY_QUICK_RECOVERY,
		ItemTooltip.LEGENDARY_DUEL_MASTER,
		ItemTooltip.LEGENDARY_CRUSHING_BLOW,
		ItemTooltip.LEGENDARY_STUNNING_FORCE,
		ItemTooltip.LEGENDARY_BINDING_STRIKE,
		ItemTooltip.LEGENDARY_MERCILESS_REACH,
		ItemTooltip.LEGENDARY_FALCON_EYE,
		ItemTooltip.LEGENDARY_FIRST_SALVO,
		ItemTooltip.LEGENDARY_POWER_OVERLOAD,
		ItemTooltip.LEGENDARY_ARCANE_FOCUS,
		ItemTooltip.LEGENDARY_IRON_WILL,
		ItemTooltip.LEGENDARY_UNYIELDING_PROTECTION,
		ItemTooltip.LEGENDARY_HERO_EYE,
		ItemTooltip.LEGENDARY_GUARDIAN_SEAL
	};

	@Test
	public void allExpandedLegendaryMarkersArePublishedToStructuredTooltip() {
		final Item item = new Item("expanded legendary tooltip", "sword", "test", null);
		for (final String marker : MARKERS) {
			item.put(marker, 1.0);
		}

		ItemTooltipService.update(item);

		for (final String marker : MARKERS) {
			assertEquals("missing tooltip marker " + marker, "1.0",
					item.getMap(ItemTooltip.ATTRIBUTE).get(marker));
		}
	}

	@Test
	public void mercilessReachKeepsBonusOutOfDisplayedBaseRange() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "20");
		attributes.put("rate", "5");
		attributes.put("range", "2");
		final Item whip = new Item("legendary reach tooltip", "whip", "test",
				attributes);
		whip.put(WeaponAffixCombatService.LEGENDARY_MERCILESS_REACH_ATTRIBUTE, 1.0);

		ItemTooltipService.update(whip);

		assertEquals(2, whip.getRange());
		assertEquals("1", whip.getMap(ItemTooltip.ATTRIBUTE).get(ItemTooltip.RANGE));
		assertEquals("1.0", whip.getMap(ItemTooltip.ATTRIBUTE).get(
				ItemTooltip.LEGENDARY_MERCILESS_REACH));
	}

	@Test
	public void valueRemainsStoredButIsNotPublishedToTooltip() {
		final Item item = new Item("test item", "sword", "test", null);
		item.setValue(12345);

		ItemTooltipService.update(item);

		assertEquals(12345, item.getValue());
		assertFalse(item.getMap(ItemTooltip.ATTRIBUTE).containsKey(
				ItemTooltip.VALUE));
	}

	@Test
	public void wallOfGordMarkerIsPublishedWithoutChangingDisplayedDefense() {
		final HashMap<String, String> attributes = new HashMap<String, String>();
		attributes.put("def", "50");
		final Item armor = new Item("wall of the gord tooltip", "armor", "test",
				attributes);
		armor.put(WallOfGordService.ATTRIBUTE, 1.0);

		ItemTooltipService.update(armor);

		assertEquals("50", armor.getMap(ItemTooltip.ATTRIBUTE).get(ItemTooltip.DEFENSE));
		assertEquals("1.0", armor.getMap(ItemTooltip.ATTRIBUTE).get(
				ItemTooltip.LEGENDARY_WALL_OF_GORD));
	}
}
