/***************************************************************************
 *                     Copyright © 2020 - Arianne                          *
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

import java.util.Arrays;
import java.util.Collection;

import games.stendhal.server.core.rp.achievement.Achievement;
import games.stendhal.server.core.rp.achievement.Category;

public class ExperienceATKAchievementFactory extends AbstractAchievementFactory {
	@Override
	public Collection<Achievement> createAchievements() {
		return Arrays.asList(
				createStatLevelAchievement("atk", "ATK", 25, "Początkujący Napastnik", Achievement.EASY_BASE_SCORE),
				createStatLevelAchievement("atk", "ATK", 50, "Napastnik", Achievement.EASY_BASE_SCORE),
				createStatLevelAchievement("atk", "ATK", 75, "Zaawansowany Napastnik", Achievement.MEDIUM_BASE_SCORE),
				createStatLevelAchievement("atk", "ATK", 100, "Ekspert Ataku", Achievement.MEDIUM_BASE_SCORE),
				createStatLevelAchievement("atk", "ATK", 150, "Mistrz Ataku", Achievement.HARD_BASE_SCORE));
	}

	@Override
	protected Category getCategory() {
		return Category.EXPERIENCE_ATK;
	}
}
