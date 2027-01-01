/***************************************************************************
 *                   (C) Copyright 2003-2022 - Stendhal                    *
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
import java.util.Locale;

import games.stendhal.common.constants.Testing;
import games.stendhal.server.core.rp.achievement.Achievement;
import games.stendhal.server.core.rp.achievement.Category;
import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.npc.condition.ComparisonOperator;
import games.stendhal.server.entity.npc.condition.PlayerStatLevelCondition;

/**
 * Factory class for achievements creation with a fixed category
 *
 * @author madmetzger
 */
public abstract class AbstractAchievementFactory {
	/**
	 * @return the category the factory should use
	 */
	protected abstract Category getCategory();

	/**
	 * Creates a collection of achievements
	 *
	 * @return the achievments
	 */
	public abstract Collection<Achievement> createAchievements();

	/**
	 * Creates a single achievement
	 * @param identifier
	 * @param title
	 * @param description
	 * @param score
     * @param active
	 * @param condition
	 * @return the new Achievement
	 */
	protected Achievement createAchievement(String identifier, String title, String description, int score, boolean active, ChatCondition condition) {
		return new Achievement(identifier, title, getCategory(), description, score, active, condition);
	}

	protected Achievement createStatLevelAchievement(final String stat, final String label, final int level,
			final String title, final int score) {
		final String id = String.format(Locale.ROOT, "%s.level.%03d", stat, level);
		final String description = "Osiągnięto " + level + " poziom " + label;
		return createAchievement(id, title, description, score, true,
				new PlayerStatLevelCondition(stat, ComparisonOperator.GREATER_OR_EQUALS, level));
	}

	/**
	 * Create a list of all known achievement factories
	 * @return the list of factories
	 */
	public static List<AbstractAchievementFactory> createFactories() {
		List<AbstractAchievementFactory> list = new LinkedList<AbstractAchievementFactory>();
		//add new created factories here
		list.add(new AdosItemQuestAchievementsFactory());
		list.add(new AgeAchievementFactory());
		list.add(new DeathmatchAchievementFactory());
		list.add(new ExperienceAchievementFactory());
		list.add(new ExperienceDEFAchievementFactory());
		list.add(new ExperienceATKAchievementFactory());
		list.add(new ExperienceMININGAchievementFactory());
		if (Testing.COMBAT) {
			list.add(new ExperienceRATKAchievementFactory());
		}
		list.add(new FightingAchievementFactory());
		list.add(new ChallengeArenaAchievementFactory());
		list.add(new FriendAchievementFactory());
		list.add(new InteriorZoneAchievementFactory());
		list.add(new ItemAchievementFactory());
		list.add(new ItemSetsAchievementFactory());
		list.add(new ItemUpgradesAchievementFactory());
		list.add(new ObtainAchievementsFactory());
		list.add(new FishingAchievementFactory());
		list.add(new GlyphAchievementFactory());
		list.add(new OutsideZoneAchievementFactory());
		list.add(new PetsWeightAchievementFactory());
		list.add(new ProductionAchievementFactory());
		list.add(new QuestAchievementFactory());
		list.add(new SemosMonsterQuestAchievementFactory());
		list.add(new UndergroundZoneAchievementFactory());
		list.add(new KirdnehItemAchievementFactory());
		list.add(new KuzniceMonsterQuestAchievementFactory());
		list.add(new MithrilbourghEnemyArmyAchievementFactory());
		list.add(new CommerceAchievementFactory());
		list.add(new KillBlordroughsAchievementFactory());
		list.add(new ZakopaneItemQuestAchievementsFactory());
		list.add(new GdanskJewelleryQuestAchievementFactory());
		list.add(new RebornAchievementFactory());
		list.add(new CiupagaAchievementFactory());
		return list;
	}
}
