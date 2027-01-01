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
package games.stendhal.server.entity.npc.behaviour.impl.idle;

import java.awt.Point;
import java.util.List;

import games.stendhal.server.core.pathfinder.FixedPath;
import games.stendhal.server.core.pathfinder.Node;
import games.stendhal.server.core.pathfinder.Path;
import games.stendhal.server.entity.npc.NPC;

/** Walk to a random reachable point in the current zone, then pause before the next patrol. */
public class RandomPatrolBehaviour extends AbstractIdleBehaviour {
	private static final int PAUSE_TURNS = 15;
	private int pause;

	@Override
	public void perform(final NPC npc) {
		if (npc.hasPath()) {
			npc.applyMovement();
			return;
		}
		if (pause > 0) {
			pause--;
			return;
		}

		pause = PAUSE_TURNS;
		final Point destination = npc.getZone().getRandomSpawnPosition(npc);
		if (destination != null) {
			final List<Node> path = Path.searchPath(npc, destination.x, destination.y);
			if (!path.isEmpty()) {
				npc.setPath(new FixedPath(path, false));
			}
		}
	}

	@Override
	public boolean handleSimpleCollision(final NPC npc, final int x, final int y) {
		npc.stop();
		npc.clearPath();
		return true;
	}
}
