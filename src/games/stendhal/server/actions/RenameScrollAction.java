/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.server.actions;

import java.util.Arrays;
import java.util.List;
import games.stendhal.common.Constants;
import games.stendhal.common.EquipActionConsts;
import games.stendhal.common.MarkedScrollLabel;
import games.stendhal.common.constants.Actions;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.item.scroll.MarkedScroll;
import games.stendhal.server.entity.player.Player;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPAction;

/** Rename a carried marked scroll without changing its teleport destination. */
public final class RenameScrollAction implements ActionListener {
	@Override
	public void onAction(final Player player, final RPAction action) {
		if (!action.has(Actions.TARGET_PATH) || !action.has("label")) {
			return;
		}
		if (action.has("zone") && !action.get("zone").equals(player.getZone().getName())) {
			return;
		}
		final List<String> path;
		try {
			path = action.getList(Actions.TARGET_PATH);
		} catch (IllegalArgumentException | ClassCastException exception) {
			return;
		}
		if (path == null || path.size() < 3 || path.size() > 1 + 2 * EquipActionConsts.MAX_CONTAINED_DEPTH || path.size() % 2 == 0
				|| !String.valueOf(player.getID().getObjectID()).equals(path.get(0))
				|| !Arrays.asList(Constants.CARRYING_SLOTS).contains(path.get(1))) {
			return;
		}
		for (int index = 0; index < path.size(); index += 2) {
			try {
				Integer.parseInt(path.get(index));
			} catch (NumberFormatException exception) {
				return;
			}
		}
		// Resolve only carried entity slots, without interpreting arbitrary RP data.
		RPObject target = player;
		for (int index = 1; index < path.size(); index += 2) {
			final String slot = path.get(index);
			if ((index > 1 && !"content".equals(slot)) || !target.hasSlot(slot)) {
				return;
			}
			final RPObject.ID itemId = new RPObject.ID(Integer.parseInt(path.get(index + 1)), "");
			if (!target.getSlot(slot).has(itemId)) {
				return;
			}
			target = target.getSlot(slot).get(itemId);
			if (!(target instanceof Entity)) {
				return;
			}
		}
		final Entity entity = (Entity) target;
		if (!(entity instanceof MarkedScroll)
				|| !"scroll".equals(((MarkedScroll) entity).getItemClass())
				|| !"marked".equals(((MarkedScroll) entity).getItemSubclass())
				|| !entity.isContained()
				|| entity.getContainerBaseOwner() != player
				|| !ItemAccessPermissions.mayAccessContainedEntity(player, entity)
				|| ItemAccessPermissions.isItemBoundToOtherPlayer(player, entity)) {
			return;
		}
		final String label = action.get("label");
		if (!MarkedScrollLabel.isValid(label)) {
			player.sendPrivateText("Nazwa może mieć najwyżej 32 znaki i nie może zawierać znaczników ani znaków sterujących.");
			return;
		}
		((MarkedScroll) entity).setScrollLabel(label);
		player.notifyWorldAboutChanges();
	}
}
