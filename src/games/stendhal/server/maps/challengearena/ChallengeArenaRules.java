/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena;

import games.stendhal.server.entity.player.Player;

/** Optional combat rules for a single arena run. */
public interface ChallengeArenaRules {
	ChallengeArenaRules STANDARD = new ChallengeArenaRules() { };

	default String description() {
		return "";
	}

	/** Zero waits for all living opponents to be defeated before starting another wave. */
	default long waveIntervalMillis() {
		return 0L;
	}

	default boolean canUseHealingPotion(final Player player) {
		return true;
	}

	/** Called after a successful use, including potions conserved by an affix. */
	default void onHealingPotionUsed(final Player player) {
	}
}
