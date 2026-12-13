/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;

import games.stendhal.server.entity.player.Player;

/** One published arena rule per Warsaw calendar week. */
enum ChallengeArenaWeekly {
	THREE_POTIONS("Trzy eliksiry", "Na całą walkę masz trzy użycia eliksirów leczniczych."),
	PRESSURE("Napór", "Kolejna fala rusza po 25 sekundach, nawet jeśli poprzednia nadal walczy.");

	static final int POTION_LIMIT = 3;
	static final long WAVE_INTERVAL_MILLIS = 25000L;
	static final String REWARD_SLOT = "challenge_arena_weekly_reward";
	private static final ZoneId TIME_ZONE = ZoneId.of("Europe/Warsaw");
	private static final LocalDate FIRST_POTION_WEEK = LocalDate.of(2026, 12, 14);

	private final String title;
	private final String rule;

	ChallengeArenaWeekly(final String title, final String rule) {
		this.title = title;
		this.rule = rule;
	}

	static LocalDate weekAt(final long timeMillis) {
		return Instant.ofEpochMilli(timeMillis).atZone(TIME_ZONE).toLocalDate()
				.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
	}

	static ChallengeArenaWeekly forWeek(final LocalDate week) {
		return ChronoUnit.WEEKS.between(FIRST_POTION_WEEK, week) % 2 == 0
				? THREE_POTIONS : PRESSURE;
	}

	String description() {
		return title + ". " + rule;
	}

	/** The run keeps its edition's Monday date even if it finishes in a later week. */
	static boolean isBonusAvailable(final Player player, final LocalDate week) {
		final String lastReward = player.getQuest(REWARD_SLOT);
		return lastReward == null || lastReward.compareTo(week.toString()) < 0;
	}

	static int bonusXp(final ChallengeArenaTier tier) {
		switch (tier) {
			case SKIRMISH: return 100_000;
			case HUNTER: return 250_000;
			case VETERAN: return 500_000;
			case CHAMPION: return 1_000_000;
			case LEGEND: return 2_000_000;
			default: return 50_000;
		}
	}

	static int bonusFragments(final ChallengeArenaTier tier) {
		switch (tier) {
			case CHAMPION: return 3;
			case LEGEND: return 4;
			case HUNTER:
			case VETERAN: return 2;
			default: return 1;
		}
	}
}
