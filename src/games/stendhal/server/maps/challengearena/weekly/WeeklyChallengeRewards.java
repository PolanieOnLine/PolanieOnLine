/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena.weekly;

import java.util.EnumMap;
import java.util.Map;

import games.stendhal.common.Rand;
import games.stendhal.server.core.rule.rarity.ItemAffixRerollService;
import games.stendhal.server.maps.challengearena.ChallengeArenaTier;

/** Bonus for a first win, including the odds shown before entering the arena. */
public final class WeeklyChallengeRewards {
	private static final String[] BASIC = {"sztabka żelaza", "sztabka srebra", "kryształ ametystu"};
	private static final String[] ADVANCED = {"sztabka złota", "kryształ rubinu", "kryształ obsydianu"};
	private static final String[] MASTER = {"sztabka mithrilu", "kryształ diamentu", "pióro serafina"};

	private static final Map<ChallengeArenaTier, WeeklyChallengeRewards> BY_TIER = new EnumMap<>(ChallengeArenaTier.class);
	static {
		// Difficulty, XP, glyph fragments, stone chance, materials and their quantities.
		BY_TIER.put(ChallengeArenaTier.TRIAL, new WeeklyChallengeRewards(50_000, 1, 0, BASIC, 6, 3, 2));
		BY_TIER.put(ChallengeArenaTier.SKIRMISH, new WeeklyChallengeRewards(100_000, 1, 0, BASIC, 10, 5, 3));
		BY_TIER.put(ChallengeArenaTier.HUNTER, new WeeklyChallengeRewards(250_000, 2, 0, ADVANCED, 4, 2, 2));
		BY_TIER.put(ChallengeArenaTier.VETERAN, new WeeklyChallengeRewards(500_000, 2, 3, ADVANCED, 6, 3, 3));
		BY_TIER.put(ChallengeArenaTier.CHAMPION, new WeeklyChallengeRewards(1_000_000, 3, 5, MASTER, 2, 2, 1));
		BY_TIER.put(ChallengeArenaTier.LEGEND, new WeeklyChallengeRewards(2_000_000, 4, 8, MASTER, 3, 3, 2));
	}

	private final int xp;
	private final int fragments;
	private final int stoneChance;
	private final String[] materials;
	private final int[] quantities;

	private WeeklyChallengeRewards(final int xp, final int fragments, final int stoneChance,
			final String[] materials, final int... quantities) {
		this.xp = xp;
		this.fragments = fragments;
		this.stoneChance = stoneChance;
		this.materials = materials;
		this.quantities = quantities;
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
		final String materialsDescription = "Losujesz też pakiet materiałów.";
		final String stoneDescription = stoneChance == 0 ? ""
				: " Szansa na kamień przemiany zamiast materiałów: " + stoneChance + "%.";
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
		return new Loot(materials[materialRoll], quantities[materialRoll]);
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
