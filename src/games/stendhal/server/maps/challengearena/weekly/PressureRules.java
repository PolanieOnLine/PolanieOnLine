/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena.weekly;

import games.stendhal.server.maps.challengearena.ChallengeArenaRules;

final class PressureRules implements ChallengeArenaRules {
	@Override
	public String description() {
		return "Napór. Kolejna fala rusza po 25 sekundach, nawet jeśli poprzednia nadal walczy.";
	}

	@Override
	public long waveIntervalMillis() {
		return 25_000L;
	}
}
