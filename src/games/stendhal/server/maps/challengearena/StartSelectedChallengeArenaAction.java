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
import games.stendhal.server.maps.challengearena.weekly.WeeklyChallenge;

/** Starts the tier selected in the current Challenge Arena conversation. */
public final class StartSelectedChallengeArenaAction implements ChatAction {
	@Override
	public void fire(final Player player, final Sentence sentence,
			final EventRaiser raiser) {
		if (player == null) {
			return;
		}
		final String value = player.getQuest(SelectChallengeArenaTierAction.SELECTION_SLOT);
		final String[] selection = value == null ? new String[0] : value.split(";", -1);
		final ChallengeArenaTier tier = selection.length == 0 ? null : selectedTier(selection[0]);
		if (tier == null) {
			raiser.say("Najpierw wybierz jedną z prób Areny Wyzwań.");
			return;
		}

		final WeeklyChallenge edition = selection.length > 1 ? WeeklyChallenge.current() : null;
		if (edition != null && !edition.editionId().equals(selection[1])) {
			player.setQuest(SelectChallengeArenaTierAction.SELECTION_SLOT, "");
			raiser.say("Zaczęło się nowe wyzwanie tygodnia. Powiedz #tydzień, żeby sprawdzić jego zasady.");
			return;
		}
		new StartChallengeArenaAction(tier, edition).fire(player, sentence, raiser);
		final ChallengeArenaState state = ChallengeArenaState.parse(
				player.getQuest(ChallengeArenaState.QUEST_SLOT));
		if (state != null
				&& state.getLifecycle() == ChallengeArenaState.Lifecycle.ACTIVE) {
			player.setQuest(SelectChallengeArenaTierAction.SELECTION_SLOT, "");
		}
	}

	private ChallengeArenaTier selectedTier(final String value) {
		try {
			return ChallengeArenaTier.valueOf(value.trim());
		} catch (final IllegalArgumentException e) {
			return null;
		}
	}
}
