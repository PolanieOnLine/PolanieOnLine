/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.server.entity;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Level;
import games.stendhal.common.constants.GameTiming;
import games.stendhal.server.core.rule.damage.WeaponArmorInteractionService;
import games.stendhal.server.core.rule.glyph.GlyphEffectService;
import games.stendhal.server.core.rule.glyph.GlyphProgressionService;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.item.Corpse;
import games.stendhal.server.entity.item.Glyph;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.Weapon;
import games.stendhal.server.entity.npc.action.IncreaseBaseHPAction;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.player.RebornSystem;
import games.stendhal.server.entity.player.UpdateConverter;
import games.stendhal.server.entity.slot.PlayerSlot;
import marauroa.common.game.RPObject;
import utilities.PlayerTestHelper;
import utilities.RPClass.CreatureTestHelper;
import utilities.RPClass.ItemTestHelper;

public class RPEntityWeaponDamageRollTest {
	private static final String OFFENSIVE_RUNE_SLOT = "offensive_rune";

	@BeforeClass
	public static void generateRPClasses() {
		ItemTestHelper.generateRPClasses();
		CreatureTestHelper.generateRPClasses();
	}

	@Test
	public void fractionalGlyphSpeedUsesThreeDistinctAttackIntervals() {
		final TestDressedEntity attacker = new TestDressedEntity(Arrays.<Item>asList(fixedWeapon("axe", 10, 4)), 0, 0.0);
		for (double reduction : new double[] {0.4, 0.7, 1.0}) {
			attacker.setAttackRateReduction(reduction);
			assertEquals(4.0 - reduction, attacker.getPreciseAttackRate(), 0.000001);
			int attacks = 0;
			for (int turn = 1; turn <= 3960; turn++) {
				if (GameTiming.isAttackTurn(turn, attacker.getPreciseAttackRate())) attacks++;
			}
			assertEquals((int)Math.floor(3960 / (4.0 - reduction)), attacks);
		}
		for (int rate = 1; rate <= 20; rate++) {
			for (int turn = 1; turn < 100; turn++) {
				assertEquals(turn % rate == 0, GameTiming.isAttackTurn(turn, rate));
			}
		}
	}

	@Test
	public void mixedWeaponRollsUseIndependentArmorMultipliers() {
		final Weapon dagger = fixedWeapon("dagger", 20);
		final Weapon axe = fixedWeapon("axe", 10);
		final TestEntity attacker = new TestEntity(Arrays.<Item>asList(
				dagger, axe), 50.0f);
		final Creature defender = new Creature();
		defender.setArmorType("heavy");

		// Heavy armor: dagger 40%, axe 130%. The extra 50 ATK represents
		// rings/glyphs/other equipment and must not receive either multiplier.
		final float expected = 50.0f + 20.0f * 0.40f + 10.0f * 1.30f;
		final float attack = attacker.getItemAtkForAttack(weapon ->
				WeaponArmorInteractionService.getDamageMultiplier(
						weapon, defender));

		assertEquals(expected, attack, 0.0001f);
	}

	@Test
	public void unmodifiedRollPreservesStableAttack() {
		final Weapon dagger = fixedWeapon("dagger", 20);
		final Weapon axe = fixedWeapon("axe", 10);
		final TestEntity attacker = new TestEntity(Arrays.<Item>asList(
				dagger, axe), 50.0f);

		assertEquals(80.0f, attacker.getItemAtkForAttack(), 0.0001f);
	}

	@Test
	public void glyphAttackPercentageFollowsActualModifiedWeaponRoll() {
		final Weapon dagger = fixedWeapon("dagger", 20);
		final Weapon axe = fixedWeapon("axe", 10);
		final TestDressedEntity attacker = new TestDressedEntity(
				Arrays.<Item>asList(dagger, axe), 50, 10.0);
		final Creature defender = new Creature();
		defender.setArmorType("heavy");

		// Stable equipment attack is 80, so the stable value is 88 with the
		// +10% glyph. Against heavy armor the actual weapon contribution is
		// 20*0.40 + 10*1.30 = 21. The percentage must follow that actual 21-point
		// contribution: (50 + 21) * 1.10 = 78.1. Applying the glyph to the stable
		// weapon value before substituting the roll would incorrectly produce 79.
		final float expected = (50.0f + 20.0f * 0.40f + 10.0f * 1.30f) * 1.10f;
		final float attack = attacker.getItemAtkForAttack(weapon ->
				WeaponArmorInteractionService.getDamageMultiplier(
						weapon, defender));

		assertEquals(expected, attack, 0.0001f);
	}

	@Test
	public void glyphAttackPercentagesKeepSmallBonusesInActualWeaponRolls() {
		for (double bonus : new double[] {4.0, 7.0, 10.0}) {
			final TestDressedEntity attacker = new TestDressedEntity(
					Arrays.<Item>asList(fixedWeapon("sword", 10)), 0, bonus);
			final float expected = (float) (10.0 * (1.0 + bonus / 100.0));
			assertEquals(expected, attacker.getItemAtkForAttack(), 0.0001f);
			assertEquals((float) Math.round(expected), attacker.getItemAtk(), 0.0f);
			assertEquals(expected / 2.0f,
					attacker.getItemAtkForAttack(weapon -> 0.5), 0.0001f);
		}
	}

	@Test
	public void swarogRoundsTheCompleteDefenseBonusAtEveryLevel() {
		final Player player = PlayerTestHelper.createPlayer("swarog-rounding");
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("def", "11");
		player.getSlot("armor").add(new Item("test armor", "armor", "test", attributes));
		final Glyph glyph = new Glyph("glif Swaroga", "glyph", "glyph_defensive", null);
		player.getSlot("defensive_rune").add(glyph);
		for (int level = 1; level <= 3; level++) {
			GlyphProgressionService.applyLevel(glyph, level);
			final double bonus = new double[] {8.0, 14.0, 20.0}[level - 1];
			assertEquals((float) Math.round(11.0 * (1.0 + bonus / 100.0)),
					player.getItemDef(), 0.0f);
		}
	}

	@Test
	public void skillAttackGlyphDoesNotMutateStoredAttack() {
		final TestDressedEntity attacker = new TestDressedEntity(
				Arrays.<Item>asList(), 0, 0.0);
		attacker.setAtk(20);
		attacker.setSkillAttackBonus(5);

		assertEquals(20, attacker.getInt("atk"));
		assertEquals(25, attacker.getAtk());
		assertEquals(25, attacker.getCappedAtk());

		attacker.clearGlyphs();
		assertEquals(20, attacker.getInt("atk"));
		assertEquals(20, attacker.getAtk());
	}

	@Test
	public void skillAttackGlyphDoesNotCorruptAttackXpProgression() {
		final TestDressedEntity attacker = new TestDressedEntity(
				Arrays.<Item>asList(), 0, 0.0);
		attacker.setName("glyph-atk-xp-test");
		attacker.setAtk(20);
		attacker.setSkillAttackBonus(5);

		// Level 11 ATK XP should advance the trained/raw ATK from 20 to 21.
		// The equipped +5 skill_atk remains a dynamic effect on top of that raw
		// value instead of participating in the XP level-delta calculation.
		attacker.setAtkXP(Level.getXP(11));

		assertEquals(21, attacker.getInt("atk"));
		assertEquals(26, attacker.getAtk());

		attacker.clearGlyphs();
		assertEquals(21, attacker.getAtk());
	}

	@Test
	public void healthGlyphStatePreservesCurrentHpRules() {
		final Player player = PlayerTestHelper.createPlayer("glyph-health-test");
		final Item glyph = new Item("test health glyph", "glyph", "test", null);
		glyph.put("health", 100);

		player.setBaseHP(1000);
		player.setHP(900);
		GlyphEffectService.applyHealthOnEquipped(player, glyph);
		assertEquals(1100, player.getBaseHP());
		assertEquals(900, player.getHP());

		GlyphEffectService.applyHealthOnUnequipped(player, glyph);
		assertEquals(1000, player.getBaseHP());
		assertEquals(900, player.getHP());

		GlyphEffectService.applyHealthOnEquipped(player, glyph);
		player.setHP(1100);
		GlyphEffectService.applyHealthOnUnequipped(player, glyph);
		assertEquals(1000, player.getBaseHP());
		assertEquals(1000, player.getHP());

		glyph.put("health", 500);
		player.setBaseHP(32500);
		player.setHP(32000);
		GlyphEffectService.applyHealthOnEquipped(player, glyph);
		assertEquals(Short.MAX_VALUE, player.getBaseHP());
		assertEquals(32000, player.getHP());
		GlyphEffectService.applyHealthOnUnequipped(player, glyph);
		assertEquals(32500, player.getBaseHP());

		GlyphEffectService.applyHealthOnEquipped(player, glyph);
		final Player restored = new Player(new RPObject(player));
		GlyphEffectService.applyHealthOnUnequipped(restored, glyph);
		assertEquals(32500, restored.getBaseHP());

		final Item secondGlyph = new Item("second health glyph", "glyph", "test", null);
		secondGlyph.put("health", 200);
		GlyphEffectService.applyHealthOnEquipped(player, secondGlyph);
		GlyphEffectService.applyHealthOnUnequipped(player, glyph);
		assertEquals(32700, player.getBaseHP());
		GlyphEffectService.applyHealthOnUnequipped(player, secondGlyph);
		assertEquals(32500, player.getBaseHP());

		GlyphEffectService.applyHealthOnEquipped(player, glyph);
		player.addXP(50);
		GlyphEffectService.applyHealthOnUnequipped(player, glyph);
		assertEquals(32510, player.getBaseHP());

		GlyphEffectService.applyHealthOnEquipped(player, glyph);
		new IncreaseBaseHPAction(100).fire(player, null, null);
		GlyphEffectService.applyHealthOnUnequipped(player, glyph);
		assertEquals(32610, player.getBaseHP());
	}

	@Test
	public void loginBaseHpNormalizationUsesGlyphEffectService() {
		final Player player = PlayerTestHelper.createPlayer("glyph-login-health-test");
		final Item glyph = new Item("test login health glyph", "glyph", "test", null);
		glyph.put("health", 100);
		if (!player.hasSlot("healing_rune")) {
			player.addSlot(new PlayerSlot("healing_rune"));
		}
		player.getSlot("healing_rune").add(glyph);

		player.setBaseHP(50);
		player.setHP(50);
		UpdateConverter.updateBaseHP(player);

		// Level 0 base HP is 100 and the equipped glyph adds another 100.
		assertEquals(200, player.getBaseHP());
		assertEquals(50, player.getHP());

		player.setLevel(3240);
		glyph.put("health", 500);
		UpdateConverter.updateBaseHP(player);
		player.setHP(32000);
		UpdateConverter.updateBaseHP(player);
		assertEquals(33000, player.getUncappedBaseHP());
		GlyphEffectService.applyHealthOnUnequipped(player, glyph);
		assertEquals(32500, player.getBaseHP());
		assertEquals(32000, player.getHP());

		player.put(RebornSystem.ATTR_REBORNS, 5);
		RebornSystem.updateBaseHP(player);
		player.setHP(32000);
		RebornSystem.updateBaseHP(player);
		assertEquals(39000, player.getUncappedBaseHP());
		assertEquals(32000, player.getHP());
		GlyphEffectService.applyHealthOnUnequipped(player, glyph);
		assertEquals(38500, player.getUncappedBaseHP());
	}

	@Test
	public void legacyRateIncreaseKeyIsExposedAsAttackRateReduction() {
		final TestDressedEntity attacker = new TestDressedEntity(
				Arrays.<Item>asList(), 0, 0.0);
		attacker.setAttackRateReduction(1);

		assertEquals(1.0,
				GlyphEffectService.getAttackRateReduction(attacker), 0.0001);
	}

	@Test
	public void strzybogDoesNotSpeedUpRateTwoWeapon() {
		final TestDressedEntity attacker = new TestDressedEntity(
				Arrays.<Item>asList(fixedWeapon("axe", 10, 2)), 0, 0.0);
		attacker.setAttackRateReduction(1);

		assertEquals(2, attacker.getAttackRate());
	}

	@Test
	public void strzybogSpeedsUpRateThreeWeaponToTwo() {
		final TestDressedEntity attacker = new TestDressedEntity(
				Arrays.<Item>asList(fixedWeapon("axe", 10, 3)), 0, 0.0);
		attacker.setAttackRateReduction(1);

		assertEquals(2, attacker.getAttackRate());
	}

	@Test
	public void strzybogDoesNotAlterNaturalRateOneWeapon() {
		final TestDressedEntity attacker = new TestDressedEntity(
				Arrays.<Item>asList(fixedWeapon("axe", 10, 1)), 0, 0.0);
		attacker.setAttackRateReduction(1);

		assertEquals(1, attacker.getAttackRate());
	}

	@Test
	public void lifeStealEffectivenessMultipliesOnlyTheWeaponFraction() {
		final Item weapon = fixedWeapon("sword", 40);
		weapon.put("lifesteal", 0.075);
		weapon.put("lifesteal_effectiveness", 20);
		final TestDressedEntity attacker = new TestDressedEntity(
				Arrays.asList(weapon), 0, 0.0);
		attacker.setBaseHP(1000);
		attacker.setHP(500);

		attacker.handleLifesteal(attacker, attacker.getWeapons(), 100);

		assertEquals(509, attacker.getHP());
	}

	@Test
	public void bloodGlyphStealsLifeFromUnarmedDamage() {
		final TestDressedEntity attacker = new TestDressedEntity(
				Arrays.<Item>asList(), 0, 0.0);
		attacker.setBaseHP(1000);
		attacker.setHP(500);
		attacker.setLifestealBonus(20.0);

		attacker.handleLifesteal(attacker, attacker.getWeapons(), 100);

		assertEquals(520, attacker.getHP());
	}

	private static Weapon fixedWeapon(final String weaponClass,
			final int damage) {
		return fixedWeapon(weaponClass, damage, 5);
	}

	private static Weapon fixedWeapon(final String weaponClass,
			final int damage, final int rate) {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", Integer.toString(damage));
		attributes.put("damage_min", Integer.toString(damage));
		attributes.put("damage_max", Integer.toString(damage));
		attributes.put("rate", Integer.toString(rate));
		return new Weapon("test " + weaponClass, weaponClass, "test",
				attributes);
	}

	private static final class TestEntity extends RPEntity {
		private final List<Item> weapons;
		private final float nonWeaponAttack;

		private TestEntity(final List<Item> weapons,
				final float nonWeaponAttack) {
			this.weapons = weapons;
			this.nonWeaponAttack = nonWeaponAttack;
		}

		@Override
		public List<Item> getWeapons() {
			return weapons;
		}

		@Override
		public float getItemAtk() {
			float attack = nonWeaponAttack;
			for (final Item weapon : weapons) {
				attack += weapon.getAverageDamage();
			}
			return attack;
		}

		@Override
		protected void dropItemsOn(final Corpse corpse) {
			// no items
		}

		@Override
		public void logic() {
			// no logic
		}
	}

	private static final class TestDressedEntity extends DressedEntity {
		private final List<Item> weapons;
		private final Item glyph;

		private TestDressedEntity(final List<Item> weapons,
				final int flatGlyphAttack, final double glyphAttackPercentage) {
			this.weapons = weapons;
			addSlot(OFFENSIVE_RUNE_SLOT);
			glyph = new Item("test attack glyph", "glyph", "test", null);
			glyph.put("atk", flatGlyphAttack);
			glyph.put("atk_additional_bonus", glyphAttackPercentage);
			getSlot(OFFENSIVE_RUNE_SLOT).add(glyph);
		}

		private void setSkillAttackBonus(final int bonus) {
			glyph.put("skill_atk", bonus);
		}

		private void setAttackRateReduction(final double reduction) {
			glyph.put("glyph_attack_rate_reduction", reduction);
		}

		private void setLifestealBonus(final double percentage) {
			glyph.put("lifesteal_increase", percentage);
		}

		private void clearGlyphs() {
			getSlot(OFFENSIVE_RUNE_SLOT).clear();
		}

		@Override
		public List<Item> getWeapons() {
			return weapons;
		}

		@Override
		protected void dropItemsOn(final Corpse corpse) {
			// no items
		}

		@Override
		public void logic() {
			// no logic
		}
	}

	private Player attacker;

	@Before public void setUp() {
		attacker = PlayerTestHelper.createPlayer("lifesteal equipment test");
		attacker.setBaseHP(10000);
		attacker.setHP(500);
	}

	@Test public void unarmedGlovesStealLife() {
		equip("glove", "glove", 0.05);
		hit(1000);
		assertEquals(550, attacker.getHP());
	}

	@Test public void unarmedRingStealsLifeInEitherSlot() {
		for (String slot : new String[] {"finger", "fingerb"}) {
			equip(slot, "ring", 0.025);
			attacker.setHP(500);
			hit(1000);
			assertEquals(slot, 525, attacker.getHP());
			attacker.getSlot(slot).clear();
		}
	}

	@Test public void unarmedEquipmentAndBloodGlyphBonusesCombine() {
		equip("glove", "glove", 0.05);
		equip("finger", "ring", 0.025);
		equipBloodGlyph(20.0);
		hit(1000);
		assertEquals(775, attacker.getHP());
	}

	@Test public void unarmedEquipmentKeepsLifeStealEffectiveness() {
		Item gloves = equip("glove", "glove", 0.05);
		gloves.put("lifesteal_effectiveness", 20);
		hit(1000);
		assertEquals(560, attacker.getHP());
	}

	@Test public void zeroAndNegativeLifeStealUseCorrectHealthChanges() {
		hit(1000);
		assertEquals(500, attacker.getHP());
		Item weapon = new Item("cursed weapon", "club", "test", null);
		weapon.put("atk", 48);
		weapon.put("lifesteal", -0.1);
		for (int damage : new int[] {5, 10, 100}) {
			attacker.setHP(500);
			attacker.handleLifesteal(attacker, Arrays.asList(weapon), damage);
			assertEquals("Damage=" + damage, damage == 100 ? 490 : 499, attacker.getHP());
		}
	}

	@Test public void armedWeaponWeightsAndEquipmentBonusesStayUnchanged() {
		Item first = new Item("first weapon", "sword", "test", null);
		first.put("atk", 100);
		first.put("lifesteal", 0.1);
		Item second = new Item("second weapon", "sword", "test", null);
		second.put("atk", 300);
		second.put("lifesteal", 0.2);
		equip("glove", "glove", 0.05);
		equip("finger", "ring", 0.025);
		equipBloodGlyph(20.0);
		attacker.handleLifesteal(attacker, Arrays.asList(first, second), 1000);
		// Weapon average: 17.5%; equipment and glyph: 5% + 2.5% + 20%.
		assertEquals(950, attacker.getHP());
	}

	@Test public void bothRingsStackRegardlessOfSlotOrHeldWeapon() {
		for (boolean armed : new boolean[] {false, true}) {
			if (armed) equipNonLifeStealWeapon();
			for (boolean swapped : new boolean[] {false, true}) {
				equip("finger", "ring", swapped ? 0.025 : 0.01);
				equip("fingerb", "ring", swapped ? 0.01 : 0.025);
				attacker.setHP(500);
				hit(1000);
				assertEquals("armed=" + armed + ", swapped=" + swapped, 535, attacker.getHP());
				attacker.getSlot("finger").clear();
				attacker.getSlot("fingerb").clear();
			}
		}
	}

	@Test public void zeroLifeStealInFirstRingDoesNotHideSecondRing() {
		equipNonLifeStealWeapon();
		equip("finger", "ring", 0.0);
		equip("fingerb", "ring", 0.025);
		hit(1000);
		assertEquals(525, attacker.getHP());
	}

	@Test public void bothRingsKeepEffectivenessAndCombineWithGlovesAndGlyph() {
		equip("finger", "ring", 0.01);
		Item secondRing = equip("fingerb", "ring", 0.025);
		secondRing.put("lifesteal_effectiveness", 20);
		equip("glove", "glove", 0.05);
		equipBloodGlyph(20.0);
		hit(1000);
		// 1% + (2.5% * 1.2) + 5% + 20% = 29%.
		assertEquals(790, attacker.getHP());
	}

	private void equipNonLifeStealWeapon() {
		Item weapon = equip("lhand", "sword", 0.0);
		weapon.put("atk", 100);
		weapon.put("rate", 5);
	}

	private void hit(int damage) {
		attacker.handleLifesteal(attacker, attacker.getWeapons(), damage);
	}

	private Item equip(String slot, String itemClass, double lifesteal) {
		Item item = new Item("test " + slot, itemClass, "test", null);
		item.put("lifesteal", lifesteal);
		attacker.getSlot(slot).add(item);
		return item;
	}

	private void equipBloodGlyph(double percent) {
		if (!attacker.hasSlot("offensive_rune")) attacker.addSlot(new PlayerSlot("offensive_rune"));
		Item glyph = new Item("test blood glyph", "glyph", "test", null);
		glyph.put("lifesteal_increase", percent);
		attacker.getSlot("offensive_rune").add(glyph);
	}
}
