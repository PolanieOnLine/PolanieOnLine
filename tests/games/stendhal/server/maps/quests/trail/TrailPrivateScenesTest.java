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
package games.stendhal.server.maps.quests.trail;

import static org.junit.Assert.*;
import static utilities.SpeakerNPCTestHelper.getReply;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.core.navigation.NavigationGoal;
import games.stendhal.server.core.rp.StendhalQuestSystem;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.PlayerPrivateScene;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.creature.Sheep;
import games.stendhal.server.entity.item.Corpse;
import games.stendhal.server.entity.mapstuff.spawner.CreatureRespawnPoint;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.NPCList;
import games.stendhal.server.entity.npc.PlayerPrivateSpeakerNPC;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.status.PoisonStatus;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.krakow.archeologist.ArcheologistNPC;
import games.stendhal.server.maps.krakow.forest.WagabundusNPC;
import games.stendhal.server.maps.quests.IQuest;
import games.stendhal.server.maps.quests.challenges.ChallengeGlutton;
import games.stendhal.server.maps.quests.trail.TrailQuestLine.Step;
import games.stendhal.server.maps.tatry.mountain.HunterNPC;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class TrailPrivateScenesTest {
	private StendhalRPZone zone;
	private final List<Player> players = new ArrayList<>();

	@BeforeClass
	public static void init() throws Exception {
		QuestHelper.setUpBeforeClass();
	}

	private void setUpPrivateScene() {
		zone = new StendhalRPZone("int_zakopane_shop", 128, 128);
		MockStendlRPWorld.get().addRPZone(zone);
		new TrailSites().configureZone(zone, null);
	}

	@After
	public void tearDown() {
		if (zone == null) {
			return;
		}
		for (Player player : players) {
			if (zone.has(player.getID())) {
				zone.remove(player);
			}
		}
		MockStendlRPWorld.get().removeZone(zone);
		MockStendhalRPRuleProcessor.get().clearPlayers();
		turns();
	}

	@Test
	public void inactiveStoryHasNoClueOnTheMap() {
		setUpPrivateScene();
		enter("spectator", null);
		turns();
		assertTrue(zone.getEntitiesOfClass(TrailEvidence.class).isEmpty());
	}

	@Test
	public void twoPlayersGetIndependentCluesAndCompletionRemovesOnlyOne() {
		setUpPrivateScene();
		final Player first = enter("first-investigator", "inspect");
		final Player second = enter("second-investigator", "inspect");
		turns();
		assertEquals(1, clues(first).size());
		assertEquals(1, clues(second).size());
		final TrailEvidence firstClue = clues(first).get(0);
		first.setPosition(firstClue.getX(), firstClue.getY());
		second.setPosition(firstClue.getX(), firstClue.getY());
		assertFalse(firstClue.onUsed(second));
		assertTrue(firstClue.onUsed(first));
		turns();
		assertEquals(0, clues(first).size());
		assertEquals(1, clues(second).size());
	}

	@Test
	public void leavingCleansSceneAndReturningRespectsSavedProgress() {
		setUpPrivateScene();
		final Player player = enter("returning-investigator", "inspect");
		turns();
		assertEquals(1, clues(player).size());
		zone.remove(player);
		assertEquals(0, clues(player).size());
		player.setQuest(TrailQuestLine.Step.DELIVERY.slot, "archive");
		zone.add(player);
		turns();
		assertEquals(0, clues(player).size());
	}

	@Test
	public void combatProgressAndEnemiesAreIndependentForTwoOwners() {
		setUpPrivateScene();
		final StendhalRPZone forest = new StendhalRPZone(TrailQuestLine.FOREST, 128, 128);
		MockStendlRPWorld.get().addRPZone(forest);
		new TrailSites().configureZone(forest, null);
		final Player first = enter("first-fighter", null);
		final Player second = enter("second-fighter", null);
		try {
			for (final Player player : new Player[] {first, second}) {
				player.setQuest(TrailQuestLine.Step.GUEST.slot, "done");
				player.setQuest(TrailQuestLine.Step.SEAL.slot, "guard");
				zone.remove(player);
				forest.add(player);
				player.setPosition(TrailQuestLine.STOCK_X - 1, TrailQuestLine.STOCK_Y);
			}
			turns();
			final Creature firstGuard = guard(forest, first);
			final Creature secondGuard = guard(forest, second);
			final int firstHealth = firstGuard.getHP();
			firstGuard.onDamaged(second, 10000);
			assertEquals(firstHealth, firstGuard.getHP());
			firstGuard.addDropItem(SingletonRepository.getEntityManager().getItem("straszna dynia"));
			firstGuard.onDamaged(first, 10000);
			assertEquals(0, firstGuard.getHP());
			firstGuard.onDead(first);
			assertEquals("documents", first.getQuest(TrailQuestLine.Step.SEAL.slot));
			assertEquals("guard", second.getQuest(TrailQuestLine.Step.SEAL.slot));
			for (final Entity corpse : forest.getEntitiesOfClass(Corpse.class)) {
				assertEquals(0, ((Corpse) corpse).size());
				assertTrue(PlayerPrivateScene.isOwnedBy(corpse, first));
			}
			turns();
			assertEquals(null, guard(forest, first));
			assertTrue(forest.has(secondGuard.getID()));
			final Sheep companion = new Sheep();
			companion.setOwner(second);
			companion.setPosition(secondGuard.getX() - 1, secondGuard.getY());
			forest.add(companion);
			secondGuard.onDamaged(companion, 10000);
			secondGuard.onDead(companion);
			forest.remove(companion);
			assertEquals("documents", second.getQuest(TrailQuestLine.Step.SEAL.slot));
			turns();
			forest.remove(second);
			assertEquals(null, guard(forest, second));
		} finally {
			for (final Player player : new Player[] {first, second}) {
				if (forest.getPlayers().contains(player)) {
					forest.remove(player);
				}
			}
			MockStendlRPWorld.get().removeZone(forest);
		}
	}

	@Test
	public void leavingCancelsEffectsOnRemovedEnemies() {
		setUpPrivateScene();
		TrailSceneRegistry.encounter(zone, "cleanup-test", 10, 10,
				player -> player.isQuestInState(TrailQuestLine.Step.DELIVERY.slot, "inspect"),
				() -> SingletonRepository.getEntityManager().getCreature("szczur"));
		final Player player = enter("poisoned-scene-owner", "inspect");
		turns();
		final Creature enemy = guard(zone, player);
		enemy.getStatusList().inflictStatus(new PoisonStatus(-10, 2, -1, player), player);
		zone.remove(player);
		assertTrue(enemy.getStatusList().getStatuses().isEmpty());
		final int health = enemy.getHP();
		turns();
		assertEquals(health, enemy.getHP());
	}

	@Test
	public void privateNpcCopiesKeepRealQuestDialogueAndSeparateConversationState() {
		setUpPrivateScene();
		final String[] names = {"Margaret", "Lieutenant Drilenun", "Tragarz Olek"};
		final Map<String, SpeakerNPC> previous = new HashMap<>();
		for (final String name : names) {
			previous.put(name, NPCList.get().remove(name));
		}
		final StendhalRPZone city = new StendhalRPZone("0_semos_city", 128, 128);
		MockStendlRPWorld.get().addRPZone(city);
		final Player first = enter("first-carrier-contact", null);
		final Player second = enter("second-carrier-contact", null);
		try {
			city.add(new SpeakerNPC("Margaret"));
			city.add(new SpeakerNPC("Lieutenant Drilenun"));
			new SemosTrailSites().configureZone(city, null);
			new FalsePickupQuest().addToWorld();
			for (final Player player : new Player[] {first, second}) {
				player.setQuest(TrailQuestLine.Step.SEMOS_SIGN.slot, "done");
				player.setQuest(TrailQuestLine.Step.SEMOS_PICKUP.slot, "contact");
				zone.remove(player);
				city.add(player);
				player.setPosition(48, 41);
			}
			turns();
			final SpeakerNPC firstCarrier = actor(city, first);
			final SpeakerNPC secondCarrier = actor(city, second);
			assertTrue(firstCarrier.canStartConversationWith(first));
			assertFalse(firstCarrier.canStartConversationWith(second));
			assertFalse(NPCList.get().get("Tragarz Olek").canStartConversationWith(first));
			second.put("text", "hi");
			NPCList.get().get("Tragarz Olek").preLogic();
			firstCarrier.preLogic();
			assertFalse("A hidden dialogue template must ignore spoken greetings",
					NPCList.get().get("Tragarz Olek").isTalking());
			assertFalse("An outsider cannot occupy another player's conversation", firstCarrier.isTalking());
			second.remove("text");
			assertEquals(100, firstCarrier.getInt("resistance"));
			assertTrue(firstCarrier.getEngine().step(first, "hi"));
			assertEquals(ConversationStates.IDLE, secondCarrier.getEngine().getCurrentState());
			assertTrue(firstCarrier.getEngine().step(first, "suchy ładunek"));
			assertEquals("question", first.getQuest(TrailQuestLine.Step.SEMOS_PICKUP.slot));
			assertEquals("contact", second.getQuest(TrailQuestLine.Step.SEMOS_PICKUP.slot));
			assertTrue(firstCarrier.getEngine().step(first, "kwit"));
			assertEquals("return", first.getQuest(TrailQuestLine.Step.SEMOS_PICKUP.slot));
			first.setQuest(TrailQuestLine.Step.SEMOS_PICKUP.slot, "done");
			turns();
			assertEquals(null, actor(city, first));
			assertTrue(city.has(secondCarrier.getID()));
		} finally {
			for (final Player player : new Player[] {first, second}) {
				if (city.getPlayers().contains(player)) {
					city.remove(player);
				}
			}
			for (final Entity npc : new ArrayList<>(city.getEntitiesOfClass(SpeakerNPC.class))) {
				city.remove(npc);
			}
			MockStendlRPWorld.get().removeZone(city);
			for (final String name : names) {
				if (previous.get(name) != null) {
					NPCList.get().add(previous.get(name));
				}
			}
		}
	}

	private Creature guard(final StendhalRPZone current, final Player owner) {
		for (final Entity entity : current.getEntitiesOfClass(Creature.class)) {
			if (PlayerPrivateScene.isOwnedBy(entity, owner)) {
				return (Creature) entity;
			}
		}
		return null;
	}

	private SpeakerNPC actor(final StendhalRPZone current, final Player owner) {
		for (final Entity entity : current.getEntitiesOfClass(PlayerPrivateSpeakerNPC.class)) {
			if (PlayerPrivateScene.isOwnedBy(entity, owner)) {
				return (SpeakerNPC) entity;
			}
		}
		return null;
	}

	private Player enter(final String name, final String state) {
		final Player player = PlayerTestHelper.createPlayer(name);
		if (state != null) {
			player.setQuest("wegiel_na_opal", "done");
			player.setQuest(TrailQuestLine.Step.DELIVERY.slot, state);
		}
		players.add(player);
		MockStendhalRPRuleProcessor.get().addPlayer(player);
		zone.add(player);
		return player;
	}

	private List<TrailEvidence> clues(final Player player) {
		final List<TrailEvidence> result = new ArrayList<>();
		for (Entity entity : zone.getEntitiesOfClass(TrailEvidence.class)) {
			if (entity.has("#perception_value") && player.getName().equals(entity.get("#perception_value"))) {
				result.add((TrailEvidence) entity);
			}
		}
		return result;
	}

	private void turns() {
		final TurnNotifier notifier = TurnNotifier.get();
		final int start = Math.max(0, notifier.getCurrentTurnForDebugging());
		for (int turn = start + 1; turn <= start + 3; turn++) {
			notifier.logic(turn);
		}
	}

	private final Map<String, SpeakerNPC> previousNpcs = new HashMap<>();
	private final List<StendhalRPZone> zones = new ArrayList<>();
	private List<IQuest> loaded, previousQuests;

	@SuppressWarnings("unchecked")
	private void isolate() throws Exception {
		Field field = StendhalQuestSystem.class.getDeclaredField("quests");
		field.setAccessible(true);
		loaded = (List<IQuest>) field.get(null);
		previousQuests = new ArrayList<>(loaded);
		loaded.clear();
		for (String name : new String[] { "Wszebor", "Wszemir", "Wagabundus", "Amileusz" }) {
			previousNpcs.put(name, NPCList.get().remove(name));
		}
	}

	@After
	public void restore() {
		if (loaded == null) {
			return;
		}
		loaded.clear();
		loaded.addAll(previousQuests);
		MockStendhalRPRuleProcessor.get().clearPlayers();
		for (StendhalRPZone zone : zones) {
			MockStendlRPWorld.get().removeZone(zone);
		}
		for (Map.Entry<String, SpeakerNPC> entry : previousNpcs.entrySet()) {
			NPCList.get().remove(entry.getKey());
			if (entry.getValue() != null) NPCList.get().add(entry.getValue());
		}
	}

	@Test
	public void originalHunterCanLoadBeforeTheStoryGuard() throws Exception {
		isolate();
		checkBothNpcs(true);
	}

	@Test
	public void originalHunterCanLoadAfterTheStoryGuard() throws Exception {
		isolate();
		checkBothNpcs(false);
	}

	private StendhalRPZone zone(String name) {
		StendhalRPZone zone = new StendhalRPZone(name, 128, 128);
		zones.add(zone);
		MockStendlRPWorld.get().addRPZone(zone);
		return zone;
	}

	private void checkBothNpcs(boolean hunterFirst) {
		StendhalRPZone tatry = zone("0_tatry_dolina_mietusia");
		StendhalRPZone north = zone(OathTrailProgress.NORTH);
		StendhalRPZone west = zone(OathTrailProgress.WEST);
		StendhalRPZone south = zone("0_krakow_wisla_s");
		new WagabundusNPC().configureZone(south, null);
		new ArcheologistNPC().configureZone(zone("int_krakow_archeologist_house"), null);
		if (hunterFirst) new HunterNPC().configureZone(tatry, null);
		new OathTrailSites().configureZone(north, null);
		new OathTrailSites().configureZone(west, null);
		if (!hunterFirst) new HunterNPC().configureZone(tatry, null);

		SpeakerNPC hunter = NPCList.get().get("Wszebor");
		SpeakerNPC sentry = NPCList.get().get(OathTrailProgress.SENTRY);
		assertNotSame("Hunter and story guard need separate dialogue bindings", hunter, sentry);
		assertSame(tatry, hunter.getZone());
		assertSame(north, sentry.getZone());
		assertEquals(OathTrailProgress.SENTRY, Step.OATH_BANNER.npc);
		for (Step step : Step.values()) {
			if (step.chapter.equals(TrailQuestLine.OATH_CHAPTER)) {
				StendhalQuestSystem.get().loadQuest(new OathTrailQuest(step));
			}
		}
		ChallengeGlutton challenge = new ChallengeGlutton();
		StendhalQuestSystem.get().loadQuest(challenge);
		assertEquals("Wszebor", challenge.getNPCName());

		Player player = PlayerTestHelper.createPlayer("oath-npc-isolation");
		player.setQuest("wegiel_na_opal", "done");
		for (Step step : Step.values()) {
			if (step == Step.OATH_WATCH) break;
			player.setQuest(step.slot, "done");
		}
		player.setLevel(100);
		player.setQuest(Step.OATH_WATCH.slot, "witness");
		tatry.add(player);
		List<NavigationGoal> goals = TrailNavigationTargets.targets(player);
		assertEquals(1, goals.size());
		assertEquals(OathTrailProgress.SENTRY, goals.get(0).label);
		assertEquals(north.getName(), goals.get(0).zone);
		assertEquals(sentry.getX(), goals.get(0).x);
		assertEquals(sentry.getY(), goals.get(0).y);
		player.setPosition(hunter.getX(), hunter.getY() + 1);
		hunter.getEngine().setCurrentState(ConversationStates.IDLE);
		assertTrue(hunter.getEngine().step(player, "hi"));
		assertTrue(getReply(hunter).contains("wyzwanie"));
		assertEquals("witness", player.getQuest(Step.OATH_WATCH.slot));
		assertTrue(player.isQuestCompleted("meet_wszebor"));

		tatry.remove(player);
		north.add(player);
		player.setPosition(sentry.getX(), sentry.getY() + 1);
		sentry.getEngine().setCurrentState(ConversationStates.IDLE);
		assertTrue(sentry.getEngine().step(player, "hi"));
		assertTrue(getReply(sentry).contains("nie zwolnił nas z warty"));
		assertTrue(sentry.getEngine().step(player, "polegli wartownicy"));
		assertEquals("report", player.getQuest(Step.OATH_WATCH.slot));
		assertFalse(player.hasQuest(ChallengeGlutton.QUEST_SLOT));
	}

	private static List<GuardCase> guards() {
		return Arrays.asList(
				new GuardCase("mountain",  () -> new MountainTrailGuard(
								TrailCreatureVariants.create(
										"wspólnik Radana"),
								MountainTrailProgress.Encounter.MEETING_HUMAN),
						Step.MOUNTAIN_MEETING, "guards;0", 91, 65),
				new GuardCase("keep",  () -> new AdosKeepGuardian(
						TrailCreatureVariants.create("strażnik warowni")),
						Step.KEEP_GUARDIAN, "fight", 45, 108),
				new GuardCase("oath",  () -> new OathTrailGuard(
								TrailCreatureVariants.create(
										"poległy wartownik"),
								OathTrailProgress.Encounter.WATCH),
						Step.OATH_WATCH, "fight", 73, 38),
				new GuardCase("warsaw",  () -> new WarsawFortressGuard(
								TrailCreatureVariants.create(
										"wartownik buntowników"),
								WarsawFortressProgress.Encounter.GATE),
						Step.WARSAW_GATE, "fight", 23, 37),
				new GuardCase("coast",  () -> new CoastTrailGuard(
								TrailCreatureVariants.create("rabuś wybrzeża"),
								CoastTrailProgress.Encounter.BEACH),
						Step.COAST_LIGHTS, "fight", 108, 64),
				new GuardCase("salt",  () -> new SaltMineGuard(
								TrailCreatureVariants.create("solny szlam"),
								SaltMineProgress.Encounter.SEEP),
						Step.SALT_RESCUE, "fight", 50, 82),
				new GuardCase("dragon",  () -> new DragonTrailGuard(
								TrailCreatureVariants.create(
										"strażnik łowców jaj"),
								DragonTrailProgress.Encounter.CAPTOR),
						Step.EMBER_GUIDE, "fight", 99, 46));
	}

	private StendhalRPZone guardZone;
	private Player player;
	private Creature guard;

	private void setUpGuard(final GuardCase guardCase) {
		guardZone = new StendhalRPZone("quest-guard-return", 128, 128);
		MockStendlRPWorld.get().addRPZone(guardZone);
		player = PlayerTestHelper.createPlayer("return-investigator");
		player.setQuest(guardCase.step.previousSlot(), "done");
		player.setQuest(guardCase.step.slot, guardCase.phase);
		guardZone.add(player);
		MockStendhalRPRuleProcessor.get().addPlayer(player);
		guard = guardCase.factory.get();
		PlayerPrivateScene.assign(guard, player);
		guard.setRespawnPoint(
				new CreatureRespawnPoint(guardZone, guardCase.homeX, guardCase.homeY, guard, 1));
		guard.setPosition(guardCase.homeX + 8, guardCase.homeY);
		guardZone.add(guard);
		player.setPosition(guardCase.homeX + 9, guardCase.homeY);
		guard.setTarget(player);
	}

	private void cleanUpGuard() {
		MockStendhalRPRuleProcessor.get().clearPlayers();
		MockStendlRPWorld.get().removeZone(guardZone);
	}

	@Test
	public void disengagingReturnsTheGuardInsteadOfLeavingAHelplessTarget() {
		for (final GuardCase guardCase : guards()) {
			try {
				setUpGuard(guardCase);
				guard.logic();
				assertNull(guard.getAttackTarget());
				assertEquals(guardCase.name, guardCase.homeX, guard.getX());
				assertEquals(guardCase.name, guardCase.homeY, guard.getY());
				assertFalse(guard.nextTo(player));
			} finally {
				cleanUpGuard();
			}
		}
	}

	@Test
	public void leavingTheZoneAlsoReturnsTheGuardWhenNobodyElseIsPresent() {
		for (final GuardCase guardCase : guards()) {
			try {
				setUpGuard(guardCase);
				guardZone.remove(player);
				guard.logic();
				assertNull(guard.getAttackTarget());
				assertEquals(guardCase.name, guardCase.homeX, guard.getX());
				assertEquals(guardCase.name, guardCase.homeY, guard.getY());
			} finally {
				cleanUpGuard();
			}
		}
	}

	private static final class GuardCase {
		private final String name;
		private final Supplier<Creature> factory;
		private final Step step;
		private final String phase;
		private final int homeX;
		private final int homeY;

		private GuardCase(final String name, final Supplier<Creature> factory, final Step step,
				final String phase, final int homeX, final int homeY) {
			this.name = name;
			this.factory = factory;
			this.step = step;
			this.phase = phase;
			this.homeX = homeX;
			this.homeY = homeY;
		}
	}
}
