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

import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.ChallengeArenaRules;
import games.stendhal.server.maps.challengearena.ChallengeArenaTier;

final class IronGuardRules implements ChallengeArenaRules {
	private static final int ARMOR_PERCENT = 60;

	@Override
	public String description() {
		return "Żelazna straż. Każdy przeciwnik dostaje dodatkowe opancerzenie równe "
				+ ARMOR_PERCENT + "% jego maksymalnych PZ.";
	}

	@Override
	public void prepareCreature(final Creature creature) {
		final long extraArmor = Math.max(1L, Math.round(creature.getBaseHP() * (ARMOR_PERCENT / 100.0)));
		creature.initArmorHP((int) Math.min(Integer.MAX_VALUE, creature.getBaseArmorHP() + extraArmor));
	}

	@Override
	public void recordVictory(final Player player, final ChallengeArenaTier tier,
			final long elapsedMillis, final boolean threeWavesOverlapped) {
		WeeklyChallengeProgress.record(player, WeeklyChallengeProgress.IRON_GUARD);
	}
}
