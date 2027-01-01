/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena.weekly;

import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.ChallengeArenaRules;
import games.stendhal.server.maps.challengearena.ChallengeArenaTier;

final class PressureRules implements ChallengeArenaRules {
	@Override
	public String description() {
		return "Napór. Kolejna fala rusza po 25 sekundach, nawet jeśli poprzednia nadal walczy.";
	}

	@Override
	public long waveIntervalMillis() {
		return 25_000L;
	}

	@Override
	public void recordVictory(final Player player, final ChallengeArenaTier tier,
			final long elapsedMillis, final boolean threeWavesOverlapped) {
		if (threeWavesOverlapped) {
			WeeklyChallengeProgress.record(player, WeeklyChallengeProgress.PRESSURE, WeeklyChallengeProgress.THREE_WAVES);
		} else {
			WeeklyChallengeProgress.record(player, WeeklyChallengeProgress.PRESSURE);
		}
	}
}
