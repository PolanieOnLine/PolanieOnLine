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
package games.stendhal.client.gui.chatlog;

import games.stendhal.common.NotificationType;

public class StandardHeaderedEventLine extends EventLine {

	private final String itemId;

	public StandardHeaderedEventLine(final String header, final String text) {
		this(header, text, null);
	}

	public StandardHeaderedEventLine(final String header, final String text, final String itemId) {
		super(header, text, NotificationType.NORMAL);
		this.itemId = itemId;
	}

	public String getItemId() {
		return itemId;
	}

}
