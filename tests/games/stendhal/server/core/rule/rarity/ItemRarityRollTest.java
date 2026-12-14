/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.server.core.rule.rarity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.ItemRarity;
import games.stendhal.common.constants.ItemTooltip;
import games.stendhal.server.entity.item.Glyph;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.ItemTooltipService;
import games.stendhal.server.entity.item.Weapon;
import utilities.RPClass.ItemTestHelper;

public class ItemRarityRollTest {
	private static final double EPSILON = 0.0000001;

	@BeforeClass
	public static void setUpBeforeClass() {
		ItemTestHelper.generateRPClasses();
	}

	@Test
	public void randomRarityModifierAndFloatingResultUseTwoDecimalPrecision() {
		final Item item = combatItem();
		item.put("lifesteal", 0.10);
		final ItemRarityService service =
				new ItemRarityService(new FixedDoubleRandom(1.0 / 3.0));

		service.initialize(item, ItemCreationContext
				.builder(ItemCreationContext.Source.DEFAULT)
				.withRarity(ItemRarity.RARE).build());

		assertEquals(1.07, item.getRarityModifier("atk").doubleValue(), 0.0);
		assertEquals(1.07, item.getRarityModifier("def").doubleValue(), 0.0);
		assertEquals(1.07, item.getRarityModifier("rate").doubleValue(), 0.0);
		assertFalse(item.getRarityModifiers().containsKey("lifesteal"));
		assertEquals(0.10, item.getDouble("lifesteal"), 0.0);
		assertFalse(ItemAffixState.has(item, "lifesteal"));
	}

	@Test
	public void fixedModifierIsRoundedBeforeItIsAppliedAndPersisted() {
		final Item item = combatItem();
		item.put("lifesteal", 0.10);
		final ItemRarityModifiers modifiers = ItemRarityModifiers.builder()
				.statMultiplier(1.2695127077879125).build();

		new ItemRarityService(new Random(1L)).initialize(item,
				ItemCreationContext.builder(ItemCreationContext.Source.ADMIN)
						.withRarity(ItemRarity.RARE)
						.withModifiers(modifiers).build());

		assertEquals(127, item.getInt("atk"));
		assertEquals(1.27, item.getRarityModifier("atk").doubleValue(), 0.0);
		assertFalse(item.getRarityModifiers().containsKey("lifesteal"));
		assertEquals(0.10, item.getDouble("lifesteal"), 0.0);
	}

	@Test
	public void commonPreservesPositiveIntrinsicLifesteal() {
		final Item item = combatItem();
		final double intrinsic = 0.12512031523088826;
		item.put("lifesteal", intrinsic);

		new ItemRarityService(new Random(1L)).initialize(item,
				ItemCreationContext.builder(ItemCreationContext.Source.ADMIN)
						.withRarity(ItemRarity.COMMON).build());

		assertEquals(intrinsic, item.getDouble("lifesteal"), 0.0);
		assertFalse(item.getRarityModifiers().containsKey("lifesteal"));
	}

	@Test
	public void oneRarityRollScalesAttackAndBothRangeEndpoints() {
		final Map<String, String> attributes = new HashMap<>();
		attributes.put("atk", "100");
		attributes.put("rate", "5");
		final Weapon weapon = new Weapon("test axe", "axe", "test", attributes);
		weapon.setEquipableSlots(Arrays.asList("rhand", "bag"));
		weapon.configureRarity(null, "default", 1000);
		final FixedDoubleRandom random = new FixedDoubleRandom(0.5);

		new ItemRarityService(random).initialize(weapon,
				ItemCreationContext.builder(ItemCreationContext.Source.DEFAULT)
						.withRarity(ItemRarity.RARE).build());

		assertEquals(92, weapon.getInt("damage_min"));
		assertEquals(124, weapon.getInt("damage_max"));
		final double attackMultiplier = weapon.getRarityModifier("atk").doubleValue();
		assertEquals(1.08, attackMultiplier, EPSILON);
		assertEquals(attackMultiplier,
				weapon.getRarityModifier("damage_min").doubleValue(), EPSILON);
		assertEquals(attackMultiplier,
				weapon.getRarityModifier("damage_max").doubleValue(), EPSILON);
		// One rounded roll for the complete damage group and one for attack speed.
		assertEquals(2, random.calls);
	}

	@Test
	public void roundsFiniteRollsHalfUpToTwoDecimalPlaces() {
		assertEquals(1.27, ItemRollPrecision.round(1.2695127077879125), 0.0);
		assertEquals(0.13, ItemRollPrecision.round(0.12512031523088826), 0.0);
		assertEquals(1.21, ItemRollPrecision.round(1.2053918188589878), 0.0);
		assertEquals(-1.24, ItemRollPrecision.round(-1.235), 0.0);
	}

	@Test
	public void positiveMultiplierKeepsMinimumRepresentablePrecision() {
		assertEquals(0.01, ItemRollPrecision.roundPositive(0.004), 0.0);
		assertEquals(1.27, ItemRollPrecision.roundPositive(1.2695), 0.0);
	}

	private Item combatItem() {
		return combatItem("default");
	}

	private Item combatItem(final String profile) {
		final Map<String, String> attributes = new HashMap<>();
		attributes.put("atk", "100");
		attributes.put("def", "50");
		attributes.put("rate", "10");
		final Item item = new Item("roll precision sword", "sword", "test", attributes);
		item.setEquipableSlots(Arrays.asList("rhand", "bag"));
		item.configureRarity(null, profile, 1000);
		return item;
	}

	private static final class FixedDoubleRandom extends Random {
		private static final long serialVersionUID = 1L;
		private final double value;
		private int calls;

		private FixedDoubleRandom(final double value) {
			this.value = value;
		}

		@Override
		public double nextDouble() {
			calls++;
			return value;
		}
	}

	@Test
	public void keepsBestTierFromTwoIndependentRolls() {
		final SequenceRandom random = new SequenceRandom(0.10, 0.95);
		final Item item = combatItem("default");

		new ItemRarityService(random).initialize(item,
				ItemCreationContext.builder(ItemCreationContext.Source.DEFAULT)
						.withRarityRolls(2)
						.randomizeModifiers(false)
						.build());

		assertSame(ItemRarity.EPIC, item.getRarity());
		assertEquals(2, random.calls);
	}

	@Test
	public void bonusRollsRespectItemSpecificRarityProfile() {
		final SequenceRandom random = new SequenceRandom(0.05, 0.50);
		final ItemRarityService service = new ItemRarityService(random);
		service.registerProfile(ItemRarityProfile.builder("elite-test")
				.tier(ItemRarity.COMMON, 10, 1.00, 1.00, 1.00)
				.tier(ItemRarity.RARE, 10, 1.05, 1.10, 1.20)
				.tier(ItemRarity.EPIC, 10, 1.10, 1.20, 1.50)
				.tier(ItemRarity.LEGENDARY, 70, 1.20, 1.35, 2.00)
				.build());
		final Item item = combatItem("elite-test");

		service.initialize(item,
				ItemCreationContext.builder(ItemCreationContext.Source.DROP)
						.withRarityRolls(2)
						.randomizeModifiers(false)
						.generateAffixes(false)
						.build());

		assertSame(ItemRarity.LEGENDARY, item.getRarity());
		assertEquals("elite-test", item.get(Item.RARITY_PROFILE));
		assertEquals(2, random.calls);
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsNonPositiveRarityRollCount() {
		ItemCreationContext.builder(ItemCreationContext.Source.DROP)
				.withRarityRolls(0);
	}

	private static final class SequenceRandom extends Random {
		private static final long serialVersionUID = 1L;
		private final double[] values;
		private int index;
		private int calls;

		private SequenceRandom(final double... values) {
			this.values = values;
		}

		@Override
		public double nextDouble() {
			calls++;
			if (index >= values.length) {
				throw new AssertionError("Unexpected extra random roll");
			}
			return values[index++];
		}
	}

	@Test
	public void glyphNeverReceivesRarityOrAffixesEvenWhenForced() {
		final Map<String, String> attributes = new HashMap<>();
		attributes.put("critical_chance", "15.0");
		final Glyph glyph = new Glyph("glif testowy", "glyph", "glyph_test",
				attributes);
		glyph.setEquipableSlots(Arrays.asList("bag", "control_rune"));
		glyph.configureRarity(Boolean.TRUE, ItemRarityProfile.DEFAULT_ID, 10000);

		forceLegendary(new ItemRarityService(new Random(7L)), glyph);

		assertNull(glyph.getRarity());
		assertFalse(ItemAffixState.hasAny(glyph));
		assertEquals(15.0, glyph.getDouble("critical_chance"), 0.0);
	}

	@Test
	public void missileClassCannotEnterRarityOrAffixSystemsEvenWhenForced() {
		final Weapon missile = missile();
		missile.configureRarity(Boolean.TRUE, ItemRarityProfile.DEFAULT_ID, 1000);
		final ItemRarityService service = new ItemRarityService(new Random(7L));

		assertFalse(service.isEligible(missile));
		forceLegendary(service, missile);

		assertNull(missile.getRarity());
		assertEquals(20, missile.getInt("atk"));
		assertTrue(missile.getRarityModifiers().isEmpty());
		assertFalse(ItemAffixState.hasAny(missile));
		assertNull(ItemAffixState.getSeed(missile));
		assertFalse(missile.has("damage_min"));
		assertFalse(missile.has("damage_max"));
	}

	@Test
	public void missileClassIsNotPublishedAsWeaponByStructuredTooltip() {
		final Weapon missile = missile();
		ItemTooltipService.update(missile);

		assertEquals(ItemTooltip.CATEGORY_OTHER,
				missile.getMap(ItemTooltip.ATTRIBUTE).get(ItemTooltip.CATEGORY));
	}

	@Test
	public void missileClassHasNoLegendarySignatureEligibility() {
		final Weapon missile = missile();
		missile.setRarity(ItemRarity.LEGENDARY);

		assertTrue(LegendaryItemAffixRegistry.getInstance()
				.getEligible(missile).isEmpty());
	}

	private static void forceLegendary(final ItemRarityService service, final Item item) {
		service.initialize(item, ItemCreationContext.builder(ItemCreationContext.Source.ADMIN)
				.withForcedRarity(ItemRarity.LEGENDARY)
				.withAffixSeed(12345L)
				.build());
	}

	private Weapon missile() {
		final Map<String, String> attributes = new HashMap<>();
		attributes.put("atk", "20");
		attributes.put("rate", "5");
		attributes.put("range", "4");
		final Weapon missile = new Weapon("test missile", "missile", "test",
				attributes);
		missile.setEquipableSlots(Arrays.asList("rhand", "lhand", "bag"));
		return missile;
	}
}
