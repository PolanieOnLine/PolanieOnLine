/***************************************************************************
 *                   (C) Copyright 2003-2023 - Stendhal                    *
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

import games.stendhal.server.core.rp.achievement.Achievement;
import games.stendhal.server.core.rp.achievement.Category;
import games.stendhal.server.core.rp.achievement.condition.ChildFriendQuestCondition;
import games.stendhal.server.core.rp.achievement.condition.QuestCompletionCountCondition;
import games.stendhal.server.core.rp.achievement.condition.QuestWithPrefixCompletedCondition;
import games.stendhal.server.entity.npc.condition.AndCondition;
import games.stendhal.server.entity.npc.condition.KarmaGreaterThanCondition;
import games.stendhal.server.entity.npc.condition.OrCondition;
import games.stendhal.server.entity.npc.condition.QuestCompletedCondition;
import games.stendhal.server.entity.npc.condition.QuestStartedCondition;
import games.stendhal.server.maps.quests.AGrandfathersWish;
import games.stendhal.server.maps.quests.FindDragons;
import games.stendhal.server.maps.quests.SevenCherubs;

/**
 * Factory for quest achievements
 *
 * @author kymara
 */
public class FriendAchievementFactory extends AbstractAchievementFactory {
	public static final String ID_CHILD_FRIEND = "friend.quests.children";
	public static final String ID_PRIVATE_DETECTIVE = "friend.quests.find";
	public static final String ID_DRAGONS = "friend.quests.dragons";
	public static final String ID_BAD_DREAMS = "friend.quest.dreams";
	public static final String ID_PIZZA_DELIVERY = "friend.quest.pizza";
	public static final String ID_GOOD_SAMARITAN = "friend.karma.250";
	public static final String ID_MERCIFUL = "friend.karma.2000";
	public static final String ID_KILLER = "friend.playerkiller";
	public static final String ID_STILL_BELIEVING = "friend.meet.seasonal";
	public static final String ID_PET_FRIEND = "friend.pet.condition";
	public static final String ID_MARRIAGE = "friend.marriage";

	@Override
	protected Category getCategory() {
		return Category.FRIEND;
	}

	@Override
	public Collection<Achievement> createAchievements() {
		final LinkedList<Achievement> achievements = new LinkedList<Achievement>();

		// Befriend Susi and complete quests for all children
		achievements.add(createAchievement(
				ID_CHILD_FRIEND, "Przyjaciel Dzieci",
				"Ukończono zadania wszystkich dzieci",
				Achievement.MEDIUM_BASE_SCORE, true,
				new AndCondition(
						// Susi Quest is never set to done, therefore we check just if the quest has been started (condition "anyFriends" from FoundGirl.java)
						new QuestStartedCondition("susi"),
						// Help Tad, Semos Town Hall (Medicine for Tad)
						new QuestCompletedCondition("introduce_players"),
						// Plink, Semos Plains North
						new OrCondition(new QuestCompletedCondition("plink_toy"),
								new QuestCompletedCondition("plinks_toy")),
						// Anna, in Ados
						new QuestCompletedCondition("toys_collector"),
						// First completion remains credited when Sally, Annie, Elisabeth,
						// Hughie or Marianne asks for help again.
						new ChildFriendQuestCondition(),
						// Jef, Kirdneh
						new QuestCompletedCondition("find_jefs_mom"),
						// Finn Farmer, George
						new QuestCompletedCondition("coded_message")
						)
				));

		achievements.add(createAchievement(
				ID_BAD_DREAMS, "Spokojny Sen",
				"Pozbyto się złych koszmarów małej dziewczynki Alicji",
				Achievement.EXTREME_BASE_SCORE, true,
				new QuestCompletedCondition("kill_dragons")));

		// quests about finding people
		achievements.add(createAchievement(
				ID_PRIVATE_DETECTIVE, "Prywatny Detektyw",
				"Odnaleziono wszystkie zagubione i ukrywające się aniołki oraz osoby",
				Achievement.HARD_BASE_SCORE, true,
				new AndCondition(
						// Rat Children (Agnus)
						new QuestCompletedCondition("find_rat_kids"),
						// Find Ghosts (Carena)
						new QuestCompletedCondition("find_ghosts"),
						new QuestCompletionCountCondition(new SevenCherubs(), 1),
						// Jef, Kirdneh
						new QuestCompletedCondition("find_jefs_mom"),
						// Elias Breland, Deniran
						new QuestCompletedCondition(AGrandfathersWish.QUEST_SLOT)
					)));

		// quests about finding dragons
		achievements.add(createAchievement(
				ID_DRAGONS, "Przyjaciel Smoków",
				"Odnaleziono wszystkie ukrywające się smoki",
				Achievement.HARD_BASE_SCORE, true,
				new QuestCompletionCountCondition(new FindDragons(), 1)));

		// earn over 250 karma
		achievements.add(createAchievement(
				ID_GOOD_SAMARITAN, "Dobry Samarytanin",
				"Zdobyto 250 karmy",
				Achievement.MEDIUM_BASE_SCORE, true,
				new KarmaGreaterThanCondition(250)));

		achievements.add(createAchievement(
				ID_MERCIFUL, "Człowiek Miłosierny",
				"Zdobyto 2,000 karmy",
				Achievement.HARD_BASE_SCORE, true,
				new KarmaGreaterThanCondition(2000)));

		achievements.add(createAchievement(
				ID_KILLER, "Aberratio Ictus",
				"Zabito innego gracza",
				Achievement.EASY_BASE_SCORE, true,
				(player, sentence, npc) -> player.isBadBoy()));

		// meet Santa Claus, Easter Bunny and Guslarz
		achievements.add(createAchievement(
				ID_STILL_BELIEVING, "Wciąż Wierzy",
				"Napotkano Świętego Mikołaja, zajączka Wielkanocnego i Guślarza",
				Achievement.EASY_BASE_SCORE, true,
				new AndCondition(
							new QuestWithPrefixCompletedCondition("meet_santa_"),
							new QuestWithPrefixCompletedCondition("meet_bunny_"),
							new QuestWithPrefixCompletedCondition("meet_guslarz_"))));

		achievements.add(createAchievement(
				ID_PIZZA_DELIVERY, "Dostawca Pizzy",
				"Rozwieziono pizze w krainie Faiumonii lub Prasłowiańskiej",
				Achievement.EASY_BASE_SCORE, true,
				new OrCondition(
						new QuestCompletedCondition("pizza_delivery"),
						new QuestCompletedCondition("dostawca_pizzy2"))));

		achievements.add(createAchievement(
				ID_MARRIAGE, "Współmałżonkowie",
				"Zawarto więzy małżeńskie",
				Achievement.EASY_BASE_SCORE, true,
				(player, sentence, npc) -> player.hasQuest("spouse")));

		return achievements;
	}
}
