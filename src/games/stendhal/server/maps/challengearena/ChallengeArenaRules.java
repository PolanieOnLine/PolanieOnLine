/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena;

import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.player.Player;

/** Optional combat rules for a single arena run. */
public interface ChallengeArenaRules {
	ChallengeArenaRules STANDARD = new ChallengeArenaRules() { };

	default String description() {
		return "";
	}

	default String description(final ChallengeArenaTier tier) {
		return description();
	}

	default long timeLimitMillis(final ChallengeArenaTier tier) {
		return 0L;
	}

	default void prepareCreature(final Creature creature) {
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
