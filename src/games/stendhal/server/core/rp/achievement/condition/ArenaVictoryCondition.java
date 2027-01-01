/***************************************************************************
 *                    (C) Copyright 2027 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.core.rp.achievement.condition;

import games.stendhal.common.parser.Sentence;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.ChallengeArenaRewardService;
import games.stendhal.server.maps.challengearena.ChallengeArenaTier;

/** Checks the total number of wins and the highest tier won at least once. */
public final class ArenaVictoryCondition implements ChatCondition {
	private final int requiredWins;
	private final ChallengeArenaTier minimumTier;

	public ArenaVictoryCondition(final int requiredWins, final ChallengeArenaTier minimumTier) {
		this.requiredWins = requiredWins;
		this.minimumTier = minimumTier;
	}

	@Override
	public boolean fire(final Player player, final Sentence sentence, final Entity npc) {
		if (ChallengeArenaRewardService.getWins(player) < requiredWins) {
			return false;
		}
		final ChallengeArenaTier best = ChallengeArenaRewardService.getBestTier(player);
		return best != null && best.compareTo(minimumTier) >= 0;
	}
}
