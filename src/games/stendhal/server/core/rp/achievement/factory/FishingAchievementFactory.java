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
package games.stendhal.server.core.rp.achievement.factory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import games.stendhal.server.core.rp.achievement.Achievement;
import games.stendhal.server.core.rp.achievement.Category;
import games.stendhal.server.entity.npc.condition.AndCondition;
import games.stendhal.server.entity.npc.condition.PlayerHasHarvestedNumberOfItemsCondition;
import games.stendhal.server.entity.npc.condition.PlayerProducedNumberOfItemsCondition;
import games.stendhal.server.entity.npc.condition.QuestCompletedCondition;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.krakow.sukiennice.MiloradFishOrders;
import games.stendhal.server.maps.quests.FishermansLicenseCollector;
import games.stendhal.server.maps.quests.FishermansLicenseQuiz;
import games.stendhal.server.maps.river.VistulaFishing;

public class FishingAchievementFactory extends AbstractAchievementFactory {
	public static final String ID_VISTULA_FISH = "obtain.fish.vistula";
	public static final String ID_FULL_NET = "obtain.fish.vistula.100";
	public static final String ID_FISH_ORDERS = "sell.food.fishorders";

	@Override
	protected Category getCategory() {
		return Category.FISHING;
	}

	@Override
	public Collection<Achievement> createAchievements() {
		final List<Achievement> achievements = new ArrayList<>();
		achievements.add(createAchievement(
				"quest.fishing.license", "Z Kartą w Kieszeni",
				"Zdano obie części egzaminu na kartę rybacką u Santiago",
				Achievement.EASY_BASE_SCORE, true,
				new AndCondition(new QuestCompletedCondition(FishermansLicenseQuiz.QUEST_SLOT),
						new QuestCompletedCondition(FishermansLicenseCollector.QUEST_SLOT))));

		achievements.add(createAchievement(
				"production.fishing.trout", "Z Wędki do Wędzarni",
				"Złowiono 25 pstrągów i odebrano 25 wędzonych pstrągów",
				Achievement.MEDIUM_BASE_SCORE, true,
				new AndCondition(new PlayerHasHarvestedNumberOfItemsCondition(25, "pstrąg"),
						new PlayerProducedNumberOfItemsCondition(25, "wędzony pstrąg"))));

		achievements.add(createAchievement(
				ID_VISTULA_FISH, "Wędkarz znad Wisły",
				"Złowiono wszystkie siedem gatunków ryb występujących w Wiśle",
				Achievement.EASY_BASE_SCORE, true,
				new PlayerHasHarvestedNumberOfItemsCondition(1, VistulaFishing.species())));

		achievements.add(createAchievement(
				ID_FULL_NET, "Pełna Sieć",
				"Złowiono łącznie 100 ryb z gatunków występujących w Wiśle",
				Achievement.MEDIUM_BASE_SCORE, true,
				(player, sentence, npc) -> VistulaFishing.totalCatches(player) >= 100));

		achievements.add(createAchievement(
				ID_FISH_ORDERS, "Stały Dostawca",
				"Zrealizowano siedem dziennych zamówień na ryby u Miłorada",
				Achievement.EASY_BASE_SCORE, true,
				(player, sentence, npc) -> MiloradFishOrders.completedOrders(player) >= 7));

		achievements.add(createAchievement(
				"obtain.fish", "Rybak",
				"Wyłowiono po 15 ryb każdego rodzaju",
				Achievement.MEDIUM_BASE_SCORE, true,
				new PlayerHasHarvestedNumberOfItemsCondition(15,
						"palia alpejska", "błazenek", "dorsz", "makrela", "okoń",
						"skrzydlica", "płotka", "pokolec", "pstrąg")));

		return achievements;
	}
}
