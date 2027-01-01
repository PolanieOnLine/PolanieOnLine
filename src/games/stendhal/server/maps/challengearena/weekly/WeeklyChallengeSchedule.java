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
package games.stendhal.server.maps.challengearena.weekly;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.function.Supplier;

import games.stendhal.server.maps.challengearena.ChallengeArenaRules;

/** A new rotation starts on its own Monday and leaves earlier editions intact. */
final class WeeklyChallengeSchedule {
	private final NavigableMap<LocalDate, List<Supplier<ChallengeArenaRules>>> rotations = new TreeMap<>();

	@SafeVarargs
	WeeklyChallengeSchedule(final LocalDate firstMonday, final Supplier<ChallengeArenaRules>... rules) {
		addRotation(firstMonday, rules);
	}

	@SafeVarargs
	final WeeklyChallengeSchedule addRotation(final LocalDate firstMonday,
			final Supplier<ChallengeArenaRules>... rules) {
		if (firstMonday.getDayOfWeek() != DayOfWeek.MONDAY || rules.length == 0) {
			throw new IllegalArgumentException("A rotation must start on Monday and contain at least one rule");
		}
		if (rotations.putIfAbsent(firstMonday, Arrays.asList(rules.clone())) != null) {
			throw new IllegalArgumentException("A rotation already starts on " + firstMonday);
		}
		return this;
	}

	Supplier<ChallengeArenaRules> ruleFor(final LocalDate monday) {
		Map.Entry<LocalDate, List<Supplier<ChallengeArenaRules>>> rotation = rotations.floorEntry(monday);
		if (rotation == null) {
			rotation = rotations.firstEntry();
		}
		final long weeks = ChronoUnit.WEEKS.between(rotation.getKey(), monday);
		final List<Supplier<ChallengeArenaRules>> rules = rotation.getValue();
		return rules.get((int) Math.floorMod(weeks, (long) rules.size()));
	}
}
