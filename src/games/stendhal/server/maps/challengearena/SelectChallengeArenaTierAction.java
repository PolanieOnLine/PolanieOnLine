/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena;

import games.stendhal.common.parser.Sentence;
import games.stendhal.server.entity.npc.ChatAction;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.weekly.WeeklyChallenge;

/** Remembers the paid tier until the player confirms entry to the combat ring. */
public final class SelectChallengeArenaTierAction implements ChatAction {
	static final String SELECTION_SLOT = "challenge_arena_selection";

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
		if (weekly) {
			final WeeklyChallenge edition = WeeklyChallenge.current();
			player.setQuest(SELECTION_SLOT, tier.name() + ";" + edition.editionId());
			raiser.say(edition.describeEntry(player, tier));
			return;
		}
		player.setQuest(SELECTION_SLOT, tier.name());
		raiser.say("Wybrałeś próbę za " + tier.getEntryFee()
				+ " sztuk złota. Gdy jesteś gotowy powiedz #wejście.");
	}
}
