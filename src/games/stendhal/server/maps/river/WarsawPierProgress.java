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
package games.stendhal.server.maps.river;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Map;

/** Replays the shared deliveries in Warsaw calendar weeks, including weeks spent offline. */
final class WarsawPierProgress {
	static final String BOARDS = "deski";
	static final String IRON = "sztabka żelaza";
	private static final int BOARDS_PER_STAGE = 100;
	private static final int IRON_PER_STAGE = 10;
	private static final int STAGES = 3;

	private LocalDate week;
	private int boards;
	private int iron;
	private int deliveredBoards;
	private int deliveredIron;
	private boolean maintenance;

	WarsawPierProgress(final Map<LocalDate, Map<String, Integer>> deliveries, final LocalDate today) {
		deliveries.forEach((day, items) -> {
			advance(day);
			add(BOARDS, items.getOrDefault(BOARDS, 0));
			add(IRON, items.getOrDefault(IRON, 0));
		});
		advance(today);
	}

	void advance(final LocalDate day) {
		final LocalDate monday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
		if (week != null && !monday.isAfter(week)) {
			return;
		}
		if (week != null) {
			long missed = ChronoUnit.WEEKS.between(week, monday);
			if (deliveredBoards > 0 || deliveredIron > 0) {
				missed--;
			}
			final int lost = (int) Math.min(STAGES, missed);
			boards = Math.max(0, boards - lost * BOARDS_PER_STAGE);
			iron = Math.max(0, iron - lost * IRON_PER_STAGE);
		}
		week = monday;
		deliveredBoards = 0;
		deliveredIron = 0;
		maintenance = stage() == STAGES;
	}

	int stage() {
		return Math.min(boards / BOARDS_PER_STAGE, iron / IRON_PER_STAGE);
	}

	int needed(final String material) {
		final boolean wood = BOARDS.equals(material);
		final int perStage = wood ? BOARDS_PER_STAGE : IRON_PER_STAGE;
		if (maintenance) {
			return perStage - (wood ? deliveredBoards : deliveredIron);
		}
		return STAGES * perStage - (wood ? boards : iron);
	}

	void add(final String material, final int amount) {
		final int accepted = Math.min(needed(material), Math.max(0, amount));
		if (BOARDS.equals(material)) {
			deliveredBoards += accepted;
			if (!maintenance) {
				boards += accepted;
			}
		} else {
			deliveredIron += accepted;
			if (!maintenance) {
				iron += accepted;
			}
		}
	}

	String status() {
		if (maintenance && (needed(BOARDS) > 0 || needed(IRON) > 0)) {
			return "Pomost jest gotowy. Dostawy w tym tygodniu. Deski " + deliveredBoards
					+ "/100. Sztabki żelaza " + deliveredIron + "/10.";
		}
		if (stage() == STAGES) {
			return "Pomost jest gotowy! W tym tygodniu mamy już wszystko. Wróć w poniedziałek.";
		}
		return "Pomost w Warszawie. Etap " + stage() + "/3. Deski " + boards + "/300. Sztabki żelaza " + iron + "/30.";
	}
}
