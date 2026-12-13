/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena;

import java.time.LocalDate;

import games.stendhal.common.parser.Sentence;
import games.stendhal.server.entity.npc.ChatAction;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.player.Player;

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

		final LocalDate week = ChallengeArenaWeekly.weekAt(System.currentTimeMillis());
		if (selection.length > 1 && !week.toString().equals(selection[1])) {
			player.setQuest(SelectChallengeArenaTierAction.SELECTION_SLOT, "");
			raiser.say("Zmieniło się wyzwanie tygodnia. Powiedz #tydzień, aby poznać nową próbę.");
			return;
		}
		new StartChallengeArenaAction(tier, selection.length > 1 ? week : null)
				.fire(player, sentence, raiser);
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
