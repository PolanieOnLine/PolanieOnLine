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

import java.util.Collection;
import java.util.LinkedList;

import games.stendhal.server.core.rp.achievement.Achievement;
import games.stendhal.server.core.rp.achievement.Category;
import games.stendhal.server.core.rp.achievement.condition.ArenaVictoryCondition;
import games.stendhal.server.maps.challengearena.ChallengeArenaRewardService;
import games.stendhal.server.maps.challengearena.ChallengeArenaTier;
import games.stendhal.server.maps.challengearena.weekly.WeeklyChallengeProgress;

public class ChallengeArenaAchievementFactory extends AbstractAchievementFactory {
	public static final String ID_ARENA_LEGEND = "fight.arena.legend";

	@Override
	protected Category getCategory() {
		return Category.CHALLENGE_ARENA;
	}

	@Override
	public Collection<Achievement> createAchievements() {
		final LinkedList<Achievement> achievements = new LinkedList<>();

		achievements.add(createAchievement(
				"fight.arena.wins.25", "Stały Bywalec",
				"Wygrano 25 zwykłych prób na Arenie Wyzwań w Tarnowie",
				Achievement.MEDIUM_BASE_SCORE, true,
				(player, sentence, npc) -> ChallengeArenaRewardService.getWins(player) >= 25));

		achievements.add(createAchievement(
				"fight.arena.veteran", "Weteran z Tarnowa",
				"Wygrano 10 zwykłych prób na arenie, w tym przynajmniej jedną na poziomie Weteran lub wyższym",
				Achievement.MEDIUM_BASE_SCORE, true,
				new ArenaVictoryCondition(10, ChallengeArenaTier.VETERAN)));

		achievements.add(createAchievement(
				"fight.arena.speed", "Błyskawiczna Próba",
				"Ukończono zwykłą próbę na poziomie Łowca lub wyższym w mniej niż 7 minut",
				Achievement.HARD_BASE_SCORE, true,
				(player, sentence, npc) -> ChallengeArenaRewardService.hasFastVictory(player)));

		achievements.add(createAchievement(
				"fight.arena.shieldless", "Z Jedną Ręką za Plecami",
				"Wygrano zwykłą próbę na poziomie Weteran lub wyższym bez tarczy przez całą walkę",
				Achievement.HARD_BASE_SCORE, true,
				(player, sentence, npc) -> ChallengeArenaRewardService.hasShieldlessVictory(player)));

		achievements.add(createAchievement(
				"fight.arena.weekly.no_potions", "Bez Kropli",
				"Wygrano wyzwanie „Trzy eliksiry” bez użycia eliksiru leczniczego",
				Achievement.HARD_BASE_SCORE, true,
				(player, sentence, npc) -> WeeklyChallengeProgress.NO_POTIONS.reached(player)));

		achievements.add(createAchievement(
				"fight.arena.weekly.all", "Cztery Tygodnie Chwały",
				"Wygrano wszystkie cztery wyzwania tygodniowe na Arenie Wyzwań w Tarnowie",
				Achievement.HARD_BASE_SCORE, true,
				(player, sentence, npc) -> WeeklyChallengeProgress.wonAllChallenges(player)));

		achievements.add(createAchievement(
				"fight.arena.weekly.half_time", "Z Zapasem Czasu",
				"Ukończono „Wyścig z czasem” przed upływem połowy limitu",
				Achievement.HARD_BASE_SCORE, true,
				(player, sentence, npc) -> WeeklyChallengeProgress.HALF_TIME.reached(player)));

		achievements.add(createAchievement(
				"fight.arena.weekly.three_waves", "Nie ma Odwrotu",
				"Wygrano „Napór” po walce z przeciwnikami z trzech fal jednocześnie",
				Achievement.HARD_BASE_SCORE, true,
				(player, sentence, npc) -> WeeklyChallengeProgress.THREE_WAVES.reached(player)));

		achievements.add(createAchievement(
				ID_ARENA_LEGEND, "Pogromca Areny",
				"Wygrano zwykłą próbę na poziomie Legenda na Arenie Wyzwań w Tarnowie",
				Achievement.HARD_BASE_SCORE, true,
				new ArenaVictoryCondition(1, ChallengeArenaTier.LEGEND)));

		return achievements;
	}
}
