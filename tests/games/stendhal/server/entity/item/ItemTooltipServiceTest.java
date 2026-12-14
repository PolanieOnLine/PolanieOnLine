/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.server.entity.item;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.net.URI;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.ItemTooltip;
import games.stendhal.common.constants.Nature;
import games.stendhal.server.core.config.ItemsXMLLoader;
import games.stendhal.server.core.rule.damage.WallOfGordService;
import games.stendhal.server.core.rule.damage.WeaponAffixCombatService;
import games.stendhal.server.core.rule.defaultruleset.DefaultItem;
import games.stendhal.server.core.rule.rarity.EquipmentUtilityAffixDefinition;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import games.stendhal.server.core.rule.rarity.ItemCreationContext;
import utilities.RPClass.ItemTestHelper;

public class ItemTooltipServiceTest {
	private BreakableWeapon starterAxe() {
		final Map<String, String> attributes = new HashMap<>();
		attributes.put("durability", "1000");
		attributes.put("uses", "0");
		return new BreakableWeapon("ciupaga startowa", "axe", "ciupaga", attributes);
	}

	@Test
	public void deteriorationPublishesCurrentUsesWithoutRebuildingTheTooltip() {
		final BreakableWeapon weapon = starterAxe();
		ItemTooltipService.update(weapon);
		for (int hit = 1; hit <= 4; hit++) {
			weapon.deteriorate();
			assertEquals(hit, weapon.getUses());
			assertEquals(Integer.toString(hit), stat(weapon, ItemTooltip.USES));
			assertEquals("1000", stat(weapon, ItemTooltip.DURABILITY));
		}
	}

	@Test
	public void repairPublishesRestoredDurability() {
		final BreakableWeapon weapon = starterAxe();
		weapon.put("uses", 430);
		ItemTooltipService.update(weapon);
		weapon.repair();
		assertEquals(0, weapon.getUses());
		assertEquals("0", stat(weapon, ItemTooltip.USES));
	}

	@Test
	public void mapOnlyAffixesPublishTheirDescriptionsAndEffectiveWeaponRange() {
		final Map<String, String> attributes = new HashMap<>();
		attributes.put("damage_min", "100");
		attributes.put("damage_max", "160");
		final Item item = new Item("steady sword", "sword", "test", attributes);
		item.put("item_affixes", "steady_hand", "0.1");
		item.put("item_affixes", "poison_potency", "0.25");
		item.put("item_affixes", "bleed_potency", "0.20");
		item.put("item_affixes", "vigilance", "0.12");
		item.put("item_affixes", "ammo_conservation", "0.20");
		item.put("item_affixes", "legendary_inevitability", "1.0");
		item.put("item_affixes", "legendary_iron_resolve", "1.0");
		ItemTooltipService.update(item);
		assertEquals("110", stat(item, ItemTooltip.DAMAGE_MIN));
		assertEquals("160", stat(item, ItemTooltip.DAMAGE_MAX));
		assertEquals("0.1", stat(item, ItemTooltip.STEADY_HAND));
		assertEquals("0.25", stat(item, ItemTooltip.POISON_POTENCY));
		assertEquals("0.2", stat(item, ItemTooltip.BLEED_POTENCY));
		assertEquals("0.12", stat(item, ItemTooltip.VIGILANCE));
		assertEquals("0.2", stat(item, ItemTooltip.AMMO_CONSERVATION));
		assertEquals("1.0", stat(item, ItemTooltip.LEGENDARY_INEVITABILITY));
		assertEquals("1.0", stat(item, ItemTooltip.LEGENDARY_IRON_RESOLVE));
	}
	@BeforeClass
	public static void setUpClass() {
		ItemTestHelper.generateRPClasses();
	}

	@Test
	public void lifeStealCoreAndEffectivenessArePublishedSeparately() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("lifesteal", "0.075");
		final Item item = new Item("life steal sword", "sword", "test", attributes);
		item.put("lifesteal_effectiveness", 20);

		ItemTooltipService.update(item);

		assertEquals("0.075", stat(item, "base_lifesteal"));
		assertEquals("0.0", stat(item, "affix_lifesteal"));
		assertEquals("20", stat(item, "lifesteal_effectiveness"));
		assertEquals(0.09, Double.parseDouble(stat(item, "effective_lifesteal")), 0.000001);
	}

	@Test
	public void testNegativeAttackIsPublishedWithoutChangingCombatValue() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "-5");
		final Item item = new Item("test attack penalty", "armor", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals("-5", stat(item, ItemTooltip.ATTACK));
		assertEquals(-5, item.getAttack());
	}

	@Test
	public void testNegativeBaseAttackRemainsSeparateFromAffixBonus() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "-3");
		attributes.put(ItemTooltip.FLAT_ATTACK_BONUS, "2");
		final Item item = new Item("test affixed attack penalty", "ring", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals("-5", stat(item, ItemTooltip.ATTACK));
		assertEquals("2", stat(item, ItemTooltip.AFFIX_FLAT_ATTACK_BONUS));
		assertEquals(-3, item.getAttack());
	}

	@Test
	public void testUpgradeCancellingAttackPenaltyPublishesAuthoritativeZero() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "-1");
		final Item item = new Item("test upgraded gloves", "glove", "test", attributes);
		item.put(Item.MAX_UPGRADE_LEVEL_ATTRIBUTE, 1);
		item.put(Item.UPGRADE_LEVEL_ATTRIBUTE, 1);

		ItemTooltipService.update(item);

		assertEquals(0, item.getAttack());
		assertEquals("0", stat(item, ItemTooltip.ATTACK));
	}

	@Test
	public void testNegativeRangedAttackIsPublished() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("ratk", "-4");
		final Item item = new Item("test ranged attack penalty", "ring", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals("-4", stat(item, ItemTooltip.RANGED_ATTACK));
		assertEquals(-4, item.getRangedAttack());
	}

	@Test
	public void testWeaponPublishesCategoryAndTiming() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "30");
		attributes.put("rate", "2");
		final Item item = new Item("test axe", "axe", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals(ItemTooltip.CATEGORY_WEAPON,
				stat(item, ItemTooltip.CATEGORY));
		assertEquals(0.6, Double.parseDouble(stat(item,
				ItemTooltip.ATTACK_INTERVAL_SECONDS)), 0.0001);
		assertEquals(5.0 / 3.0, Double.parseDouble(stat(item,
				ItemTooltip.ATTACKS_PER_SECOND)), 0.0001);
	}

	@Test
	public void testGlyphEffectsPublishPercentagePointsAndRefreshStaleValues() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put(ItemTooltip.CRITICAL_BONUS_REDUCTION, "25");
		attributes.put(ItemTooltip.OUT_OF_COMBAT_REGEN, "1");
		attributes.put(ItemTooltip.CONSUMABLE_HEALING_BONUS, "20");
		attributes.put(ItemTooltip.PHYSICAL_DODGE_CHANCE, "5");
		attributes.put(ItemTooltip.LOW_HEALTH_DAMAGE_REDUCTION, "10");
		attributes.put(ItemTooltip.NIGHTMARE_CHANCE, "10");
		attributes.put(ItemTooltip.RATE_INCREASE, "1");
		final Item item = new Item("test glyph", "glyph", "test", attributes);

		ItemTooltipService.update(item);

		for (final String key : new String[] {ItemTooltip.CRITICAL_BONUS_REDUCTION,
				ItemTooltip.OUT_OF_COMBAT_REGEN, ItemTooltip.CONSUMABLE_HEALING_BONUS,
				ItemTooltip.PHYSICAL_DODGE_CHANCE, ItemTooltip.LOW_HEALTH_DAMAGE_REDUCTION,
				ItemTooltip.NIGHTMARE_CHANCE}) {
			assertEquals(Double.parseDouble(attributes.get(key)),
					Double.parseDouble(stat(item, key)), 0.0001);
		}
		assertEquals(1.0, Double.parseDouble(stat(item, ItemTooltip.RATE_INCREASE)), 0.0001);
		item.remove(ItemTooltip.NIGHTMARE_CHANCE);
		ItemTooltipService.update(item);
		assertFalse(item.getMap(ItemTooltip.ATTRIBUTE).containsKey(ItemTooltip.NIGHTMARE_CHANCE));
	}

	@Test
	public void testParryChanceIsPublishedForTooltip() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "30");
		attributes.put("parry_chance", "0.15");
		final Item item = new Item("test sword", "sword", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals("0.15", stat(item, ItemTooltip.PARRY_CHANCE));
	}

	@Test
	public void testArmorPenetrationIsPublishedForTooltip() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "30");
		attributes.put("armor_penetration", "0.25");
		final Item item = new Item("test dagger", "dagger", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals("0.25", stat(item, ItemTooltip.ARMOR_PENETRATION));
	}

	@Test
	public void testExpandedWeaponAffixesArePublishedForTooltip() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "30");
		attributes.put(ItemTooltip.CRITICAL_DAMAGE_BONUS, "0.20");
		attributes.put(ItemTooltip.BLEED_ON_HIT, "0.10");
		attributes.put(ItemTooltip.LEGENDARY_DEEP_WOUNDS, "1.0");
		attributes.put(ItemTooltip.LEGENDARY_ARMOR_BREAKER, "1.0");
		attributes.put(ItemTooltip.LEGENDARY_LONGSHOT, "1.0");
		attributes.put(ItemTooltip.LEGENDARY_EXECUTIONER, "1.0");
		attributes.put(ItemTooltip.EXECUTE_DAMAGE, "0.25");
		attributes.put(ItemTooltip.POISON_ON_HIT, "0.08");
		attributes.put(ItemTooltip.DISTANCE_DAMAGE, "0.15");
		final Item item = new Item("test affix weapon", "sword", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals("0.2", stat(item, ItemTooltip.CRITICAL_DAMAGE_BONUS));
		assertEquals("0.1", stat(item, ItemTooltip.BLEED_ON_HIT));
		assertEquals("1.0", stat(item, ItemTooltip.LEGENDARY_DEEP_WOUNDS));
		assertEquals("1.0", stat(item, ItemTooltip.LEGENDARY_ARMOR_BREAKER));
		assertEquals("1.0", stat(item, ItemTooltip.LEGENDARY_LONGSHOT));
		assertEquals("1.0", stat(item, ItemTooltip.LEGENDARY_EXECUTIONER));
		assertEquals("0.25", stat(item, ItemTooltip.EXECUTE_DAMAGE));
		assertEquals("0.08", stat(item, ItemTooltip.POISON_ON_HIT));
		assertEquals("0.15", stat(item, ItemTooltip.DISTANCE_DAMAGE));
	}

	@Test
	public void testEquipmentAffixesArePublishedForTooltip() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("def", "40");
		attributes.put(ItemTooltip.FLAT_DEFENSE_BONUS, "5");
		attributes.put(ItemTooltip.LEGENDARY_BASTION_BONUS, "12");
		attributes.put(ItemTooltip.RESIST_POISONED, "0.20");
		attributes.put(ItemTooltip.RESIST_BLEEDING, "0.15");
		attributes.put(ItemTooltip.RESIST_SHOCKED, "0.12");
		attributes.put(ItemTooltip.RESIST_CONFUSED, "0.18");
		attributes.put(ItemTooltip.RESIST_HEAVY, "0.25");
		attributes.put(ItemTooltip.RESIST_STUNNED, "0.30");
		final Item item = new Item("test affix armour", "armor", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals("5", stat(item, ItemTooltip.AFFIX_FLAT_DEFENSE_BONUS));
		assertFalse(item.getMap(ItemTooltip.ATTRIBUTE).containsKey(
				ItemTooltip.FLAT_DEFENSE_BONUS));
		assertEquals("12", stat(item, ItemTooltip.LEGENDARY_BASTION_BONUS));
		assertEquals("0.2", stat(item, ItemTooltip.RESIST_POISONED));
		assertEquals("0.15", stat(item, ItemTooltip.RESIST_BLEEDING));
		assertEquals("0.12", stat(item, ItemTooltip.RESIST_SHOCKED));
		assertEquals("0.18", stat(item, ItemTooltip.RESIST_CONFUSED));
		assertEquals("0.25", stat(item, ItemTooltip.RESIST_HEAVY));
		assertEquals("0.3", stat(item, ItemTooltip.RESIST_STUNNED));
	}

	@Test
	public void testLionfishPublishesPoisonDamageInsteadOfHealing() throws Exception {
		assertPoisonStats(configuredConsumable("food", "skrzydlica"),
				"80", "5", "7.5", "120.0");
	}

	@Test
	public void testBottledPoisonsPublishTheirConfiguredEffectsIncludingPartialLastTick()
			throws Exception {
		final String[] names = {"trucizna", "mocna trucizna", "śmiertelna trucizna",
				"zabójcza trucizna", "bardzo mocna trucizna", "jad kobry"};
		final String[] amounts = {"40", "60", "100", "2000", "500", "1000"};
		final String[] damage = {"2", "3", "5", "3", "30", "60"};
		final String[] seconds = {"9.0", "4.5", "4.5", "6.0", "3.0", "3.0"};
		final String[] durations = {"180.0", "90.0", "90.0", "4002.0", "51.0", "51.0"};
		for (int index = 0; index < names.length; index++) {
			assertPoisonStats(configuredConsumable("drinks", names[index]),
					amounts[index], damage[index],
					seconds[index], durations[index]);
		}
	}

	private ConsumableItem configuredConsumable(final String file, final String name)
			throws Exception {
		for (final DefaultItem definition : new ItemsXMLLoader().load(
				new URI("/data/conf/items/" + file + ".xml"))) {
			if (name.equals(definition.getItemName())) {
				return (ConsumableItem) definition.getItem(ItemCreationContext.restore());
			}
		}
		throw new AssertionError("Missing configured consumable: " + name);
	}

	private void assertPoisonStats(final ConsumableItem item, final String amount,
			final String damage, final String frequency, final String duration) {
		ItemTooltipService.update(item);
		assertEquals(amount, stat(item, "consumable_poison_amount"));
		assertEquals(damage, stat(item, "consumable_poison_damage"));
		assertEquals(frequency, stat(item, "consumable_poison_frequency_seconds"));
		assertEquals(duration, stat(item, "consumable_poison_duration_seconds"));
		assertFalse(item.getMap(ItemTooltip.ATTRIBUTE).containsKey(
				ItemTooltip.CONSUMABLE_HEALING_REGEN));
	}

	@Test
	public void testFoodPublishesHealingPerTickAndFrequency() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("amount", "20");
		attributes.put("regen", "3");
		attributes.put("frequency", "5");
		final Food item = new Food("jabłko testowe", "food", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals("3", stat(item, ItemTooltip.CONSUMABLE_HEALING_REGEN));
		assertEquals("1.5", stat(item,
				ItemTooltip.CONSUMABLE_HEALING_FREQUENCY_SECONDS));
		assertEquals("10.5", stat(item,
				ItemTooltip.CONSUMABLE_HEALING_DURATION_SECONDS));
		assertFalse(item.getMap(ItemTooltip.ATTRIBUTE).containsKey(
				ItemTooltip.CONSUMABLE_HEALING_AMOUNT));
		assertFalse(item.getMap(ItemTooltip.ATTRIBUTE).containsKey(
				ItemTooltip.CONSUMABLE_HEALING_INSTANT));
	}

	@Test
	public void testElixirPublishesImmediateHealingWithoutDuration() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("amount", "50");
		final ConsumableItem item = new ConsumableItem(
				"eliksir zdrowia", "potion", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals("50", stat(item, ItemTooltip.CONSUMABLE_HEALING_AMOUNT));
		assertEquals("true", stat(item, ItemTooltip.CONSUMABLE_HEALING_INSTANT));
		assertFalse(item.getMap(ItemTooltip.ATTRIBUTE).containsKey(
				ItemTooltip.CONSUMABLE_HEALING_FREQUENCY_SECONDS));
		assertFalse(item.getMap(ItemTooltip.ATTRIBUTE).containsKey(
				ItemTooltip.CONSUMABLE_HEALING_DURATION_SECONDS));
	}

	@Test
	public void testAccessoryFlatAttackAffixIsPublishedForTooltip() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "9");
		attributes.put(ItemTooltip.FLAT_ATTACK_BONUS, "1");
		attributes.put(ItemTooltip.LEGENDARY_RELIC_POWER, "5");
		final Item item = new Item("test affix ring", "ring", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals("3", stat(item, ItemTooltip.ATTACK));
		assertEquals("1", stat(item, ItemTooltip.AFFIX_FLAT_ATTACK_BONUS));
		assertFalse(item.getMap(ItemTooltip.ATTRIBUTE).containsKey(
				ItemTooltip.FLAT_ATTACK_BONUS));
		assertEquals("5", stat(item, ItemTooltip.LEGENDARY_RELIC_POWER));
	}

	@Test
	public void testPluralBeltsClassIsArmour() {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("def", "21");
		final Item item = new Item("test belt", "belts", "test", attributes);

		ItemTooltipService.update(item);

		assertEquals(ItemTooltip.CATEGORY_ARMOUR,
				stat(item, ItemTooltip.CATEGORY));
	}

	@Test
	public void testRealGloveClassIsArmour() {
		assertCategory("glove", ItemTooltip.CATEGORY_ARMOUR);
	}

	@Test
	public void testRingAndNecklaceAreAccessories() {
		assertCategory("ring", ItemTooltip.CATEGORY_ACCESSORY);
		assertCategory("necklace", ItemTooltip.CATEGORY_ACCESSORY);
	}

	@Test
	public void testUnknownClassIsOther() {
		assertCategory("container", ItemTooltip.CATEGORY_OTHER);
	}

	@Test
	public void testPublishesOnlyEquipmentSlotsInDefinitionOrder() {
		final Item item = new Item("test sword", "sword", "test", null);
		item.setEquipableSlots(Arrays.asList("bag", "lhand", "content", "rhand"));

		ItemTooltipService.update(item);

		assertEquals("lhand;rhand", stat(item, ItemTooltip.EQUIPMENT_SLOTS));
	}

	@Test
	public void testElementalSusceptibilitiesBecomeResistancePercentages() {
		final Item item = new Item("test armour", "armor", "test", null);
		final Map<Nature, Double> susceptibilities =
				new EnumMap<Nature, Double>(Nature.class);
		susceptibilities.put(Nature.LIGHT, Double.valueOf(0.8));
		susceptibilities.put(Nature.DARK, Double.valueOf(1.2));
		item.setSusceptibilities(susceptibilities);

		ItemTooltipService.update(item);

		assertEquals("120", stat(item, ItemTooltip.RESISTANCE_PREFIX + "light"));
		assertEquals("80", stat(item, ItemTooltip.RESISTANCE_PREFIX + "dark"));
		assertFalse(item.getMap(ItemTooltip.ATTRIBUTE).containsKey(
				ItemTooltip.RESISTANCE_PREFIX + "fire"));
	}

	private void assertCategory(final String itemClass,
			final String expectedCategory) {
		final Item item = new Item("test item", itemClass, "test", null);
		ItemTooltipService.update(item);
		assertEquals(expectedCategory, stat(item, ItemTooltip.CATEGORY));
	}

	private String stat(final Item item, final String key) {
		return item.getMap(ItemTooltip.ATTRIBUTE).get(key);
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
