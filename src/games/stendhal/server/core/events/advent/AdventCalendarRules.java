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
package games.stendhal.server.core.events.advent;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Calendar dates are always interpreted in Polish civil time. */
public final class AdventCalendarRules {

	public static final ZoneId TIME_ZONE = ZoneId.of("Europe/Warsaw");
	static final int CATCH_UP_DAYS = 1;

	private AdventCalendarRules() {
	}

	public static LocalDate dateAt(final Instant instant) {
		return instant.atZone(TIME_ZONE).toLocalDate();
	}

	public static String state(final LocalDate today, final int day, final int claimedMask) {
		return state(today, day, claimedMask, false);
	}

	static String state(final LocalDate today, final int day, final int claimedMask, final boolean debug) {
		if (day < 1 || day > 24) {
			return "invalid";
		}
		if ((claimedMask & (1 << (day - 1))) != 0) {
			return "claimed";
		}
		if (debug) {
			return "available";
		}
		if (today.getMonthValue() != 12 || today.getDayOfMonth() < day) {
			return "future";
		}
		return today.getDayOfMonth() - day <= CATCH_UP_DAYS ? "available" : "expired";
	}
}
