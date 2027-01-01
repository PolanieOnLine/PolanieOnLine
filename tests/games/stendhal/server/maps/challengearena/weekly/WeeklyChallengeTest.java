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
package games.stendhal.server.maps.challengearena.weekly;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.time.LocalDate;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Translation;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.rule.rarity.ItemAffixRerollService;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.maps.challengearena.ChallengeArenaRules;
import games.stendhal.server.maps.challengearena.ChallengeArenaTier;
import games.stendhal.server.entity.player.Player;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class WeeklyChallengeTest {
	@BeforeClass
	public static void setup() throws Exception {
		QuestHelper.setUpBeforeClass();
	}

	@Test
	public void progressCountsDistinctVictoriesAndSpecificFeats() {
		final Player player = PlayerTestHelper.createPlayer("weekly-achievements");
		final ChallengeArenaTier tier = ChallengeArenaTier.TRIAL;
		final ThreePotionsRules potions = new ThreePotionsRules();
		potions.onHealingPotionUsed(player);
		potions.recordVictory(player, tier, 1000, false);
		assertFalse(WeeklyChallengeProgress.NO_POTIONS.reached(player));
		new ThreePotionsRules().recordVictory(player, tier, 1000, false);
		assertTrue(WeeklyChallengeProgress.NO_POTIONS.reached(player));
		new PressureRules().recordVictory(player, tier, 1000, false);
		assertFalse(WeeklyChallengeProgress.THREE_WAVES.reached(player));
		final TimeTrialRules timed = new TimeTrialRules();
		final long half = timed.timeLimitMillis(tier) / 2;
		timed.recordVictory(player, tier, half, false);
		assertFalse(WeeklyChallengeProgress.HALF_TIME.reached(player));
		timed.recordVictory(player, tier, half - 1, false);
		assertTrue(WeeklyChallengeProgress.HALF_TIME.reached(player));
		assertFalse(WeeklyChallengeProgress.wonAllChallenges(player));
		new IronGuardRules().recordVictory(player, tier, 1000, false);
		assertTrue(WeeklyChallengeProgress.wonAllChallenges(player));
	}

	@Test
	public void weeklyRotationUsesMondayAtMidnightInWarsaw() {
		final WeeklyChallenge sunday = WeeklyChallenge.atTime(Instant.parse("2026-12-13T22:59:59Z").toEpochMilli());
		final WeeklyChallenge monday = WeeklyChallenge.atTime(Instant.parse("2026-12-13T23:00:00Z").toEpochMilli());
		assertEquals("2026-12-14", monday.editionId());
		assertTrue(sunday.createRules() instanceof PressureRules);
		assertTrue(monday.createRules() instanceof ThreePotionsRules);
	}

	@Test
	public void laterRotationStartsOnItsOwnMondayWithoutChangingEarlierEditions() {
		final LocalDate firstMonday = LocalDate.of(2026, 12, 14);
		final LocalDate nextRotation = firstMonday.plusWeeks(3);
		final WeeklyChallengeSchedule schedule = new WeeklyChallengeSchedule(
				firstMonday, ThreePotionsRules::new, PressureRules::new);
		schedule.addRotation(nextRotation, () -> ChallengeArenaRules.STANDARD, PressureRules::new, ThreePotionsRules::new);

		assertTrue(schedule.ruleFor(firstMonday.minusWeeks(1)).get() instanceof PressureRules);
		assertTrue(schedule.ruleFor(nextRotation.minusWeeks(1)).get() instanceof ThreePotionsRules);
		assertSame(ChallengeArenaRules.STANDARD, schedule.ruleFor(nextRotation).get());
		assertTrue(schedule.ruleFor(nextRotation.plusWeeks(1)).get() instanceof PressureRules);
		assertThrows(IllegalArgumentException.class, () -> schedule.addRotation(firstMonday, PressureRules::new));
		assertThrows(IllegalArgumentException.class, () -> schedule.addRotation(nextRotation.plusDays(1), PressureRules::new));
	}

	@Test
	public void productionRotationKeepsBothDecemberEditionsAndCyclesThroughFourRules() {
		final LocalDate firstMonday = LocalDate.of(2026, 12, 14);
		assertTrue(WeeklyChallenge.forWeek(firstMonday).createRules() instanceof ThreePotionsRules);
		assertTrue(WeeklyChallenge.forWeek(firstMonday.plusWeeks(1)).createRules() instanceof PressureRules);
		final ChallengeArenaRules timeTrial = WeeklyChallenge.forWeek(firstMonday.plusWeeks(2)).createRules();
		assertTrue(timeTrial instanceof TimeTrialRules);
		assertEquals(270_000L, timeTrial.timeLimitMillis(ChallengeArenaTier.TRIAL));
		assertEquals(810_000L, timeTrial.timeLimitMillis(ChallengeArenaTier.LEGEND));
		assertTrue(Translation.getText("en", timeTrial.description(ChallengeArenaTier.TRIAL))
				.contains("270 seconds"));
		assertTrue(WeeklyChallenge.forWeek(firstMonday.plusWeeks(3)).createRules() instanceof IronGuardRules);
		assertTrue(WeeklyChallenge.forWeek(firstMonday.plusWeeks(4)).createRules() instanceof ThreePotionsRules);
		assertTrue(WeeklyChallenge.forWeek(firstMonday.plusWeeks(5)).createRules() instanceof PressureRules);
		assertTrue(WeeklyChallenge.forWeek(firstMonday.plusWeeks(6)).createRules() instanceof TimeTrialRules);
	}

	@Test
	public void ironGuardGivesArmorToEveryCreatureWithoutReplacingExistingArmor() {
		final ChallengeArenaRules guard = WeeklyChallenge.forWeek(LocalDate.of(2027, 1, 4)).createRules();
		final Creature creature = SingletonRepository.getEntityManager().getCreature("szczur").getNewInstance();
		creature.initHP(200);
		for (final int existingArmor : new int[] {0, 60}) {
			creature.initArmorHP(existingArmor);
			guard.prepareCreature(creature);
			assertEquals(existingArmor + 120, creature.getBaseArmorHP());
			assertEquals(existingArmor + 120, creature.getArmorHP());
			assertEquals(200, creature.getHP());
		}
		assertTrue(Translation.getText("es", guard.description()).contains("60% de sus PV máximos"));
	}

	@Test
	public void weeklyLootUsesExistingItemsAndTheAdvertisedStoneChances() {
		final int[] chances = {0, 0, 0, 3, 5, 8};
		for (final ChallengeArenaTier tier : ChallengeArenaTier.values()) {
			final int chance = chances[tier.ordinal()];
			final WeeklyChallengeRewards rewards = WeeklyChallengeRewards.forTier(tier);
			int stoneRolls = 0;
			for (int roll = 0; roll < 100; roll++) {
				final WeeklyChallengeRewards.Loot loot = rewards.drawLoot(roll, 0);
				if (ItemAffixRerollService.STONE.equals(loot.getItemName())) {
					stoneRolls++;
					assertEquals(1, loot.getQuantity());
				}
			}
			assertEquals(chance, stoneRolls);
			for (int material = 0; material < 3; material++) {
				final WeeklyChallengeRewards.Loot loot = rewards.drawLoot(chance, material);
				assertFalse(ItemAffixRerollService.STONE.equals(loot.getItemName()));
				assertTrue(SingletonRepository.getEntityManager().getItem(loot.getItemName()) instanceof StackableItem);
				assertTrue(loot.getQuantity() > 0);
			}
		}
	}
}
