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

import java.util.Arrays;
import java.util.Collection;

import games.stendhal.common.Constants;
import games.stendhal.server.core.rp.achievement.Achievement;
import games.stendhal.server.core.rp.achievement.Category;
import games.stendhal.server.core.rule.glyph.GlyphCraftingService;
import games.stendhal.server.entity.npc.condition.PlayerProducedNumberOfItemsCondition;
import games.stendhal.server.entity.npc.condition.QuestCompletedCondition;
import games.stendhal.server.entity.player.Player;

public class GlyphAchievementFactory extends AbstractAchievementFactory {
	public static final String ID_LEVEL_THREE = "glyphs.level.3";
	public static final String LEVEL_THREE_SLOT = "glyph_level_three";

	@Override
	protected Category getCategory() {
		return Category.GLYPHS;
	}

	@Override
	public Collection<Achievement> createAchievements() {
		final String[] recipes = GlyphCraftingService.getRecipes().keySet().toArray(new String[0]);
		return Arrays.asList(
				createAchievement("glyphs.workshop", "Runiczny Warsztat",
						"Wytworzono po jednym glifie z każdego przepisu na stole runicznym",
						Achievement.HARD_BASE_SCORE, true, new PlayerProducedNumberOfItemsCondition(1, recipes)),
				createAchievement("glyphs.trio", "Runiczny Tryptyk",
						"Wytworzono glify Peruna, Swaroga i Tytana",
						Achievement.MEDIUM_BASE_SCORE, true,
						new PlayerProducedNumberOfItemsCondition(1, "glif Peruna", "glif Swaroga", "glif Tytana")),
				createAchievement(ID_LEVEL_THREE, "Pierwsza Klasa",
						"Ulepszono glif do poziomu III", Achievement.MEDIUM_BASE_SCORE, true,
						new QuestCompletedCondition(LEVEL_THREE_SLOT)),
				createAchievement("glyphs.altar", "Pełny Ołtarz",
						"Obsadzono jednocześnie wszystkie siedem miejsc na ołtarzu runicznym",
						Achievement.MEDIUM_BASE_SCORE, true,
						(player, sentence, npc) -> hasFullAltar(player)));
	}

	private static boolean hasFullAltar(final Player player) {
		for (final String slot : Constants.RUNE_SLOTS) {
			if (!player.isEquippedItemClass(slot, "glyph")) {
				return false;
			}
		}
		return true;
	}
}
