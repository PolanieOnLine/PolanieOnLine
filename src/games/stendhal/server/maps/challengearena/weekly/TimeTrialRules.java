/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena.weekly;

import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.ChallengeArenaRules;
import games.stendhal.server.maps.challengearena.ChallengeArenaTier;

final class TimeTrialRules implements ChallengeArenaRules {
	private static final int SECONDS_PER_WAVE = 90;

	@Override
	public String description() {
		return "Wyścig z czasem. Limit całej próby zależy od liczby fal. Na każdą przypada "
				+ SECONDS_PER_WAVE + " sekund.";
	}

	@Override
	public String description(final ChallengeArenaTier tier) {
		return "Wyścig z czasem. Masz " + timeLimitMillis(tier) / 1000 + " sekund na pokonanie wszystkich fal.";
	}

	@Override
	public long timeLimitMillis(final ChallengeArenaTier tier) {
		return tier.getWaveCount() * SECONDS_PER_WAVE * 1000L;
	}

	@Override
	public void recordVictory(final Player player, final ChallengeArenaTier tier,
			final long elapsedMillis, final boolean threeWavesOverlapped) {
		if (elapsedMillis < timeLimitMillis(tier) / 2) {
			WeeklyChallengeProgress.record(player, WeeklyChallengeProgress.TIME_TRIAL, WeeklyChallengeProgress.HALF_TIME);
		} else {
			WeeklyChallengeProgress.record(player, WeeklyChallengeProgress.TIME_TRIAL);
		}
	}
}
