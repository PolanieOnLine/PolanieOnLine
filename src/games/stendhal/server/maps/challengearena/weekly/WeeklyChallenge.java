/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena.weekly;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.ChallengeArenaRules;
import games.stendhal.server.maps.challengearena.ChallengeArenaTier;

/** One edition of the weekly arena, kept by the run even after the next Monday starts. */
public final class WeeklyChallenge {
	private static final String REWARD_SLOT = "challenge_arena_weekly_reward";
	private static final ZoneId TIME_ZONE = ZoneId.of("Europe/Warsaw");
	private static final LocalDate FIRST_WEEK = LocalDate.of(2026, 12, 14);
	// Add new rules here. Each factory supplies fresh state for every entrant.
	private static final List<Supplier<ChallengeArenaRules>> ROTATION = Arrays.asList(
			ThreePotionsRules::new, PressureRules::new);

	private final String editionId;
	private final Supplier<ChallengeArenaRules> ruleFactory;

	private WeeklyChallenge(final LocalDate week) {
		editionId = week.toString();
		final long weeks = ChronoUnit.WEEKS.between(FIRST_WEEK, week);
		ruleFactory = ROTATION.get((int) Math.floorMod(weeks, (long) ROTATION.size()));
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
		return description() + " Wpisowe: " + tier.getEntryFee() + ". "
				+ (bonus == null ? "Premia za tę edycję została już odebrana." : bonus.description())
				+ " Aby zacząć, powiedz #wejście.";
	}
}
