/***************************************************************************
 *                   (C) Copyright 2013 - Faiumoni e. V.                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.entity.status;

import games.stendhal.common.NotificationType;
import games.stendhal.common.Rand;
import games.stendhal.common.constants.GameTiming;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.RPEntity;

/**
 * handles ShockStatusHandler
 */
public class ShockStatusHandler implements StatusHandler<ShockStatus> {

	/**
	 * inflicts a status
	 *
	 * @param status Status to inflict
	 * @param statusList StatusList
	 * @param attacker the attacker
	 */
	@Override
	public void inflict(ShockStatus status, StatusList statusList, Entity attacker) {

		final String resistName = "resist_shocked";

		if (!statusList.hasStatus(status.getStatusType())) {
			RPEntity entity = statusList.getEntity();
			if (entity != null) {
				if (attacker == null) {
					entity.sendPrivateText(NotificationType.SCENE_SETTING, "Zostałeś zszokowany.");
				} else {
					entity.sendPrivateText(NotificationType.SCENE_SETTING,
							"Doznałeś szoku przez " + StatusAttacker.sourceName(attacker, entity) + ".");
				}

				// lasts between 30 seconds & 5 minutes
				int persistence = Rand.randUniform(30, 60 * 5);
				// shock-resistance also alters duration
				if (entity.has(resistName)) {
					persistence = (int) Math.round(persistence * (1.0 - Math.min(1.0, entity.getDouble(resistName))));
				}

				int turns = SingletonRepository.getRPWorld().getTurnsInSeconds(persistence);
				status.setExpiresAt(System.currentTimeMillis()
						+ (turns + 1L) * GameTiming.MILLISECONDS_PER_TURN);
				statusList.addInternal(status);
				statusList.activateStatusAttribute("status_" + status.getName());
				status.schedule(statusList, turns);
			}
		}
	}

	/**
	 * removes a status
	 *
	 * @param status Status to inflict
	 * @param statusList StatusList
	 */
	@Override
	public void remove(ShockStatus status, StatusList statusList) {
		if (!statusList.getStatuses().contains(status)) {
			return;
		}
		statusList.removeInternal(status);
		status.cancelNotifications();

		final RPEntity entity = statusList.getEntity();
		if (entity == null) {
			return;
		}

		entity.sendPrivateText(NotificationType.SCENE_SETTING, "Nie jesteś już dłużej zszokowany.");
		entity.remove("status_" + status.getName());

	}
}
