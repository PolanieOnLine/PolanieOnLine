/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.server.core.rule.damage;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.core.rule.rarity.LegendaryEquipmentAffixService;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.Weapon;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.status.StatusType;
import marauroa.common.game.Definition;
import marauroa.common.game.Definition.DefinitionClass;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class CombatStatsServiceTest {
	private Player player;
	private void setUpStats() {
		player = PlayerTestHelper.createPlayer("combat stats");
		player.setBaseHP(1000);
		player.setHP(1000);
	}
	@Test public void snapshotContainsEffectiveValuesAndCapsWithoutChangingCombat() {
		setUpStats();
		Item ring = equip("finger", "ring", "resist_bleeding", 0.35);
		ring.put("critical_chance", 80.0);
		player.updateItemAtkDef();
		assertTrue(player.hasMap("combat_stats"));
		assertNumber("resist_bleeding", 35);
		assertNumber("resist_bleeding.limit", 60);
		assertNumber("critical_chance", 50);
		assertNumber("critical_chance.limit", 50);
		assertEquals(0.35, EquipmentStatusResistanceService.getResistance(player,
				StatusType.BLEEDING), 0.000001);
	}
	@Test public void gearRemovalRefreshesInsteadOfLeavingOldBonuses() {
		setUpStats();
		equip("finger", "ring", "resist_bleeding", 0.35);
		player.updateItemAtkDef();
		assertNumber("resist_bleeding", 35);
		player.getSlot("finger").clear();
		player.updateItemAtkDef();
		assertNumber("resist_bleeding", 0);
		assertNumber("critical_chance", 10);
	}
	@Test public void resistanceCapReflectsIntrinsicResistanceToo() {
		setUpStats();
		player.put("resist_bleeding", 0.4);
		equip("finger", "ring", "resist_bleeding", 0.9);
		player.updateItemAtkDef();
		assertNumber("resist_bleeding", 76);
		assertNumber("resist_bleeding.limit", 76);
	}
	@Test public void legendaryResistanceIsIncludedButDoesNotBypassCurrentCap() {
		setUpStats();
		Item ring = equip("finger", "ring", "resist_bleeding", 0.5);
		ring.put(LegendaryEquipmentAffixService.GUARDIAN_SEAL_ATTRIBUTE, 1);
		equip("fingerb", "ring", "resist_bleeding", 0.5);
		player.updateItemAtkDef();
		assertNumber("resist_bleeding", 60);
		assertNumber("resist_bleeding.limit", 60);
	}
	@Test public void unchangedSnapshotsAreNotRepublishedAndConditionalParryRefreshes() {
		setUpStats();
		Item armor = equip("armor", "armor", LegendaryEquipmentAffixService.UNYIELDING_PROTECTION_ATTRIBUTE, 1.0);
		armor.put("def", 10);
		player.updateItemAtkDef();
		assertNumber("parry_chance", 0);
		assertFalse(CombatStatsService.update(player));
		player.setHP(200);
		assertTrue(CombatStatsService.update(player));
		assertNumber("parry_chance", 10);
		assertNumber("parry_chance.limit", 15);
		assertFalse(CombatStatsService.update(player));
	}
	@Test public void snapshotIsPrivateAndNeverSavedAsCharacterState() {
		setUpStats();
		Definition definition = player.getRPClass().getDefinition(DefinitionClass.ATTRIBUTE, "combat_stats");
		assertTrue(definition.isPrivate());
		assertFalse(definition.isVisible());
		assertFalse(definition.isStorable());
	}
	@Test public void retiredSlowResistanceIsNotPublishedAndOldSnapshotKeysAreRemovedOnce() {
		setUpStats();
		player.updateItemAtkDef();
		assertFalse(player.getMap("combat_stats").containsKey("resist_heavy"));
		assertFalse(player.getMap("combat_stats").containsKey("resist_heavy.limit"));
		player.put("combat_stats", "resist_heavy", "0");
		player.put("combat_stats", "resist_heavy.limit", "60");
		assertTrue(CombatStatsService.update(player));
		assertFalse(player.getMap("combat_stats").containsKey("resist_heavy"));
		assertFalse(player.getMap("combat_stats").containsKey("resist_heavy.limit"));
		assertNumber("resist_bleeding", 0);
		assertFalse("Do not republish unchanged snapshots every turn", CombatStatsService.update(player));
	}
	private Item equip(String slot, String itemClass, String attribute, double value) {
		Item item = new Item("stats " + slot, itemClass, "test", null);
		item.put(attribute, value);
		player.getSlot(slot).add(item);
		return item;
	}
	private void assertNumber(String key, double expected) {
		assertTrue("Missing stats map", player.hasMap("combat_stats"));
		assertEquals(key, expected, Double.parseDouble(player.get("combat_stats", key)), 0.000001);
	}

	@BeforeClass
	public static void setUpBeforeClass() {
		ItemTestHelper.generateRPClasses();
	}

	@Test
	public void fractionalCriticalChanceHasExactBasisPointBoundary() {
		assertTrue(CriticalHitService.isCriticalSuccessfulBasisPoints(13.5, 1350));
		assertFalse(CriticalHitService.isCriticalSuccessfulBasisPoints(13.5, 1351));
	}

	@Test
	public void baseChanceIsExactlyTenPercent() {
		final Player player = player();
		assertEquals(10.0, CriticalHitService.getCriticalChance(player), 0.0);
		assertEquals(10.0, CriticalHitService.getCriticalChance(null), 0.0);
	}

	@Test
	public void weaponCriticalChanceAddsPercentagePoints() {
		final Player player = player();
		final Weapon weapon = weapon(7.0);
		assertTrue(player.equip("rhand", weapon));

		assertEquals(17.0, CriticalHitService.getCriticalChance(player), 0.0);
	}

	@Test
	public void falconEyeAddsTenPointsOnlyWhenDistanceGateIsActive() {
		final Player player = player();
		final Weapon weapon = weapon("ranged", 0.0);
		weapon.put(WeaponAffixCombatService.LEGENDARY_FALCON_EYE_ATTRIBUTE, 1.0);
		assertTrue(player.equip("rhand", weapon));

		assertEquals(10.0,
				CriticalHitService.getCriticalChance(player, false), 0.0);
		assertEquals(20.0,
				CriticalHitService.getCriticalChance(player, true), 0.0);
	}

	@Test
	public void heroEyeAddsEightCriticalPercentagePoints() {
		final Player player = player();
		final Item ring = accessory("hero eye ring", "ring");
		ring.put(LegendaryEquipmentAffixService.HERO_EYE_ATTRIBUTE, 1.0);
		assertTrue(player.equip("finger", ring));

		assertEquals(18.0, CriticalHitService.getCriticalChance(player), 0.0);
	}

	@Test
	public void weaponAndGlyphBonusesAreAdditive() {
		final Player player = player();
		assertTrue(player.equip("rhand", weapon(7.0)));
		final Item glyph = new Item("critical glyph", "glyph", "test", null);
		glyph.put(CriticalHitService.CRITICAL_CHANCE_ATTRIBUTE, 15.0);
		assertTrue(player.equip("offensive_rune", glyph));

		assertEquals(32.0, CriticalHitService.getCriticalChance(player), 0.0);
	}

	@Test
	public void jewelleryCriticalChanceAddsPercentagePoints() {
		final Player player = player();
		final Item ring = accessory("critical ring", "ring");
		final Item necklace = accessory("critical necklace", "necklace");
		ring.put(CriticalHitService.CRITICAL_CHANCE_ATTRIBUTE, 5.0);
		necklace.put(CriticalHitService.CRITICAL_CHANCE_ATTRIBUTE, 6.0);
		assertTrue(player.equip("finger", ring));
		assertTrue(player.equip("neck", necklace));

		assertEquals(21.0, CriticalHitService.getCriticalChance(player), 0.0);
	}

	@Test
	public void legendaryAndRegularCriticalBonusesShareFiftyPercentCap() {
		final Player player = player();
		final Weapon weapon = weapon("ranged", 35.0);
		weapon.put(WeaponAffixCombatService.LEGENDARY_FALCON_EYE_ATTRIBUTE, 1.0);
		final Item ring = accessory("hero eye ring", "ring");
		ring.put(LegendaryEquipmentAffixService.HERO_EYE_ATTRIBUTE, 1.0);
		assertTrue(player.equip("rhand", weapon));
		assertTrue(player.equip("finger", ring));

		assertEquals(50.0,
				CriticalHitService.getCriticalChance(player, true), 0.0);
	}

	@Test
	public void finalChanceIsCappedAtFiftyPercent() {
		final Player player = player();
		assertTrue(player.equip("rhand", weapon(90.0)));

		assertEquals(50.0, CriticalHitService.getCriticalChance(player), 0.0);
	}

	@Test
	public void criticalDamageAffixRaisesMultiplierAboveBaseDoubleDamage() {
		final Player player = player();
		final Weapon weapon = weapon(0.0);
		weapon.put(CriticalHitService.CRITICAL_DAMAGE_BONUS_ATTRIBUTE, 0.20);
		assertTrue(player.equip("rhand", weapon));

		assertEquals(2.20, CriticalHitService.getCriticalDamageMultiplier(player),
				0.0000001);
		assertEquals(220, CriticalHitService.applyCriticalDamage(player, 100));
	}

	@Test
	public void jewelleryCriticalDamageStacksWithWeaponAndUsesSharedCap() {
		final Player player = player();
		final Weapon weapon = weapon(0.0);
		weapon.put(CriticalHitService.CRITICAL_DAMAGE_BONUS_ATTRIBUTE, 0.30);
		final Item ring = accessory("critical ring", "ring");
		final Item necklace = accessory("critical necklace", "necklace");
		ring.put(CriticalHitService.CRITICAL_DAMAGE_BONUS_ATTRIBUTE, 0.15);
		necklace.put(CriticalHitService.CRITICAL_DAMAGE_BONUS_ATTRIBUTE, 0.15);
		assertTrue(player.equip("rhand", weapon));
		assertTrue(player.equip("finger", ring));
		assertTrue(player.equip("neck", necklace));

		assertEquals(2.50, CriticalHitService.getCriticalDamageMultiplier(player),
				0.0000001);
		assertEquals(250, CriticalHitService.applyCriticalDamage(player, 100));
	}

	@Test
	public void glyphCriticalDamageBonusUsesPercentageSemantics() {
		final Player player = player();
		final Item glyph = new Item("critical damage glyph", "glyph", "test", null);
		glyph.put(CriticalHitService.GLYPH_CRITICAL_DAMAGE_PERCENT_ATTRIBUTE, 25.0);
		assertTrue(player.equip("offensive_rune", glyph));

		assertEquals(2.25, CriticalHitService.getCriticalDamageMultiplier(player),
				0.0000001);
		assertEquals(225, CriticalHitService.applyCriticalDamage(player, 100));
	}

	@Test
	public void glyphAndEquipmentCriticalDamageShareFiftyPercentCap() {
		final Player player = player();
		final Weapon weapon = weapon(0.0);
		weapon.put(CriticalHitService.CRITICAL_DAMAGE_BONUS_ATTRIBUTE, 0.30);
		final Item glyph = new Item("critical damage glyph", "glyph", "test", null);
		glyph.put(CriticalHitService.GLYPH_CRITICAL_DAMAGE_PERCENT_ATTRIBUTE, 25.0);
		assertTrue(player.equip("rhand", weapon));
		assertTrue(player.equip("offensive_rune", glyph));

		assertEquals(2.50, CriticalHitService.getCriticalDamageMultiplier(player),
				0.0000001);
		assertEquals(250, CriticalHitService.applyCriticalDamage(player, 100));
	}

	@Test
	public void deterministicRollUsesExactPercentageBoundary() {
		assertTrue(CriticalHitService.isCriticalSuccessful(10.0, 10));
		assertFalse(CriticalHitService.isCriticalSuccessful(10.0, 11));
		assertTrue(CriticalHitService.isCriticalSuccessful(50.0, 50));
		assertFalse(CriticalHitService.isCriticalSuccessful(50.0, 51));
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsRollBelowD100Range() {
		CriticalHitService.isCriticalSuccessful(10.0, 0);
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsRollAboveD100Range() {
		CriticalHitService.isCriticalSuccessful(10.0, 101);
	}

	private Player player() {
		return PlayerTestHelper.createPlayer("critical tester");
	}

	private Item accessory(final String name, final String itemClass) {
		return new Item(name, itemClass, "test", null);
	}

	private Weapon weapon(final double criticalChance) {
		return weapon("sword", criticalChance);
	}

	private Weapon weapon(final String itemClass, final double criticalChance) {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "30");
		attributes.put("rate", "5");
		final Weapon weapon = new Weapon("critical weapon", itemClass, "test",
				attributes);
		weapon.put(CriticalHitService.CRITICAL_CHANCE_ATTRIBUTE, criticalChance);
		return weapon;
	}
}
