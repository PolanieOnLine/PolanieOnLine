/***************************************************************************
 *                    (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.core.rule.glyph;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.Nature;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.Killer;
import games.stendhal.server.entity.RPEntity;
import games.stendhal.server.entity.item.Glyph;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.slot.Slots;
import games.stendhal.server.entity.spell.effect.DamageEffect;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class GlyphCombatServiceTest {
	@Test public void progressionSetsExactHealthLevelsWithoutCompoundingOrHealing() {
		Player p=player("glyph-level-health");
		Glyph glyph = new Glyph(
				"glif daru Mokoszy", "glyph", "glyph_health", null);
		glyph.put("health",500);
		p.getSlot("healing_rune").add(glyph);
		p.setBaseHP(1500); p.setHP(1500);
		assertTrue(GlyphProgressionService.isUpgradeable(glyph));
		GlyphProgressionService.applyLevel(glyph,1);
		assertEquals(100,glyph.getInt("health"));
		assertEquals(1100,p.getBaseHP()); assertEquals(1100,p.getHP());
		GlyphProgressionService.applyLevel(glyph,2);
		assertEquals(250,glyph.getInt("health"));
		assertEquals(1250,p.getBaseHP()); assertEquals(1100,p.getHP());
		GlyphProgressionService.applyLevel(glyph,3);
		GlyphProgressionService.applyLevel(glyph,3);
		assertEquals(500,glyph.getInt("health"));
		assertEquals(1500,p.getBaseHP()); assertEquals(1100,p.getHP());
		assertEquals(3,GlyphProgressionService.getLevel(glyph));
	}
	@Test public void progressionRetainsFractionalEffectsAndDerivesResistanceFromTargetReduction() {
		Player p=player("glyph-level-fractions");
		Glyph wind = new Glyph(
				"glif wichru","glyph","glyph_whirlwind",null);
		GlyphProgressionService.applyLevel(wind,1);
		assertEquals(0.4,wind.getDouble("glyph_attack_rate_reduction"),0.000001);
		assertEquals(2,wind.getDouble("physical_dodge_chance"),0);
		GlyphProgressionService.applyLevel(wind,2);
		assertEquals(0.7,wind.getDouble("glyph_attack_rate_reduction"),0.000001);
		assertEquals(3.5,wind.getDouble("physical_dodge_chance"),0);
		Glyph resistance = new Glyph(
				"glif Jarowita","glyph","glyph_resistance",null);
		for (int level=1;level<=3;level++) {
			GlyphProgressionService.applyLevel(resistance,level);
			assertEquals(new double[]{0.94,0.9,0.85}[level-1],
					resistance.getSusceptibilities().get(Nature.FIRE),0.000001);
		}
		GlyphProgressionService.applyLevel(resistance,1);
		assertEquals(0.94,resistance.getSusceptibilities().get(Nature.FIRE),0.000001);
	}
	@Test public void knowledgeAndOrdinaryItemsCannotBeLeveledAndInvalidTargetsDoNotChangeItems() {
		player("glyph-level-exclusions");
		Glyph knowledge = new Glyph(
				"glif wiedzy","glyph","glyph_knowledge",null);
		assertFalse(GlyphProgressionService.isUpgradeable(knowledge));
		assertEquals(0,GlyphProgressionService.getLevel(knowledge));
		try { GlyphProgressionService.applyLevel(knowledge,2); fail(); }
		catch (IllegalArgumentException expected) { }
		assertFalse(knowledge.has(GlyphProgressionService.LEVEL_ATTRIBUTE));
		Item ordinary = new Item("glif siły","sword","test",null);
		assertFalse(GlyphProgressionService.isUpgradeable(ordinary));
		Glyph glyph = new Glyph(
				"glif siły","glyph","glyph_strength",null);
		GlyphProgressionService.applyLevel(glyph,2);
		for (int invalid : new int[]{0,4,-1}) {
			try { GlyphProgressionService.applyLevel(glyph,invalid); fail(); }
			catch (IllegalArgumentException expected) { }
			assertEquals(2,GlyphProgressionService.getLevel(glyph));
			assertEquals(3,glyph.getInt("atk"));
		}
	}
	@BeforeClass public static void setup() {
		MockStendlRPWorld.get();
		MockStendhalRPRuleProcessor.get();
		ItemTestHelper.generateRPClasses();
		PlayerTestHelper.generatePlayerRPClasses();
	}
	private Player player(String name) {
		Player p = PlayerTestHelper.createPlayer(name);
		p.setBaseHP(1000); p.setHP(1000); return p;
	}
	private void equip(Player p, String slot, String key, double value) {
		Item g = new Item("test glyph", "glyph", "test", null);
		g.put(key, value); p.getSlot(slot).add(g);
	}
	@Test public void oakReducesOnlyCriticalBonus() {
		Player p=player("oak"); equip(p,"defensive_rune","critical_bonus_reduction",25);
		assertEquals(175, GlyphCombatService.reduceCriticalBonus(p,100,200));
		assertEquals(100, GlyphCombatService.reduceCriticalBonus(p,100,100));
		assertEquals(194, GlyphCombatService.reduceCriticalBonus(p,100,225));
	}
	@Test public void whirlwindDodgesOnlyNormalPhysicalHits() {
		Player p=player("wind"); equip(p,"utility_rune","physical_dodge_chance",5);
		assertTrue(GlyphCombatService.dodges(p,Nature.CUT,false,5));
		assertFalse(GlyphCombatService.dodges(p,Nature.CUT,false,6));
		assertFalse(GlyphCombatService.dodges(p,Nature.CUT,true,1));
		assertFalse(GlyphCombatService.dodges(p,Nature.FIRE,false,1));
	}
	@Test public void fractionalDodgeChanceUsesExactBasisPointBoundary() {
		Player p=player("fractional-dodge"); equip(p,"utility_rune","physical_dodge_chance",3.5);
		assertTrue(GlyphCombatService.dodgesOnBasisPointRoll(p,Nature.CUT,false,350));
		assertFalse(GlyphCombatService.dodgesOnBasisPointRoll(p,Nature.CUT,false,351));
	}
	@Test public void enduranceHasStrictThresholdAndNoEffectOnHealing() {
		Player p=player("endurance"); equip(p,"utility_rune","low_health_damage_reduction",10);
		p.setHP(350); assertEquals(100,GlyphCombatService.reduceIncomingDamage(p,100));
		p.setHP(349); assertEquals(90,GlyphCombatService.reduceIncomingDamage(p,100));
		assertEquals(0,GlyphCombatService.reduceIncomingDamage(p,0));
		assertEquals(-5,GlyphCombatService.reduceIncomingDamage(p,-5));
		p.setHP(0); assertEquals(100,GlyphCombatService.reduceIncomingDamage(p,100));
	}
	@Test public void nightmareExpiresAndUsesPerAttackerCooldownWithoutStacking() {
		Player source=player("nightmare"), target=player("victim"), other=player("other");
		equip(source,"control_rune","nightmare_chance",10);
		equip(other,"control_rune","nightmare_chance",10);
		assertTrue(GlyphCombatService.tryNightmare(source,target,100,10,1000));
		assertEquals(.9,GlyphCombatService.outgoingAttackMultiplier(target,1001),.00001);
		assertFalse(GlyphCombatService.tryNightmare(source,other,100,1,2000));
		assertFalse(GlyphCombatService.tryNightmare(other,target,100,1,2000));
		assertEquals(1,GlyphCombatService.outgoingAttackMultiplier(target,7000),.00001);
		assertFalse(GlyphCombatService.tryNightmare(source,target,100,1,12999));
		assertTrue(GlyphCombatService.tryNightmare(source,target,100,1,13000));
	}
	@Test public void nightmareNeedsActualDamageLivingTargetsAndEquippedGlyph() {
		Player source=player("no-proc"), target=player("no-victim");
		assertFalse(GlyphCombatService.tryNightmare(source,target,100,1,1000));
		equip(source,"control_rune","nightmare_chance",10);
		assertFalse(GlyphCombatService.tryNightmare(source,target,0,1,1000));
		assertFalse(GlyphCombatService.tryNightmare(source,target,100,11,1000));
		target.setHP(0);
		assertFalse(GlyphCombatService.tryNightmare(source,target,100,1,1000));
	}

	@Test public void lifecycleCleanupRemovesBothIncomingAndSourcedEffects() {
		Player source=player("cleanup-source"), target=player("cleanup-target");
		equip(source,"control_rune","nightmare_chance",10);
		assertTrue(GlyphCombatService.tryNightmare(source,target,100,1,1000));
		GlyphCombatService.clearEffects(source);
		assertEquals(1,GlyphCombatService.outgoingAttackMultiplier(target,1001),.00001);
		assertFalse(GlyphCombatService.tryNightmare(source,target,100,1,1002));
		assertTrue(GlyphCombatService.tryNightmare(source,target,100,1,13000));
		GlyphCombatService.clearEffects(target);
		assertEquals(1,GlyphCombatService.outgoingAttackMultiplier(target,13001),.00001);
	}

	private StendhalRPZone zone;

	private void setUpDamageZone() {

		zone = new StendhalRPZone("glyph-integration");
	}

	private Player target(final int maximum, final int current) {
		final Player player = PlayerTestHelper.createPlayer("endurance-target");
		player.setBaseHP(maximum);
		player.setHP(current);
		final Item glyph = new Item("endurance", "glyph", "test", null);
		glyph.put("low_health_damage_reduction", 10.0);
		player.getSlot("utility_rune").add(glyph);
		zone.add(player);
		return player;
	}

	private Player caster() {
		// Only replace the random damage roll; all spell and damage hooks remain real.
		final Player caster = new Player(PlayerTestHelper.createPlayer("spell-caster")) {
			@Override
			public int damageDone(final RPEntity defender, final double weapon,
					final Nature nature) {
				return 100;
			}
		};
		caster.setBaseHP(1000);
		caster.setHP(100);
		zone.add(caster);
		return caster;
	}

	@Test
	public void lethalHitIsReducedBeforeCurrentHealthCap() {
		setUpDamageZone();
		final Player target = target(100, 30);
		target.onDamaged(caster(), 100);
		assertEquals(0, target.getHP());
	}

	@Test
	public void environmentalDamageSinkReducesOnlyOnceAndReturnsActualLoss() {
		setUpDamageZone();
		final Player target = target(1000, 300);
		assertEquals(90, target.damage(100, (Killer) caster()));
		assertEquals(210, target.getHP());
	}

	@Test
	public void environmentalOverkillReturnsRemainingHealthAndCallsDeathHook() {
		setUpDamageZone();
		final boolean[] died = { false };
		final Player target = new Player(target(100, 30)) {
			@Override
			public void onDead(final Killer killer, final boolean remove) {
				died[0] = true;
			}
		};
		assertEquals(30, target.damage(100, (Killer) caster()));
		assertEquals(0, target.getHP());
		assertTrue(died[0]);
	}

	@Test
	public void spellLifestealUsesEnduranceReducedDamage() {
		setUpDamageZone();
		final Player target = target(1000, 300);
		final Player caster = caster();
		final DamageEffect effect = new DamageEffect(Nature.FIRE, 1, 100, 0,
				.5, 1, 0, 1);
		effect.act(caster, target);
		effect.onTurnReached(0);
		assertEquals(210, target.getHP());
		assertEquals(145, caster.getHP());
	}

	@Test
	public void spellOverkillLifestealIsCappedToActualRemainingHealth() {
		setUpDamageZone();
		final Player target = target(100, 30);
		final Player caster = caster();
		final DamageEffect effect = new DamageEffect(Nature.FIRE, 1, 100, 0,
				.5, 1, 0, 1);
		effect.act(caster, target);
		effect.onTurnReached(0);
		assertEquals(0, target.getHP());
		assertEquals(115, caster.getHP());
	}

	private Player player;
	private Glyph glyph;

	private void equipRecoveryGlyph() {
		player = PlayerTestHelper.createPlayer("recovery");
		player.setBaseHP(1000);
		player.setHP(100);
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("out_of_combat_regen", "1");
		attributes.put("consumable_healing_bonus", "20");
		glyph = new Glyph("recovery glyph", "glyph", "glyph_test", attributes);
		player.getSlot(Slots.GLYPHS.getNames().get(0)).add(glyph);
	}

	@Test
	public void progressionCapsRecoveryAndPreservesSubHealthPulses() {
		equipRecoveryGlyph();
		player.getSlot(Slots.GLYPHS.getNames().get(0)).clear();
		glyph = new Glyph("glif żywej wody", "glyph", "glyph_water", null);
		player.getSlot(Slots.GLYPHS.getNames().get(0)).add(glyph);
		for (int level = 1; level <= 3; level++) {
			GlyphProgressionService.applyLevel(glyph, level);
			player.setBaseHP(5000); player.setHP(100);
			GlyphRecoveryService.tick(player, 0); GlyphRecoveryService.tick(player, 10000);
			assertEquals(100 + new int[] {8, 14, 20}[level - 1], player.getHP());
		}
		GlyphProgressionService.applyLevel(glyph, 1);
		player.setBaseHP(100); player.setHP(50);
		GlyphRecoveryService.tick(player, 0); GlyphRecoveryService.tick(player, 10000);
		assertEquals(50, player.getHP());
		GlyphRecoveryService.tick(player, 15000);
		assertEquals(51, player.getHP());
		player.setHP(100); GlyphRecoveryService.tick(player, 20000);
		player.setHP(50); GlyphRecoveryService.tick(player, 25000);
		assertEquals(50, player.getHP());
	}

	@Test
	public void waitsTenSecondsThenFiveSecondsBetweenPulses() {
		equipRecoveryGlyph();
		GlyphRecoveryService.tick(player, 0);
		GlyphRecoveryService.tick(player, 9999);
		assertEquals(100, player.getHP());
		GlyphRecoveryService.tick(player, 10000);
		assertEquals(110, player.getHP());
		GlyphRecoveryService.tick(player, 14999);
		assertEquals(110, player.getHP());
		GlyphRecoveryService.tick(player, 15000);
		assertEquals(120, player.getHP());
	}

	@Test
	public void positiveDamageOnEitherSideRestartsQuietPeriod() {
		equipRecoveryGlyph();
		final Player other = PlayerTestHelper.createPlayer("other");
		GlyphRecoveryService.tick(player, 0);
		GlyphRecoveryService.recordDamage(other, player, 1, 9000);
		GlyphRecoveryService.tick(player, 10000);
		assertEquals(100, player.getHP());
		GlyphRecoveryService.recordDamage(player, other, 0, 18000);
		GlyphRecoveryService.tick(player, 19000);
		assertEquals(110, player.getHP());
		GlyphRecoveryService.recordDamage(player, other, 1, 20000);
		GlyphRecoveryService.tick(player, 29999);
		assertEquals(110, player.getHP());
		GlyphRecoveryService.tick(player, 30000);
		assertEquals(120, player.getHP());
	}

	@Test
	public void capsAtTwentyAndDoesNotBankPulsesOrOverheal() {
		equipRecoveryGlyph();
		player.setBaseHP(5000);
		GlyphRecoveryService.tick(player, 0);
		GlyphRecoveryService.tick(player, 1000000);
		assertEquals(120, player.getHP());
		player.setHP(4999);
		GlyphRecoveryService.tick(player, 1005000);
		assertEquals(5000, player.getHP());
	}

	@Test
	public void deathAndEquipmentResetRequireFreshQuietPeriod() {
		equipRecoveryGlyph();
		GlyphRecoveryService.tick(player, 0);
		player.setHP(0);
		GlyphRecoveryService.tick(player, 10000);
		assertEquals(0, player.getHP());
		player.setHP(100);
		GlyphRecoveryService.tick(player, 20000);
		assertEquals(100, player.getHP());
		glyph.onUnequipped();
		glyph.onEquipped(player, Slots.GLYPHS.getNames().get(0));
		GlyphRecoveryService.tick(player, 29000);
		GlyphRecoveryService.tick(player, 38999);
		assertEquals(100, player.getHP());
		GlyphRecoveryService.tick(player, 39000);
		assertEquals(110, player.getHP());
	}

	@Test
	public void onlyExplicitConsumableHealingGetsBonus() {
		equipRecoveryGlyph();
		assertEquals(120, GlyphRecoveryService.boostConsumableHealing(player, 100));
		assertEquals(-10, GlyphRecoveryService.boostConsumableHealing(player, -10));
		player.heal(100, false);
		assertEquals(200, player.getHP());
		GlyphRecoveryService.tick(player, 0);
		GlyphRecoveryService.tick(player, 10000);
		assertEquals(210, player.getHP());
	}
	@Test
	public void fractionalConsumableBonusAccumulatesAcrossSmallPulses() {
		equipRecoveryGlyph();
		glyph.remove("out_of_combat_regen");
		int total = 0;
		for (int i = 0; i < 5; i++) {
			total += GlyphRecoveryService.boostConsumableHealing(player, 1);
			GlyphRecoveryService.tick(player, i * 1000L);
		}
		assertEquals(6, total);
		final Player plain = PlayerTestHelper.createPlayer("plain");
		total = 0;
		for (int i = 0; i < 5; i++) {
			total += GlyphRecoveryService.boostConsumableHealing(plain, 1);
		}
		assertEquals(5, total);
	}

	@Test
	public void equipmentResetDiscardsFractionalConsumableCredit() {
		equipRecoveryGlyph();
		for (int i = 0; i < 4; i++) {
			assertEquals(1, GlyphRecoveryService.boostConsumableHealing(player, 1));
		}
		GlyphRecoveryService.reset(player);
		assertEquals(1, GlyphRecoveryService.boostConsumableHealing(player, 1));
		final int hp = player.getHP();
		player.heal(1, false);
		assertEquals(hp + 1, player.getHP());
	}
}
