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
import games.stendhal.server.entity.item.money.MoneyUtils;
import games.stendhal.server.entity.npc.ChatAction;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.weekly.WeeklyChallenge;

/** Charges one fixed stake, moves the player to the arena and starts a run. */
public final class StartChallengeArenaAction implements ChatAction {
	private final ChallengeArenaTier tier;
	private final WeeklyChallenge weeklyChallenge;

	public StartChallengeArenaAction(final ChallengeArenaTier tier) {
		this(tier, null);
	}

	StartChallengeArenaAction(final ChallengeArenaTier tier, final WeeklyChallenge weeklyChallenge) {
		this.tier = tier;
		this.weeklyChallenge = weeklyChallenge;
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

		final int entryFee = tier.getEntryFee();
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
			refundEntry(player, raiser, entryFee, "Nie udało się wejść na arenę.");
			ChallengeArenaManager.returnAndRelease(player, arenaInfo);
			return;
		}

		if (!arenaInfo.startSession(player, tier, weeklyChallenge, entryFee)) {
			refundEntry(player, raiser, entryFee, "Nie udało się rozpocząć walki.");
			ChallengeArenaManager.returnAndRelease(player, arenaInfo);
			return;
		}

		ChallengeArenaRewardService.recordEntry(player, entryFee);
		SelectChallengeArenaTierAction.rememberAttempt(player, tier, weeklyChallenge);
		raiser.setAttending(null);
		raiser.setCurrentState(ConversationStates.IDLE);
	}

	private void refundEntry(final Player player, final EventRaiser raiser, final int entryFee,
			final String reason) {
		raiser.say(reason + " " + ChallengeArenaPendingRewards.refund(player, entryFee));
	}
}
