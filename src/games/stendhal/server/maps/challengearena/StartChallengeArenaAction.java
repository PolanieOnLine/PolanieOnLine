/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena;

import java.time.LocalDate;

import games.stendhal.common.parser.Sentence;
import games.stendhal.server.entity.item.money.MoneyUtils;
import games.stendhal.server.entity.npc.ChatAction;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.player.Player;

/** Charges one fixed stake, moves the player to the arena and starts a run. */
public final class StartChallengeArenaAction implements ChatAction {
	private final ChallengeArenaTier tier;
	private final LocalDate weeklyDate;

	public StartChallengeArenaAction(final ChallengeArenaTier tier) {
		this(tier, null);
	}

	StartChallengeArenaAction(final ChallengeArenaTier tier, final LocalDate weeklyDate) {
		this.tier = tier;
		this.weeklyDate = weeklyDate;
	}

	@Override
	public void fire(final Player player, final Sentence sentence,
			final EventRaiser raiser) {
		if (player == null || tier == null) {
			return;
		}

		if (ChallengeArenaManager.getArenaInfo() == null) {
			raiser.say("Arena nie jest teraz dostępna.");
			return;
		}

		if (ChallengeArenaManager.isReservedBy(player.getName())) {
			raiser.say("Prowadzisz już własną walkę na Arenie Wyzwań.");
			return;
		}

		ChallengeArenaState previous = ChallengeArenaState.parse(
				player.getQuest(ChallengeArenaState.QUEST_SLOT));
		if (previous != null
				&& previous.getLifecycle() == ChallengeArenaState.Lifecycle.ACTIVE) {
			previous = previous.withLifecycle(ChallengeArenaState.Lifecycle.FAILED);
			player.setQuest(ChallengeArenaState.QUEST_SLOT, previous.serialize());
		}

		final int entryFee = weeklyDate == null ? tier.getStake() : ChallengeArenaWeekly.entryFee(tier);
		if (!MoneyUtils.hasEnoughMoney(player, entryFee)) {
			raiser.say("Nie masz wystarczająco dużo pieniędzy na tę stawkę.");
			return;
		}

		final ChallengeArenaInfo arenaInfo = ChallengeArenaManager.createSession(player);
		if (arenaInfo == null) {
			raiser.say("Nie udało się przygotować twojej areny. Wpisowe nie zostało pobrane.");
			return;
		}

		if (!MoneyUtils.removeMoney(player, entryFee)) {
			ChallengeArenaManager.release(player.getName());
			raiser.say("Nie udało się pobrać wpisowego.");
			return;
		}

		if (!arenaInfo.teleportIntoArena(player) || !arenaInfo.hasOnlyPlayer(player)) {
			MoneyUtils.giveMoney(player, entryFee);
			ChallengeArenaManager.returnAndRelease(player, arenaInfo);
			raiser.say("Nie udało się wejść na arenę. Wpisowe zostało zwrócone.");
			return;
		}

		if (!arenaInfo.startSession(player, tier, weeklyDate)) {
			MoneyUtils.giveMoney(player, entryFee);
			ChallengeArenaManager.returnAndRelease(player, arenaInfo);
			raiser.say("Nie udało się rozpocząć walki. Wpisowe zostało zwrócone.");
			return;
		}

		ChallengeArenaRewardService.recordEntry(player, entryFee);
		raiser.setAttending(null);
		raiser.setCurrentState(ConversationStates.IDLE);
	}
}
