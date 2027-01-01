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

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import games.stendhal.common.MarkedScrollLabel;
import games.stendhal.common.parser.Sentence;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.scroll.MarkedScroll;
import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.player.Player;

/** Counts carried scrolls whose names and destinations are both distinct. */
public final class NamedScrollsCondition implements ChatCondition {
	private final int count;

	public NamedScrollsCondition(final int count) {
		this.count = count;
	}

	@Override
	public boolean fire(final Player player, final Sentence sentence, final Entity npc) {
		final Map<String, Set<String>> destinations = new HashMap<>();
		for (final Item item : player.getAllEquipped("zwój zapisany")) {
			if (!(item instanceof MarkedScroll) || item.getItemData() == null) {
				continue;
			}
			final String label = MarkedScrollLabel.getLabel(item);
			final String destination = item.getItemData().trim().replaceAll("\\s+", " ");
			if (!label.isEmpty() && destination.matches("\\S+ -?\\d+ -?\\d+")) {
				destinations.computeIfAbsent(label.toLowerCase(Locale.ROOT), key -> new HashSet<>()).add(destination);
			}
		}
		if (destinations.size() < count) {
			return false;
		}
		final Map<String, String> assigned = new HashMap<>();
		for (final String name : destinations.keySet()) {
			if (assignDestination(name, destinations, assigned, new HashSet<>()) && assigned.size() == count) {
				return true;
			}
		}
		return false;
	}

	/** If a destination is already used, try another scroll with the previous name. */
	private boolean assignDestination(final String name, final Map<String, Set<String>> destinations,
			final Map<String, String> assigned, final Set<String> visited) {
		for (final String destination : destinations.get(name)) {
			if (!visited.add(destination)) {
				continue;
			}
			final String previous = assigned.get(destination);
			if (previous == null || assignDestination(previous, destinations, assigned, visited)) {
				assigned.put(destination, name);
				return true;
			}
		}
		return false;
	}
}
