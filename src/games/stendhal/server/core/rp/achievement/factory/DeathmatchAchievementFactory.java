/***************************************************************************
 *                    Copyright © 2003-2022 - Arianne                      *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.core.rp.achievement.factory;

import java.util.Collection;
import java.util.LinkedList;
import java.util.List;

import games.stendhal.server.core.rp.achievement.Achievement;
import games.stendhal.server.core.rp.achievement.Category;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.npc.condition.QuestStateGreaterThanCondition;

/**
 * Deathmatch related achievements.
 */
public class DeathmatchAchievementFactory extends AbstractAchievementFactory {
	public static final String HELPER_SLOT = "deathmatch_helper";
	public static final String SOLOER_SLOT = "deathmatch_soloer";
	public static final String WINS_SLOT = "deathmatch_wins";

	public static final String ID_HELPER_25 = "deathmatch.helper.0025";
	public static final String ID_HELPER_50 = "deathmatch.helper.0050";
	public static final String ID_HELPER_100 = "deathmatch.helper.0100";
	public static final String ID_SOLO_5 = "deathmatch.solo.0005";
	public static final String ID_HELM_MAX = "deathmatch.helmet.0124";

	@Override
	protected Category getCategory() {
		return Category.DEATHMATCH;
	}

	@Override
	public Collection<Achievement> createAchievements() {
		final List<Achievement> achievements = new LinkedList<Achievement>();

		achievements.add(createAchievement(
				"deathmatch.001", "Pachołek",
				"Zawalczono swoją pierwszą rundę na deathmatchu",
				Achievement.EASY_BASE_SCORE, true,
				rounds(WINS_SLOT, 1)));

		achievements.add(createAchievement(
				"deathmatch.025", "Gladiator",
				"Zawalczono 25 rund na deathmatchu",
				Achievement.MEDIUM_BASE_SCORE, true,
				rounds(WINS_SLOT, 25)));

		achievements.add(createAchievement(
				"deathmatch.050", "Postrach Areny",
				"Zawalczono 50 rund na deathmatchu",
				Achievement.HARD_BASE_SCORE, true,
				rounds(WINS_SLOT, 50)));

		achievements.add(createAchievement(
				"quest.deathmatch.frequenter", "Bywalec Deathmatchu",
				"Zdobyto 20,000 punktów na arenie deathmatch",
				Achievement.EASY_BASE_SCORE, true,
				new QuestStateGreaterThanCondition("deathmatch_score", 0, 20000)));

		achievements.add(createAchievement(
				"quest.deathmatch", "Bohater Deathmatchu",
				"Zdobyto 100,000 punktów na arenie deathmatch",
				Achievement.MEDIUM_BASE_SCORE, true,
				new QuestStateGreaterThanCondition("deathmatch_score", 0, 100000)));

		achievements.add(createAchievement(
				"quest.deathmatch.king", "Król Deathmatchu",
				"Zdobyto 500,000 punktów na arenie deathmatch",
				Achievement.HARD_BASE_SCORE, true,
				new QuestStateGreaterThanCondition("deathmatch_score", 0, 500000)));

		achievements.add(createAchievement(
				"quest.deathmatch.legend", "Legenda Deathmatchu",
				"Zdobyto 1,000,000 punktów na arenie deathmatch",
				Achievement.EXTREME_BASE_SCORE, true,
				new QuestStateGreaterThanCondition("deathmatch_score", 0, 1000000)));

		achievements.add(createAchievement(
				ID_HELPER_25, "Pomocnik w Deathmatchu",
				"Wspierano innych graczy w 25 rundach deathmatchu",
				Achievement.EASY_BASE_SCORE, true,
				rounds(HELPER_SLOT, 25)));

		achievements.add(createAchievement(
				ID_HELPER_50, "Kompan w Deathmatchu",
				"Wspierano innych graczy w 50 rundach deathmatchu",
				Achievement.EASY_BASE_SCORE, true,
				rounds(HELPER_SLOT, 50)));

		achievements.add(createAchievement(
				ID_HELPER_100, "Eskortnik w Deathmatchu",
				"Wspierano innych graczy w 100 rundach deathmatchu",
				Achievement.MEDIUM_BASE_SCORE, true,
				rounds(HELPER_SLOT, 100)));

		achievements.add(createAchievement(
				ID_SOLO_5, "Wyzwanie Przyjęte",
				"Ukończono 5 rund deathmatchu bez pomocy",
				Achievement.EASY_BASE_SCORE, true,
				rounds(SOLOER_SLOT, 5)));

		achievements.add(createAchievement(
				ID_HELM_MAX, "Determinacja",
				"Zwiększono zdobyczny hełm do maksymalnej obrony",
				Achievement.HARD_BASE_SCORE, true,
				(player, sentence, npc) -> {
					for (final Item helm: player.getAllEquipped("zdobyczny hełm")) {
						if (helm.getDefense() > 123) {
							return true;
						}
					}
					return false;
				}));

		return achievements;
	}

	private static ChatCondition rounds(final String slot, final int required) {
		return new QuestStateGreaterThanCondition(slot, 0, required - 1);
	}
}
