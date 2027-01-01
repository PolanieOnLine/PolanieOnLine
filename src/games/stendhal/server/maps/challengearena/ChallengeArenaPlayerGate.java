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
package games.stendhal.server.maps.challengearena;

import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.ActiveEntity;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.mapstuff.area.OnePlayerArea;
import games.stendhal.server.entity.player.Player;

/** Blocks the combat ring unless the player owns the paid arena reservation. */
public final class ChallengeArenaPlayerGate extends OnePlayerArea {
	private final String ownerName;

	public ChallengeArenaPlayerGate(final int width, final int height) {
		this(width, height, null);
	}

	public ChallengeArenaPlayerGate(final int width, final int height, final String ownerName) {
		super(width, height);
		this.ownerName = ownerName;
	}

	@Override public void onEntered(final ActiveEntity entity, final StendhalRPZone zone,
			final int x, final int y) {
		if (entity instanceof Player) {
			final Player player = (Player) entity;
			if (player.isArenaSpectator()
					|| (hasAdministrativeAccess(player) && !player.getName().equals(ownerName))) { return; }
		}
		super.onEntered(entity, zone, x, y);
	}

	static boolean hasAdministrativeAccess(final Player player) {
		// Match teleportto's minimum privilege, not the lower support-only level.
		// Entering through an observation orb still grants only a read-only view.
		return player.getAdminLevel() >= 8 && !player.isArenaSpectator();
	}

	@Override
	public boolean isObstacle(final Entity entity) {
		if (!(entity instanceof Player)) {
			return false;
		}
		final Player player = (Player) entity;
		// Observers are parked outside the ring and locked by the server action
		// dispatcher. This admits their zone transfer, not normal arena entry.
		if (player.isArenaSpectator()
				&& ChallengeArenaObservation.isWatchingZone(player, getZone())) {
			return false;
		}
		// Players saved in the former shared ring before upgrading can still leave.
		if (ownerName == null && contains(player)) {
			return false;
		}
		// The lobby's empty ring has no owner. Paid fights use separate maps.
		return !player.isGhost() && !hasAdministrativeAccess(player) && !player.getName().equals(ownerName);
	}
}
