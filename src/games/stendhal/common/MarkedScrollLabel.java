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

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import marauroa.common.game.RPObject;

/** Literal, player-provided names of marked scrolls. Never translate these. */
public final class MarkedScrollLabel {
	public static final String ATTRIBUTE = "scroll_label";
	public static final int MAX_LENGTH = 32;
	private static final Pattern LEGACY_DESCRIPTION = Pattern.compile(
			"(?:Jest na nim napisane: |Napis głosi: |Pisze na nim: )\"(.*)\"\\.?\\s*");
	private static final Pattern LEGACY_DESTINATION = Pattern.compile(
			"^[^,]+,-?\\d+,-?\\d+ \\((.*)\\)$");

	private MarkedScrollLabel() {
	}

	public static String getLabel(final RPObject scroll) {
		if (scroll == null) {
			return "";
		}
		if (scroll.has(ATTRIBUTE)) {
			return normalize(scroll.get(ATTRIBUTE));
		}
		if (scroll.has("description")) {
			final Matcher match = LEGACY_DESCRIPTION.matcher(scroll.get("description"));
			if (match.find()) {
				return normalize(match.group(1));
			}
		}
		if (scroll.has("dest")) {
			final Matcher match = LEGACY_DESTINATION.matcher(scroll.get("dest"));
			if (match.matches()) {
				return normalize(match.group(1));
			}
		}
		return "";
	}

	public static String removeLegacyDescriptionLabel(final String description) {
		return description == null ? "" : LEGACY_DESCRIPTION.matcher(description).replaceAll("").trim();
	}

	public static String normalize(final String raw) {
		if (raw == null) {
			return "";
		}
		int start = 0;
		int end = raw.length();
		while (start < end && isSpace(raw.codePointAt(start))) {
			start += Character.charCount(raw.codePointAt(start));
		}
		while (end > start && isSpace(raw.codePointBefore(end))) {
			end -= Character.charCount(raw.codePointBefore(end));
		}
		return raw.substring(start, end);
	}

	private static boolean isSpace(final int codePoint) {
		return Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint) || codePoint == 0xfeff;
	}

	public static boolean isValid(final String raw) {
		if (raw == null) {
			return false;
		}
		final String value = normalize(raw);
		if (value.codePointCount(0, value.length()) > MAX_LENGTH) {
			return false;
		}
		for (int offset = 0; offset < raw.length();) {
			final int codePoint = raw.codePointAt(offset);
			final int type = Character.getType(codePoint);
			if (Character.isISOControl(codePoint) || type == Character.FORMAT
					|| type == Character.SURROGATE || type == Character.LINE_SEPARATOR
					|| type == Character.PARAGRAPH_SEPARATOR || codePoint == '<' || codePoint == '>'
					|| codePoint == '#' || codePoint == '§') {
				return false;
			}
			offset += Character.charCount(codePoint);
		}
		return true;
	}
}
