/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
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
	private static final String[] FISH_FOR_SALE = {
			"okoń", "makrela", "płotka", "palia alpejska", "błazenek", "pokolec", "pstrąg",
			"dorsz", "skrzydlica", "tuńczyk", "leszcz", "szczupak", "karp", "karp lustrzeń"
	};

	@Override
	protected Category getCategory() {
		return Category.FISHING;
	}

	@Override
	public Collection<Achievement> createAchievements() {
		final List<Achievement> achievements = new ArrayList<>();
		achievements.add(createAchievement(
				"quest.fishing.license", "Z kartą w kieszeni",
				"Zdano obie części egzaminu na kartę rybacką u Santiago",
				Achievement.EASY_BASE_SCORE, true,
				new AndCondition(new QuestCompletedCondition(FishermansLicenseQuiz.QUEST_SLOT),
						new QuestCompletedCondition(FishermansLicenseCollector.QUEST_SLOT))));

		achievements.add(createAchievement(
				"production.fishing.trout", "Z wędki do wędzarni",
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
				ID_FULL_NET, "Pełna sieć",
				"Złowiono łącznie 100 ryb z gatunków występujących w Wiśle",
				Achievement.MEDIUM_BASE_SCORE, true,
				(player, sentence, npc) -> VistulaFishing.totalCatches(player) >= 100));

		achievements.add(createAchievement(
				ID_FISH_ORDERS, "Stały dostawca",
				"Zrealizowano siedem dziennych zamówień na ryby u Miłorada",
				Achievement.EASY_BASE_SCORE, true,
				(player, sentence, npc) -> MiloradFishOrders.completedOrders(player) >= 7));

		// Keep the original identifiers so existing awards follow the new category.
		achievements.add(createAchievement(
				"obtain.fish", "Rybak",
				"Wyłowiono po 15 ryb każdego rodzaju",
				Achievement.MEDIUM_BASE_SCORE, true,
				new PlayerHasHarvestedNumberOfItemsCondition(15,
						"palia alpejska", "błazenek", "dorsz", "makrela", "okoń",
						"skrzydlica", "płotka", "pokolec", "pstrąg")));

		achievements.add(createAchievement(
				"sell.food.fishshop", "Działalność Rybacka",
				"Sprzedano łącznie 1,000 różnych ryb",
				Achievement.MEDIUM_BASE_SCORE, true,
				(player, sentence, npc) -> soldFish(player) >= 1000));
		return achievements;
	}

	private static int soldFish(final Player player) {
		int count = 0;
		for (final String fish : FISH_FOR_SALE) {
			count += player.getQuantityOfSoldItems(fish);
		}
		return count;
	}
}
