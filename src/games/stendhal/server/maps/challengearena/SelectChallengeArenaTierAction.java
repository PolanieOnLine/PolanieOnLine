/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena;

import games.stendhal.common.parser.Sentence;
import games.stendhal.server.entity.npc.ChatAction;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.weekly.WeeklyChallenge;

/** Remembers the paid tier until the player confirms entry to the combat ring. */
public final class SelectChallengeArenaTierAction implements ChatAction {
	static final String SELECTION_SLOT = "challenge_arena_selection";
	static final String LAST_ATTEMPT_SLOT = "challenge_arena_last_attempt";

	private final ChallengeArenaTier tier;
	private final boolean weekly;

	public SelectChallengeArenaTierAction(final ChallengeArenaTier tier) {
		this(tier, false);
	}

	SelectChallengeArenaTierAction(final ChallengeArenaTier tier, final boolean weekly) {
		this.tier = tier;
		this.weekly = weekly;
	}

	@Override
	public void fire(final Player player, final Sentence sentence,
			final EventRaiser raiser) {
		if (player == null || tier == null) {
			return;
		}
		raiser.say(prepare(player, tier, weekly ? WeeklyChallenge.current() : null));
	}

	static void repeat(final Player player, final Sentence sentence, final EventRaiser raiser) {
		final String lastAttempt = player.getQuest(LAST_ATTEMPT_SLOT);
		final String[] fields = lastAttempt == null ? new String[] {""} : lastAttempt.split(";", 2);
		final ChallengeArenaTier tier = ChallengeArenaTier.fromRecord(fields[0]);
		if (tier == null) {
			player.setQuest(SELECTION_SLOT, "");
			raiser.setCurrentState(ConversationStates.ATTENDING);
			raiser.say("Nie masz jeszcze próby do powtórzenia. Powiedz #arena lub #tydzień.");
			return;
		}

		final WeeklyChallenge edition = fields.length == 2 ? WeeklyChallenge.current() : null;
		raiser.setCurrentState(edition == null ? ConversationStates.QUESTION_2 : ConversationStates.QUESTION_4);
		final String summary = edition == null ? "Powtarzasz zwykłą próbę na poziomie „"
				: "Powtarzasz wyzwanie tygodniowe na poziomie „";
		raiser.say(summary + tier.getLabel() + "”.\n" + prepare(player, tier, edition));
	}

	static void rememberAttempt(final Player player, final ChallengeArenaTier tier, final WeeklyChallenge edition) {
		player.setQuest(LAST_ATTEMPT_SLOT, selection(tier, edition));
	}

	private static String prepare(final Player player, final ChallengeArenaTier tier, final WeeklyChallenge edition) {
		player.setQuest(SELECTION_SLOT, selection(tier, edition));
		return edition == null ? "Wybrałeś próbę za " + tier.getEntryFee()
				+ " sztuk złota. Gdy jesteś gotowy powiedz #wejście."
				: edition.describeEntry(player, tier);
	}

	private static String selection(final ChallengeArenaTier tier, final WeeklyChallenge edition) {
		return edition == null ? tier.name() : tier.name() + ";" + edition.editionId();
	}
}
