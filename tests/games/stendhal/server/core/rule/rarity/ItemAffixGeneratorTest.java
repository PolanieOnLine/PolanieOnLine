/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.server.core.rule.rarity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.ItemRarity;
import games.stendhal.common.constants.ItemTooltip;
import games.stendhal.server.core.rule.damage.CriticalHitService;
import games.stendhal.server.core.rule.damage.EquipmentStatusResistanceService;
import games.stendhal.server.core.rule.damage.ParryService;
import games.stendhal.server.core.rule.damage.WeaponArmorInteractionService;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.status.StatusType;
import utilities.RPClass.ItemTestHelper;

public class ItemAffixGeneratorTest {
	@Test
	public void maxModeUsesHighestRollsWithoutChangingPoolsOrIntrinsicLifesteal() {
		final Map<String, Double> maximums = new HashMap<String, Double>();
		maximums.put("lifesteal", 0.10);
		maximums.put("lifesteal_effectiveness", 20.0);
		maximums.put("parry_chance", 0.15);
		maximums.put("critical_damage_bonus", 0.15);
		maximums.put("bleed_on_hit", 0.08);
		maximums.put("poison_on_hit", 0.08);
		maximums.put("execute_damage", 0.15);
		maximums.put("distance_damage", 0.12);
		maximums.put("armor_penetration", 0.15);
		maximums.put("flat_attack_bonus", 2.0);
		maximums.put("spiked_plating", 0.30);
		maximums.put("hunter_mark", 1.0);
		maximums.put("giant_slayer", 1.0);
		maximums.put("armor_crushing", 0.15);
		maximums.put("critical_hardening", 0.08);
		maximums.put("steady_hand", 0.10);
		maximums.put("poison_potency", 0.25);
		maximums.put("bleed_potency", 0.25);
		maximums.put("vigilance", 0.12);
		maximums.put("ammo_conservation", 0.20);
		maximums.put("kill_recovery", 100.0);
		maximums.put("potion_conservation", 0.08);
		maximums.put("single_combat_bonus", 0.05);
		maximums.put("coin_bonus", 0.06);
		maximums.put("durability_conservation", 0.20);
		maximums.put("legendary_relic_power", 7.0);
		for (StatusType status : StatusType.values()) {
			maximums.put(EquipmentStatusResistanceService.getResistanceAttribute(status), 0.12);
		}
		final Set<String> seen = new HashSet<String>();
		for (String itemClass : new String[] {"sword", "axe", "dagger", "club", "ranged", "wand", "whip", "armor", "shield", "helmet", "ring", "necklace"}) {
			final boolean accessory = "ring".equals(itemClass) || "necklace".equals(itemClass);
			maximums.put("accuracy_bonus", accessory ? 7.0 : 8.0);
			maximums.put("critical_chance", accessory ? 4.0 : 6.0);
			maximums.put("critical_damage_bonus", accessory ? 0.10 : 0.15);
			for (int seed = 0; seed < 64; seed++) {
				final Map<String, String> attributes = new HashMap<String, String>();
				attributes.put("atk", "20"); attributes.put("def", "20");
				if ("axe".equals(itemClass)) attributes.put("lifesteal", "0.07");
				final Item item = new Item("max affix test", itemClass, "test", attributes);
				item.setRarity(ItemRarity.LEGENDARY);
				final ItemCreationContext context = ItemCreationContext.builder(ItemCreationContext.Source.ADMIN)
						.maximizeAffixes(true).withAffixSeed(seed).build();
				final ItemAffixGenerator generator = new ItemAffixGenerator(new Random(1L));
				assertEquals(4, generator.generate(item, context).size());
				for (Map.Entry<String, String> entry : ItemAffixState.getValues(item).entrySet()) {
					final String id = entry.getKey();
					final double expected = maximums.containsKey(id) ? maximums.get(id) : 1.0;
					assertEquals(itemClass + ": " + id, expected, Double.parseDouble(entry.getValue()), 0.000001);
					seen.add(id);
				}
				if ("axe".equals(itemClass)) {
					assertEquals(0.07, item.getDouble("lifesteal"), 0.000001);
					assertFalse(ItemAffixState.has(item, "lifesteal"));
				}
				final Map<String, String> saved = ItemAffixState.getValues(item);
				assertTrue(generator.generate(item, context).isEmpty());
				assertEquals(saved, ItemAffixState.getValues(item));
			}
		}
		assertTrue(seen.containsAll(Arrays.asList("parry_chance", "lifesteal_effectiveness", "legendary_relic_power")));
		assertTrue(seen.toString(), seen.containsAll(Arrays.asList("bleed_potency", "vigilance",
				"ammo_conservation", "legendary_inevitability", "legendary_iron_resolve")));
	}

	@BeforeClass
	public static void setUpBeforeClass() {
		ItemTestHelper.generateRPClasses();
	}

	@Test
	public void slotCountMatchesRarity() {
		assertEquals(0, ItemAffixGenerator.getSlotCount(null));
		assertEquals(0, ItemAffixGenerator.getSlotCount(ItemRarity.COMMON));
		assertEquals(1, ItemAffixGenerator.getSlotCount(ItemRarity.RARE));
		assertEquals(2, ItemAffixGenerator.getSlotCount(ItemRarity.EPIC));
		assertEquals(3, ItemAffixGenerator.getSlotCount(ItemRarity.LEGENDARY));
		assertEquals(0, ItemAffixGenerator.getLegendarySlotCount(ItemRarity.EPIC));
		assertEquals(1, ItemAffixGenerator.getLegendarySlotCount(ItemRarity.LEGENDARY));
	}

	@Test
	public void productionRegistryMaterializesOneAffixForRareSword() {
		final Item item = item("sword", ItemRarity.RARE);
		final ItemAffixGenerator generator = new ItemAffixGenerator(new Random(7L));

		final List<String> applied = generator.generate(item,
				ItemCreationContext.drop());

		assertEquals(1, applied.size());
		assertEquals(1, ItemAffixState.getValues(item).size());
		assertTrue(ItemAffixRegistry.getInstance().get(applied.get(0)) != null);
	}

	@Test
	public void everySupportedLegendaryClassHasAtLeastThreeSignatures() {
		final ItemAffixRegistry regular = ItemAffixRegistry.getInstance();
		final LegendaryItemAffixRegistry legendary =
				LegendaryItemAffixRegistry.getInstance();
		final String[] classes = {"sword", "dagger", "axe", "club", "ranged",
				"wand", "whip", "armor", "shield", "helmet", "cloak",
				"boots", "glove", "gloves", "legs", "belt", "belts",
				"ring", "necklace"};
		for (final String itemClass : classes) {
			final Item item = item(itemClass, ItemRarity.LEGENDARY);
			assertTrue("regular pool missing for " + itemClass,
					!regular.getEligible(item).isEmpty());
			assertTrue("legendary pool has fewer than three signatures for "
					+ itemClass,
					legendary.getEligible(item).size() >= 3);
		}
	}

	@Test
	public void missileIsOutsideRegularLegendaryAndGenerationPools() {
		final Item item = item("missile", ItemRarity.LEGENDARY);
		assertTrue(ItemAffixRegistry.getInstance().getEligible(item).isEmpty());
		assertTrue(LegendaryItemAffixRegistry.getInstance().getEligible(item).isEmpty());

		final ItemAffixGenerator generator = new ItemAffixGenerator(new Random(31L));
		assertTrue(generator.generate(item, ItemCreationContext.drop()).isEmpty());
		assertFalse(ItemAffixState.hasAny(item));
		assertFalse(ItemAffixState.hasSeed(item));
	}

	@Test
	public void legendarySwordGetsThreeRegularAndOneSignatureAffix() {
		assertLegendaryGetsFour("sword", 17L);
	}

	@Test
	public void legendaryArmourGetsThreeRegularAndOneSignatureAffix() {
		assertLegendaryGetsFour("armor", 23L);
	}

	@Test
	public void legendaryRingGetsThreeRegularAndOneSignatureAffix() {
		assertLegendaryGetsFour("ring", 29L);
	}

	@Test
	public void adminLegendaryGetsAffixesWithoutExplicitAffixFlag() {
		final Item item = item("sword", ItemRarity.LEGENDARY);
		final ItemAffixGenerator generator = new ItemAffixGenerator(new Random(37L));

		final List<String> applied = generator.generate(item,
				ItemCreationContext.admin());

		assertEquals(4, applied.size());
		assertEquals(4, ItemAffixState.getValues(item).size());
	}

	@Test
	public void seededAffixGenerationIsReproducible() {
		final Item first = item("dagger", ItemRarity.LEGENDARY);
		final Item second = item("dagger", ItemRarity.LEGENDARY);
		final ItemCreationContext context = ItemCreationContext.builder(
				ItemCreationContext.Source.ADMIN)
				.generateAffixes(true).withAffixSeed(123456789L).build();
		final ItemAffixGenerator generator = new ItemAffixGenerator(new Random(1L));

		generator.generate(first, context);
		generator.generate(second, context);

		assertEquals(ItemAffixState.getValues(first), ItemAffixState.getValues(second));
	}

	@Test
	public void existingAffixStateIsNeverRerolled() {
		final Item item = item("sword", ItemRarity.RARE);
		final ItemAffixGenerator generator = new ItemAffixGenerator(new Random(11L));
		final List<String> first = generator.generate(item,
				ItemCreationContext.drop());
		final String affixId = first.get(0);
		final String original = ItemAffixState.getValues(item).get(affixId);

		assertTrue(generator.generate(item, ItemCreationContext.drop()).isEmpty());
		assertEquals(original, ItemAffixState.getValues(item).get(affixId));
	}

	@Test
	public void disabledAdminAndRestoreContextsDoNotGenerate() {
		final Item rare = item("sword", ItemRarity.RARE);
		final Item restored = item("sword", ItemRarity.RARE);
		final Item common = item("sword", ItemRarity.COMMON);
		final ItemAffixGenerator generator = new ItemAffixGenerator(new Random(3L));

		assertTrue(generator.generate(rare, ItemCreationContext.admin()).isEmpty());
		assertTrue(generator.generate(restored,
				ItemCreationContext.restore()).isEmpty());
		assertTrue(generator.generate(common,
				ItemCreationContext.drop()).isEmpty());
		assertFalse(ItemAffixState.hasAny(rare));
		assertFalse(ItemAffixState.hasAny(restored));
		assertFalse(ItemAffixState.hasAny(common));
	}

	@Test
	public void injectedRegistriesProduceThreePlusOne() {
		final Item item = item("sword", ItemRarity.LEGENDARY);
		final ItemAffixRegistry regular = new ItemAffixRegistry(Arrays.asList(
				new FixedAffix("first", "accuracy_bonus"),
				new FixedAffix("second", "critical_chance"),
				new FixedAffix("third", "lifesteal")));
		final LegendaryItemAffixRegistry legendary =
				new LegendaryItemAffixRegistry(Arrays.<ItemAffixDefinition>asList(
						new FixedAffix("signature", "legendary_test")));
		final ItemAffixGenerator generator =
				new ItemAffixGenerator(regular, legendary, new Random(19L));

		final List<String> applied = generator.generate(item,
				ItemCreationContext.drop());

		assertEquals(4, applied.size());
		assertEquals(4, new HashSet<String>(applied).size());
		assertEquals(4, ItemAffixState.getValues(item).size());
		assertTrue(applied.contains("signature"));
	}

	private void assertLegendaryGetsFour(final String itemClass, final long seed) {
		final Item item = item(itemClass, ItemRarity.LEGENDARY);
		final ItemAffixGenerator generator = new ItemAffixGenerator(new Random(seed));

		final List<String> applied = generator.generate(item,
				ItemCreationContext.drop());
		final Map<String, String> values = ItemAffixState.getValues(item);
		int regularCount = 0;
		int legendaryCount = 0;
		for (final String id : applied) {
			if (ItemAffixRegistry.getInstance().get(id) != null) {
				regularCount++;
			}
			if (LegendaryItemAffixRegistry.getInstance().get(id) != null) {
				legendaryCount++;
			}
		}

		assertEquals(4, applied.size());
		assertEquals(4, new HashSet<String>(applied).size());
		assertEquals(4, values.size());
		assertEquals(3, regularCount);
		assertEquals(1, legendaryCount);
	}

	private Item item(final String itemClass, final ItemRarity rarity) {
		final Item item = new Item("affix test item", itemClass, "test", null);
		item.setRarity(rarity);
		return item;
	}

	private static final class FixedAffix implements ItemAffixDefinition {
		private final String id;
		private final String attribute;

		FixedAffix(final String id, final String attribute) {
			this.id = id;
			this.attribute = attribute;
		}

		@Override
		public String getId() {
			return id;
		}

		@Override
		public String getAttribute() {
			return attribute;
		}

		@Override
		public boolean isEligible(final Item item) {
			return item != null && !item.has(attribute);
		}

		@Override
		public boolean apply(final Item item, final Random random) {
			if (!isEligible(item)) {
				return false;
			}
			item.put(attribute, 1.0);
			return true;
		}
	}

	@Test
	public void legendarySwordDropGetsThreeRegularAndOneSignatureAffix() {
		final Item item = sword();
		new ItemRarityService(new Random(19L)).initialize(item,
				drop(ItemRarity.LEGENDARY));

		assertSame(ItemRarity.LEGENDARY, item.getRarity());
		final Map<String, String> affixes = ItemAffixState.getValues(item);
		assertEquals(4, affixes.size());

		int regularAffixes = 0;
		int legendaryAffixes = 0;
		for (final String id : affixes.keySet()) {
			ItemAffixDefinition definition = ItemAffixRegistry.getInstance().get(id);
			if (definition != null) {
				regularAffixes++;
			} else {
				definition = LegendaryItemAffixRegistry.getInstance().get(id);
				assertTrue(definition != null);
				legendaryAffixes++;
			}
			if (definition.hasMaterializedAttribute()) {
				assertTrue(item.has(definition.getAttribute()));
			}
			assertTrue(item.getMap(ItemTooltip.ATTRIBUTE).containsKey(
					definition.getAttribute()));
		}
		assertEquals(3, regularAffixes);
		assertEquals(1, legendaryAffixes);

		if (ItemAffixState.has(item, ParryService.PARRY_CHANCE_ATTRIBUTE)) {
			assertTrue(item.getDouble(ParryService.PARRY_CHANCE_ATTRIBUTE) >= 0.05);
			assertTrue(item.getDouble(ParryService.PARRY_CHANCE_ATTRIBUTE) <= 0.15);
		}
		if (ItemAffixState.has(item, WeaponAffixService.LIFESTEAL_ATTRIBUTE)) {
			assertTrue(item.getDouble(WeaponAffixService.LIFESTEAL_ATTRIBUTE) >= 0.03);
			assertTrue(item.getDouble(WeaponAffixService.LIFESTEAL_ATTRIBUTE) <= 0.10);
		}
		if (ItemAffixState.has(item, WeaponAffixService.ACCURACY_ATTRIBUTE)) {
			assertTrue(item.getDouble(WeaponAffixService.ACCURACY_ATTRIBUTE) >= 5.0);
			assertTrue(item.getDouble(WeaponAffixService.ACCURACY_ATTRIBUTE) <= 15.0);
		}
		if (ItemAffixState.has(item, CriticalHitService.CRITICAL_CHANCE_ATTRIBUTE)) {
			assertTrue(item.getDouble(CriticalHitService.CRITICAL_CHANCE_ATTRIBUTE) >= 3.0);
			assertTrue(item.getDouble(CriticalHitService.CRITICAL_CHANCE_ATTRIBUTE) <= 10.0);
		}
		if (ItemAffixState.has(item,
				WeaponArmorInteractionService.ARMOR_PENETRATION_ATTRIBUTE)) {
			assertTrue(item.getDouble(
					WeaponArmorInteractionService.ARMOR_PENETRATION_ATTRIBUTE) >= 0.10);
			assertTrue(item.getDouble(
					WeaponArmorInteractionService.ARMOR_PENETRATION_ATTRIBUTE) <= 0.25);
		}
	}

	@Test
	public void adminLegendaryAutomaticallyGetsAffixes() {
		final Item item = sword();
		new ItemRarityService(new Random(31L)).initialize(item,
				ItemCreationContext.builder(ItemCreationContext.Source.ADMIN)
						.withForcedRarity(ItemRarity.LEGENDARY)
						.randomizeModifiers(false).withAffixSeed(123L).build());

		assertSame(ItemRarity.LEGENDARY, item.getRarity());
		assertEquals(4, ItemAffixState.getValues(item).size());
	}

	@Test
	public void rareSwordDropGetsExactlyOneAffix() {
		final Item item = sword();
		new ItemRarityService(new Random(7L)).initialize(item,
				drop(ItemRarity.RARE));

		assertEquals(1, ItemAffixState.getValues(item).size());
	}

	@Test
	public void commonDropGetsNoAffixes() {
		final Item item = sword();
		new ItemRarityService(new Random(7L)).initialize(item,
				drop(ItemRarity.COMMON));

		assertFalse(ItemAffixState.hasAny(item));
	}

	@Test
	public void forcedAdminRareGetsExactlyOneAffixByDefault() {
		final Item item = sword();
		new ItemRarityService(new Random(7L)).initialize(item,
				ItemCreationContext.builder(ItemCreationContext.Source.ADMIN)
						.withForcedRarity(ItemRarity.RARE)
						.randomizeModifiers(false).build());

		assertEquals(1, ItemAffixState.getValues(item).size());
	}

	@Test
	public void forcedAdminEpicGetsExactlyTwoAffixesByDefault() {
		final Item item = sword();
		new ItemRarityService(new Random(9L)).initialize(item,
				ItemCreationContext.builder(ItemCreationContext.Source.ADMIN)
						.withForcedRarity(ItemRarity.EPIC)
						.randomizeModifiers(false).build());

		assertEquals(2, ItemAffixState.getValues(item).size());
	}

	@Test
	public void adminEpicCanExplicitlyDisableAffixes() {
		final Item item = sword();
		new ItemRarityService(new Random(9L)).initialize(item,
				ItemCreationContext.builder(ItemCreationContext.Source.ADMIN)
						.withForcedRarity(ItemRarity.EPIC)
						.generateAffixes(false)
						.randomizeModifiers(false).build());

		assertFalse(ItemAffixState.hasAny(item));
	}

	@Test
	public void intrinsicLifestealLeavesAllLegendaryRegularAffixSlotsAvailable() {
		final Item item = sword();
		item.put(WeaponAffixService.LIFESTEAL_ATTRIBUTE, 0.30);

		new ItemRarityService(new Random(5L)).initialize(item,
				drop(ItemRarity.LEGENDARY));

		assertTrue(item.getRarityModifier(WeaponAffixService.LIFESTEAL_ATTRIBUTE) == null);
		assertEquals(0.30, item.getDouble(
				WeaponAffixService.LIFESTEAL_ATTRIBUTE), 0.0);
		assertFalse(ItemAffixState.has(item,
				WeaponAffixService.LIFESTEAL_ATTRIBUTE));
		assertEquals(4, ItemAffixState.getValues(item).size());
	}

	@Test
	public void intrinsicLifestealDoesNotFillTheOnlyRareAffixSlot() {
		final Item item = sword();
		item.put(WeaponAffixService.LIFESTEAL_ATTRIBUTE, 0.10);

		new ItemRarityService(new Random(5L)).initialize(item,
				drop(ItemRarity.RARE));

		assertEquals(1, ItemAffixState.getValues(item).size());
		assertFalse(ItemAffixState.has(item,
				WeaponAffixService.LIFESTEAL_ATTRIBUTE));
		assertEquals(0.10, item.getDouble(
				WeaponAffixService.LIFESTEAL_ATTRIBUTE), 0.0);
	}

	@Test
	public void intrinsicLifestealLeavesBothRandomEpicAffixSlots() {
		final Item item = sword();
		item.put(WeaponAffixService.LIFESTEAL_ATTRIBUTE, 0.10);

		new ItemRarityService(new Random(5L)).initialize(item,
				drop(ItemRarity.EPIC));

		assertEquals(2, ItemAffixState.getValues(item).size());
		assertFalse(ItemAffixState.has(item,
				WeaponAffixService.LIFESTEAL_ATTRIBUTE));
	}

	@Test
	public void commonRetainsPositiveIntrinsicLifesteal() {
		final Item item = sword();
		item.put(WeaponAffixService.LIFESTEAL_ATTRIBUTE, 0.10);

		new ItemRarityService(new Random(5L)).initialize(item,
				drop(ItemRarity.COMMON));

		assertEquals(0.10, item.getDouble(WeaponAffixService.LIFESTEAL_ATTRIBUTE), 0.0);
		assertFalse(ItemAffixState.hasAny(item));
	}

	@Test
	public void negativeLifestealRemainsAnIntrinsicDrawback() {
		final Item item = sword();
		item.put(WeaponAffixService.LIFESTEAL_ATTRIBUTE, -0.10);

		new ItemRarityService(new Random(5L)).initialize(item,
				drop(ItemRarity.COMMON));

		assertEquals(-0.10, item.getDouble(
				WeaponAffixService.LIFESTEAL_ATTRIBUTE), 0.0);
		assertFalse(ItemAffixState.hasAny(item));
	}

	@Test
	public void commonAccessoryKeepsItsIntrinsicLifesteal() {
		final Item item = equipment("ring", "finger");
		item.put(WeaponAffixService.LIFESTEAL_ATTRIBUTE, 0.01);

		new ItemRarityService(new Random(5L)).initialize(item,
				drop(ItemRarity.COMMON));

		assertEquals(0.01, item.getDouble(
				WeaponAffixService.LIFESTEAL_ATTRIBUTE), 0.0);
		assertFalse(ItemAffixState.hasAny(item));
	}

	private ItemCreationContext drop(final ItemRarity rarity) {
		return ItemCreationContext.builder(ItemCreationContext.Source.DROP)
				.withForcedRarity(rarity)
				.randomizeModifiers(false).build();
	}

	private Item sword() {
		return equipment("sword", "rhand");
	}

	private Item equipment(final String itemClass, final String slot) {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "30");
		attributes.put("rate", "5");
		final Item item = new Item("affix drop item", itemClass, "test",
				attributes);
		item.setEquipableSlots(Arrays.asList(slot, "bag"));
		item.configureRarity(Boolean.TRUE, ItemRarityProfile.DEFAULT_ID, 1000);
		return item;
	}
}
