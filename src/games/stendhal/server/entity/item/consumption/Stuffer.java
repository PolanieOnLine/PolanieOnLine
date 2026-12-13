/* $Id$ */
/***************************************************************************
 *                   (C) Copyright 2003-2010 - Stendhal                    *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.entity.item.consumption;

import games.stendhal.server.core.rule.glyph.GlyphRecoveryService;
import games.stendhal.server.core.rule.damage.LifeTideService;
import games.stendhal.server.core.rule.damage.EquipmentUtilityAffixService;
import games.stendhal.server.entity.item.ConsumableItem;
import games.stendhal.server.entity.item.Potion;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.ChallengeArenaEngine;
import games.stendhal.server.maps.challengearena.ChallengeArenaManager;

class Stuffer implements Feeder {

	@Override
	public boolean feed(final ConsumableItem item, final Player player) {
		if (item instanceof Potion && (item.getQuantity() <= 0 || item.getAmount() <= 0
				|| player.getHP() <= 0 || player.has("dead"))) {
			return false;
		}
		final ChallengeArenaEngine arena = item.getAmount() > 0
				? ChallengeArenaManager.getPotionLimitedRun(player) : null;
		if (arena != null && !arena.canUseHealingPotion()) {
			return false;
		}
		final ConsumableItem used = EquipmentUtilityAffixService.conserveHealingPotion(player, item)
				? item : (ConsumableItem) item.splitOff(1);
		if (used == null) {
			return false;
		}
		LifeTideService.healFromPotion(player, GlyphRecoveryService.boostConsumableHealing(player,
				used.getAmount()));
		if (arena != null) {
			arena.recordHealingPotionUse();
		}
		return true;
	}

}
