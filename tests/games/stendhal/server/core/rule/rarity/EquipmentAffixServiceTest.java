/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.server.core.rule.rarity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.core.rule.damage.CriticalHitService;
import games.stendhal.server.core.rule.damage.EquipmentStatusResistanceService;
import games.stendhal.server.core.rule.damage.WeaponAffixCombatService;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StatusResistantItem;
import games.stendhal.server.entity.status.StatusType;
import utilities.RPClass.ItemTestHelper;

public class EquipmentAffixServiceTest {
	@BeforeClass
	public static void setUpBeforeClass() {
		ItemTestHelper.generateRPClasses();
	}

	@Test
	public void flatDefenseIsEquipmentOnlyAndMaterializesFinalDefense() {
		final Item armour = item("armor", 100);
		final Item sword = item("sword", 100);

		assertTrue(EquipmentAffixService.applyFlatDefense(armour,
				new Random(7L)));
		assertTrue(armour.getInt(EquipmentAffixService.FLAT_DEFENSE_BONUS_ATTRIBUTE)
				>= 5);
		assertTrue(armour.getInt(EquipmentAffixService.FLAT_DEFENSE_BONUS_ATTRIBUTE)
				<= 15);
		assertTrue(armour.getInt("def") > 100);
		assertFalse(EquipmentAffixService.applyFlatDefense(sword,
				new Random(7L)));
	}

	@Test
	public void accessoryFlatAttackAndDefenseUseSmallExactRolls() {
		final Item ring = item("ring", 0);

		assertTrue(EquipmentAffixService.applyFlatAttack(ring,
				new Random(11L)));
		assertTrue(ring.getInt(EquipmentAffixService.FLAT_ATTACK_BONUS_ATTRIBUTE)
				>= 1);
		assertTrue(ring.getInt(EquipmentAffixService.FLAT_ATTACK_BONUS_ATTRIBUTE)
				<= 2);
		assertTrue(ring.getInt("atk") >= 1 && ring.getInt("atk") <= 2);

		assertTrue(EquipmentAffixService.applyFlatDefense(ring,
				new Random(13L)));
		assertTrue(ring.getInt(EquipmentAffixService.FLAT_DEFENSE_BONUS_ATTRIBUTE)
				>= 1);
		assertTrue(ring.getInt(EquipmentAffixService.FLAT_DEFENSE_BONUS_ATTRIBUTE)
				<= 3);
		assertTrue(ring.getInt("def") >= 1 && ring.getInt("def") <= 3);
	}

	@Test
	public void accessoryOffensivePercentageRollsStayInsideConfiguredRanges() {
		final Item accuracy = item("necklace", 0);
		final Item criticalChance = item("ring", 0);
		final Item criticalDamage = item("ring", 0);

		assertTrue(EquipmentAffixService.applyAccessoryAccuracy(accuracy,
				new Random(17L)));
		assertBetween(accuracy.getDouble(WeaponAffixService.ACCURACY_ATTRIBUTE),
				2.0, 7.0);

		assertTrue(EquipmentAffixService.applyAccessoryCriticalChance(
				criticalChance, new Random(19L)));
		assertBetween(criticalChance.getDouble(
				CriticalHitService.CRITICAL_CHANCE_ATTRIBUTE), 2.0, 4.0);

		assertTrue(EquipmentAffixService.applyAccessoryCriticalDamage(
				criticalDamage, new Random(23L)));
		assertBetween(criticalDamage.getDouble(
				CriticalHitService.CRITICAL_DAMAGE_BONUS_ATTRIBUTE), 0.04, 0.10);
	}

	@Test
	public void allCombatStatusResistanceRollsUseFiveToTwelvePercent() {
		final StatusType[] statuses = {
				StatusType.POISONED, StatusType.BLEEDING, StatusType.SHOCKED,
				StatusType.CONFUSED, StatusType.STUNNED };
		for (int i = 0; i < statuses.length; i++) {
			final Item item = item("helmet", 20);
			final StatusType status = statuses[i];
			assertTrue(EquipmentAffixService.applyStatusResistance(item, status,
					new Random(31L + i)));
			final String attribute = EquipmentStatusResistanceService
					.getResistanceAttribute(status);
			assertBetween(item.getDouble(attribute), 0.05, 0.12);
		}
		assertFalse(EquipmentAffixService.applyStatusResistance(item("helmet", 20), StatusType.HEAVY, new Random(1)));
	}

	@Test
	public void intrinsicAccessoryAttributePreventsEquivalentRolledAffix() {
		final Item ring = item("ring", 0);
		ring.put(WeaponAffixService.ACCURACY_ATTRIBUTE, 12.0);

		assertFalse(EquipmentAffixService.isAccessoryAccuracyEligible(ring));
		assertFalse(EquipmentAffixService.applyAccessoryAccuracy(ring,
				new Random(37L)));
	}

	@Test
	public void intrinsicStatusResistantItemPreventsEquivalentRolledResistance() {
		final StatusResistantItem ring = new StatusResistantItem(
				"intrinsic resistance ring", "ring", "test", null);
		final Map<StatusType, Double> resistances =
				new EnumMap<StatusType, Double>(StatusType.class);
		resistances.put(StatusType.POISONED, Double.valueOf(0.40));
		ring.initializeStatusResistancesList(resistances);

		assertFalse(EquipmentAffixService.isStatusResistanceEligible(
				ring, StatusType.POISONED));
		assertTrue(EquipmentAffixService.isStatusResistanceEligible(
				ring, StatusType.BLEEDING));
	}

	@Test
	public void configuredEquipmentRangesIncludeBothRequestedEndpoints() {
		for (final boolean maximum : new boolean[] {false, true}) {
			final Random random = new Random(0L) {
				@Override public int nextInt(final int bound) {
					return maximum ? bound - 1 : 0;
				}
			};
			final Item accuracy = item("ring", 0);
			assertTrue(EquipmentAffixService.applyAccessoryAccuracy(accuracy, random));
			assertEquals(maximum ? 7.0 : 2.0,
					accuracy.getDouble(WeaponAffixService.ACCURACY_ATTRIBUTE), 0.0);
			final Item criticalDamage = item("necklace", 0);
			assertTrue(EquipmentAffixService.applyAccessoryCriticalDamage(criticalDamage, random));
			assertEquals(maximum ? 0.10 : 0.04,
					criticalDamage.getDouble(CriticalHitService.CRITICAL_DAMAGE_BONUS_ATTRIBUTE), 0.0);
			final Item resistance = item("helmet", 20);
			assertTrue(EquipmentAffixService.applyStatusResistance(resistance, StatusType.STUNNED, random));
			assertEquals(maximum ? 0.12 : 0.05, resistance.getDouble(
					EquipmentStatusResistanceService.getResistanceAttribute(StatusType.STUNNED)), 0.0);
			final Item reflection = item("shield", 20);
			assertTrue(EquipmentAffixService.applySpikedPlating(reflection, random));
			assertEquals(maximum ? 0.30 : 0.20,
					reflection.getDouble(EquipmentAffixService.SPIKED_PLATING_ATTRIBUTE), 0.0);
		}
	}

	private Item item(final String itemClass, final int defense) {
		final Map<String, String> attributes = new HashMap<String, String>();
		if (defense > 0) {
			attributes.put("def", Integer.toString(defense));
		}
		return new Item("equipment affix test", itemClass, "test", attributes);
	}

	private void assertBetween(final double value, final double minimum,
			final double maximum) {
		assertTrue("Expected " + value + " >= " + minimum, value >= minimum);
		assertTrue("Expected " + value + " <= " + maximum, value <= maximum);
	}

	@Test
	public void flatDefenseRemainsLegacyButIsNoLongerInRandomRegistry() {
		assertNull(ItemAffixRegistry.getInstance().get(
				EquipmentAffixService.FLAT_DEFENSE_BONUS_ATTRIBUTE));
		assertNotNull(ItemAffixRegistry.getInstance().get(
				EquipmentAffixService.SPIKED_PLATING_ATTRIBUTE));
		assertNotNull(ItemAffixRegistry.getInstance().get(
				EquipmentAffixService.HUNTER_MARK_ATTRIBUTE));
		assertNotNull(ItemAffixRegistry.getInstance().get(
				EquipmentAffixService.GIANT_SLAYER_ATTRIBUTE));
	}

	@Test
	public void spikedPlatingRollsTwentyToThirtyPercentOnlyOnBodyArmorAndShields() {
		final Item armour = item("armor", 100);
		final Item shield = item("shield", 100);
		final Item helmet = item("helmet", 100);

		assertTrue(EquipmentAffixService.applySpikedPlating(armour,
				new Random(7L)));
		assertTrue(EquipmentAffixService.applySpikedPlating(shield,
				new Random(11L)));
		assertBetween(armour.getDouble(EquipmentAffixService.SPIKED_PLATING_ATTRIBUTE),
				0.20, 0.30);
		assertBetween(shield.getDouble(EquipmentAffixService.SPIKED_PLATING_ATTRIBUTE),
				0.20, 0.30);
		assertFalse(EquipmentAffixService.applySpikedPlating(helmet,
				new Random(13L)));
	}

	@Test
	public void hunterMarkAndGiantSlayerAreArmorAffixesNotJewelleryAffixes() {
		final Item helmet = item("helmet", 20);
		final Item ring = item("ring", 0);

		assertTrue(EquipmentAffixService.applyHunterMark(helmet,
				new Random(17L)));
		assertTrue(helmet.has(EquipmentAffixService.HUNTER_MARK_ATTRIBUTE));
		assertFalse(EquipmentAffixService.applyHunterMark(ring,
				new Random(19L)));

		final Item boots = item("boots", 20);
		assertTrue(EquipmentAffixService.applyGiantSlayer(boots,
				new Random(23L)));
		assertTrue(boots.has(EquipmentAffixService.GIANT_SLAYER_ATTRIBUTE));
		assertFalse(EquipmentAffixService.applyGiantSlayer(ring,
				new Random(29L)));
	}

	@Test
	public void bastionStoresExactBonusAndMaterializesDefense() {
		final Item armor = item("armor", "def", 100);

		assertTrue(LegendaryEquipmentAffixService.applyBastion(
				armor, new Random(7L)));

		final int bonus = armor.getInt(
				LegendaryEquipmentAffixService.BASTION_BONUS_ATTRIBUTE);
		assertTrue(bonus >= 20 && bonus <= 30);
		assertEquals(100 + bonus, armor.getInt("def"));
	}

	@Test
	public void bastionCannotBeAppliedTwice() {
		final Item armor = item("armor", "def", 100);
		assertTrue(LegendaryEquipmentAffixService.applyBastion(
				armor, new Random(1L)));
		assertFalse(LegendaryEquipmentAffixService.applyBastion(
				armor, new Random(2L)));
	}

	@Test
	public void relicPowerStoresExactBonusAndMaterializesAttack() {
		final Item ring = item("ring", "atk", 3);

		assertTrue(LegendaryEquipmentAffixService.applyRelicPower(
				ring, new Random(11L)));

		final int bonus = ring.getInt(
				LegendaryEquipmentAffixService.RELIC_POWER_ATTRIBUTE);
		assertTrue(bonus >= 4 && bonus <= 7);
		assertEquals(3 + bonus, ring.getInt("atk"));
	}

	@Test
	public void armourLegendaryMarkersMaterializeWithoutChangingBaseStats() {
		final Item ironWill = item("armor", "def", 50);
		final Item unyielding = item("helmet", "def", 20);

		assertTrue(LegendaryEquipmentAffixService.applyIronWill(
				ironWill, new Random(1L)));
		assertTrue(ironWill.has(LegendaryEquipmentAffixService.IRON_WILL_ATTRIBUTE));
		assertEquals(50, ironWill.getInt("def"));

		assertTrue(LegendaryEquipmentAffixService.applyUnyieldingProtection(
				unyielding, new Random(2L)));
		assertTrue(unyielding.has(
				LegendaryEquipmentAffixService.UNYIELDING_PROTECTION_ATTRIBUTE));
		assertEquals(20, unyielding.getInt("def"));
	}

	@Test
	public void accessoryLegendaryMarkersMaterializeWithoutChangingBaseStats() {
		final Item heroEye = item("ring", "atk", 3);
		final Item guardianSeal = item("necklace", "def", 2);

		assertTrue(LegendaryEquipmentAffixService.applyHeroEye(
				heroEye, new Random(3L)));
		assertTrue(heroEye.has(LegendaryEquipmentAffixService.HERO_EYE_ATTRIBUTE));
		assertEquals(3, heroEye.getInt("atk"));

		assertTrue(LegendaryEquipmentAffixService.applyGuardianSeal(
				guardianSeal, new Random(4L)));
		assertTrue(guardianSeal.has(
				LegendaryEquipmentAffixService.GUARDIAN_SEAL_ATTRIBUTE));
		assertEquals(2, guardianSeal.getInt("def"));
	}

	@Test
	public void legendaryEquipmentSignaturesRespectItemFamilies() {
		final Item ring = item("ring", "def", 5);
		final Item armor = item("armor", "atk", 5);
		assertFalse(LegendaryEquipmentAffixService.isBastionEligible(ring));
		assertFalse(LegendaryEquipmentAffixService.isIronWillEligible(ring));
		assertFalse(LegendaryEquipmentAffixService.isUnyieldingProtectionEligible(ring));
		assertFalse(LegendaryEquipmentAffixService.isRelicPowerEligible(armor));
		assertFalse(LegendaryEquipmentAffixService.isHeroEyeEligible(armor));
		assertFalse(LegendaryEquipmentAffixService.isGuardianSealEligible(armor));
	}

	private Item item(final String itemClass, final String attribute,
			final int value) {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put(attribute, Integer.toString(value));
		return new Item("legendary equipment test", itemClass, "test", attributes);
	}

	@Test
	public void mercilessReachAddsExactlyOneTileToWhipRange() {
		final Item whip = weapon("whip", 1);

		assertTrue(LegendaryWeaponAffixService.applyMercilessReach(
				whip, new Random(1L)));

		assertEquals(2, whip.getRange());
		assertTrue(whip.has(
				WeaponAffixCombatService.LEGENDARY_MERCILESS_REACH_ATTRIBUTE));
	}

	@Test
	public void mercilessReachCannotBeAppliedTwice() {
		final Item whip = weapon("whip", 1);
		assertTrue(LegendaryWeaponAffixService.applyMercilessReach(
				whip, new Random(1L)));
		assertFalse(LegendaryWeaponAffixService.applyMercilessReach(
				whip, new Random(2L)));
		assertEquals(2, whip.getRange());
	}

	@Test
	public void mercilessReachRejectsNonWhips() {
		final Item sword = weapon("sword", 1);

		assertFalse(LegendaryWeaponAffixService.applyMercilessReach(
				sword, new Random(1L)));
		assertEquals(1, sword.getRange());
		assertFalse(sword.has(
				WeaponAffixCombatService.LEGENDARY_MERCILESS_REACH_ATTRIBUTE));
	}

	private Item weapon(final String itemClass, final int range) {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "20");
		attributes.put("rate", "5");
		attributes.put("range", Integer.toString(range));
		return new Item("legendary reach test", itemClass, "test", attributes);
	}
}
