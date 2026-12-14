/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.server.core.rule.damage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.ItemTooltip;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rule.rarity.EquipmentAffixService;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.Weapon;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import utilities.PlayerTestHelper;
import utilities.RPClass.CreatureTestHelper;
import utilities.RPClass.ItemTestHelper;

public class EquipmentAffixCombatServiceTest {
	@BeforeClass
	public static void generateRPClasses() {
		MockStendlRPWorld.get();
		MockStendhalRPRuleProcessor.get();
		ItemTestHelper.generateRPClasses();
		CreatureTestHelper.generateRPClasses();
		PlayerTestHelper.generatePlayerRPClasses();
	}

	@Before
	public void clearMarks() {
		EquipmentAffixCombatService.clearMarksForTests();
	}

	@Test
	public void giantSlayerUsesFiftyLevelStepsAndTenPercentCap() {
		assertEquals(0.0, EquipmentAffixCombatService.giantSlayerPenetration(
				350, 399), 0.0);
		assertEquals(0.01, EquipmentAffixCombatService.giantSlayerPenetration(
				350, 400), 0.0000001);
		assertEquals(0.03, EquipmentAffixCombatService.giantSlayerPenetration(
				350, 500), 0.0000001);
		assertEquals(0.05, EquipmentAffixCombatService.giantSlayerPenetration(
				350, 600), 0.0000001);
		assertEquals(0.10, EquipmentAffixCombatService.giantSlayerPenetration(
				350, 850), 0.0000001);
		assertEquals(0.10, EquipmentAffixCombatService.giantSlayerPenetration(
				350, 1000), 0.0000001);
	}

	@Test
	public void spikedPlatingReflectionUsesActualDamageAndFiftyPercentCap() {
		assertEquals(40, EquipmentAffixCombatService.reflectedDamage(200, 0.20));
		assertEquals(60, EquipmentAffixCombatService.reflectedDamage(200, 0.30));
		assertEquals(100, EquipmentAffixCombatService.reflectedDamage(200, 0.60));
		assertEquals(0, EquipmentAffixCombatService.reflectedDamage(0, 0.10));
		assertEquals(0, EquipmentAffixCombatService.reflectedDamage(1000, -0.10));
	}

	@Test
	public void hunterMarkIsTargetSpecificAndExpires() {
		final Player player = player("hunter");
		final Creature marked = creature(500);
		final Creature other = creature(500);
		final long now = 1000L;

		EquipmentAffixCombatService.mark(player, marked, now);
		assertEquals(true, EquipmentAffixCombatService.isMarked(
				player, marked, now + 1L));
		assertEquals(false, EquipmentAffixCombatService.isMarked(
				player, other, now + 1L));
		assertEquals(true, EquipmentAffixCombatService.isMarked(
				player, marked, now + 5999L));
		assertEquals(false, EquipmentAffixCombatService.isMarked(
				player, marked, now + 6001L));
	}

	@Test
	public void equippedWeaponKeepsPlayerContainerForTacticalPenetration() {
		final Player player = player("giant-hunter");
		player.setLevel(350);
		final Weapon dagger = weapon("dagger");
		player.getSlot("rhand").add(dagger);
		final Item armour = item("armor", 20);
		armour.put(EquipmentAffixService.GIANT_SLAYER_ATTRIBUTE, 1.0);
		player.getSlot("armor").add(armour);

		final Creature defender = creature(500);
		defender.setArmorType("heavy");

		assertSame(player, dagger.getContainer());
		// Dagger vs heavy is 0.40. Three percent Giant Slayer penetration moves
		// it to 0.418, so a 100 point resolved hit becomes 42 after rounding.
		assertEquals(42, WeaponArmorInteractionService.applyDamageMultiplier(
				100, Arrays.<Item>asList(dagger), defender));
	}

	@Test
	public void hunterMarkAndGiantSlayerDoNotStackAcrossDuplicatePieces() {
		final Player player = player("marked-hunter");
		player.setLevel(350);
		final Weapon dagger = weapon("dagger");
		player.getSlot("rhand").add(dagger);

		final Item armour = item("armor", 20);
		armour.put(EquipmentAffixService.HUNTER_MARK_ATTRIBUTE, 1.0);
		armour.put(EquipmentAffixService.GIANT_SLAYER_ATTRIBUTE, 1.0);
		player.getSlot("armor").add(armour);
		final Item shield = item("shield", 20);
		shield.put(EquipmentAffixService.HUNTER_MARK_ATTRIBUTE, 1.0);
		shield.put(EquipmentAffixService.GIANT_SLAYER_ATTRIBUTE, 1.0);
		player.getSlot("lhand").add(shield);

		final Creature defender = creature(500);
		defender.setArmorType("heavy");
		EquipmentAffixCombatService.mark(player, defender, System.currentTimeMillis());

		// Hunter's Mark 5% and Giant Slayer 3% combine independently to 7.85%.
		// 0.40 + 0.60 * 0.0785 = 0.4471 -> 45 damage after rounding.
		assertEquals(45, WeaponArmorInteractionService.applyDamageMultiplier(
				100, Arrays.<Item>asList(dagger), defender));
	}

	private Player player(final String name) {
		return PlayerTestHelper.createPlayer(name);
	}

	private Creature creature(final int level) {
		final Creature creature = new Creature();
		creature.setBaseHP(1000);
		creature.setHP(1000);
		creature.setLevel(level);
		return creature;
	}

	private Item item(final String itemClass, final int defense) {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("def", Integer.toString(defense));
		return new Item("tactical armour", itemClass, "test", attributes);
	}

	private Weapon weapon(final String itemClass) {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "30");
		attributes.put("rate", "5");
		return new Weapon("tactical weapon", itemClass, "test", attributes);
	}

	private Player player;
	private Creature target;
	private StendhalRPZone zone;

	private void setupFight() {
		zone = new StendhalRPZone("expanded-affixes", 20, 20);
		zone.protectionMap.init(20, 20);
		player = PlayerTestHelper.createPlayer("affix fighter");
		player.setPosition(5, 5);
		zone.add(player);
		target = creature(6, 5);
		player.setTarget(target);
	}

	@Test
	public void crushingOnlySpeedsUpArmorAndCannotBecomeHealthDamageOnOverflow() {
		setupFight();
		weapon(ItemTooltip.ARMOR_CRUSHING, 0.15);
		Item gloves = armour("glove", ItemTooltip.ARMOR_CRUSHING, 0.15);
		player.getSlot("glove").add(gloves);
		assertEquals(1.30, TacticalAffixCombatService.getArmorMultiplier(player), 0.00001);
		target.initArmorHP(65);
		ArmorPoolService.DamageResult hit = target.receiveCombatDamage(player, 100,
				TacticalAffixCombatService.getArmorMultiplier(player));
		assertEquals(65, hit.getArmorDamage());
		assertEquals(50, hit.getHealthDamage());
		assertEquals(100, target.receiveCombatDamage(player, 100,
				TacticalAffixCombatService.getArmorMultiplier(player)).getHealthDamage());
	}

	@Test
	public void hardeningCapsOnlyTheExtraCriticalDamage() {
		setupFight();
		for (String[] entry : new String[][] {{"armor", "armor"}, {"head", "helmet"},
				{"legs", "legs"}, {"feet", "boots"}}) {
			player.getSlot(entry[0]).add(armour(entry[1], ItemTooltip.CRITICAL_HARDENING, 0.08));
		}
		assertEquals(170, TacticalAffixCombatService.reduceCriticalBonus(player, 100, 200));
		assertEquals(100, TacticalAffixCombatService.reduceCriticalBonus(player, 100, 100));
		assertEquals(200, TacticalAffixCombatService.reduceCriticalBonus(target, 100, 200));
	}

	@Test
	public void tenacityBuildsOnSuccessfulHitsAndResetsOnTargetTimeoutAndWeaponChange() {
		setupFight();
		weapon(ItemTooltip.LEGENDARY_TENACITY, 1);
		for (int hit = 0; hit < 8; hit++) {
			assertEquals(100 + 3 * Math.min(5, hit),
					TacticalAffixCombatService.prepareHit(player, target, 100, 1000 + hit));
			hit(target, 10, 1000 + hit, false);
		}
		assertEquals(100, TacticalAffixCombatService.prepareHit(player, target, 100, 7000));
		hit(target, 10, 7000, false);
		Creature other = creature(6, 6);
		assertEquals(100, TacticalAffixCombatService.prepareHit(player, other, 100, 7001));
		assertEquals(100, TacticalAffixCombatService.prepareHit(player, target, 100, 7002));
		hit(target, 10, 7002, false);
		player.getSlot("rhand").clear();
		weapon(ItemTooltip.LEGENDARY_TENACITY, 1);
		assertEquals(100, TacticalAffixCombatService.prepareHit(player, target, 100, 7003));
	}

	@Test
	public void breachImprovesSeveralFollowingHitsOnlyForTheBreakerAndForSixSeconds() {
		setupFight();
		weapon(ItemTooltip.LEGENDARY_BREACH, 1);
		target.initArmorHP(50);
		assertEquals(100, TacticalAffixCombatService.prepareHit(player, target, 100, 1000));
		hit(target, 100, 1000, false);
		assertEquals(115, TacticalAffixCombatService.prepareHit(player, target, 100, 1001));
		assertEquals(115, TacticalAffixCombatService.prepareHit(player, target, 100, 2000));
		Creature otherTarget = creature(6, 6);
		player.setTarget(otherTarget);
		assertEquals(100, TacticalAffixCombatService.prepareHit(player, otherTarget, 100, 2001));
		player.setTarget(target);
		assertEquals(115, TacticalAffixCombatService.prepareHit(player, target, 100, 2002));
		assertEquals(100, TacticalAffixCombatService.prepareHit(player, target, 100, 7000));
		target.setArmorHP(50);
		assertEquals(100, TacticalAffixCombatService.prepareHit(player, target, 100, 2001));
		Player other = PlayerTestHelper.createPlayer("other breaker");
		zone.add(other);
		assertEquals(100, TacticalAffixCombatService.prepareHit(other, target, 100, 2001));
	}

	@Test
	public void brieflyRemovingAndReequippingTheSameWeaponCannotPreserveTenacity() {
		setupFight();
		weapon(ItemTooltip.LEGENDARY_TENACITY, 1);
		Item original = player.getWeapon();
		hit(target, 10, 1000, false);
		hit(target, 10, 1001, false);
		assertEquals(106, TacticalAffixCombatService.prepareHit(player, target, 100, 1002));
		original.onUnequipped();
		player.getSlot("rhand").clear();
		player.getSlot("rhand").add(original);
		original.onEquipped(player, "rhand");
		assertEquals(100, TacticalAffixCombatService.prepareHit(player, target, 100, 1003));
	}

	@Test
	public void cleaveHitsAtMostTwoNearbyAggressorsAndNeverNeutralCreaturesOrPlayers() {
		setupFight();
		weapon(ItemTooltip.LEGENDARY_CLEAVE, 1);
		Creature first = creature(4, 5);
		Creature second = creature(5, 4);
		Creature third = creature(5, 6);
		Creature neutral = creature(4, 4);
		Creature distant = creature(10, 10);
		for (Creature enemy : new Creature[] {first, second, third, distant}) {
			enemy.setTarget(player);
		}
		Player bystander = PlayerTestHelper.createPlayer("bystander");
		bystander.setPosition(4, 6);
		zone.add(bystander);
		int bystanderHP = bystander.getHP();
		for (int hit = 0; hit < 3; hit++) {
			hit(target, 100, 1000 + hit, true);
		}
		assertEquals(1000, first.getHP());
		hit(target, 100, 1003, true);
		assertEquals(2940, first.getHP() + second.getHP() + third.getHP());
		assertEquals(1000, neutral.getHP());
		assertEquals(1000, distant.getHP());
		assertEquals(bystanderHP, bystander.getHP());
		assertTrue(first.getHP() >= 970 && second.getHP() >= 970 && third.getHP() >= 970);
	}

	@Test
	public void recoveryUsesTurnsAndDoesNotStackAcrossArmourPieces() {
		setupFight();
		player.getSlot("armor").add(armour("armor", ItemTooltip.LEGENDARY_QUICK_RECOVERY, 1));
		player.getSlot("head").add(armour("helmet", ItemTooltip.LEGENDARY_QUICK_RECOVERY, 1));
		assertEquals(14, TacticalAffixCombatService.statusDurationTurns(player, 6));
		assertEquals(200, TacticalAffixCombatService.statusDurationTurns(target, 60));
		assertEquals(140, TacticalAffixCombatService.statusDurationTurns(player, 60));
	}

	private void hit(final Creature victim, final int damage, final long time, final boolean melee) {
		int armorBefore = victim.getArmorHP();
		ArmorPoolService.DamageResult result = victim.receiveCombatDamage(player, damage);
		TacticalAffixCombatService.onHit(player, victim, armorBefore, result, melee, time);
	}

	private Creature creature(final int x, final int y) {
		Creature creature = new Creature();
		creature.setBaseHP(1000);
		creature.setHP(1000);
		creature.setPosition(x, y);
		zone.add(creature);
		return creature;
	}

	private void weapon(final String attribute, final double value) {
		Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "30");
		attributes.put("rate", "5");
		Weapon weapon = new Weapon("expanded weapon", "sword", "test", attributes);
		weapon.put(attribute, value);
		player.getSlot("rhand").add(weapon);
	}

	private Item armour(final String itemClass, final String attribute, final double value) {
		Item item = new Item("expanded armour", itemClass, "test", null);
		item.put(attribute, value);
		return item;
	}
}
