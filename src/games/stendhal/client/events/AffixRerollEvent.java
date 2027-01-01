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
package games.stendhal.client.events;

import games.stendhal.client.entity.Entity;
import games.stendhal.client.gui.AffixRerollWindow;

/** Receives private Przemir service state for the current player. */
final class AffixRerollEvent extends Event<Entity> {
	@Override
	public void execute() {
		AffixRerollWindow.show(event, entity.getRPObject());
	}
}
