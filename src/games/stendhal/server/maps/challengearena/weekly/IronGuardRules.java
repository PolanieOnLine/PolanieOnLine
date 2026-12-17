/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena.weekly;

import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.maps.challengearena.ChallengeArenaRules;

final class IronGuardRules implements ChallengeArenaRules {
	private static final int ARMOR_PERCENT = 60;

	@Override
	public String description() {
		return "Żelazna straż. Każdy przeciwnik dostaje dodatkowe opancerzenie równe "
				+ ARMOR_PERCENT + "% jego maksymalnych PZ.";
	}

	@Override
	public void prepareCreature(final Creature creature) {
		final long extraArmor = Math.max(1L, Math.round(creature.getBaseHP() * (ARMOR_PERCENT / 100.0)));
		creature.initArmorHP((int) Math.min(Integer.MAX_VALUE, creature.getBaseArmorHP() + extraArmor));
	}
}
