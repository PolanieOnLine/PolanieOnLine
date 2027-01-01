/***************************************************************************
 *                   (C) Copyright 2003-2019 - Stendhal                    *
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
import games.stendhal.server.core.rp.achievement.condition.PetWeightCondition;
import games.stendhal.server.entity.player.Player;

/**
 * Factory for required weight achievements of pets, or sheep, or goat
 *  
 * @author zekkeq
 */
public class PetsWeightAchievementFactory extends AbstractAchievementFactory {

	@Override
	protected Category getCategory() {
		return Category.WEIGHT;
	}

	@Override
	public Collection<Achievement> createAchievements() {
		final LinkedList<Achievement> achievements = new LinkedList<Achievement>();

		achievements.add(createAchievement(
				"weight.sheep.100", "Wypasiona Owca",
				"Wypasiono owcę do 100 wagi",
				Achievement.EASY_BASE_SCORE, true,
				new PetWeightCondition(Player::getSheep, 100)));
		achievements.add(createAchievement(
				"weight.goat.100", "Wypasiona Koza",
				"Wypasiono kozę do 100 wagi",
				Achievement.EASY_BASE_SCORE, true,
				new PetWeightCondition(Player::getGoat, 100)));
		achievements.add(createAchievement(
				"weight.pet.100", "Duże Zwierzątko",
				"Zwierzątko urosło do 100 wagi",
				Achievement.EASY_BASE_SCORE, true,
				new PetWeightCondition(Player::getPet, 100)));

		return achievements;
	}
}
