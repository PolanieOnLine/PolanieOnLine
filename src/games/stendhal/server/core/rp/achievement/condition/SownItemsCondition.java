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
package games.stendhal.server.core.rp.achievement.condition;

import games.stendhal.common.parser.Sentence;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.player.Player;

/** Requires the minimum number of sowings for each listed item. */
public final class SownItemsCondition implements ChatCondition {
	private final int required;
	private final String[] items;

	public SownItemsCondition(final int required, final String... items) {
		this.required = required;
		this.items = items.clone();
	}

	@Override
	public boolean fire(final Player player, final Sentence sentence, final Entity npc) {
		for (final String item : items) {
			if (player.getQuantityOfSownItems(item) < required) {
				return false;
			}
		}
		return true;
	}
}
