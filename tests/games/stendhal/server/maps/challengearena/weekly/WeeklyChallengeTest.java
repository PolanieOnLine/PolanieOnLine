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

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.rule.rarity.ItemAffixRerollService;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.maps.challengearena.ChallengeArenaRules;
import games.stendhal.server.maps.challengearena.ChallengeArenaTier;
import utilities.QuestHelper;

public class WeeklyChallengeTest {
	@BeforeClass
	public static void setup() throws Exception {
		QuestHelper.setUpBeforeClass();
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
