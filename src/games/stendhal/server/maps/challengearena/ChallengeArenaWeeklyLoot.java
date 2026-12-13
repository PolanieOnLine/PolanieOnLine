/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena;

import games.stendhal.common.Rand;
import games.stendhal.server.core.rule.rarity.ItemAffixRerollService;

/** One item type from the weekly bonus, with a quantity set by difficulty. */
final class ChallengeArenaWeeklyLoot {
	private static final String[] BASIC = {"sztabka żelaza", "sztabka srebra", "kryształ ametystu"};
	private static final String[] ADVANCED = {"sztabka złota", "kryształ rubinu", "kryształ obsydianu"};
	private static final String[] MASTER = {"sztabka mithrilu", "kryształ diamentu", "kryształ ciemnolitu"};

	final String itemName;
	final int quantity;

	private ChallengeArenaWeeklyLoot(final String itemName, final int quantity) {
		this.itemName = itemName;
		this.quantity = quantity;
	}

	static int stoneChance(final ChallengeArenaTier tier) {
		switch (tier) {
			case VETERAN: return 3;
			case CHAMPION: return 5;
			case LEGEND: return 8;
			default: return 0;
		}
	}

	static ChallengeArenaWeeklyLoot roll(final ChallengeArenaTier tier) {
		return roll(tier, Rand.rand(100), Rand.rand(3));
	}

	static ChallengeArenaWeeklyLoot roll(final ChallengeArenaTier tier, final int specialRoll,
			final int materialRoll) {
		if (specialRoll < stoneChance(tier)) {
			return new ChallengeArenaWeeklyLoot(ItemAffixRerollService.STONE, 1);
		}
		switch (tier) {
			case SKIRMISH: return material(BASIC, materialRoll, 10, 5, 3);
			case HUNTER: return material(ADVANCED, materialRoll, 4, 2, 2);
			case VETERAN: return material(ADVANCED, materialRoll, 6, 3, 3);
			case CHAMPION: return material(MASTER, materialRoll, 2, 2, 1);
			case LEGEND: return material(MASTER, materialRoll, 3, 3, 2);
			default: return material(BASIC, materialRoll, 6, 3, 2);
		}
	}

	private static ChallengeArenaWeeklyLoot material(final String[] pool, final int roll,
			final int... quantities) {
		return new ChallengeArenaWeeklyLoot(pool[roll], quantities[roll]);
	}
}
