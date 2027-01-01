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

import games.stendhal.common.parser.Sentence;
import games.stendhal.server.entity.npc.ChatAction;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.player.Player;

/** Lets the owner abandon an active Challenge Arena run without a refund. */
public final class ForfeitChallengeArenaAction implements ChatAction {
	@Override
	public void fire(final Player player, final Sentence sentence,
			final EventRaiser raiser) {
		final ChallengeArenaInfo arenaInfo = ChallengeArenaManager.getArenaInfo(player.getName());
		final ChallengeArenaEngine engine = arenaInfo == null
				? null : arenaInfo.getEngine();
		if (engine == null || !engine.forfeit(player)) {
			raiser.say("Nie prowadzisz teraz walki na Arenie Wyzwań.");
		}
	}
}
