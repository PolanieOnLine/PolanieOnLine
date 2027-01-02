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
package games.stendhal.server.maps.river;

import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

import games.stendhal.common.Rand;
import games.stendhal.server.core.config.ZoneConfigurator;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.mapstuff.useable.FishSource;
import games.stendhal.server.entity.player.Player;

public class VistulaFishing implements ZoneConfigurator {
	private static final NavigableMap<Integer, String> CATCHES = new TreeMap<>();

	static {
		CATCHES.put(30, "płotka");
		CATCHES.put(55, "okoń");
		CATCHES.put(70, "leszcz");
		CATCHES.put(82, "pstrąg");
		CATCHES.put(92, "karp");
		CATCHES.put(97, "szczupak");
		CATCHES.put(100, "karp lustrzeń");
	}

	@Override
	public void configureZone(final StendhalRPZone zone, final Map<String, String> attributes) {
		for (final String point : attributes.get("water").trim().split("\\s+")) {
			final String[] coordinates = point.split(",");
			final FishSource water = new FishSource(() -> chooseFish(Rand.roll1D100()));
			water.setPosition(Integer.parseInt(coordinates[0]), Integer.parseInt(coordinates[1]));
			zone.add(water);
		}
	}

	/** The deeper water at the end of the pier favours pike and mirror carp. */
	static String choosePierFish(final int roll) {
		if (roll > 92) {
			return "karp lustrzeń";
		}
		if (roll > 80) {
			return "szczupak";
		}
		return chooseFish(1 + (roll - 1) * 92 / 80);
	}

	static String chooseFish(final int roll) {
		return CATCHES.ceilingEntry(roll).getValue();
	}

	public static String[] species() {
		return CATCHES.values().toArray(new String[0]);
	}

	public static int totalCatches(final Player player) {
		int total = 0;
		for (final String fish : CATCHES.values()) {
			total += player.getQuantityOfHarvestedItems(fish);
		}
		return total;
	}

	/** Use the character's existing harvest counters, including catches before the journal was added. */
	public static String journal(final Player player) {
		int caught = 0;
		final StringBuilder entries = new StringBuilder();
		for (final String fish : CATCHES.values()) {
			final int count = player.getQuantityOfHarvestedItems(fish);
			if (count > 0) {
				caught++;
			}
			entries.append('\n').append(fish).append(": ").append(count);
		}
		return "Złowione gatunki: " + caught + "/" + CATCHES.size() + entries;
	}
}
