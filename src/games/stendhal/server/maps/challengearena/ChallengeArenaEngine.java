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

import java.util.List;
import java.util.function.LongSupplier;

import org.apache.log4j.Logger;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.events.TurnListener;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.weekly.WeeklyChallenge;

/** Runs one paid Challenge Arena session. */
public final class ChallengeArenaEngine implements TurnListener {
	private static final Logger logger = Logger.getLogger(ChallengeArenaEngine.class);
	private static final long WAVE_DELAY_MILLIS = 2500L;
	private static final long LOOT_PERIOD_MILLIS = 60000L;
	private static final long BLOCKED_WAVE_TIMEOUT_MILLIS = 60000L;
	private static final long TIME_TRIAL_WARNING_MILLIS = 30_000L;

	private final Player player;
	private final ChallengeArenaInfo arenaInfo;
	private final ChallengeArenaCreatureSpawner spawner;
	private final List<ChallengeArenaModifier> modifiers;
	private final LongSupplier clock;
	private final WeeklyChallenge weeklyChallenge;
	private final ChallengeArenaRules rules;
	private final long waveInterval;
	private final long timeLimit;
	private final int entryFee;

	private boolean running = true;
	private boolean finishing;
	private long nextPlacementAt;
	private long nextTimedWaveAt;
	private long timeTrialEndsAt;
	private boolean warnedOfTimeLimit;
	private boolean threeWavesOverlapped;
	private boolean usedShield;
	private boolean waveBlocked;
	private long lootUntil;
	private long blockedWaveSince = -1L;

	ChallengeArenaEngine(final Player player, final ChallengeArenaInfo arenaInfo) {
		this(player, arenaInfo, System::currentTimeMillis);
	}

	ChallengeArenaEngine(final Player player, final ChallengeArenaInfo arenaInfo,
			final LongSupplier clock) {
		this(player, arenaInfo, clock, null);
	}

	ChallengeArenaEngine(final Player player, final ChallengeArenaInfo arenaInfo,
			final LongSupplier clock, final WeeklyChallenge weeklyChallenge) {
		this(player, arenaInfo, clock, weeklyChallenge, 0);
	}

	ChallengeArenaEngine(final Player player, final ChallengeArenaInfo arenaInfo,
			final LongSupplier clock, final WeeklyChallenge weeklyChallenge, final int entryFee) {
		this.clock = clock;
		this.player = player;
		this.usedShield = player.hasShield();
		this.arenaInfo = arenaInfo;
		this.weeklyChallenge = weeklyChallenge;
		this.rules = weeklyChallenge == null ? ChallengeArenaRules.STANDARD : weeklyChallenge.createRules();
		this.waveInterval = rules.waveIntervalMillis();
		this.entryFee = entryFee;

		final ChallengeArenaState state = getState();
		timeLimit = state == null ? 0L : rules.timeLimitMillis(state.getTier());
		this.spawner = new ChallengeArenaCreatureSpawner(timeLimit > 0 ? clock : null);
		final int modifierCount = state == null ? 0
				: state.getTier().getModifierCount();
		this.modifiers = ChallengeArenaModifier.randomModifiers(modifierCount);
		announceStart(state);
	}

	@Override
	public void onTurnReached(final int currentTurn) {
		if (!running) {
			return;
		}
		if (finishing) {
			finishAndReturnPlayer();
			return;
		}

		final ChallengeArenaState state = getState();
		if (lootUntil != 0) {
			if (clock.getAsLong() >= lootUntil || player.isDisconnected()
					|| player.getHP() <= 0 || !arenaInfo.isInArena(player)
					|| !ChallengeArenaManager.isReservedBy(player.getName())) {
				finishAndReturnPlayer();
			} else {
				SingletonRepository.getTurnNotifier().notifyInTurns(0, this);
			}
			return;
		}
		if (!isSessionValid(state)) {
			failRun(state);
			return;
		}

		final long now = clock.getAsLong();
		final boolean allCreaturesDead = spawner.areAllCreaturesDead(now);
		final ChallengeArenaTier tier = state.getTier();
		final boolean completed = allCreaturesDead && state.getSpawnedCreatures() >= tier.getCreatureCount();
		final int waveNumber = tier.getNextWaveNumber(state.getSpawnedCreatures());
		final int remainingInWave = tier.getRemainingWaveSize(state.getSpawnedCreatures());
		final boolean partialWave = remainingInWave > 0
				&& remainingInWave < tier.getWaveSizeForWave(waveNumber);
		final boolean waitingForPlacement = (partialWave || waveBlocked) && allCreaturesDead;
		// Use the last defeat time for a victory or a pause while waiting for reinforcements.
		final long combatTime = timeTrialEndsAt != 0 && (completed || waitingForPlacement)
				? spawner.getLastOpponentGoneAt() : now;
		if (timeTrialEndsAt != 0 && combatTime >= timeTrialEndsAt) {
			player.sendPrivateText("Czas na ukończenie tej próby minął.");
			failRun(state);
			return;
		}
		if (completed) {
			completeRun(state, combatTime);
			return;
		}

		if (waitingForPlacement) {
			if (blockedWaveSince < 0) {
				blockedWaveSince = combatTime;
			} else if (now - blockedWaveSince >= BLOCKED_WAVE_TIMEOUT_MILLIS) {
				logger.warn("Challenge Arena partial wave remained blocked for " + player.getName());
				failRun(state, true);
				return;
			}
		} else {
			// Only track placement stalls when there is no opponent left to fight.
			blockedWaveSince = -1L;
		}

		if (timeTrialEndsAt != 0 && !waitingForPlacement
				&& timeTrialEndsAt - now <= TIME_TRIAL_WARNING_MILLIS && !warnedOfTimeLimit) {
			warnedOfTimeLimit = true;
			player.sendPrivateText("Zostało 30 sekund na ukończenie próby.");
		}

		final boolean waveDue = waveInterval > 0 ? now >= nextTimedWaveAt : allCreaturesDead;
		if ((waveDue || partialWave) && now >= nextPlacementAt) {
			spawnNextWave(state);
		}

		if (running && !finishing) {
			SingletonRepository.getTurnNotifier().notifyInTurns(0, this);
		}
	}

	boolean forfeit(final Player requester) {
		if (!running || requester == null || requester != player
				|| !ChallengeArenaManager.isReservedBy(player.getName())) {
			return false;
		}
		if (lootUntil != 0) {
			finishAndReturnPlayer();
			return true;
		}
		player.sendPrivateText("Poddajesz Arenę Wyzwań. Wpisowe przepada.");
		failRun(getState());
		return true;
	}

	private ChallengeArenaState getState() {
		return ChallengeArenaState.parse(
				player.getQuest(ChallengeArenaState.QUEST_SLOT));
	}

	private boolean isSessionValid(final ChallengeArenaState state) {
		return state != null
				&& state.getLifecycle() == ChallengeArenaState.Lifecycle.ACTIVE
				&& !player.isDisconnected()
				&& player.getHP() > 0
				&& arenaInfo.isInArena(player)
				&& ChallengeArenaManager.isReservedBy(player.getName());
	}

	void onShieldEquipped(final Player user) {
		if (user == player && running && lootUntil == 0) {
			usedShield = true;
		}
	}

	ChallengeArenaRules combatRulesFor(final Player user) {
		return user == player && running && !finishing && lootUntil == 0 && arenaInfo.isInArena(player)
				? rules : ChallengeArenaRules.STANDARD;
	}

	private void spawnNextWave(final ChallengeArenaState state) {
		final ChallengeArenaTier tier = state.getTier();
		final int alreadySpawned = state.getSpawnedCreatures();
		final int remaining = tier.getCreatureCount() - alreadySpawned;
		final int waveNumber = tier.getNextWaveNumber(alreadySpawned);
		if (remaining <= 0 || waveNumber > tier.getWaveCount()) {
			return;
		}
		final int waveSize = tier.getRemainingWaveSize(alreadySpawned);
		final boolean firstBatch = waveSize == tier.getWaveSizeForWave(waveNumber);
		if (firstBatch) {
			spawner.beginWave(tier.getTargetCreatureLevel(player.getLevel(), alreadySpawned + 1));
		}
		int spawnedNow = 0;

		for (int i = 0; i < waveSize; i++) {
			final int creatureNumber = alreadySpawned + spawnedNow + 1;
			final int targetLevel = tier.getTargetCreatureLevel(
					player.getLevel(), creatureNumber);
			final boolean finalChampion = tier.isFinalChampion(creatureNumber);
			final Creature creature = spawner.spawn(player, arenaInfo, targetLevel,
					tier.shouldForceElite(creatureNumber), finalChampion, tier,
					modifiers, rules);
			if (creature == null) {
				break;
			}
			if (finalChampion) {
				player.sendPrivateText("Na arenę wkracza Czempion Areny.");
			}
			spawnedNow++;
		}

		if (spawnedNow == 0) {
			if (!firstBatch || (waveInterval > 0 && alreadySpawned > 0)) {
				// Retry missing placements without changing the next wave's schedule.
				waveBlocked = firstBatch;
				nextPlacementAt = clock.getAsLong() + WAVE_DELAY_MILLIS;
				return;
			}
			logger.warn("Challenge Arena could not spawn a wave for "
					+ player.getName());
			failRun(state, true);
			return;
		}

		if (waveInterval > 0 && !threeWavesOverlapped) {
			threeWavesOverlapped = spawner.hasThreeActiveWaves();
		}
		final ChallengeArenaState updated = state.withSpawnedCreatures(
				alreadySpawned + spawnedNow);
		player.setQuest(ChallengeArenaState.QUEST_SLOT, updated.serialize());
		final long now = clock.getAsLong();
		if (alreadySpawned == 0 && timeLimit > 0) {
			timeTrialEndsAt = now + timeLimit;
		} else if (timeTrialEndsAt != 0 && blockedWaveSince >= 0) {
			// A stalled placement does not use up the player's combat time.
			timeTrialEndsAt += now - blockedWaveSince;
		}
		blockedWaveSince = -1L;
		waveBlocked = false;
		nextPlacementAt = now + WAVE_DELAY_MILLIS;

		if (firstBatch) {
			nextTimedWaveAt = now + waveInterval;
			// Announce the logical wave once, including any pending placements.
			player.sendPrivateText("Arena Wyzwań. Fala " + waveNumber + " z "
					+ tier.getWaveCount() + ". Przeciwników w tej fali "
					+ tier.getWaveSizeForWave(waveNumber) + ".");
		}
	}

	private void completeRun(final ChallengeArenaState state, final long combatTime) {
		final long duration = Math.max(0L,
				clock.getAsLong() - state.getStartedAt());
		player.setQuest(ChallengeArenaState.QUEST_SLOT,
				state.withLifecycle(ChallengeArenaState.Lifecycle.VICTORY).serialize());
		ChallengeArenaRewardService.rewardVictory(player, state.getTier(), duration, weeklyChallenge,
				!usedShield && !player.hasShield());
		final long elapsed = timeTrialEndsAt == 0 ? duration : timeLimit - (timeTrialEndsAt - combatTime);
		rules.recordVictory(player, state.getTier(), elapsed, threeWavesOverlapped);
		player.setQuest(ChallengeArenaState.QUEST_SLOT,
				state.withLifecycle(ChallengeArenaState.Lifecycle.DONE).serialize());
		lootUntil = clock.getAsLong() + LOOT_PERIOD_MILLIS;
		ChallengeArenaObservation.returnViewers(arenaInfo);
		player.sendPrivateText("Zwycięstwo! Masz 60 sekund na zebranie łupów, zanim wrócisz do kupca. Możesz wcześniej opuścić arenę południową bramą bez utraty nagrody.");
		SingletonRepository.getTurnNotifier().notifyInTurns(0, this);
	}

	private void failRun(final ChallengeArenaState state) {
		failRun(state, false);
	}

	private void failRun(final ChallengeArenaState state, final boolean placementFailed) {
		if (!running || finishing) {
			return;
		}
		if (state != null) {
			player.setQuest(ChallengeArenaState.QUEST_SLOT,
					state.withLifecycle(ChallengeArenaState.Lifecycle.FAILED).serialize());
		}
		if (placementFailed) {
			String message = "Nie udało się rozstawić przeciwników na arenie.";
			if (entryFee > 0) {
				ChallengeArenaRewardService.recordEntry(player, -entryFee);
				message += " " + ChallengeArenaPendingRewards.refund(player, entryFee);
			}
			finishAndReturnPlayer();
			player.sendPrivateText(message);
			return;
		}
		if (!player.isDisconnected() && player.getHP() > 0) {
			player.sendPrivateText("Arena Wyzwań została przerwana. Wpisowe przepada.");
		}
		finishAndReturnPlayer();
	}

	private void finishAndReturnPlayer() {
		finishing = true;
		spawner.removeAllCreatures();
		if (!player.isDisconnected() && arenaInfo.isInZone(player)
				&& !arenaInfo.teleportToLobby(player)) {
			// Keep the map alive and retry rather than stranding its occupant.
			SingletonRepository.getTurnNotifier().notifyInTurns(1, this);
			return;
		}
		stop();
		ChallengeArenaManager.release(player.getName(), arenaInfo);
		// Legacy/test sessions do not have a registered private instance.
		if (ChallengeArenaManager.getArenaInfo(player.getName()) == null) {
			ChallengeArenaManager.release(player.getName());
		}
	}

	void stop() {
		running = false;
		ChallengeArenaObservation.returnViewers(arenaInfo);
		SingletonRepository.getTurnNotifier().dontNotify(this);
		spawner.removeAllCreatures();
		arenaInfo.clearEngine(this);
	}

	private void announceStart(final ChallengeArenaState state) {
		if (state == null) {
			return;
		}
		player.sendPrivateText("Arena Wyzwań rozpoczęta. Do pokonania "
				+ state.getTier().getCreatureCount() + " przeciwników w "
				+ state.getTier().getWaveCount() + " falach.");
		player.sendPrivateText("To twoja prywatna arena. Aby się poddać, użyj południowej bramy. Podczas walki wpisowe przepada.");
		final String description = rules.description(state.getTier());
		if (!description.isEmpty()) {
			player.sendPrivateText(description);
		}
		if (!modifiers.isEmpty()) {
			final StringBuilder text = new StringBuilder("Modyfikatory areny ");
			for (int i = 0; i < modifiers.size(); i++) {
				if (i > 0) {
					text.append(", ");
				}
				text.append(modifiers.get(i).getDisplayName());
			}
			player.sendPrivateText(text.toString());
		}
	}
}
