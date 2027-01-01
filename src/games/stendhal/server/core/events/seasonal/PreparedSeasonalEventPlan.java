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
package games.stendhal.server.core.events.seasonal;

/**
 * Already prepared runtime state for one seasonal event.
 *
 * Implementations may parse XML/TMX and validate resources while they are
 * prepared, but {@link #apply()} must only mutate the live world using data
 * which has already been prepared.
 */
abstract class PreparedSeasonalEventPlan {
	private final boolean enabled;

	PreparedSeasonalEventPlan(final boolean enabled) {
		this.enabled = enabled;
	}

	final boolean isEnabled() {
		return enabled;
	}

	abstract void apply() throws Exception;
}
