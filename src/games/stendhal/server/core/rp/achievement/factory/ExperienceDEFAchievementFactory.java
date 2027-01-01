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

public class ExperienceDEFAchievementFactory extends AbstractAchievementFactory {
	@Override
	public Collection<Achievement> createAchievements() {
		return Arrays.asList(
				createStatLevelAchievement("def", "OBR", 25, "Początkujący Obrońca", Achievement.EASY_BASE_SCORE),
				createStatLevelAchievement("def", "OBR", 50, "Obrońca", Achievement.EASY_BASE_SCORE),
				createStatLevelAchievement("def", "OBR", 75, "Zaawansowany Obrońca", Achievement.MEDIUM_BASE_SCORE),
				createStatLevelAchievement("def", "OBR", 100, "Ekspert Obrony", Achievement.MEDIUM_BASE_SCORE),
				createStatLevelAchievement("def", "OBR", 150, "Mistrz Obrony", Achievement.HARD_BASE_SCORE));
	}

	@Override
	protected Category getCategory() {
		return Category.EXPERIENCE_DEF;
	}
}
