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
package games.stendhal.server.maps.challengearena;

import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.entity.mapstuff.sign.Sign;
import games.stendhal.server.entity.mapstuff.sign.SignFromHallOfFameLoader;

/** Displays the ten best Challenge Arena competitors. */
public final class ChallengeArenaRankingSign extends Sign {
	private static final int SIGN_LENGTH = 10;

	public ChallengeArenaRankingSign() {
		put("class", "transparent");
		setText("Najlepsi wojownicy Areny Wyzwań");
		updatePlayers();
	}

	public void updatePlayers() {
		final SignFromHallOfFameLoader loader = new SignFromHallOfFameLoader(
				this, "Najlepsi wojownicy Areny Wyzwań\n",
				ChallengeArenaRankingService.FAME_TYPE, SIGN_LENGTH, false, true, true);
		TurnNotifier.get().notifyInTurns(0, loader);
	}
}
