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

import games.stendhal.common.parser.Sentence;
import games.stendhal.server.entity.npc.ChatAction;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.player.Player;

/** Shows one player's persistent Challenge Arena results. */
public final class ShowChallengeArenaStatsAction implements ChatAction {
	@Override
	public void fire(final Player player, final Sentence sentence,
			final EventRaiser raiser) {
		final int wins = ChallengeArenaRewardService.getWins(player);
		if (wins <= 0) {
			raiser.say("Nie masz jeszcze zwycięstwa na Arenie Wyzwań.");
			return;
		}

		final ChallengeArenaTier bestTier = ChallengeArenaRewardService.getBestTier(player);
		final int entryFee = bestTier == null ? 0 : bestTier.getEntryFee();
		final long bestTime = ChallengeArenaRewardService.getBestTimeMillis(player);
		final long totalSpent = ChallengeArenaRewardService.getTotalSpent(player);
		final long seconds = Math.max(0L, Math.round(bestTime / 1000.0));

		raiser.say("Masz " + wins + " zwycięstw. Wpisowe na najwyższym ukończonym poziomie wynosi "
				+ entryFee + " sztuk złota. Najlepszy czas na tym poziomie to "
				+ seconds + " sekund. Łącznie wydałeś na arenę "
				+ totalSpent + " sztuk złota.");
	}
}
