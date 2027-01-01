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
import games.stendhal.common.Constants;
import games.stendhal.common.EquipActionConsts;
import games.stendhal.common.MarkedScrollLabel;
import games.stendhal.server.core.rp.achievement.AchievementNotifier;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.scroll.MarkedScroll;
import games.stendhal.server.entity.player.Player;
import marauroa.common.game.RPAction;

/** Rename a carried marked scroll without changing its teleport destination. */
public final class RenameScrollAction implements ActionListener {
	private static final List<String> CARRYING_SLOTS = Arrays.asList(Constants.CARRYING_SLOTS);

	@Override
	public void onAction(final Player player, final RPAction action) {
		if (!action.has("label")) {
			return;
		}
		final Item item = ItemAccessPermissions.findCarriedItem(player, action,
				CARRYING_SLOTS, EquipActionConsts.MAX_CONTAINED_DEPTH);
		if (!(item instanceof MarkedScroll)
				|| !"scroll".equals(item.getItemClass())
				|| !"marked".equals(item.getItemSubclass())
				|| !item.isContained()
				|| item.getContainerBaseOwner() != player
				|| !ItemAccessPermissions.mayAccessContainedEntity(player, item)
				|| ItemAccessPermissions.isItemBoundToOtherPlayer(player, item)) {
			return;
		}
		final String label = action.get("label");
		if (!MarkedScrollLabel.isValid(label)) {
			player.sendPrivateText("Limit nazwy to 32 znaki. Nazwa nie może zawierać < > # § ani znaków sterujących.");
			return;
		}
		((MarkedScroll) item).setScrollLabel(label);
		if (!MarkedScrollLabel.getLabel(item).isEmpty()) {
			AchievementNotifier.get().onScrollNamed(player);
		}
		player.notifyWorldAboutChanges();
	}
}
