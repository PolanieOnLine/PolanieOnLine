/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.server.actions;

import java.util.List;

import games.stendhal.common.constants.Actions;
import games.stendhal.server.entity.item.FoodMill;
import games.stendhal.server.entity.player.Player;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPObject;

/** Batch use of a carried scroll eraser, addressed by its exact hand slot. */
public final class CleanScrollsAction extends UseAction {
	@Override
	public void onAction(final Player player, final RPAction action) {
		if (!action.has(Actions.TARGET_PATH) || (action.has("zone")
				&& !action.get("zone").equals(player.getZone().getName()))) {
			return;
		}
		final List<String> path;
		try {
			path = action.getList(Actions.TARGET_PATH);
		} catch (IllegalArgumentException | ClassCastException exception) {
			return;
		}
		if (path == null || path.size() != 3
				|| !String.valueOf(player.getID().getObjectID()).equals(path.get(0))
				|| !("lhand".equals(path.get(1)) || "rhand".equals(path.get(1)))) {
			return;
		}
		final RPObject.ID id;
		try {
			id = new RPObject.ID(Integer.parseInt(path.get(2)), "");
		} catch (NumberFormatException exception) {
			return;
		}
		if (!player.getSlot(path.get(1)).has(id)) {
			return;
		}
		final RPObject object = player.getSlot(path.get(1)).get(id);
		if (!(object instanceof FoodMill) || isItemBoundToOtherPlayer(player, object)
				|| isItemMinUse(player, object)) {
			return;
		}
		final String zone = player.getZone().getName();
		if (zone.endsWith("_jail") || zone.endsWith("_afterlife")) {
			player.sendPrivateText("Ze względów bezpieczeństwa przedmioty nie mogą być tutaj używane.");
			return;
		}
		((FoodMill) object).clearAllScrolls(player);
	}
}
