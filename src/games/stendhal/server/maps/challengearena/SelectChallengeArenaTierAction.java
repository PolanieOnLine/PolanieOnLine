/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena;

import java.time.LocalDate;

import games.stendhal.common.parser.Sentence;
import games.stendhal.server.entity.npc.ChatAction;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.player.Player;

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
			final LocalDate week = ChallengeArenaWeekly.weekAt(System.currentTimeMillis());
			final int stoneChance = ChallengeArenaWeeklyLoot.stoneChance(tier);
			final String itemBonus = stoneChance == 0 ? "Losujesz też pakiet materiałów."
					: "Losujesz też pakiet materiałów. Szansa na kamień przemiany zamiast materiałów: " + stoneChance + "%.";
			player.setQuest(SELECTION_SLOT, tier.name() + ";" + week);
			raiser.say(ChallengeArenaWeekly.forWeek(week).description()
					+ " Wpisowe: " + tier.getEntryFee() + ". "
					+ (ChallengeArenaWeekly.isBonusAvailable(player, week)
							? "Premia za pierwsze zwycięstwo w tej edycji: " + ChallengeArenaWeekly.bonusXp(tier)
									+ " PD. Fragmenty glifu: " + ChallengeArenaWeekly.bonusFragments(tier) + ". " + itemBonus
							: "Premia za tę edycję została już odebrana.")
					+ " Aby zacząć, powiedz #wejście.");
			return;
		}
		player.setQuest(SELECTION_SLOT, tier.name());
		raiser.say("Wybrałeś próbę za " + tier.getEntryFee()
				+ " sztuk złota. Gdy jesteś gotowy powiedz #wejście.");
	}
}
