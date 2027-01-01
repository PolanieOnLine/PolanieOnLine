/***************************************************************************
 *                    (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena.weekly;

import java.util.EnumMap;
import java.util.Map;

import games.stendhal.common.Rand;
import games.stendhal.server.core.rule.rarity.ItemAffixRerollService;
import games.stendhal.server.maps.challengearena.ChallengeArenaTier;

/** Bonus for a first win, including the odds shown before entering the arena. */
public final class WeeklyChallengeRewards {
	private static final Map<ChallengeArenaTier, WeeklyChallengeRewards> BY_TIER = new EnumMap<>(ChallengeArenaTier.class);
	static {
		// Difficulty, XP, glyph fragments, stone chance, then the possible material rewards.
		BY_TIER.put(ChallengeArenaTier.TRIAL, new WeeklyChallengeRewards(50_000, 1, 0,
				new Loot("sztabka żelaza", 6), new Loot("sztabka srebra", 3), new Loot("kryształ ametystu", 2)));
		BY_TIER.put(ChallengeArenaTier.SKIRMISH, new WeeklyChallengeRewards(100_000, 1, 0,
				new Loot("sztabka żelaza", 10), new Loot("sztabka srebra", 5), new Loot("kryształ ametystu", 3)));
		BY_TIER.put(ChallengeArenaTier.HUNTER, new WeeklyChallengeRewards(250_000, 2, 0,
				new Loot("sztabka złota", 4), new Loot("kryształ rubinu", 2), new Loot("kryształ obsydianu", 2)));
		BY_TIER.put(ChallengeArenaTier.VETERAN, new WeeklyChallengeRewards(500_000, 2, 3,
				new Loot("sztabka złota", 6), new Loot("kryształ rubinu", 3), new Loot("kryształ obsydianu", 3)));
		BY_TIER.put(ChallengeArenaTier.CHAMPION, new WeeklyChallengeRewards(1_000_000, 3, 5,
				new Loot("sztabka mithrilu", 2), new Loot("kryształ diamentu", 2), new Loot("pióro serafina", 1)));
		BY_TIER.put(ChallengeArenaTier.LEGEND, new WeeklyChallengeRewards(2_000_000, 4, 8,
				new Loot("sztabka mithrilu", 3), new Loot("kryształ diamentu", 3), new Loot("pióro serafina", 2)));
	}

	private final int xp;
	private final int fragments;
	private final int stoneChance;
	private final Loot[] materials;

	private WeeklyChallengeRewards(final int xp, final int fragments, final int stoneChance,
			final Loot... materials) {
		this.xp = xp;
		this.fragments = fragments;
		this.stoneChance = stoneChance;
		this.materials = materials;
	}

	static WeeklyChallengeRewards forTier(final ChallengeArenaTier tier) {
		return BY_TIER.get(tier);
	}

	public int getXp() {
		return xp;
	}

	public int getFragments() {
		return fragments;
	}

	String description() {
		final String materialsDescription = "Dostaniesz też losowy pakiet materiałów.";
		final String stoneDescription = stoneChance == 0 ? ""
				: " Masz " + stoneChance + "% szans na kamień przemiany zamiast materiałów.";
		return "Premia za pierwsze zwycięstwo w tej edycji: " + xp
				+ " PD. Fragmenty glifu: " + fragments + ". " + materialsDescription + stoneDescription;
	}

	public Loot drawLoot() {
		return drawLoot(Rand.rand(100), Rand.rand(materials.length));
	}

	Loot drawLoot(final int specialRoll, final int materialRoll) {
		if (specialRoll < stoneChance) {
			return new Loot(ItemAffixRerollService.STONE, 1);
		}
		return materials[materialRoll];
	}

	public static final class Loot {
		private final String itemName;
		private final int quantity;

		private Loot(final String itemName, final int quantity) {
			this.itemName = itemName;
			this.quantity = quantity;
		}

		public String getItemName() {
			return itemName;
		}

		public int getQuantity() {
			return quantity;
		}
	}
}
