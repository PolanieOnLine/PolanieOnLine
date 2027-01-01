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

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.function.Supplier;

import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.ChallengeArenaRules;
import games.stendhal.server.maps.challengearena.ChallengeArenaTier;

/** One edition of the weekly arena, kept by the run even after the next Monday starts. */
public final class WeeklyChallenge {
	private static final String REWARD_SLOT = "challenge_arena_weekly_reward";
	private static final ZoneId TIME_ZONE = ZoneId.of("Europe/Warsaw");
	// Append future rotations with addRotation(monday, ...); leave published dates intact.
	private static final WeeklyChallengeSchedule SCHEDULE = new WeeklyChallengeSchedule(
			LocalDate.of(2026, 12, 14), ThreePotionsRules::new, PressureRules::new)
			.addRotation(LocalDate.of(2026, 12, 28), TimeTrialRules::new, IronGuardRules::new,
					ThreePotionsRules::new, PressureRules::new);

	private final String editionId;
	private final Supplier<ChallengeArenaRules> ruleFactory;

	private WeeklyChallenge(final LocalDate week) {
		editionId = week.toString();
		ruleFactory = SCHEDULE.ruleFor(week);
	}

	public static WeeklyChallenge current() {
		return atTime(System.currentTimeMillis());
	}

	public static WeeklyChallenge atTime(final long timeMillis) {
		return forWeek(Instant.ofEpochMilli(timeMillis).atZone(TIME_ZONE).toLocalDate());
	}

	public static WeeklyChallenge forWeek(final LocalDate day) {
		return new WeeklyChallenge(day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));
	}

	public String editionId() {
		return editionId;
	}

	public ChallengeArenaRules createRules() {
		return ruleFactory.get();
	}

	public String description() {
		return createRules().description();
	}

	public boolean isBonusAvailable(final Player player) {
		final String lastReward = player.getQuest(REWARD_SLOT);
		return lastReward == null || lastReward.compareTo(editionId) < 0;
	}

	public void recordBonus(final Player player) {
		player.setQuest(REWARD_SLOT, editionId);
	}

	public WeeklyChallengeRewards bonusFor(final Player player, final ChallengeArenaTier tier) {
		return isBonusAvailable(player) ? WeeklyChallengeRewards.forTier(tier) : null;
	}

	public String describeEntry(final Player player, final ChallengeArenaTier tier) {
		final WeeklyChallengeRewards bonus = bonusFor(player, tier);
		return createRules().description(tier) + " Wpisowe wynosi " + tier.getEntryFee() + " sztuk złota. "
				+ (bonus == null ? "Premia za tę edycję została już odebrana." : bonus.description())
				+ " Jeśli chcesz walczyć, powiedz #wejście.";
	}
}
