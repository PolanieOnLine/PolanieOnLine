/***************************************************************************
 *                    (C) Copyright 2027 - PolanieOnLine                   *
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import games.stendhal.common.Constants;
import games.stendhal.common.EquipActionConsts;
import games.stendhal.common.constants.Actions;
import games.stendhal.server.actions.chat.PublicChatAction;
import games.stendhal.server.actions.validator.StandardActionValidations;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.ItemTooltipService;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.events.ChatItemPreviewEvent;
import marauroa.common.game.RPAction;

/** Public chat carries only a label and token. The snapshot stays on the server. */
public final class ChatItemAction implements ActionListener {
	private static final List<String> CARRYING_SLOTS = Arrays.asList(Constants.CARRYING_SLOTS);
	private static final int MAX_SNAPSHOTS = 512;
	private final Map<String, String> snapshots = new LinkedHashMap<>();

	static void register() {
		final ChatItemAction shared = new ChatItemAction();
		CommandCenter.register(Actions.SHARE_ITEM, shared);
		CommandCenter.register(Actions.CHAT_ITEM_PREVIEW, shared::preview);
	}

	@Override
	public void onAction(final Player player, final RPAction action) {
		final Item item = ItemAccessPermissions.findCarriedItem(player, action,
				CARRYING_SLOTS, EquipActionConsts.MAX_CONTAINED_DEPTH);
		if (item == null || item.getContainerBaseOwner() != player
				|| !ItemAccessPermissions.mayAccessContainedEntity(player, item)
				|| ItemAccessPermissions.isItemBoundToOtherPlayer(player, item)) {
			return;
		}
		final String label = "[" + item.getName() + "]";
		final RPAction chat = new RPAction();
		chat.put(Actions.TEXT, label);
		if (!StandardActionValidations.CHAT.validateAndInformPlayer(player, chat)) {
			return;
		}
		final String token = UUID.randomUUID().toString();
		snapshots.put(token, ItemTooltipService.snapshot(item, false));
		if (snapshots.size() > MAX_SNAPSHOTS) {
			snapshots.remove(snapshots.keySet().iterator().next());
		}
		PublicChatAction.broadcast(player, label, token);
	}

	private void preview(final Player player, final RPAction action) {
		final String token = action.get("token");
		if (token == null || token.length() != 36) {
			return;
		}
		player.addEvent(new ChatItemPreviewEvent(token, snapshots.get(token)));
		player.notifyWorldAboutChanges();
	}
}
