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
package games.stendhal.server.core.rule.damage;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;

import games.stendhal.common.constants.CombatStat;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.status.StatusType;

/** Read-only combat calculation snapshot, published only when its values change. */
public final class CombatStatsService {
	private CombatStatsService() { }

	public static boolean update(final Player player) {
		final Map<String, String> snapshot = new LinkedHashMap<String, String>();
		for (CombatStat stat : CombatStat.values()) {
			if (stat.getNature() != null) {
				// Use the same equipped-item calculation as incoming damage, including weaknesses.
				final double resistance = 100.0 * (1.0 - player.getSusceptibility(stat.getNature()));
				snapshot.put(stat.getKey(), Double.toString(resistance));
				continue;
			}
			final double value;
			final double limit;
			switch (stat) {
			case CRITICAL_CHANCE:
				value = CriticalHitService.getCriticalChance(player);
				limit = CriticalHitService.MAX_CRITICAL_CHANCE;
				break;
			case CRITICAL_DAMAGE_BONUS:
				value = 100.0 * (CriticalHitService.getCriticalDamageMultiplier(player)
						- CriticalHitService.BASE_CRITICAL_DAMAGE_MULTIPLIER);
				limit = 100.0 * CriticalHitService.MAX_CRITICAL_DAMAGE_BONUS;
				break;
			case PARRY_CHANCE:
				value = 100.0 * ParryService.getParryChance(player);
				limit = 100.0 * ParryService.MAX_PARRY_CHANCE;
				break;
			default:
				final StatusType status = StatusType.valueOf(stat.name().substring("RESIST_".length()));
				value = 100.0 * EquipmentStatusResistanceService.getResistance(player, status);
				limit = 100.0 * EquipmentStatusResistanceService.getMaximumResistance(player, status);
			}
			snapshot.put(stat.getKey(), Double.toString(value));
			snapshot.put(stat.getLimitKey(), Double.toString(limit));
		}
		if (player.hasMap(CombatStat.ATTRIBUTE) && snapshot.equals(player.getMap(CombatStat.ATTRIBUTE))) {
			return false;
		}
		if (player.hasMap(CombatStat.ATTRIBUTE)) {
			for (String key : new HashSet<String>(player.getMap(CombatStat.ATTRIBUTE).keySet())) {
				if (!snapshot.containsKey(key)) {
					player.remove(CombatStat.ATTRIBUTE, key);
				}
			}
		}
		for (Map.Entry<String, String> entry : snapshot.entrySet()) {
			if (!entry.getValue().equals(player.get(CombatStat.ATTRIBUTE, entry.getKey()))) {
				player.put(CombatStat.ATTRIBUTE, entry.getKey(), entry.getValue());
			}
		}
		player.notifyWorldAboutChanges();
		return true;
	}
}
