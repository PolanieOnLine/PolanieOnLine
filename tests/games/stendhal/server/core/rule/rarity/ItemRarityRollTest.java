/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.server.core.rule.rarity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.entity.item.Item;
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
		final Map<String, String> attributes = new HashMap<>();
		attributes.put("atk", "100");
		attributes.put("def", "50");
		attributes.put("rate", "10");
		final Item item = new Item("roll precision sword", "sword", "test", attributes);
		item.setEquipableSlots(Arrays.asList("rhand", "bag"));
		item.configureRarity(null, "default", 1000);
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
}
