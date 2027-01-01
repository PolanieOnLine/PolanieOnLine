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
package games.stendhal.server.actions;

import java.util.Arrays;
import java.util.List;

import games.stendhal.server.entity.item.FoodMill;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.player.Player;
import marauroa.common.game.RPAction;

/** Batch use of a carried scroll eraser, addressed by its exact hand slot. */
public final class CleanScrollsAction extends UseAction {
	private static final List<String> HANDS = Arrays.asList("lhand", "rhand");

	@Override
	public void onAction(final Player player, final RPAction action) {
		final Item item = ItemAccessPermissions.findCarriedItem(player, action, HANDS, 1);
		if (!(item instanceof FoodMill) || isItemBoundToOtherPlayer(player, item)
				|| isItemMinUse(player, item) || isInJailZone(player, item)) {
			return;
		}
		((FoodMill) item).clearAllScrolls(player);
	}
}
