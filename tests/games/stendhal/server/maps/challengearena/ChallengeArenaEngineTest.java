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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.geom.Rectangle2D;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Direction;
import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.core.engine.RPClassGenerator;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rule.EntityManager;
import games.stendhal.server.core.rule.rarity.ItemCreationContext;
import games.stendhal.server.entity.creature.ArenaCreature;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.money.MoneyUtils;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.challengearena.weekly.WeeklyChallenge;
import games.stendhal.server.util.Area;
import marauroa.common.game.RPEvent;
import marauroa.common.game.RPObject;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class ChallengeArenaEngineTest {
	private static final int ENTRY_FEE = ChallengeArenaTier.LEGEND.getEntryFee();

	private final long[] now = {1000L};
	private StendhalRPZone zone;
	private Player player;
	private Creature blocker;
	private ChallengeArenaEngine engine;
	private ChallengeArenaCreatureSpawner spawner;

	@BeforeClass
	public static void setupWorld() throws Exception {
		QuestHelper.setUpBeforeClass();
	}

	private void startRun(final String zoneName, final String playerName, final ChallengeArenaTier tier,
			final int spawned) {
		zone = new StendhalRPZone(zoneName, 40, 40);
		MockStendlRPWorld.get().addRPZone(zone);
		player = PlayerTestHelper.createPlayer(playerName);
		zone.add(player);
		player.setPosition(20, 20);
		ChallengeArenaManager.reserve(player.getName());
		player.setQuest(ChallengeArenaState.QUEST_SLOT, ChallengeArenaState.start(tier)
				.withSpawnedCreatures(spawned).serialize());
	}

	private void startPartialWave() throws ReflectiveOperationException {
		startPartialWave(5, null);
	}

	@SuppressWarnings("unchecked")
	private void startPartialWave(final int alreadySpawned, final WeeklyChallenge weekly)
			throws ReflectiveOperationException {
		startRun("arena-partial-wave", "PartialWavePlayer", ChallengeArenaTier.LEGEND, alreadySpawned);
		for (int y = 0; y < 40; y++) {
			for (int x = 0; x < 40; x++) {
				if (y != 20 || x < 20 || x > 28) {
					zone.collisionMap.setCollide(x, y);
				}
			}
		}
		player.setHP(100);
		blocker = addBlocker(28);
		ChallengeArenaInfo info = new ChallengeArenaInfo(new Area(zone,
				new Rectangle2D.Double(20, 20, 9, 1)), zone,
				zone.getName(), 20, 20, 20, 20);
		ChallengeArenaRewardService.recordEntry(player, ENTRY_FEE);
		engine = new ChallengeArenaEngine(player, info, () -> now[0], weekly, ENTRY_FEE);
		// Keep real placement, collision, tracking and engine behavior. Only
		// constrain the random template catalogue to a single one-tile creature.
		Field field = ChallengeArenaEngine.class.getDeclaredField("spawner");
		field.setAccessible(true);
		spawner = (ChallengeArenaCreatureSpawner) field.get(engine);
		field = ChallengeArenaCreatureSpawner.class.getDeclaredField("sortedCreatures");
		field.setAccessible(true);
		List<Creature> templates = (List<Creature>) field.get(spawner);
		templates.clear();
		templates.add(SingletonRepository.getEntityManager().getCreature("szczur"));
		player.clearEvents();
	}

	@After
	public void cleanup() {
		if (engine != null) {
			engine.stop();
		}
		ChallengeArenaManager.clearForTests();
		if (zone != null) {
			MockStendlRPWorld.get().removeZone(zone);
		}
	}

	@Test
	public void missingCreatureIsAddedWhileTheOtherFourAreStillAlive() throws ReflectiveOperationException {
		startPartialWave();
		engine.onTurnReached(1);
		assertEquals(9, state().getSpawnedCreatures());
		assertEquals(4, activeCreatures().size());
		assertFalse(spawner.areAllCreaturesDead(now[0]));
		zone.remove(blocker);
		now[0] += 2500;
		engine.onTurnReached(2);
		assertEquals("Fill the missing fifth enemy without waiting for four kills",
				10, state().getSpawnedCreatures());
		assertEquals(5, activeCreatures().size());
		assertEquals("Do not announce wave 2 twice", 1, waveMessages().size());
	}

	@Test
	public void missingCreatureDoesNotShiftEveryFollowingWaveOrIsolateChampion() throws ReflectiveOperationException {
		startPartialWave();
		engine.onTurnReached(1);
		assertEquals(9, state().getSpawnedCreatures());
		for (Creature creature : activeCreatures()) {
			creature.setHP(0);
			zone.remove(creature);
		}
		zone.remove(blocker);
		now[0] += 2500;
		engine.onTurnReached(2);
		assertEquals("Only the one missing enemy belongs to this wave",
				10, state().getSpawnedCreatures());
		assertEquals(1, activeCreatures().size());
		for (int wave = 3; wave <= 9; wave++) {
			for (Creature creature : activeCreatures()) {
				creature.setHP(0);
				zone.remove(creature);
			}
			now[0] += 2500;
			engine.onTurnReached(wave);
			assertEquals(wave * 5, state().getSpawnedCreatures());
			assertEquals("Every later wave, including the champion finale, has five enemies",
					5, activeCreatures().size());
		}
		assertEquals(8, waveMessages().size()); // This fixture starts at wave 2.
		assertTrue(waveMessages().get(0).contains("Fala 2 z 9"));
		assertTrue(waveMessages().get(7).contains("Fala 9 z 9"));
	}

	@Test
	public void temporaryFailureDoesNotForfeitAPartiallySpawnedWave() throws ReflectiveOperationException {
		startPartialWave();
		engine.onTurnReached(1);
		assertEquals(9, state().getSpawnedCreatures());
		now[0] += 2500;
		engine.onTurnReached(2);
		assertEquals(ChallengeArenaState.Lifecycle.ACTIVE, state().getLifecycle());
		assertEquals(9, state().getSpawnedCreatures());
		assertEquals(4, activeCreatures().size());
		zone.remove(blocker);
		now[0] += 2500;
		engine.onTurnReached(3);
		assertEquals(10, state().getSpawnedCreatures());
	}

	@Test
	public void permanentlyBlockedPartialWaveRefundsEntryExactlyOnce() throws ReflectiveOperationException {
		startPartialWave();
		engine.onTurnReached(1);
		assertEquals(9, state().getSpawnedCreatures());
		for (Creature creature : activeCreatures()) {
			creature.setHP(0);
			zone.remove(creature);
		}
		for (int x = 24; x <= 28; x++) {
			zone.collisionMap.setCollide(x, 20);
		}
		now[0] += 2500;
		engine.onTurnReached(2);
		assertEquals("A temporary placement failure is not an immediate forfeit",
				ChallengeArenaState.Lifecycle.ACTIVE, state().getLifecycle());
		now[0] += 60000;
		engine.onTurnReached(3);
		engine.onTurnReached(4);
		assertEquals(ChallengeArenaState.Lifecycle.FAILED, state().getLifecycle());
		assertEquals(0, activeCreatures().size());
		assertFalse(ChallengeArenaManager.isReservedBy(player.getName()));
		assertEquals(ENTRY_FEE, MoneyUtils.getTotalMoneyInCopper(player));
		assertEquals(0, ChallengeArenaRewardService.getTotalSpent(player));
	}

	@Test
	public void longFightDoesNotConsumeTheBlockedWaveTimeout() throws ReflectiveOperationException {
		startPartialWave();
		engine.onTurnReached(1);
		now[0] += 120000;
		engine.onTurnReached(2);
		assertEquals(ChallengeArenaState.Lifecycle.ACTIVE, state().getLifecycle());
		assertEquals(4, activeCreatures().size());
		zone.remove(blocker);
		now[0] += 2500;
		engine.onTurnReached(3);
		assertEquals(10, state().getSpawnedCreatures());
	}

	@Test
	public void timeTrialPausesOnlyIfAPlacementStallStartsBeforeTheDeadline() throws ReflectiveOperationException {
		final WeeklyChallenge weekly = WeeklyChallenge.forWeek(LocalDate.of(2026, 12, 28));
		startPartialWave(0, weekly);
		engine.onTurnReached(1);
		assertEquals(4, state().getSpawnedCreatures());
		final long deadline = now[0] + 810_000L;

		now[0] = deadline - 1000;
		for (final Creature enemy : activeCreatures()) {
			enemy.setHP(0);
			zone.remove(enemy);
		}
		for (int x = 24; x <= 27; x++) {
			addBlocker(x);
		}
		now[0] = deadline + 500;
		engine.onTurnReached(2);
		assertEquals(ChallengeArenaState.Lifecycle.ACTIVE, state().getLifecycle());
		assertEquals(4, state().getSpawnedCreatures());

		zone.remove(blocker);
		now[0] += 2500;
		engine.onTurnReached(3);
		assertEquals(5, state().getSpawnedCreatures());
		now[0] += 999;
		engine.onTurnReached(4);
		assertEquals(ChallengeArenaState.Lifecycle.ACTIVE, state().getLifecycle());
		now[0]++;
		engine.onTurnReached(5);
		assertEquals(ChallengeArenaState.Lifecycle.FAILED, state().getLifecycle());
		assertEquals(0, MoneyUtils.getTotalMoneyInCopper(player));
	}

	@Test
	public void clearingAPartialWaveAtTheDeadlineDoesNotExtendTheTimeTrial() throws ReflectiveOperationException {
		startPartialWave(0, WeeklyChallenge.forWeek(LocalDate.of(2026, 12, 28)));
		engine.onTurnReached(1);
		assertEquals(4, state().getSpawnedCreatures());
		now[0] += 810_000L;
		for (final Creature enemy : activeCreatures()) {
			enemy.setHP(0);
			zone.remove(enemy);
		}
		engine.onTurnReached(2);
		assertEquals(ChallengeArenaState.Lifecycle.FAILED, state().getLifecycle());
		assertEquals(0, MoneyUtils.getTotalMoneyInCopper(player));
	}

	@Test
	public void winnerHasOneMinuteToLootAndGetsRewardOnlyOnce() {
		now[0] = System.currentTimeMillis() + 1000;
		startRun("arena-grace-test", "ArenaWinnerGrace", ChallengeArenaTier.TRIAL, ChallengeArenaTier.TRIAL.getCreatureCount());
		final ChallengeArenaInfo info = new ChallengeArenaInfo(new Area(zone,
				new Rectangle2D.Double(1, 1, 38, 25)), zone, zone.getName(), 20, 30, 20, 20);
		engine = new ChallengeArenaEngine(player, info, () -> now[0]);
		engine.onTurnReached(1);
		assertTrue(info.isInArena(player));
		assertTrue(ChallengeArenaManager.isReservedBy(player.getName()));
		assertEquals(1, ChallengeArenaRewardService.getWins(player));
		now[0] += 59000;
		engine.onTurnReached(2);
		assertTrue(info.isInArena(player));
		assertEquals(1, ChallengeArenaRewardService.getWins(player));
		now[0] += 1000;
		engine.onTurnReached(3);
		assertFalse(info.isInArena(player));
		assertFalse(ChallengeArenaManager.isReserved());
		assertEquals(ChallengeArenaState.Lifecycle.DONE,
				state().getLifecycle());
		assertEquals(1, ChallengeArenaRewardService.getWins(player));
	}

	private ChallengeArenaState state() {
		return ChallengeArenaState.parse(player.getQuest(ChallengeArenaState.QUEST_SLOT));
	}

	@Test
	public void completelyUnspawnableNewWaveStillFailsWithoutAwardingProgress() throws ReflectiveOperationException {
		startPartialWave();
		for (int x = 24; x <= 28; x++) {
			zone.collisionMap.setCollide(x, 20);
		}
		engine.onTurnReached(1);
		assertEquals(ChallengeArenaState.Lifecycle.FAILED, state().getLifecycle());
		assertEquals(5, state().getSpawnedCreatures());
		assertEquals(0, waveMessages().size());
		assertEquals(ENTRY_FEE, MoneyUtils.getTotalMoneyInCopper(player));
	}

	@Test
	public void forfeitDuringPartialWaveCleansUpAndKeepsTheRunFailed() throws ReflectiveOperationException {
		startPartialWave();
		engine.onTurnReached(1);
		assertEquals(4, activeCreatures().size());
		assertTrue(engine.forfeit(player));
		assertEquals(ChallengeArenaState.Lifecycle.FAILED, state().getLifecycle());
		assertEquals(0, activeCreatures().size());
		assertFalse(ChallengeArenaManager.isReservedBy(player.getName()));
		assertEquals(0, MoneyUtils.getTotalMoneyInCopper(player));
		assertEquals(ENTRY_FEE, ChallengeArenaRewardService.getTotalSpent(player));
	}

	@Test
	public void successfulRefillRestartsTimeoutEvenIfItsCreatureDiesBeforeNextTurn() throws ReflectiveOperationException {
		startPartialWave();
		Creature extraBlocker = addBlocker(27);
		engine.onTurnReached(1);
		assertEquals(8, state().getSpawnedCreatures());
		for (Creature creature : activeCreatures()) {
			// This helper normally excludes only the fixture's original blocker.
			if (creature != extraBlocker) {
				creature.setHP(0);
				zone.remove(creature);
			}
		}
		for (int x = 24; x <= 26; x++) {
			addBlocker(x);
		}
		now[0] += 2500;
		engine.onTurnReached(2); // No slots free; start the idle timeout.
		now[0] += 59000;
		zone.remove(extraBlocker);
		engine.onTurnReached(3); // Exactly one of the two missing enemies fits.
		assertEquals(9, state().getSpawnedCreatures());
		for (RPObject object : zone) {
			if (object instanceof ArenaCreature
					&& ((Creature) object).getHP() > 0) {
				((Creature) object).setHP(0);
				zone.remove(object);
				break;
			}
		}
		addBlocker(27);
		now[0] += 2500;
		engine.onTurnReached(4);
		assertEquals("Progress grants a fresh idle timeout, not the old almost-expired one",
				ChallengeArenaState.Lifecycle.ACTIVE, state().getLifecycle());
		assertEquals(9, state().getSpawnedCreatures());
	}

	private Creature addBlocker(final int x) {
		Creature creature = new Creature();
		creature.setBaseHP(100);
		creature.setHP(100);
		zone.add(creature);
		creature.setPosition(x, 20);
		return creature;
	}

	private List<Creature> activeCreatures() {
		List<Creature> result = new ArrayList<>();
		for (RPObject object : zone) {
			if (object instanceof Creature && object != blocker
					&& ((Creature) object).getHP() > 0) {
				result.add((Creature) object);
			}
		}
		return result;
	}

	private List<String> waveMessages() {
		List<String> result = new ArrayList<>();
		for (RPEvent event : player.events()) {
			if (event.has("text") && event.get("text").startsWith("Arena Wyzwań. Fala ")) {
				result.add(event.get("text"));
			}
		}
		return result;
	}

	@Test
	public void stateRoundTripsThroughQuestString() {
		final ChallengeArenaState started = ChallengeArenaState
				.start(ChallengeArenaTier.VETERAN)
				.withSpawnedCreatures(7);

		final ChallengeArenaState parsed = ChallengeArenaState.parse(
				started.serialize());

		assertNotNull(parsed);
		assertEquals(ChallengeArenaState.Lifecycle.ACTIVE,
				parsed.getLifecycle());
		assertEquals(ChallengeArenaTier.VETERAN, parsed.getTier());
		assertEquals(7, parsed.getSpawnedCreatures());
		assertTrue(parsed.getStartedAt() > 0L);
	}

	@Test
	public void malformedLegacyValueDoesNotCrashArena() {
		assertNull(ChallengeArenaState.parse("garbage"));
		assertNull(ChallengeArenaState.parse("active;unknown;5;123"));
		assertNull(ChallengeArenaState.parse("active;TRIAL;bad;123"));
		assertNull(ChallengeArenaState.parse("active;TRIAL;5;bad"));
	}

	@Test
	public void lifecycleCanChangeWithoutLosingRunData() {
		final ChallengeArenaState started = ChallengeArenaState
				.start(ChallengeArenaTier.CHAMPION)
				.withSpawnedCreatures(22);
		final ChallengeArenaState victory = started.withLifecycle(
				ChallengeArenaState.Lifecycle.VICTORY);

		assertEquals(ChallengeArenaTier.CHAMPION, victory.getTier());
		assertEquals(22, victory.getSpawnedCreatures());
		assertEquals(started.getStartedAt(), victory.getStartedAt());
	}

	@Test
	public void playersCanReserveIndependentArenasUntilRelease() {
		assertTrue(ChallengeArenaManager.reserve("Alice"));
		assertTrue(ChallengeArenaManager.isReserved());
		assertTrue(ChallengeArenaManager.isReservedBy("Alice"));
		assertTrue(ChallengeArenaManager.reserve("Bob"));

		ChallengeArenaManager.release("Alice");

		assertFalse(ChallengeArenaManager.isReservedBy("Alice"));
		assertTrue(ChallengeArenaManager.isReservedBy("Bob"));
		ChallengeArenaManager.release("Bob");
		assertFalse(ChallengeArenaManager.isReserved());
	}

	@Test
	public void samePlayerMayReenterReservationPathSafely() {
		assertTrue(ChallengeArenaManager.reserve("Alice"));
		assertTrue(ChallengeArenaManager.reserve("Alice"));
		assertTrue(ChallengeArenaManager.isReservedBy("Alice"));
	}

	@Test
	public void lobbyReturnIsDirectlyInFrontOfArenaMaster() {
		assertEquals(ChallengeArenaZone.NPC_X, ChallengeArenaZone.LOBBY_RETURN_X);
		assertEquals(ChallengeArenaZone.NPC_Y + 1, ChallengeArenaZone.LOBBY_RETURN_Y);
	}

	@Test
	public void teleportToLobbyPlacesWinnerFacingArenaMaster() {
		final String zoneName = "int_tarnow_challenge_arena_return_test";
		final StendhalRPZone zone = new StendhalRPZone(zoneName, 64, 64);
		MockStendlRPWorld.get().addRPZone(zone);

		final ChallengeArenaInfo info = new ChallengeArenaInfo(
				new Area(zone, new Rectangle2D.Double(1, 1, 62, 39)),
				zone, zoneName,
				ChallengeArenaZone.LOBBY_RETURN_X,
				ChallengeArenaZone.LOBBY_RETURN_Y,
				32, 19);

		final Player player = PlayerTestHelper.createPlayer("ArenaWinner");
		player.setPosition(32, 19);
		zone.add(player);

		assertTrue(info.teleportToLobby(player));
		assertSame(zone, player.getZone());
		assertEquals(ChallengeArenaZone.LOBBY_RETURN_X, player.getX());
		assertEquals(ChallengeArenaZone.LOBBY_RETURN_Y, player.getY());
		assertEquals(Direction.UP, player.getDirection());
	}

	private static final ChallengeArenaTier[] REWARD_TIERS = {
		ChallengeArenaTier.HUNTER,
		ChallengeArenaTier.VETERAN,
		ChallengeArenaTier.CHAMPION,
		ChallengeArenaTier.LEGEND
	};

	@BeforeClass
	public static void createRPClasses() {
		new RPClassGenerator().createRPClassesWithoutBaking();
	}

	@Test
	public void configuredPoolsUseFullHundredPercentWeight() {
		for (final ChallengeArenaTier tier : REWARD_TIERS) {
			assertEquals(tier.name(), 100,
					ChallengeArenaLootService.getConfiguredTotalWeight(tier));
			final List<String> names =
					ChallengeArenaLootService.getConfiguredRewardNames(tier);
			final Set<String> unique = new HashSet<String>(names);
			assertEquals(tier.name(), names.size(), unique.size());
		}
		assertTrue(ChallengeArenaLootService.getConfiguredRewardNames(
				ChallengeArenaTier.TRIAL).isEmpty());
		assertTrue(ChallengeArenaLootService.getConfiguredRewardNames(
				ChallengeArenaTier.SKIRMISH).isEmpty());
	}

	@Test
	public void everyConfiguredItemExistsAndIsSafeEquipment() {
		final EntityManager entityManager = SingletonRepository.getEntityManager();
		for (final ChallengeArenaTier tier : REWARD_TIERS) {
			for (final String itemName
					: ChallengeArenaLootService.getConfiguredRewardNames(tier)) {
				assertTrue(itemName, entityManager.isItem(itemName));
				assertTrue(itemName,
						ChallengeArenaLootService.isSafeEquipmentReward(
								entityManager, itemName, 500));
			}
		}
	}

	@Test
	public void weightedSelectionUsesDesignedGroupBoundaries() {
		assertEquals("zbroja chaosu", ChallengeArenaLootService.selectRewardName(
				500, ChallengeArenaTier.HUNTER, 0.0, 0.0));
		assertEquals("lodowa zbroja", ChallengeArenaLootService.selectRewardName(
				500, ChallengeArenaTier.HUNTER, 0.45, 0.0));
		assertEquals("zbroja mainiocyjska", ChallengeArenaLootService.selectRewardName(
				500, ChallengeArenaTier.HUNTER, 0.70, 0.0));
		assertEquals("miecz chaosu", ChallengeArenaLootService.selectRewardName(
				500, ChallengeArenaTier.HUNTER, 0.90, 0.0));

		assertEquals("czarna zbroja", ChallengeArenaLootService.selectRewardName(
				500, ChallengeArenaTier.LEGEND, 0.0, 0.0));
		assertEquals("magiczna zbroja płytowa",
				ChallengeArenaLootService.selectRewardName(
						500, ChallengeArenaTier.LEGEND, 0.25, 0.0));
		assertEquals("zbroja wampirza", ChallengeArenaLootService.selectRewardName(
				500, ChallengeArenaTier.LEGEND, 0.45, 0.0));
		assertEquals("czarny płaszcz smoczy",
				ChallengeArenaLootService.selectRewardName(
						500, ChallengeArenaTier.LEGEND, 0.60, 0.0));
		assertEquals("ognisty miecz demonów",
				ChallengeArenaLootService.selectRewardName(
						500, ChallengeArenaTier.LEGEND, 0.76, 0.0));
		assertEquals("zbroja z mithrilu", ChallengeArenaLootService.selectRewardName(
				500, ChallengeArenaTier.LEGEND, 0.96, 0.0));
		assertEquals("płaszcz z mithrilu", ChallengeArenaLootService.selectRewardName(
				500, ChallengeArenaTier.LEGEND, 0.999999, 0.999999));
	}

	@Test
	public void itemLevelMayExceedPlayerByAtMostFifty() {
		final EntityManager entityManager = SingletonRepository.getEntityManager();
		assertFalse(ChallengeArenaLootService.isSafeEquipmentReward(
				entityManager, "ognisty miecz demonów", 249));
		assertTrue(ChallengeArenaLootService.isSafeEquipmentReward(
				entityManager, "ognisty miecz demonów", 250));
	}

	@Test
	public void definitionValueDoesNotLimitCuratedRewards() {
		final EntityManager entityManager = SingletonRepository.getEntityManager();
		final Item item = entityManager.getItem("ognisty miecz demonów",
				ItemCreationContext.restore());
		assertNotNull(item);
		assertTrue(item.getDefinitionValue() > 500_000);
		assertTrue(ChallengeArenaLootService.isSafeEquipmentReward(
				entityManager, item.getName(), 500));
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsOutOfRangeRewardRolls() {
		ChallengeArenaLootService.selectRewardName(500,
				ChallengeArenaTier.LEGEND, 1.0, 0.0);
	}

	@Test
	public void legendEquipmentChestNeverAwardsCommon() {
		for (int i = 0; i < 150; i++) {
			final Item reward = ChallengeArenaLootService.createEquipmentReward(500, ChallengeArenaTier.LEGEND);
			assertNotNull(reward);
			assertTrue(reward.getRarity().ordinal() >= ItemRarity.RARE.ordinal());
		}
	}
}
