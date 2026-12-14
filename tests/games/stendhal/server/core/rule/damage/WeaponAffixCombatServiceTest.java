/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.server.core.rule.damage;

import static org.easymock.classextension.EasyMock.createMock;
import static org.easymock.classextension.EasyMock.expect;
import static org.easymock.classextension.EasyMock.replay;
import static org.easymock.classextension.EasyMock.verify;
import static org.junit.Assert.*;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Rand;
import games.stendhal.common.constants.Nature;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.events.TurnListener;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.core.rp.StendhalRPAction;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import games.stendhal.server.entity.RPEntity;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.Weapon;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.status.BleedingAttacker;
import games.stendhal.server.entity.status.HeavyStatus;
import games.stendhal.server.entity.status.StatusType;
import games.stendhal.server.entity.status.StunnedStatus;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class WeaponAffixCombatServiceTest {
	@BeforeClass
	public static void setUpBeforeClass() {
		MockStendlRPWorld.get();
		MockStendhalRPRuleProcessor.get();
		ItemTestHelper.generateRPClasses();
	}

	@Test
	public void weightedFractionIncludesWeaponsWithoutAffix() {
		final Item first = weapon("sword", 20);
		final Item second = weapon("sword", 20);
		first.put(WeaponAffixCombatService.EXECUTE_DAMAGE_ATTRIBUTE, 0.20);

		assertEquals(0.10, WeaponAffixCombatService.getWeightedFraction(
				Arrays.asList(first, second),
				WeaponAffixCombatService.EXECUTE_DAMAGE_ATTRIBUTE), 0.0000001);
	}

	@Test
	public void weightedLegendaryBonusIncludesWeaponWithoutSignature() {
		final Item first = weapon("ranged", 30);
		final Item second = weapon("ranged", 10);
		first.put(WeaponAffixCombatService.LEGENDARY_LONGSHOT_ATTRIBUTE, 1.0);

		assertEquals(0.1875, WeaponAffixCombatService.getWeightedFixedBonus(
				Arrays.asList(first, second),
				WeaponAffixCombatService.LEGENDARY_LONGSHOT_ATTRIBUTE, 0.25),
				0.0000001);
	}

	@Test
	public void executeOnlyActivatesBelowQuarterHealth() {
		final Player target = target(100, 24);
		assertTrue(WeaponAffixCombatService.isExecuteActive(target));
		target.setHP(25);
		assertFalse(WeaponAffixCombatService.isExecuteActive(target));
	}

	@Test
	public void legendaryExecutionerOnlyActivatesBelowTwentyPercentHealth() {
		final Player target = target(100, 19);
		assertTrue(WeaponAffixCombatService.isLegendaryExecutionActive(target));
		target.setHP(20);
		assertFalse(WeaponAffixCombatService.isLegendaryExecutionActive(target));
	}

	@Test
	public void executeAndDistanceBonusesStackOnActualRangedHit() {
		final Item weapon = weapon("dagger", 20);
		weapon.put(WeaponAffixCombatService.EXECUTE_DAMAGE_ATTRIBUTE, 0.25);
		weapon.put(WeaponAffixCombatService.DISTANCE_DAMAGE_ATTRIBUTE, 0.20);
		final Player target = target(100, 20);

		assertEquals(150, WeaponAffixCombatService.applyConditionalDamageBonuses(
				100, Arrays.asList(weapon), target, true));
		assertEquals(125, WeaponAffixCombatService.applyConditionalDamageBonuses(
				100, Arrays.asList(weapon), target, false));
	}

	@Test
	public void legendaryLongshotRequiresActualRangedAttack() {
		final Item weapon = weapon("ranged", 20);
		weapon.put(WeaponAffixCombatService.LEGENDARY_LONGSHOT_ATTRIBUTE, 1.0);
		final Player target = target(100, 100);

		assertEquals(125, WeaponAffixCombatService.applyConditionalDamageBonuses(
				100, Arrays.asList(weapon), target, true));
		assertEquals(100, WeaponAffixCombatService.applyConditionalDamageBonuses(
				100, Arrays.asList(weapon), target, false));
	}

	@Test
	public void legendaryExecutionerAddsThirtyFivePercentBelowThreshold() {
		final Item weapon = weapon("axe", 20);
		weapon.put(WeaponAffixCombatService.LEGENDARY_EXECUTIONER_ATTRIBUTE, 1.0);
		final Player target = target(100, 19);

		assertEquals(135, WeaponAffixCombatService.applyConditionalDamageBonuses(
				100, Arrays.asList(weapon), target, false));
		target.setHP(20);
		assertEquals(100, WeaponAffixCombatService.applyConditionalDamageBonuses(
				100, Arrays.asList(weapon), target, false));
	}

	@Test
	public void distanceBonusRequiresActualRangedAttack() {
		final Item weapon = weapon("ranged", 20);
		weapon.put(WeaponAffixCombatService.DISTANCE_DAMAGE_ATTRIBUTE, 0.20);
		final Player target = target(100, 100);

		assertEquals(120, WeaponAffixCombatService.applyConditionalDamageBonuses(
				100, Arrays.asList(weapon), target, true));
		assertEquals(100, WeaponAffixCombatService.applyConditionalDamageBonuses(
					100, Arrays.asList(weapon), target, false));
	}

	@Test
	public void procChancesCombineIndependentlyAndAreCapped() {
		final Item first = weapon("sword", 20);
		final Item second = weapon("sword", 20);
		first.put(WeaponAffixCombatService.BLEED_ON_HIT_ATTRIBUTE, 0.10);
		second.put(WeaponAffixCombatService.BLEED_ON_HIT_ATTRIBUTE, 0.10);
		assertEquals(0.19, WeaponAffixCombatService.combinedProcChance(
				Arrays.asList(first, second),
				WeaponAffixCombatService.BLEED_ON_HIT_ATTRIBUTE), 0.0000001);

		first.put(WeaponAffixCombatService.BLEED_ON_HIT_ATTRIBUTE, 0.15);
		second.put(WeaponAffixCombatService.BLEED_ON_HIT_ATTRIBUTE, 0.15);
		assertEquals(0.25, WeaponAffixCombatService.combinedProcChance(
				Arrays.asList(first, second),
				WeaponAffixCombatService.BLEED_ON_HIT_ATTRIBUTE), 0.0000001);
	}

	@Test
	public void bleedProcDelegatesCombinedChanceToBleedingTwoPointZero() {
		final Item first = weapon("sword", 20);
		final Item second = weapon("sword", 20);
		first.put(WeaponAffixCombatService.BLEED_ON_HIT_ATTRIBUTE, 0.10);
		second.put(WeaponAffixCombatService.BLEED_ON_HIT_ATTRIBUTE, 0.10);

		final BleedingAttacker bleeding =
				WeaponAffixCombatService.createBleedingAttacker(
						Arrays.asList(first, second));

		assertEquals(19.0, bleeding.getProbability(), 0.0000001);
		assertEquals(0.25, bleeding.getDamageFactor(), 0.0);
	}

	@Test
	public void legendaryDeepWoundsWorksWithoutNormalBleedAffix() {
		final Item weapon = weapon("sword", 20);
		weapon.put(WeaponAffixCombatService.LEGENDARY_DEEP_WOUNDS_ATTRIBUTE, 1.0);

		final BleedingAttacker bleeding =
				WeaponAffixCombatService.createBleedingAttacker(
						Arrays.asList(weapon));

		assertEquals(15.0, bleeding.getProbability(), 0.0000001);
		assertEquals(0.35, bleeding.getDamageFactor(), 0.0);
	}

	@Test
	public void legendaryAndNormalBleedShareOneCappedProc() {
		final Item weapon = weapon("sword", 20);
		weapon.put(WeaponAffixCombatService.BLEED_ON_HIT_ATTRIBUTE, 0.15);
		weapon.put(WeaponAffixCombatService.LEGENDARY_DEEP_WOUNDS_ATTRIBUTE, 1.0);

		final BleedingAttacker bleeding =
				WeaponAffixCombatService.createBleedingAttacker(
						Arrays.asList(weapon));

		assertEquals(25.0, bleeding.getProbability(), 0.0000001);
		assertEquals(0.35, bleeding.getDamageFactor(), 0.0);
	}

	@Test
	public void twoDeepWoundsSourcesRespectGlobalProcCap() {
		final Item first = weapon("sword", 20);
		final Item second = weapon("axe", 20);
		first.put(WeaponAffixCombatService.LEGENDARY_DEEP_WOUNDS_ATTRIBUTE, 1.0);
		second.put(WeaponAffixCombatService.LEGENDARY_DEEP_WOUNDS_ATTRIBUTE, 1.0);

		assertEquals(0.25, WeaponAffixCombatService.combinedFixedProcChance(
				Arrays.asList(first, second),
				WeaponAffixCombatService.LEGENDARY_DEEP_WOUNDS_ATTRIBUTE, 0.15),
				0.0000001);
	}

	@Test
	public void bleedProcCapIsConvertedToPercentExactlyOnce() {
		final Item first = weapon("sword", 20);
		final Item second = weapon("sword", 20);
		first.put(WeaponAffixCombatService.BLEED_ON_HIT_ATTRIBUTE, 0.15);
		second.put(WeaponAffixCombatService.BLEED_ON_HIT_ATTRIBUTE, 0.15);

		final BleedingAttacker bleeding =
				WeaponAffixCombatService.createBleedingAttacker(
						Arrays.asList(first, second));

		assertEquals(25.0, bleeding.getProbability(), 0.0000001);
	}

	@Test
	public void noBleedAffixDoesNotCreateBleedingAttacker() {
		assertNull(WeaponAffixCombatService.createBleedingAttacker(
				Arrays.asList(weapon("sword", 20))));
	}

	@Test
	public void equipmentResistanceResolverReducesPoisonProcChance() {
		final Player target = target(100, 100);
		target.put("resist_poisoned", 0.50);

		assertEquals(0.10, WeaponAffixCombatService.effectiveStatusChance(
				target, StatusType.POISONED, 0.20), 0.0000001);
	}

	@Test
	public void deterministicProcRollUsesExactFractionBoundary() {
		assertTrue(WeaponAffixCombatService.rollChance(0.10, 1000));
		assertFalse(WeaponAffixCombatService.rollChance(0.10, 1001));
	}

	private Player target(final int baseHp, final int hp) {
		final Player target = PlayerTestHelper.createPlayer("affix target");
		target.setBaseHP(baseHp);
		target.setHP(hp);
		return target;
	}

	private Item weapon(final String itemClass, final int attack) {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", Integer.toString(attack));
		attributes.put("rate", "5");
		return new Item("affix combat weapon", itemClass, "test", attributes);
	}

	@Test
	public void firstSalvoAddsThirtyPercentAtEightyPercentHealthOrHigher() {
		final Item weapon = signatureWeapon("ranged", 20);
		weapon.put(WeaponAffixCombatService.LEGENDARY_FIRST_SALVO_ATTRIBUTE, 1.0);
		final Player target = signatureTarget(100, 80);

		assertEquals(130, WeaponAffixCombatService.applyConditionalDamageBonuses(
				100, Arrays.asList(weapon), target, true));
		target.setHP(79);
		assertEquals(100, WeaponAffixCombatService.applyConditionalDamageBonuses(
				100, Arrays.asList(weapon), target, true));
	}

	@Test
	public void firstSalvoRequiresActualRangedAttack() {
		final Item weapon = signatureWeapon("ranged", 20);
		weapon.put(WeaponAffixCombatService.LEGENDARY_FIRST_SALVO_ATTRIBUTE, 1.0);
		final Player target = signatureTarget(100, 100);

		assertEquals(100, WeaponAffixCombatService.applyConditionalDamageBonuses(
				100, Arrays.asList(weapon), target, false));
	}

	@Test
	public void crushingBlowRecognizesMediumAndHeavySemanticArmor() {
		final Creature medium = creatureWithArmor("medium");
		final Creature heavy = creatureWithArmor("heavy");
		final Creature light = creatureWithArmor("light");

		assertTrue(WeaponAffixCombatService.isCrushingBlowActive(medium));
		assertTrue(WeaponAffixCombatService.isCrushingBlowActive(heavy));
		assertFalse(WeaponAffixCombatService.isCrushingBlowActive(light));
		verify(medium, heavy, light);
	}

	@Test
	public void powerOverloadUsesExactFifteenPercentBoundary() {
		final Item wand = signatureWeapon("wand", 20);
		wand.put(WeaponAffixCombatService.LEGENDARY_POWER_OVERLOAD_ATTRIBUTE, 1.0);

		assertTrue(WeaponAffixCombatService.isPowerOverloadSuccessful(
				Arrays.asList(wand), true, 1500));
		assertFalse(WeaponAffixCombatService.isPowerOverloadSuccessful(
				Arrays.asList(wand), true, 1501));
		assertFalse(WeaponAffixCombatService.isPowerOverloadSuccessful(
				Arrays.asList(wand), false, 1));
	}

	@Test
	public void arcaneFocusAddsTwentyFivePercentAgainstActiveCombatStatus() {
		final Item wand = signatureWeapon("wand", 20);
		wand.put(WeaponAffixCombatService.LEGENDARY_ARCANE_FOCUS_ATTRIBUTE, 1.0);
		final Player target = signatureTarget(100, 100);
		target.getStatusList().getStatuses().add(new HeavyStatus(10));

		assertTrue(WeaponAffixCombatService.hasCombatStatus(target));
		assertEquals(125, WeaponAffixCombatService.applyConditionalDamageBonuses(
				100, Arrays.asList(wand), target, true));
		assertEquals(100, WeaponAffixCombatService.applyConditionalDamageBonuses(
				100, Arrays.asList(wand), target, false));
	}

	@Test
	public void arcaneFocusRecognizesStunAsNegativeCombatStatus() {
		final Player target = signatureTarget(100, 100);
		target.getStatusList().getStatuses().add(new StunnedStatus());

		assertTrue(WeaponAffixCombatService.hasCombatStatus(target));
	}

	@Test
	public void stunningForceKeepsItsStatusProcBoundary() {
		final Item club = signatureWeapon("club", 20);
		final Item whip = signatureWeapon("whip", 20);
		club.put(WeaponAffixCombatService.LEGENDARY_STUNNING_FORCE_ATTRIBUTE, 1.0);
		whip.put(WeaponAffixCombatService.LEGENDARY_BINDING_STRIKE_ATTRIBUTE, 1.0);

		final double stunning = WeaponAffixCombatService.combinedFixedProcChance(
				Arrays.asList(club, whip),
				WeaponAffixCombatService.LEGENDARY_STUNNING_FORCE_ATTRIBUTE, 0.15);
		assertEquals(0.15, stunning, 0.0000001);
		assertTrue(WeaponAffixCombatService.rollChance(stunning, 1500));
		assertFalse(WeaponAffixCombatService.rollChance(stunning, 1501));
	}

	@Test
	public void legacyBindingStrikeCannotSlowWhileStunningForceStillStuns() throws Exception {
		final Item weapon = signatureWeapon("club", 20);
		weapon.put(WeaponAffixCombatService.LEGENDARY_BINDING_STRIKE_ATTRIBUTE, 1.0);
		weapon.put(WeaponAffixCombatService.LEGENDARY_STUNNING_FORCE_ATTRIBUTE, 1.0);
		final Player attacker = signatureTarget(100, 100);
		final Player defender = signatureTarget(100, 100);
		final double speed = defender.getBaseSpeed();
		final Field randomField = Rand.class.getDeclaredField("rand");
		randomField.setAccessible(true);
		final Random previous = (Random) randomField.get(null);
		final TurnNotifier notifier = TurnNotifier.get();
		final Set<TurnListener> before = new HashSet<TurnListener>();
		for (Set<TurnListener> listeners : notifier.getEventListForDebugging().values()) {
			before.addAll(listeners);
		}
		try {
			randomField.set(null, new Random() {
				@Override
				public int nextInt(final int bound) {
					return 0;
				}
			});
			WeaponAffixCombatService.applyOnHitProcs(attacker, defender,
					Arrays.asList(weapon), 10);
			assertTrue(defender.getStatusList().hasStatus(StatusType.STUNNED));
			assertFalse(defender.getStatusList().hasStatus(StatusType.HEAVY));
			assertEquals(speed, defender.getBaseSpeed(), 0.0);
		} finally {
			randomField.set(null, previous);
			defender.getStatusList().removeAll();
			final Set<TurnListener> added = new HashSet<TurnListener>();
			for (Set<TurnListener> listeners : notifier.getEventListForDebugging().values()) {
				added.addAll(listeners);
			}
			added.removeAll(before);
			for (TurnListener listener : added) {
				notifier.dontNotify(listener);
			}
		}
	}

	private Creature creatureWithArmor(final String armorType) {
		final Creature creature = createMock(Creature.class);
		expect(creature.getEffectiveArmorType()).andReturn(armorType);
		replay(creature);
		return creature;
	}

	private Player signatureTarget(final int baseHp, final int hp) {
		final Player target = PlayerTestHelper.createPlayer("legendary target");
		target.setBaseHP(baseHp);
		target.setHP(hp);
		return target;
	}

	private Item signatureWeapon(final String itemClass, final int attack) {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", Integer.toString(attack));
		attributes.put("rate", "5");
		return new Item("legendary combat weapon", itemClass, "test", attributes);
	}

	@Test public void twoMissesGuaranteeTheNextValidAttackAndIncreaseItsDamage() {
		final Player player = player("inevitable-attack");
		final Creature target = signatureTarget(player);
		assertFalse(StendhalRPAction.playerAttack(player, target));
		assertFalse(StendhalRPAction.playerAttack(player, target));
		assertTrue(StendhalRPAction.playerAttack(player, target));
		assertEquals(10000 - 120 * (target.has("crit") ? 2 : 1), target.getHP());
	}

	@Test public void damageBonusLastsFourSecondsAndDoesNotStackWithAnotherCopy() {
		final Player player = player("inevitable-time");
		final Weapon duplicate = new Weapon("second inevitability weapon", "sword", "test", null);
		duplicate.put("damage_min", "100");
		duplicate.put("damage_max", "100");
		duplicate.put(ItemAffixState.ATTRIBUTE, "legendary_inevitability", "1.0");
		player.getSlot("lhand").add(duplicate);
		final Creature target = signatureTarget(player);
		assertFalse(InevitabilityService.resolveHit(player, target, false, 1000));
		assertFalse(InevitabilityService.resolveHit(player, target, false, 2000));
		assertEquals(120, InevitabilityService.boostDamage(player, target, 100, 5999));
		assertEquals(100, InevitabilityService.boostDamage(player, target, 100, 6000));
		assertTrue(InevitabilityService.resolveHit(player, target, false, 6000));
		assertFalse(InevitabilityService.resolveHit(player, target, false, 7000));
		assertFalse(InevitabilityService.resolveHit(player, target, false, 8000));
		assertEquals(120, InevitabilityService.boostDamage(player, target, 100, 8000));
		assertEquals(Integer.MAX_VALUE, InevitabilityService.boostDamage(player, target, Integer.MAX_VALUE, 8000));
	}

	@Test public void successfulHitsAndChangesOfTargetOrWeaponClearTheMissStreak() {
		final Player player = player("inevitable-reset");
		final Creature first = signatureTarget(player);
		final Creature second = signatureTarget(player);
		assertFalse(InevitabilityService.resolveHit(player, first, false, 1000));
		assertTrue(InevitabilityService.resolveHit(player, first, true, 2000));
		assertFalse(InevitabilityService.resolveHit(player, first, false, 3000));
		assertEquals(100, InevitabilityService.boostDamage(player, first, 100, 3000));
		assertFalse(InevitabilityService.resolveHit(player, second, false, 4000));
		assertFalse(InevitabilityService.resolveHit(player, first, false, 5000));
		assertFalse(InevitabilityService.resolveHit(player, first, false, 6000));
		player.getWeapon().onUnequipped();
		assertEquals(100, InevitabilityService.boostDamage(player, first, 100, 6001));
		assertFalse(InevitabilityService.resolveHit(player, first, false, 6001));
	}

	private Player player(final String name) {
		final Player player = new Player(PlayerTestHelper.createPlayer(name)) {
			@Override public boolean canHit(final RPEntity defender) { return false; }
			@Override public int damageDone(final RPEntity defender, final double attack, final Nature nature) { return 100; }
		};
		player.initHP(1000);
		new StendhalRPZone(name, 20, 20).add(player);
		player.setPosition(5, 5);
		final Map<String, String> attributes = new HashMap<>();
		attributes.put("damage_min", "100");
		attributes.put("damage_max", "100");
		final Weapon weapon = new Weapon("inevitability weapon", "sword", "test", attributes);
		weapon.put(ItemAffixState.ATTRIBUTE, "legendary_inevitability", "1.0");
		player.getSlot("rhand").add(weapon);
		return player;
	}

	private Creature signatureTarget(final Player player) {
		final Creature target = new Creature();
		target.put("name", "inevitability target");
		target.setGender("M");
		target.initHP(10000);
		player.getZone().add(target);
		target.setPosition(6, 5);
		return target;
	}
}
