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
package games.stendhal.common;

import marauroa.common.game.RPObject;

/** Availability is published by the server, independently of the client's clock. */
public final class AdventCalendarAccess {
	public static final String ATTRIBUTE = "advent_calendar_available";

	private AdventCalendarAccess() {
	}

	public static boolean isAvailable(final RPObject player) {
		return player != null && player.has(ATTRIBUTE) && player.getInt(ATTRIBUTE) == 1;
	}
}
