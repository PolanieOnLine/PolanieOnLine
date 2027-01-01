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

public class ExperienceMININGAchievementFactory extends AbstractAchievementFactory {
	@Override
	public Collection<Achievement> createAchievements() {
		return Arrays.asList(
				createStatLevelAchievement("mining", "górnictwa", 20, "Obeznanie z Kilofem", Achievement.EASY_BASE_SCORE),
				createStatLevelAchievement("mining", "górnictwa", 40, "Kilofioza", Achievement.EASY_BASE_SCORE),
				createStatLevelAchievement("mining", "górnictwa", 60, "Zaawansowany Kopacz", Achievement.MEDIUM_BASE_SCORE));
	}

	@Override
	protected Category getCategory() {
		return Category.EXPERIENCE_MINING;
	}
}
