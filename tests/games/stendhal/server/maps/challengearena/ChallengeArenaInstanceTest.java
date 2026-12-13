/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena;

import static org.junit.Assert.*;
import static utilities.SpeakerNPCTestHelper.getReply;

import java.awt.geom.Rectangle2D;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Level;
import games.stendhal.common.constants.CurrencyReform;
import games.stendhal.common.tiled.StendhalMapStructure;
import games.stendhal.server.actions.CommandCenter;
import games.stendhal.server.actions.move.MoveToAction;
import games.stendhal.server.core.config.zone.TMXLoader;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rule.rarity.ItemAffixRerollService;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.item.ChallengeArenaRewardChest;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.Potion;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.item.money.MoneyUtils;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.npc.NPC;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.fsm.Engine;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.util.Area;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPObject;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class ChallengeArenaInstanceTest {
	private StendhalRPZone lobby;
	private final List<Player> players = new ArrayList<>();
	private int initialInstances;

	@BeforeClass public static void init() throws Exception { QuestHelper.setUpBeforeClass(); }

	@Before public void setup() throws Exception {
		ChallengeArenaManager.clearForTests();
		// Real maps populate the arena's creature cache; this fixture loads only the arena map.
		SingletonRepository.getEntityManager().getCreature("szczur");
		lobby = new StendhalRPZone("arena_private_test_lobby", 64, 64);
		final StendhalMapStructure map = TMXLoader.load("data/maps/interiors/tarnow/challenge_arena.tmx");
		lobby.addCollisionLayer(lobby.getName() + ".collision", map.getLayer("collision"));
		MockStendlRPWorld.get().addRPZone(lobby);
		ChallengeArenaManager.configureArena(new ChallengeArenaInfo(new Area(lobby,
				new Rectangle2D.Double(1, 1, 62, 39)), lobby, lobby.getName(), 32, 47, 32, 19));
		initialInstances = SingletonRepository.getRPWorld().getInstanceZoneManager().getInstanceCount();
	}

	@After public void cleanup() throws Exception {
		for (final Player player : players) {
			final ChallengeArenaInfo info = ChallengeArenaManager.getArenaInfo(player.getName());
			if (info != null) {
				if (info.getEngine() != null) { info.getEngine().forfeit(player); }
				if (info.isInZone(player)) { info.teleportToLobby(player); }
				ChallengeArenaManager.release(player.getName(), info);
			}
			SingletonRepository.getRPWorld().getInstanceZoneManager().releaseMember(player.getName());
			if (player.getZone().has(player.getID())) { player.getZone().remove(player); }
		}
		ChallengeArenaManager.clearForTests();
	}

	private Player player(final String name) {
		final Player player = PlayerTestHelper.createPlayer(name);
		lobby.add(player);
		player.setPosition(32, 47);
		players.add(player);
		MoneyUtils.giveMoney(player, ChallengeArenaTier.TRIAL.getEntryFee() * 2);
		return player;
	}

	private ChallengeArenaInfo start(final Player player) {
		return start(player, null);
	}

	private ChallengeArenaInfo start(final Player player, final LocalDate weeklyDate) {
		return start(player, ChallengeArenaTier.TRIAL, weeklyDate);
	}

	private ChallengeArenaInfo start(final Player player, final ChallengeArenaTier tier,
			final LocalDate weeklyDate) {
		new StartChallengeArenaAction(tier, weeklyDate)
				.fire(player, null, new EventRaiser(player));
		final ChallengeArenaInfo info = ChallengeArenaManager.getArenaInfo(player.getName());
		assertNotNull(info);
		assertEquals(info.getZone().getName(), info.getZone().getAttributes().get("runtime_zone"));
		assertTrue(info.isInArena(player));
		assertNotNull(info.getEngine());
		for (int x = 31; x <= 33; x++) {
			assertFalse("Exit must be on a walkable tile of the real arena map",
					info.getZone().collisionMap.collides(x, ChallengeArenaInstanceFactory.EXIT_Y));
		}
		return info;
	}

	@Test public void fourthHealingPotionDoesNotLeaveTheStackOrHeal() {
		final Player owner = player("WeeklyPotionOwner");
		final ChallengeArenaInfo info = start(owner, LocalDate.of(2026, 12, 14));
		final Potion potion = (Potion) SingletonRepository.getEntityManager().getItem("eliksir");
		potion.setQuantity(5);
		owner.getSlot("bag").add(potion);
		for (int i = 0; i < 3; i++) {
			owner.setHP(1);
			assertTrue(potion.onUsed(owner));
			assertTrue(owner.getHP() > 1);
		}
		owner.setHP(1);
		assertFalse(potion.onUsed(owner));
		assertEquals(2, potion.getQuantity());
		assertEquals(1, owner.getHP());
		assertTrue(info.getEngine().forfeit(owner));
		assertTrue(potion.onUsed(owner));
	}

	@Test public void pressureAddsTheSecondWaveWithTheFirstStillAlive() {
		final Player owner = player("WeeklyPressureOwner");
		final LocalDate week = LocalDate.of(2026, 12, 21);
		final ChallengeArenaInfo info = start(owner, week);
		final long[] now = {1000L};
		final ChallengeArenaEngine engine = new ChallengeArenaEngine(owner, info, () -> now[0], week);
		try {
			engine.onTurnReached(1);
			final Creature first = (Creature) info.getZone().getEntitiesOfClass(Creature.class).iterator().next();
			assertEquals(4, state(owner).getSpawnedCreatures());
			now[0] += 24999;
			engine.onTurnReached(2);
			assertEquals(4, state(owner).getSpawnedCreatures());
			now[0]++;
			engine.onTurnReached(3);
			assertEquals(7, state(owner).getSpawnedCreatures());
			assertTrue(first.getHP() > 0 && info.getZone().has(first.getID()));
		} finally {
			engine.stop();
		}
	}

	@Test public void repeatVictoryOnlyGrantsOneWeeklyBonusAndDoesNotSetRank() {
		final Player owner = player("WeeklyRewardOwner");
		final LocalDate week = LocalDate.of(2026, 12, 14);
		final int startingXp = owner.getXP();
		Map<String, Integer> firstLoot = null;
		for (int i = 0; i < 2; i++) {
			final ChallengeArenaEngine engine = start(owner, week).getEngine();
			assertEquals((1 - i) * 50_000, MoneyUtils.getTotalMoneyInCopper(owner));
			assertEquals((1 + i) * 50_000, ChallengeArenaRewardService.getTotalSpent(owner));
			owner.setQuest(ChallengeArenaState.QUEST_SLOT, state(owner)
					.withSpawnedCreatures(ChallengeArenaTier.TRIAL.getCreatureCount()).serialize());
			engine.onTurnReached(1);
			assertTrue(engine.forfeit(owner));
			final Map<String, Integer> loot = getWeeklyLoot(owner, ChallengeArenaTier.TRIAL);
			assertEquals(1, loot.size());
			if (i == 0) {
				firstLoot = loot;
			} else {
				assertEquals(firstLoot, loot);
			}
		}
		assertEquals(3, owner.getNumberOfEquipped("fragment glifu"));
		assertEquals(startingXp + 60_000, owner.getXP());
		assertEquals(week.toString(), owner.getQuest(ChallengeArenaWeekly.REWARD_SLOT));
		assertEquals(0, ChallengeArenaRewardService.getWins(owner));
		assertTrue(ChallengeArenaWeekly.isBonusAvailable(owner, week.plusWeeks(1)));
	}

	@Test public void firstWavePlacementFailureRefundsTheFeeExactlyOnce() {
		final Player owner = player("WeeklyFirstWaveRefund");
		ChallengeArenaManager.configureArena(new ChallengeArenaInfo(new Area(lobby,
				new Rectangle2D.Double(32, 19, 1, 1)), lobby, lobby.getName(), 32, 47, 32, 19));
		final ChallengeArenaEngine engine = start(owner, LocalDate.of(2026, 12, 14)).getEngine();
		assertEquals(50_000, MoneyUtils.getTotalMoneyInCopper(owner));
		engine.onTurnReached(1);
		engine.onTurnReached(2);
		assertEquals(ChallengeArenaState.Lifecycle.FAILED, state(owner).getLifecycle());
		assertEquals(0, state(owner).getSpawnedCreatures());
		assertEquals(100_000, MoneyUtils.getTotalMoneyInCopper(owner));
		assertEquals(0, ChallengeArenaRewardService.getTotalSpent(owner));
		assertNull(owner.getQuest(ChallengeArenaWeekly.REWARD_SLOT));
		assertSame(lobby, owner.getZone());
		assertNull(ChallengeArenaManager.getArenaInfo(owner.getName()));
	}

	@Test public void firstWaveRefundWaitsAtTheMasterWhenTheInventoryIsFull() {
		final Player owner = player("WeeklyPendingRefund");
		ChallengeArenaManager.configureArena(new ChallengeArenaInfo(new Area(lobby,
				new Rectangle2D.Double(32, 19, 1, 1)), lobby, lobby.getName(), 32, 47, 32, 19));
		final ChallengeArenaInfo info = start(owner, LocalDate.of(2026, 12, 14));
		assertTrue(MoneyUtils.removeMoney(owner, 50_000));
		fillCarryingSlotsFor(owner, CurrencyReform.useReformedCurrency() ? "dukat" : "money");
		info.getEngine().onTurnReached(1);
		assertSame(lobby, owner.getZone());
		assertEquals(0, MoneyUtils.getTotalMoneyInCopper(owner));
		assertEquals(0, ChallengeArenaRewardService.getTotalSpent(owner));
		assertTrue(ChallengeArenaPendingRewards.hasPending(owner));
		freeOneBagSlot(owner);
		assertEquals("Odbierasz zaległe nagrody z areny.", ChallengeArenaPendingRewards.claim(owner));
		assertEquals(50_000, MoneyUtils.getTotalMoneyInCopper(owner));
		assertFalse(ChallengeArenaPendingRewards.hasPending(owner));
	}

	@Test public void fullInventoryRewardsSurviveReloggingAndCanBeClaimedInParts() {
		final Player owner = player("WeeklyPendingRewards");
		final LocalDate week = LocalDate.of(2026, 12, 14);
		owner.setLevel(300);
		owner.setXP(Level.getXP(300));
		MoneyUtils.giveMoney(owner, 200_000);
		final ChallengeArenaTier tier = ChallengeArenaTier.HUNTER;
		final ChallengeArenaInfo info = start(owner, tier, week);
		fillCarryingSlotsFor(owner, "fragment glifu");
		owner.setQuest(ChallengeArenaState.QUEST_SLOT, state(owner)
				.withSpawnedCreatures(tier.getCreatureCount()).serialize());
		info.getEngine().onTurnReached(1);
		assertTrue(info.getZone().getEntitiesOfClass(Item.class).isEmpty());
		assertTrue(ChallengeArenaPendingRewards.hasPending(owner));
		assertEquals(0, owner.getNumberOfEquipped("fragment glifu"));
		assertEquals(week.toString(), owner.getQuest(ChallengeArenaWeekly.REWARD_SLOT));
		final int earnedLevel = owner.getLevel();
		assertTrue(info.getEngine().forfeit(owner));
		Player.destroy(owner);
		final Player restored = new Player(new RPObject(owner));
		lobby.add(restored);
		players.add(restored);
		assertTrue(ChallengeArenaPendingRewards.hasPending(restored));
		assertFalse(ChallengeArenaWeekly.isBonusAvailable(restored, week));
		restored.setLevel(350);

		ChallengeArenaNPC.create(lobby, 32, 49);
		final SpeakerNPC master = lobby.getEntitiesOfClass(SpeakerNPC.class).stream()
				.map(SpeakerNPC.class::cast).filter(npc -> "Mistrz Wyzwań".equals(npc.getName())).findFirst().get();
		final Engine dialog = master.getEngine();
		dialog.step(restored, "cześć");
		assertTrue(getReply(master).contains("Czekają tu na ciebie nagrody"));
		dialog.step(restored, "odbierz nagrody");
		assertTrue(getReply(master).contains("Zwolnij miejsce"));
		assertTrue(ChallengeArenaPendingRewards.hasPending(restored));

		freeOneBagSlot(restored);
		dialog.step(restored, "odbierz nagrody");
		assertTrue(getReply(master).contains("część zaległych nagród"));
		assertEquals(4, restored.getNumberOfEquipped("fragment glifu"));
		assertEquals(0, restored.getNumberOfEquipped(ChallengeArenaRewardService.REWARD_CHEST_NAME));

		freeOneBagSlot(restored);
		dialog.step(restored, "odbierz nagrody");
		assertTrue(getReply(master).contains("część zaległych nagród"));
		final Item chest = restored.getAllEquipped(ChallengeArenaRewardService.REWARD_CHEST_NAME).get(0);
		assertEquals(ChallengeArenaRewardChest.createRewardData(tier, earnedLevel), chest.getItemData());
		assertEquals(restored.getName(), chest.getBoundTo());
		assertTrue(getWeeklyLoot(restored, tier).isEmpty());
		freeOneBagSlot(restored);
		dialog.step(restored, "odbierz nagrody");
		assertTrue(getReply(master).contains("Odbierasz zaległe nagrody"));
		final Map<String, Integer> loot = getWeeklyLoot(restored, tier);
		assertEquals(1, loot.size());
		assertFalse(ChallengeArenaPendingRewards.hasPending(restored));
		dialog.step(restored, "odbierz nagrody");
		assertTrue(getReply(master).contains("Nie masz nagród do odebrania"));
		assertEquals(4, restored.getNumberOfEquipped("fragment glifu"));
		assertEquals(1, restored.getNumberOfEquipped(ChallengeArenaRewardService.REWARD_CHEST_NAME));
		assertEquals(loot, getWeeklyLoot(restored, tier));
	}

	@Test public void weeklyLootUsesExistingItemsAndTheAdvertisedStoneChances() {
		final int[] chances = {0, 0, 0, 3, 5, 8};
		for (final ChallengeArenaTier tier : ChallengeArenaTier.values()) {
			final int chance = chances[tier.ordinal()];
			int stoneRolls = 0;
			for (int roll = 0; roll < 100; roll++) {
				final ChallengeArenaWeeklyLoot loot = ChallengeArenaWeeklyLoot.roll(tier, roll, 0);
				if (ItemAffixRerollService.STONE.equals(loot.itemName)) {
					stoneRolls++;
					assertEquals(1, loot.quantity);
				}
			}
			assertEquals(chance, stoneRolls);
			for (int material = 0; material < 3; material++) {
				final ChallengeArenaWeeklyLoot loot = ChallengeArenaWeeklyLoot.roll(tier, chance, material);
				assertFalse(ItemAffixRerollService.STONE.equals(loot.itemName));
				assertTrue(SingletonRepository.getEntityManager().getItem(loot.itemName) instanceof StackableItem);
				assertTrue(loot.quantity > 0);
			}
		}
	}

	@Test public void deferredTransformationStoneIsBoundToItsWinner() {
		final Player owner = player("WeeklyStoneOwner");
		final ChallengeArenaWeeklyLoot stone = ChallengeArenaWeeklyLoot.roll(ChallengeArenaTier.LEGEND, 0, 0);
		fillCarryingSlotsFor(owner, stone.itemName);
		final ChallengeArenaPendingRewards pending = new ChallengeArenaPendingRewards(owner);
		pending.grant(stone.itemName, stone.quantity);
		assertTrue(pending.save());
		assertFalse(owner.isEquipped(ItemAffixRerollService.STONE));
		freeOneBagSlot(owner);
		assertEquals("Odbierasz zaległe nagrody z areny.", ChallengeArenaPendingRewards.claim(owner));
		final Item claimed = owner.getAllEquipped(ItemAffixRerollService.STONE).get(0);
		assertEquals(owner.getName(), claimed.getBoundTo());
		assertEquals(1, claimed.getQuantity());
	}

	private Map<String, Integer> getWeeklyLoot(final Player player, final ChallengeArenaTier tier) {
		final Map<String, Integer> loot = new LinkedHashMap<>();
		for (int material = 0; material < 3; material++) {
			final String itemName = ChallengeArenaWeeklyLoot.roll(tier, 99, material).itemName;
			final int quantity = player.getNumberOfEquipped(itemName);
			if (quantity > 0) {
				loot.put(itemName, quantity);
			}
		}
		final int stones = player.getNumberOfEquipped(ItemAffixRerollService.STONE);
		if (stones > 0) {
			loot.put(ItemAffixRerollService.STONE, stones);
		}
		return loot;
	}

	private void fillCarryingSlotsFor(final Player player, final String itemName) {
		final Item example = SingletonRepository.getEntityManager().getItem(itemName);
		for (final String slot : example.getPossibleSlots()) {
			if (player.hasSlot(slot)) {
				while (!player.getSlot(slot).isFull()) {
					player.getSlot(slot).add(SingletonRepository.getEntityManager().getItem("jabłko"));
				}
			}
		}
	}

	private void freeOneBagSlot(final Player player) {
		for (final RPObject item : player.getSlot("bag")) {
			if (item instanceof Item && "jabłko".equals(((Item) item).getName())) {
				assertTrue(player.drop((Item) item));
				return;
			}
		}
		fail("The fixture should have a filler item to remove");
	}

	@Test public void mondayVictoriesCanPayTheEndingAndNewEditionOnlyOnceEach() {
		final Player owner = player("WeeklyAcrossMidnight");
		MoneyUtils.giveMoney(owner, 50_000);
		final long midnight = Instant.parse("2026-12-13T23:00:00Z").toEpochMilli();
		final LocalDate oldWeek = ChallengeArenaWeekly.weekAt(midnight - 1);
		final LocalDate newWeek = ChallengeArenaWeekly.weekAt(midnight);
		final LocalDate[] editions = {oldWeek, newWeek, newWeek};
		for (int i = 0; i < editions.length; i++) {
			final ChallengeArenaInfo info = start(owner, editions[i]);
			owner.setQuest(ChallengeArenaState.QUEST_SLOT, "active;TRIAL;10;" + (midnight + i * 10_000 - 1000));
			final long winTime = midnight + i * 10_000 + 1000;
			final ChallengeArenaEngine engine = new ChallengeArenaEngine(owner, info, () -> winTime, editions[i]);
			try {
				engine.onTurnReached(1);
				assertEquals(editions[i].toString(), owner.getQuest(ChallengeArenaWeekly.REWARD_SLOT));
				assertTrue(engine.forfeit(owner));
			} finally {
				engine.stop();
			}
		}
		assertEquals(115_000, owner.getXP());
		assertEquals(5, owner.getNumberOfEquipped("fragment glifu"));
	}

	@Test public void weeklyRotationUsesMondayAtMidnightInWarsaw() {
		final LocalDate sundayWeek = ChallengeArenaWeekly.weekAt(
				Instant.parse("2026-12-13T22:59:59Z").toEpochMilli());
		final LocalDate mondayWeek = ChallengeArenaWeekly.weekAt(
				Instant.parse("2026-12-13T23:00:00Z").toEpochMilli());
		assertEquals(LocalDate.of(2026, 12, 14), mondayWeek);
		assertEquals(ChallengeArenaWeekly.PRESSURE, ChallengeArenaWeekly.forWeek(sundayWeek));
		assertEquals(ChallengeArenaWeekly.THREE_POTIONS, ChallengeArenaWeekly.forWeek(mondayWeek));
	}

	private ChallengeArenaState state(final Player player) {
		return ChallengeArenaState.parse(player.getQuest(ChallengeArenaState.QUEST_SLOT));
	}

	@Test public void concurrentRunsIsolatePlayersLootAndCharges() {
		final Player alice = player("PrivateArenaAlice"), bob = player("PrivateArenaBob");
		final ChallengeArenaInfo first = start(alice), second = start(bob);
		assertNotSame(first.getZone(), second.getZone());
		assertNotSame(lobby, first.getZone());
		assertEquals(initialInstances + 2,
				SingletonRepository.getRPWorld().getInstanceZoneManager().getInstanceCount());
		assertFalse(first.getZone().has(bob.getID()));
		assertEquals(50_000, MoneyUtils.getTotalMoneyInCopper(alice));
		new StartChallengeArenaAction(ChallengeArenaTier.TRIAL).fire(alice, null, new EventRaiser(alice));
		assertSame(first, ChallengeArenaManager.getArenaInfo(alice.getName()));
		assertEquals(50_000, MoneyUtils.getTotalMoneyInCopper(alice));
		final Item loot = SingletonRepository.getEntityManager().getItem("miecz");
		first.getZone().add(loot);
		assertFalse(second.getZone().has(loot.getID()));
		assertTrue(first.getEngine().forfeit(alice));
		assertSame(lobby, alice.getZone());
		assertNull(ChallengeArenaManager.getArenaInfo(alice.getName()));
		assertSame(second.getZone(), bob.getZone());
		assertNotNull(second.getEngine());
		assertEquals(initialInstances + 1,
				SingletonRepository.getRPWorld().getInstanceZoneManager().getInstanceCount());
	}

	@Test public void fighterCanClickAWalkableTileDuringCombatWithoutLosingTarget() {
		final Player fighter = player("MouseArenaFighter");
		final ChallengeArenaInfo info = start(fighter);
		final Creature opponent = SingletonRepository.getEntityManager().getCreature("szczur");
		opponent.setPosition(31, 19);
		info.getZone().add(opponent);
		fighter.setTarget(opponent);
		opponent.setTarget(fighter);
		final RPAction click = new RPAction();
		click.put("type", "moveto");
		click.put("x", 34);
		click.put("y", 19);
		new MoveToAction().onAction(fighter, click);
		assertTrue("A mouse click during combat must start the path", fighter.hasPath());
		assertSame(opponent, fighter.getAttackTarget());
		assertSame(info.getZone(), fighter.getZone());
		assertSame(info, ChallengeArenaManager.getArenaInfo(fighter.getName()));
	}

	@Test public void cannotTeleportAnotherPlayerAnywhereIntoPrivateMap() {
		final Player owner = player("PrivateArenaOwner"), stranger = player("PrivateArenaStranger");
		final ChallengeArenaInfo info = start(owner);
		assertFalse(stranger.teleport(info.getZone(), 32, 19, null, null));
		assertSame(lobby, stranger.getZone());
		assertFalse(info.getZone().isPublicAccessible());
		assertFalse(info.getZone().isTeleportInAllowed(32, 19));
	}

	@Test public void administratorCanTeleportWalkAndUseExitWithoutGhostMode() {
		final Player owner = player("AdminVisitOwner"), admin = player("AdminArenaVisitor");
		admin.setAdminLevel(8);
		final ChallengeArenaInfo info = start(owner);
		final String ownerState = owner.getQuest(ChallengeArenaState.QUEST_SLOT);
		final long money = MoneyUtils.getTotalMoneyInCopper(admin);
		MockStendhalRPRuleProcessor.get().addPlayer(owner);
		final RPAction teleport = new RPAction();
		teleport.put("type", "teleportto"); teleport.put("target", owner.getName());
		assertTrue(CommandCenter.execute(admin, teleport));
		assertSame(info.getZone(), admin.getZone());
		assertFalse(admin.isGhost());
		assertFalse(admin.isArenaSpectator());
		assertTrue("The arena gate must allow administrative movement", admin.canMoveTo(34, 19));
		for (final Entity entity : info.getZone().getEntitiesAt(0, 0)) {
			if (entity instanceof ChallengeArenaPlayerGate) {
				final ChallengeArenaPlayerGate gate = (ChallengeArenaPlayerGate) entity;
				gate.onEntered(admin, info.getZone(), admin.getX(), admin.getY());
				assertFalse(gate.isObstacle(admin));
			}
		}
		admin.setPosition(32, ChallengeArenaInstanceFactory.EXIT_Y - 1);
		assertTrue(info.getZone().getPortal(32, ChallengeArenaInstanceFactory.EXIT_Y).onUsed(admin));
		assertSame(lobby, admin.getZone());
		assertSame(info.getZone(), owner.getZone());
		assertNotNull(info.getEngine());
		assertEquals(ownerState, owner.getQuest(ChallengeArenaState.QUEST_SLOT));
		assertEquals(money, MoneyUtils.getTotalMoneyInCopper(admin));
		assertEquals(0, ChallengeArenaRewardService.getWins(admin));
	}

	@Test public void supportPrivilegesDoNotGrantPrivateArenaEntry() {
		final Player owner = player("SupportVisitOwner"), support = player("SupportArenaVisitor");
		support.setAdminLevel(1);
		final ChallengeArenaInfo info = start(owner);
		assertFalse(support.teleport(info.getZone(), 32, 19, null, null));
		assertSame(lobby, support.getZone());
	}

	@Test public void anAdministratorFightingHisOwnTrialStillForfeitsThroughTheExit() {
		final Player admin = player("AdminArenaFighter");
		admin.setAdminLevel(8);
		final ChallengeArenaInfo info = start(admin);
		admin.setPosition(32, ChallengeArenaInstanceFactory.EXIT_Y - 1);
		assertTrue(info.getZone().getPortal(32, ChallengeArenaInstanceFactory.EXIT_Y).onUsed(admin));
		assertSame(lobby, admin.getZone());
		assertEquals(ChallengeArenaState.Lifecycle.FAILED,
				ChallengeArenaState.parse(admin.getQuest(ChallengeArenaState.QUEST_SLOT)).getLifecycle());
		assertNull(ChallengeArenaManager.getArenaInfo(admin.getName()));
		assertEquals(0, ChallengeArenaRewardService.getWins(admin));
	}

	@Test public void administrativeVisitorsReturnToLobbyWhenThePrivateArenaCloses() {
		final Player owner = player("AdminReturnOwner"), admin = player("AdminReturnVisitor");
		admin.setAdminLevel(8);
		final ChallengeArenaInfo info = start(owner);
		assertTrue(admin.teleport(info.getZone(), 34, 19, null, admin));
		assertTrue(info.getEngine().forfeit(owner));
		assertSame(lobby, admin.getZone());
		assertSame(lobby, owner.getZone());
		assertFalse(admin.isGhost());
		assertEquals(0, ChallengeArenaRewardService.getWins(admin));
	}

	@Test public void logoutPersistsLobbyAndOnlyDestroysOwnArena() throws Exception {
		final Player alice = player("PrivateArenaLogout"), bob = player("PrivateArenaRemaining");
		final ChallengeArenaInfo first = start(alice), second = start(bob);
		Player.destroy(alice);
		assertEquals(lobby.getName(), alice.get("zoneid"));
		assertEquals(32, alice.getInt("x"));
		assertEquals(47, alice.getInt("y"));
		assertEquals(ChallengeArenaState.Lifecycle.FAILED,
				ChallengeArenaState.parse(alice.getQuest(ChallengeArenaState.QUEST_SLOT)).getLifecycle());
		SingletonRepository.getRPWorld().getInstanceZoneManager().releaseMember(alice.getName());
		assertNull(ChallengeArenaManager.getArenaInfo(alice.getName()));
		assertNull(SingletonRepository.getRPWorld().getZone(first.getZone().getName()));
		assertSame(second, ChallengeArenaManager.getArenaInfo(bob.getName()));
	}

	@Test public void victoryExitKeepsRewardAndDestroysMap() {
		final Player owner = player("PrivateArenaWinner");
		final ChallengeArenaInfo info = start(owner);
		owner.setQuest(ChallengeArenaState.QUEST_SLOT, ChallengeArenaState.start(ChallengeArenaTier.TRIAL)
				.withSpawnedCreatures(ChallengeArenaTier.TRIAL.getCreatureCount()).serialize());
		final ChallengeArenaEngine engine = info.getEngine();
		engine.onTurnReached(1);
		assertEquals(1, ChallengeArenaRewardService.getWins(owner));
		owner.setPosition(32, ChallengeArenaInstanceFactory.EXIT_Y - 1);
		assertTrue(info.getZone().getPortal(32, ChallengeArenaInstanceFactory.EXIT_Y).onUsed(owner));
		assertSame(lobby, owner.getZone());
		assertEquals(ChallengeArenaState.Lifecycle.DONE,
				ChallengeArenaState.parse(owner.getQuest(ChallengeArenaState.QUEST_SLOT)).getLifecycle());
		engine.onTurnReached(2);
		assertEquals(1, ChallengeArenaRewardService.getWins(owner));
		assertNull(ChallengeArenaManager.getArenaInfo(owner.getName()));
	}

	@Test public void unfinishedExitAndDeathDoNotAwardVictory() {
		final Player owner = player("PrivateArenaForfeit"), dead = player("PrivateArenaDead");
		final ChallengeArenaInfo first = start(owner), second = start(dead);
		owner.setPosition(32, ChallengeArenaInstanceFactory.EXIT_Y - 1);
		assertTrue(first.getZone().getPortal(32, ChallengeArenaInstanceFactory.EXIT_Y).onUsed(owner));
		dead.setHP(0);
		second.getEngine().onTurnReached(1);
		assertSame(lobby, owner.getZone());
		assertSame(lobby, dead.getZone());
		assertFalse(ChallengeArenaManager.isReserved());
		assertEquals(0, ChallengeArenaRewardService.getWins(owner));
		assertEquals(0, ChallengeArenaRewardService.getWins(dead));
	}

	@Test public void insufficientMoneyDoesNotCreateOrReserveMap() {
		final Player owner = player("PrivateArenaNoMoney");
		MoneyUtils.removeMoney(owner, MoneyUtils.getTotalMoneyInCopper(owner));
		new StartChallengeArenaAction(ChallengeArenaTier.TRIAL).fire(owner, null, new EventRaiser(owner));
		assertFalse(ChallengeArenaManager.isReservedBy(owner.getName()));
		assertNull(ChallengeArenaManager.getArenaInfo(owner.getName()));
		assertSame(lobby, owner.getZone());
		assertEquals(initialInstances, SingletonRepository.getRPWorld().getInstanceZoneManager().getInstanceCount());
	}

	@Test public void failedEntryRefundsStakeAndDestroysEmptyInstance() {
		final Player owner = player("PrivateArenaFailedEntry");
		final ChallengeArenaInfo unreachable = new ChallengeArenaInfo(new Area(lobby,
				new Rectangle2D.Double(1000, 1000, 1, 1)), lobby, lobby.getName(), 32, 47, 32, 19);
		ChallengeArenaManager.configureArena(unreachable);
		new StartChallengeArenaAction(ChallengeArenaTier.TRIAL).fire(owner, null, new EventRaiser(owner));
		assertEquals(100_000, MoneyUtils.getTotalMoneyInCopper(owner));
		new StartChallengeArenaAction(ChallengeArenaTier.TRIAL, LocalDate.of(2026, 12, 14))
				.fire(owner, null, new EventRaiser(owner));
		assertEquals(100_000, MoneyUtils.getTotalMoneyInCopper(owner));
		assertEquals(0, ChallengeArenaRewardService.getTotalSpent(owner));
		assertSame(lobby, owner.getZone());
		assertFalse(ChallengeArenaManager.isReserved());
		assertEquals(initialInstances, SingletonRepository.getRPWorld().getInstanceZoneManager().getInstanceCount());
	}

	@Test public void delayedExitDoesNotCancelNewRun() {
		final Player owner = player("PrivateArenaRepeat");
		final ChallengeArenaInfo old = start(owner);
		assertTrue(old.getEngine().forfeit(owner));
		final ChallengeArenaInfo current = start(owner);
		ChallengeArenaManager.release(owner.getName(), old);
		assertSame(current, ChallengeArenaManager.getArenaInfo(owner.getName()));
		assertTrue(current.isInArena(owner));
		assertNotNull(current.getEngine());
	}

	@Test public void blockedLobbyKeepsMapAliveAndRetriesReturnWithoutDuplicatingReward() {
		final Player owner = player("PrivateArenaBlockedReturn");
		final ChallengeArenaInfo info = start(owner);
		owner.setQuest(ChallengeArenaState.QUEST_SLOT, ChallengeArenaState.start(ChallengeArenaTier.TRIAL)
				.withSpawnedCreatures(ChallengeArenaTier.TRIAL.getCreatureCount()).serialize());
		final ChallengeArenaEngine engine = info.getEngine();
		engine.onTurnReached(1);
		final ChallengeArenaPlayerGate blocked = new ChallengeArenaPlayerGate(64, 64);
		blocked.setPosition(0, 0);
		lobby.add(blocked);
		assertTrue(engine.forfeit(owner));
		assertTrue(info.isInZone(owner));
		assertSame(info, ChallengeArenaManager.getArenaInfo(owner.getName()));
		assertSame(info.getZone(), SingletonRepository.getRPWorld().getZone(info.getZone().getName()));
		lobby.remove(blocked);
		engine.onTurnReached(2);
		assertSame(lobby, owner.getZone());
		assertEquals(1, ChallengeArenaRewardService.getWins(owner));
		assertNull(ChallengeArenaManager.getArenaInfo(owner.getName()));
	}

	@Test public void concurrentRunsSpawnIndependentCreatures() {
		final Player alice = player("PrivateArenaWaveAlice"), bob = player("PrivateArenaWaveBob");
		final ChallengeArenaInfo first = start(alice), second = start(bob);
		first.getEngine().onTurnReached(1);
		second.getEngine().onTurnReached(1);
		assertFalse(first.getZone().getNPCList().isEmpty());
		assertFalse(second.getZone().getNPCList().isEmpty());
		for (final NPC creature : first.getZone().getNPCList()) {
			assertSame(first.getZone(), creature.getZone());
			assertFalse(second.getZone().has(creature.getID()));
		}
		assertTrue(first.getEngine().forfeit(alice));
		assertFalse(second.getZone().getNPCList().isEmpty());
	}
}
