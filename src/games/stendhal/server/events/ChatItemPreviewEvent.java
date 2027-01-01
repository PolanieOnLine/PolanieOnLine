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
package games.stendhal.server.events;

import games.stendhal.common.constants.Events;
import marauroa.common.game.Definition.DefinitionClass;
import marauroa.common.game.Definition.Type;
import marauroa.common.game.RPClass;
import marauroa.common.game.RPEvent;

/** Only the player who requested the preview receives the item data. */
public final class ChatItemPreviewEvent extends RPEvent {
	public static void generateRPClass() {
		final RPClass event = new RPClass(Events.CHAT_ITEM_PREVIEW);
		event.add(DefinitionClass.ATTRIBUTE, "token", Type.STRING);
		event.add(DefinitionClass.ATTRIBUTE, "snapshot", Type.VERY_LONG_STRING);
	}

	public ChatItemPreviewEvent(final String token, final String snapshot) {
		super(Events.CHAT_ITEM_PREVIEW);
		put("token", token);
		if (snapshot != null) {
			put("snapshot", snapshot);
		}
	}
}
