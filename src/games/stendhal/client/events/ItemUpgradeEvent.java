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
import games.stendhal.client.gui.ItemUpgradeWindow;

/** Opens or refreshes the desktop item-upgrade window. */
final class ItemUpgradeEvent extends Event<Entity> {
	@Override
	public void execute() {
		ItemUpgradeWindow.show(event);
	}
}
