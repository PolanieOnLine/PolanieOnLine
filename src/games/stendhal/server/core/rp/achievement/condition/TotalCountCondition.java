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

import java.util.function.ToIntBiFunction;

import games.stendhal.common.parser.Sentence;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.player.Player;

/** Checks a single threshold across all listed creatures or items. */
public final class TotalCountCondition implements ChatCondition {
	private final int required;
	private final String[] names;
	private final ToIntBiFunction<Player, String> count;

	private TotalCountCondition(final int required, final String[] names, final ToIntBiFunction<Player, String> count) {
		this.required = required;
		this.names = names.clone();
		this.count = count;
	}

	public static TotalCountCondition kills(final int required, final String... creatures) {
		return new TotalCountCondition(required, creatures,
				(player, name) -> player.getSoloKill(name) + player.getSharedKill(name));
	}

	public static TotalCountCondition purchases(final int required, final String... items) {
		return new TotalCountCondition(required, items, Player::getQuantityOfBoughtItems);
	}

	public static TotalCountCondition sales(final int required, final String... items) {
		return new TotalCountCondition(required, items, Player::getQuantityOfSoldItems);
	}

	public static TotalCountCondition loot(final int required, final String... items) {
		return new TotalCountCondition(required, items, Player::getNumberOfLootsForItem);
	}

	@Override
	public boolean fire(final Player player, final Sentence sentence, final Entity npc) {
		long total = 0;
		for (final String name : names) {
			total += count.applyAsInt(player, name);
		}
		return total >= required;
	}
}
