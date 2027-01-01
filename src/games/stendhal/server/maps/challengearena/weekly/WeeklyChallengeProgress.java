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
package games.stendhal.server.maps.challengearena.weekly;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

import games.stendhal.server.core.rp.achievement.AchievementNotifier;
import games.stendhal.server.entity.player.Player;

/** Persistent milestones, independent of the weekly bonus and the ranked arena. */
public enum WeeklyChallengeProgress {
	THREE_POTIONS, PRESSURE, TIME_TRIAL, IRON_GUARD,
	NO_POTIONS, HALF_TIME, THREE_WAVES;

	private static final String SLOT = "challenge_arena_weekly_wins";

	static void record(final Player player, final WeeklyChallengeProgress victory,
			final WeeklyChallengeProgress... feats) {
		final Set<String> progress = saved(player);
		boolean changed = progress.add(victory.name());
		for (final WeeklyChallengeProgress feat : feats) {
			changed |= progress.add(feat.name());
		}
		if (changed) {
			player.setQuest(SLOT, String.join(";", progress));
			AchievementNotifier.get().onChallengeArenaVictory(player);
		}
	}

	public boolean reached(final Player player) {
		return saved(player).contains(name());
	}

	public static boolean wonAllChallenges(final Player player) {
		final Set<String> progress = saved(player);
		return progress.contains(THREE_POTIONS.name()) && progress.contains(PRESSURE.name())
				&& progress.contains(TIME_TRIAL.name()) && progress.contains(IRON_GUARD.name());
	}

	private static Set<String> saved(final Player player) {
		final String state = player.getQuest(SLOT);
		return state == null || state.isEmpty() ? new LinkedHashSet<>()
				: new LinkedHashSet<>(Arrays.asList(state.split(";")));
	}
}
