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
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import games.stendhal.common.Level;
import games.stendhal.common.tiled.LayerDefinition;
import games.stendhal.server.core.navigation.NavigationGoal;
import games.stendhal.common.tiled.StendhalMapStructure;
import games.stendhal.server.core.config.zone.TMXLoader;
import games.stendhal.server.core.pathfinder.Path;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import marauroa.common.game.RPObject;
import games.stendhal.common.QuestMarker;
import games.stendhal.common.QuestRewardPreview;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rp.StendhalQuestSystem;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.mapstuff.spawner.CreatureRespawnPoint;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.NPCList;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.PlayerPrivateScene;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.entity.player.QuestMarkerService;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.kikareukin.cave.Skille350NPC;
import games.stendhal.server.maps.quests.IQuest;
import games.stendhal.server.maps.quests.trail.BellTrailProgress.Encounter;
import games.stendhal.server.maps.quests.trail.BellTrailSites.Kind;
import games.stendhal.server.maps.quests.trail.TrailQuestLine.Step;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class BellTrailStoryTest {
	private final StendhalQuestSystem system = StendhalQuestSystem.get();
	private final Map<String, SpeakerNPC> previousNpcs = new HashMap<>();
	private List<IQuest> loaded, previous;
	private StendhalRPZone cave, islands;
	private Player player;
	private static final String[] NAMES = { "Festris", "Niemir", "Witosław",
			"Borzęta", "Milan" };

	@BeforeClass
	public static void init() throws Exception {
		QuestHelper.setUpBeforeClass();
	}

	@Before
	@SuppressWarnings("unchecked")
	public void setup() throws Exception {
		Field field = StendhalQuestSystem.class.getDeclaredField("quests");
		field.setAccessible(true);
		loaded = (List<IQuest>) field.get(null);
		previous = new ArrayList<>(loaded);
		loaded.clear();
		for (String name : NAMES) {
			previousNpcs.put(name, NPCList.get().remove(name));
		}
		cave = new StendhalRPZone(BellTrailProgress.CAVE, 128, 128);
		islands = new StendhalRPZone(BellTrailProgress.ISLANDS, 128, 128);
		MockStendlRPWorld.get().addRPZone(cave);
		MockStendlRPWorld.get().addRPZone(islands);
		new Skille350NPC().configureZone(cave, null);
		new BellTrailSites().configureZone(cave, null);
		new BellTrailSites().configureZone(islands, null);
		for (Step step : Step.values()) {
			if (TrailQuestLine.BELL_CHAPTER.equals(step.chapter)) {
				system.loadQuest(new BellTrailQuest(step));
			}
		}
		player = PlayerTestHelper.createPlayer("bell-story");
		player.setQuest("FestrisReward", "done");
		cave.add(player);
		MockStendhalRPRuleProcessor.get().addPlayer(player);
	}

	@After
	public void cleanup() {
		loaded.clear();
		loaded.addAll(previous);
		MockStendhalRPRuleProcessor.get().clearPlayers();
		for (String name : NAMES) {
			NPCList.get().remove(name);
			if (previousNpcs.get(name) != null) {
				NPCList.get().add(previousNpcs.get(name));
			}
		}
		MockStendlRPWorld.get().removeZone(cave);
		MockStendlRPWorld.get().removeZone(islands);
	}

	private void ready(int level) {
		player.setQuest("wegiel_na_opal", "done");
		for (Step step : Step.values()) {
			if (step == Step.BELL_RETURNED) {
				break;
			}
			player.setQuest(step.slot, "done");
		}
		player.setXP(Level.getXP(level));
		player.setLevel(level);
	}

	private void before(Step target) {
		ready(550);
		for (Step step : Step.values()) {
			if (step == target) {
				break;
			}
			player.setQuest(step.slot, "done");
		}
	}

	private void move(StendhalRPZone zone) {
		if (player.getZone() != zone) {
			player.getZone().remove(player);
			zone.add(player);
		}
	}

	private String say(String name, String text) {
		SpeakerNPC npc = NPCList.get().get(name);
		assertTrue(name + ": " + text, npc.getEngine().step(player, text));
		return getReply(npc);
	}

	private void visit(String name) {
		SpeakerNPC npc = NPCList.get().get(name);
		move(npc.getZone());
		player.setPosition(npc.getX(), npc.getY() + 1);
		npc.getEngine().setCurrentState(ConversationStates.IDLE);
		say(name, "hi");
	}

	private void accept(String name, String topic) {
		visit(name);
		say(name, topic);
		say(name, "tak");
	}

	private BellTrailSites.Evidence evidence(Kind kind) {
		BellTrailSites.Evidence prop = new BellTrailSites.Evidence(kind);
		PlayerPrivateScene.assign(prop, player);
		StendhalRPZone zone = islands;
		zone.add(prop);
		return prop;
	}

	private void refreshScene() {
		TrailSceneRegistry.refreshLater(player);
		TurnNotifier notifier = TurnNotifier.get();
		int start = Math.max(0, notifier.getCurrentTurnForDebugging());
		for (int turn = start + 1; turn <= start + 3; turn++) {
			notifier.logic(turn);
		}
	}

	private boolean use(Kind kind) {
		move(islands);
		player.setPosition(kind.x, kind.y + 1);
		return evidence(kind).onUsed(player);
	}

	private BellTrailGuard guard(Encounter role, boolean legitimate) {
		StendhalRPZone zone = islands;
		if (legitimate && player.getZone() == zone) {
			refreshScene();
			for (Entity entity : zone.getEntitiesOfClass(BellTrailGuard.class)) {
				BellTrailGuard current = (BellTrailGuard) entity;
				if (PlayerPrivateScene.isOwnedBy(current, player) && current.role == role
						&& current.getRespawnPoint() != null) {
					return current;
				}
			}
			assertFalse("An active owned encounter must be reconstructed", BellTrailProgress.needs(player, role));
		}
		BellTrailGuard guard = new BellTrailGuard(
				TrailCreatureVariants.create(role.name), role);
		PlayerPrivateScene.assign(guard, player);
		guard.setPosition(role.x, role.y);
		if (legitimate) {
			guard.setRespawnPoint(new CreatureRespawnPoint(zone, role.x, role.y, guard, 1));
		}
		zone.add(guard);
		return guard;
	}

	private void kill(Encounter role) {
		move(islands);
		player.setPosition(role.x - 1, role.y);
		BellTrailGuard guard = guard(role, true);
		guard.onDamaged(player, guard.getHP() + guard.getArmorHP());
		guard.onDead(player);
	}

	private void arrive(Kind kind) {
		for (BellTrailEscort npc : BellTrailEscort.group(player)) {
			npc.setPosition(kind.x + 1, kind.y);
		}
		assertTrue(use(kind));
	}

	@Test
	public void finalChapterStartsAt550AfterTheDragonLands() {
		Step finale = Step.values()[Step.values().length - 1];
		assertEquals("Milczący dzwon", finale.chapter);
		assertEquals(550, finale.minimumLevel);
		assertEquals(Step.EMBER_RETURN.slot, Step.BELL_RETURNED.previousSlot());
		ready(549);
		visit("Festris");
		say("Festris", "zaginiona wyprawa");
		assertFalse(player.hasQuest(Step.BELL_RETURNED.slot));
		assertEquals(QuestMarker.NONE, QuestMarkerService.getMarker(player,
				NPCList.get().get("Festris")));
		ready(550);
		assertEquals(QuestMarker.MAIN_AVAILABLE, QuestMarkerService.getMarker(
				player, NPCList.get().get("Festris")));
	}

	@Test
	public void heardWitnessesStayInCampButTheObjectiveOnlyNamesTheOtherPerson() {
		before(Step.BELL_WOUNDED);
		move(islands);
		for (int heard : new int[] { 1, 2 }) {
			player.setQuest(Step.BELL_WOUNDED.slot, "wounded;" + heard);
			refreshScene();
			String objective = TrailQuestLine.objective(player, Step.BELL_WOUNDED.slot);
			assertTrue(objective, objective.contains(heard == 1 ? "Milanem" : "Borzętą"));
			assertFalse(objective, objective.contains(heard == 1 ? "Borzętą" : "Milanem"));
			SpeakerNPC remaining = NPCList.get().get(heard == 1 ? "Milan" : "Borzęta");
			List<NavigationGoal> goals = TrailNavigationTargets.targets(player);
			assertEquals(1, goals.size());
			assertEquals(remaining.getX(), goals.get(0).x);
			assertEquals(remaining.getY(), goals.get(0).y);
			assertTrue(objective, objective.contains(heard == 1 ? "pod palmami" : "przy kamiennym posągu"));
			for (String name : new String[] { "Borzęta", "Milan" }) {
				assertTrue(name + " should remain in the camp", islands.getNPCList().stream()
						.filter(npc -> npc instanceof SpeakerNPC)
						.anyMatch(npc -> name.equals(TrailSceneRegistry.speakerName((SpeakerNPC) npc))
								&& PlayerPrivateScene.canInteract(player, npc)
								&& npc.getX() == NPCList.get().get(name).getX()
								&& npc.getY() == NPCList.get().get(name).getY()));
			}
		}
	}

	@Test
	public void wholeStoryRescuesBothWoundedAndPaysOnlyOnce() {
		ready(550);
		accept("Festris", "zaginiona wyprawa");
		visit("Niemir");
		say("Niemir", "wyprawa");
		visit("Festris");
		say("Festris", "zaginiona wyprawa");
		assertTrue(player.isQuestCompleted(Step.BELL_RETURNED.slot));
		accept("Witosław", "ranni");
		visit("Borzęta");
		say("Borzęta", "ranni");
		visit("Milan");
		say("Milan", "ranni");
		visit("Witosław");
		say("Witosław", "ranni");
		accept("Borzęta", "głos z mgły");
		assertTrue(use(Kind.LOG));
		assertFalse(use(Kind.LOG));
		assertTrue(use(Kind.INSCRIPTION));
		assertTrue(use(Kind.BELL));
		visit("Borzęta");
		say("Borzęta", "głos z mgły");
		accept("Witosław", "milczący dzwon");
		assertFalse(use(Kind.BELL));
		assertTrue(use(Kind.WEST_WARD));
		assertTrue(use(Kind.EAST_WARD));
		kill(Encounter.WARDEN);
		assertEquals("silence", player.getQuest(Step.BELL_GUARD.slot));
		assertTrue(use(Kind.BELL));
		visit("Witosław");
		say("Witosław", "milczący dzwon");
		accept("Witosław", "powrót wyprawy");
		assertTrue(use(Kind.ASSEMBLY));
		assertEquals(2, BellTrailEscort.group(player).size());
		assertFalse(use(Kind.SAFE_CAMP));
		assertFalse(use(Kind.FIRST_STOP));
		arrive(Kind.FIRST_STOP);
		assertEquals("ambush;1", player.getQuest(Step.BELL_ESCAPE.slot));
		assertFalse(use(Kind.BRIDGE_STOP));
		kill(Encounter.ECHO);
		arrive(Kind.BRIDGE_STOP);
		arrive(Kind.SAFE_CAMP);
		assertTrue(BellTrailEscort.group(player).isEmpty());
		visit("Festris");
		assertEquals(QuestMarker.MAIN_READY, QuestMarkerService.getMarker(player,
				NPCList.get().get("Festris")));
		say("Festris", "powrót wyprawy");
		assertTrue(player.isQuestCompleted(Step.BELL_ESCAPE.slot));
		assertEquals(1, player.getTotalNumberOf("złota skrzynia"));
		int xp = player.getXP(), money = player.getTotalNumberOf("money");
		say("Festris", "powrót wyprawy");
		assertEquals(xp, player.getXP());
		assertEquals(money, player.getTotalNumberOf("money"));
		assertEquals(1, player.getTotalNumberOf("złota skrzynia"));
		assertNull(TrailQuestLine.nextObjective(player));
	}

	@Test
	public void guardsNeedRealSpawnAndNeverAwardCombatExperience() {
		before(Step.BELL_GUARD);
		player.setQuest(Step.BELL_GUARD.slot, "fight");
		move(islands);
		player.setPosition(Encounter.WARDEN.x - 1, Encounter.WARDEN.y);
		BellTrailGuard fake = guard(Encounter.WARDEN, false);
		BellTrailProgress.recordKill(player, fake);
		assertEquals("fight", player.getQuest(Step.BELL_GUARD.slot));
		assertEquals(0, fake.getXP());
		int xp = player.getXP();
		kill(Encounter.WARDEN);
		assertEquals("silence", player.getQuest(Step.BELL_GUARD.slot));
		assertEquals(xp, player.getXP());
	}

	@Test
	public void escortsArePersonalAndResumeAtSavedStopAfterLeavingZone() {
		before(Step.BELL_ESCAPE);
		player.setQuest(Step.BELL_ESCAPE.slot, "escort;2");
		assertTrue(use(Kind.ASSEMBLY));
		List<BellTrailEscort> first = BellTrailEscort.group(player);
		assertEquals(2, first.size());
		assertEquals(BellTrailProgress.ROUTE[2][0], first.get(0).getX());
		assertTrue(use(Kind.ASSEMBLY));
		assertEquals(2, BellTrailEscort.group(player).size());
		Player other = PlayerTestHelper.createPlayer("bell-other");
		islands.add(other);
		assertTrue(BellTrailEscort.group(other).isEmpty());
		move(cave);
		for (BellTrailEscort npc : first) {
			npc.logic();
		}
		assertTrue(islands.getEntitiesOfClass(BellTrailEscort.class).isEmpty());
		assertEquals("escort;2", player.getQuest(Step.BELL_ESCAPE.slot));
		assertTrue(use(Kind.ASSEMBLY));
		assertEquals(2, BellTrailEscort.group(player).size());
	}

	@Test
	public void compassWaitsForTheWoundedBeforeShowingTheNextStop() {
		before(Step.BELL_ESCAPE);
		move(islands);
		player.setQuest(Step.BELL_ESCAPE.slot, "escort;0");
		assertCompassTarget(Kind.ASSEMBLY);
		assertTrue(use(Kind.ASSEMBLY));
		assertCompassTarget(Kind.FIRST_STOP);

		player.setQuest(Step.BELL_ESCAPE.slot, "escort;2");
		List<BellTrailEscort> escorts = BellTrailEscort.group(player);
		islands.remove(escorts.get(0));
		assertCompassTarget(Kind.ASSEMBLY);
		islands.remove(escorts.get(1));
		assertCompassTarget(Kind.ASSEMBLY);
		assertTrue(use(Kind.ASSEMBLY));
		assertCompassTarget(Kind.SAFE_CAMP);
		assertEquals("escort;2", player.getQuest(Step.BELL_ESCAPE.slot));

		player.setQuest(Step.BELL_ESCAPE.slot, "ambush;1");
		for (BellTrailEscort escort : BellTrailEscort.group(player)) {
			islands.remove(escort);
		}
		assertCompassTarget(Kind.ASSEMBLY);
		assertTrue(use(Kind.ASSEMBLY));
		List<NavigationGoal> goals = TrailNavigationTargets.targets(player);
		assertEquals(1, goals.size());
		assertEquals(Encounter.ECHO.x, goals.get(0).x);
		assertEquals(Encounter.ECHO.y, goals.get(0).y);
	}

	private void assertCompassTarget(Kind kind) {
		List<NavigationGoal> goals = TrailNavigationTargets.targets(player);
		assertEquals(1, goals.size());
		assertEquals(BellTrailProgress.ISLANDS, goals.get(0).zone);
		assertEquals(kind.x, goals.get(0).x);
		assertEquals(kind.y, goals.get(0).y);
	}

	@Test
	public void rewardPreviewContainsOnlyGuaranteedFinalRewards() {
		QuestRewardPreview rewards = system.getQuest(
				Step.BELL_ESCAPE.title).getQuestInfo(player).getRewards();
		assertEquals(650000, rewards.xp);
		assertEquals(12500, rewards.coins);
		assertEquals(1, rewards.items.size());
		assertEquals("złota skrzynia", rewards.items.get(0).name);
		assertFalse(player.hasQuest(Step.BELL_ESCAPE.slot));
	}

	@Test
	public void woundedStayAtCampUntilTheyJoinTheConvoy() {
		before(Step.BELL_VOICE);
		move(islands);
		refreshScene();
		assertWoundedAtCamp(true);

		player.setQuest(Step.BELL_VOICE.slot, "done");
		player.setQuest(Step.BELL_GUARD.slot, "wards;0");
		refreshScene();
		assertWoundedAtCamp(true);
		move(cave);
		move(islands);
		refreshScene();
		assertWoundedAtCamp(true);

		player.setQuest(Step.BELL_GUARD.slot, "done");
		refreshScene();
		assertWoundedAtCamp(true);
		accept("Witosław", "powrót wyprawy");
		refreshScene();
		assertWoundedAtCamp(false);
		assertEquals(2, BellTrailEscort.group(player).size());

		player.setQuest(Step.BELL_ESCAPE.slot, "return");
		refreshScene();
		assertWoundedAtCamp(false);
		for (BellTrailEscort escort : new ArrayList<>(BellTrailEscort.group(player))) {
			escort.logic();
		}
		assertTrue(BellTrailEscort.group(player).isEmpty());
	}

	private void assertWoundedAtCamp(boolean present) {
		for (String name : new String[] { "Borzęta", "Milan" }) {
			boolean visible = islands.getEntitiesOfClass(SpeakerNPC.class).stream()
					.anyMatch(npc -> PlayerPrivateScene.isOwnedBy(npc, player)
							&& name.equals(TrailSceneRegistry.speakerName(npc)));
			assertEquals(name + " must stay until the convoy departs", present, visible);
		}
	}

	@Test
	public void expeditionMembersWaitAtSeparateShelters() {
		for (String first : new String[] { "Witosław", "Borzęta", "Milan" }) {
			for (String second : new String[] { "Witosław", "Borzęta", "Milan" }) {
				if (first.equals(second)) {
					continue;
				}
				SpeakerNPC a = NPCList.get().get(first), b = NPCList.get().get(second);
				assertTrue(first + " and " + second + " require separate visits",
						Math.max(Math.abs(a.getX() - b.getX()),
								Math.abs(a.getY() - b.getY())) > 8);
			}
		}
	}

	@Test
	public void legacyConvoyCheckpointsStillRestoreBothWounded() {
		before(Step.BELL_ESCAPE);
		for (String state : new String[] { "escort;0", "escort;1", "ambush;1", "escort;2" }) {
			for (BellTrailEscort escort : BellTrailEscort.group(player)) {
				islands.remove(escort);
			}
			player.setQuest(Step.BELL_ESCAPE.slot, state);
			assertTrue(use(Kind.ASSEMBLY));
			assertEquals(state, player.getQuest(Step.BELL_ESCAPE.slot));
			int checkpoint = BellTrailProgress.counter(player, Step.BELL_ESCAPE);
			List<BellTrailEscort> group = BellTrailEscort.group(player);
			assertEquals(2, group.size());
			for (int number = 0; number < 2; number++) {
				int expectedY = BellTrailProgress.ROUTE[checkpoint][1] + number;
				assertTrue(group.stream().anyMatch(escort ->
						escort.getX() == BellTrailProgress.ROUTE[checkpoint][0]
								&& escort.getY() == expectedY));
			}
		}
	}

	@Test
	public void investigationAndBindingStonesAreSpreadAcrossTheIsland() {
		assertTrue("The expedition left its notes away from the current camp",
				Math.abs(Kind.LOG.x - Kind.ASSEMBLY.x) >= 24);
		assertTrue("The inscription must require a separate northern search",
				Kind.INSCRIPTION.y <= Kind.ASSEMBLY.y - 12);
		assertTrue("The binding stones must guard separate parts of the island",
				Math.abs(Kind.WEST_WARD.x - Kind.EAST_WARD.x) >= 20);

		before(Step.BELL_VOICE);
		move(islands);
		player.setQuest(Step.BELL_VOICE.slot, "clues;0");
		refreshScene();
		List<NavigationGoal> goals = TrailNavigationTargets.targets(player);
		assertEquals(3, goals.size());
		for (Kind kind : new Kind[] { Kind.LOG, Kind.INSCRIPTION, Kind.BELL }) {
			assertTrue(kind.name + " must match the compass destination",
					goals.stream().anyMatch(goal -> goal.x == kind.x && goal.y == kind.y));
			assertTrue(kind.name + " must exist in the owner's scene",
					islands.getEntitiesOfClass(BellTrailSites.Evidence.class).stream()
							.anyMatch(prop -> PlayerPrivateScene.isOwnedBy(prop, player)
									&& ((BellTrailSites.Evidence) prop).kind == kind
									&& prop.getX() == kind.x && prop.getY() == kind.y));
		}
		assertTrue(use(Kind.LOG));
		refreshScene();
		assertEquals(2, TrailNavigationTargets.targets(player).size());
		assertFalse(TrailNavigationTargets.targets(player).stream()
				.anyMatch(goal -> goal.x == Kind.LOG.x && goal.y == Kind.LOG.y));
	}

	@Test
	public void nativeMapsHaveReachablePropsAndTheConvoyActuallyWalks()
			throws Exception {
		StendhalMapStructure map = TMXLoader.load(
				"data/maps/Level 6/kikareukin/islands.tmx");
		map.build();
		islands.addCollisionLayer(islands.getName() + ".collision",
				map.getLayer("collision"));
		LayerDefinition collision = map.getLayer("collision");
		int width = collision.getWidth(), height = collision.getHeight();
		Set<Integer> reachable = new HashSet<>();
		Queue<Integer> pending = new ArrayDeque<>();
		reachable.add(9 * width + 93);
		pending.add(9 * width + 93);
		while (!pending.isEmpty()) {
			int current = pending.remove();
			for (int[] direction : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
				int x = current % width + direction[0], y = current / width + direction[1];
				if (x >= 0 && x < width && y >= 0 && y < height
						&& collision.getTileAt(x, y) == 0 && reachable.add(y * width + x)) {
					pending.add(y * width + x);
				}
			}
		}
		for (Kind kind : Kind.values()) {
			assertTrue(kind.name + " reachable from the northern entry", reachable.contains(kind.y * width + kind.x));
			assertTrue(kind.name + " approach", reachable.contains((kind.y + 1) * width + kind.x));
			assertFalse(kind.name, islands.collides(kind.x, kind.y));
			assertFalse(kind.name, Path.searchPath(islands, 93, 9, kind.x,
					kind.y, 200).isEmpty());
		}
		for (String name : new String[] { "Witosław", "Borzęta", "Milan" }) {
			SpeakerNPC npc = NPCList.get().get(name);
			assertFalse(name + " position", islands.collides(npc.getX(), npc.getY()));
			assertTrue(name + " reachable from the northern entry", reachable.contains(npc.getY() * width + npc.getX()));
			assertEquals(name + " visible", 0, map.getLayer("3_roof").getTileAt(npc.getX(), npc.getY()));
			assertFalse(name + " reachable from the northern entry", Path.searchPath(
					islands, 93, 9, npc.getX(), npc.getY() + 1, 200).isEmpty());
			assertFalse(name + " conversation approach", islands.collides(npc.getX(), npc.getY() + 1));
		}
		for (int[] checkpoint : BellTrailProgress.ROUTE) {
			for (int number = 0; number < 2; number++) {
				assertFalse("Convoy checkpoint", islands.collides(checkpoint[0], checkpoint[1] + number));
			}
		}
		for (Encounter role : Encounter.values()) {
			for (int x = role.x; x < role.x + 3; x++) {
				for (int y = role.y; y < role.y + 2; y++) {
					assertFalse(role.name + " footprint",
							islands.collides(x, y));
				}
			}
		}
		before(Step.BELL_ESCAPE);
		player.setQuest(Step.BELL_ESCAPE.slot, "escort;2");
		assertTrue(use(Kind.ASSEMBLY));
		player.setPosition(70, 12);
		List<BellTrailEscort> group = BellTrailEscort.group(player);
		for (int turn = 0; turn < 50; turn++) {
			for (BellTrailEscort escort : group) {
				escort.logic();
			}
		}
		for (BellTrailEscort escort : group) {
			assertTrue("The wounded must follow their guide on the native map",
					escort.nextTo(player, 3));
			assertFalse(escort.isAttackable());
		}
	}

	@Test
	public void finalRewardWaitsForBagSpaceWithoutDoublePayment() {
		before(Step.BELL_ESCAPE);
		player.setQuest(Step.BELL_ESCAPE.slot, "return");
		StackableItem coins = (StackableItem) SingletonRepository.getEntityManager().getItem(
				"money");
		coins.setQuantity(12500);
		while (player.getSlotToEquip(coins) != null) {
			String slot = player.getSlotToEquip(coins).getName();
			assertTrue(player.equip(slot,
					SingletonRepository.getEntityManager().getItem("miecz")));
		}
		int xp = player.getXP();
		visit("Festris");
		say("Festris", "powrót wyprawy");
		assertEquals("return", player.getQuest(Step.BELL_ESCAPE.slot));
		assertEquals(xp, player.getXP());
		assertEquals(0, player.getTotalNumberOf("złota skrzynia"));
		RPObject first = player.getSlot("bag").iterator().next();
		player.getSlot("bag").remove(first.getID());
		say("Festris", "powrót wyprawy");
		assertEquals("return", player.getQuest(Step.BELL_ESCAPE.slot));
		assertEquals(0, player.getTotalNumberOf("złota skrzynia"));
		RPObject second = player.getSlot("bag").iterator().next();
		player.getSlot("bag").remove(second.getID());
		say("Festris", "powrót wyprawy");
		assertTrue(player.isQuestCompleted(Step.BELL_ESCAPE.slot));
		assertEquals(1, player.getTotalNumberOf("złota skrzynia"));
		assertEquals(12500, player.getTotalNumberOf("money"));
		for (Object entity : cave.getEntitiesOfClass(Item.class)) {
			assertNotEquals("money", ((Item) entity).getName());
		}
	}

	@Test
	public void fullInventoryCannotDuplicateARewardIntoAnExistingChestStack() {
		before(Step.BELL_ESCAPE);
		player.setQuest(Step.BELL_ESCAPE.slot, "return");
		Item chest = SingletonRepository.getEntityManager().getItem("złota skrzynia");
		chest.setBoundTo(player.getName());
		assertTrue(player.equip("bag", chest));
		StackableItem coins = (StackableItem) SingletonRepository.getEntityManager().getItem("money");
		coins.setQuantity(12500);
		while (player.getSlotToEquip(coins) != null) {
			String slot = player.getSlotToEquip(coins).getName();
			assertTrue(player.equip(slot, SingletonRepository.getEntityManager().getItem("miecz")));
		}
		int xp = player.getXP();
		visit("Festris");
		for (int i = 0; i < 2; i++) {
			say("Festris", "powrót wyprawy");
			assertEquals(1, player.getTotalNumberOf("złota skrzynia"));
			assertEquals("return", player.getQuest(Step.BELL_ESCAPE.slot));
			assertEquals(xp, player.getXP());
		}
		for (RPObject item : player.getSlot("bag")) {
			if (item != chest) {
				player.getSlot("bag").remove(item.getID());
				break;
			}
		}
		say("Festris", "powrót wyprawy");
		assertTrue(player.isQuestCompleted(Step.BELL_ESCAPE.slot));
		assertEquals(2, player.getTotalNumberOf("złota skrzynia"));
		assertEquals(12500, player.getTotalNumberOf("money"));
		say("Festris", "powrót wyprawy");
		assertEquals(2, player.getTotalNumberOf("złota skrzynia"));
	}

	@Test
	public void logoutRemovesConvoyEvenThoughThePlayerRemembersTheirLastZone() {
		before(Step.BELL_ESCAPE);
		player.setQuest(Step.BELL_ESCAPE.slot, "escort;0");
		assertTrue(use(Kind.ASSEMBLY));
		List<BellTrailEscort> convoy = BellTrailEscort.group(player);
		islands.remove(player);
		assertSame(islands, player.getZone());
		for (BellTrailEscort npc : convoy) {
			npc.logic();
		}
		assertTrue(islands.getEntitiesOfClass(BellTrailEscort.class).isEmpty());
	}

	@Test
	public void mandatoryEncountersExistOnlyAtTheOwnersActiveCheckpoint()
			throws Exception {
		assertTrue(islands.getRespawnPointList().isEmpty());
		assertTrue(islands.getEntitiesOfClass(BellTrailGuard.class).isEmpty());
		before(Step.BELL_GUARD);
		player.setQuest(Step.BELL_GUARD.slot, "fight");
		move(islands);
		refreshScene();
		BellTrailGuard warden = guard(Encounter.WARDEN, true);
		assertTrue(PlayerPrivateScene.isOwnedBy(warden, player));
		assertEquals(Encounter.WARDEN.x, warden.getX());
		assertEquals(Encounter.WARDEN.y, warden.getY());
		assertEquals(1, islands.getEntitiesOfClass(BellTrailGuard.class).size());
		player.setQuest(Step.BELL_GUARD.slot, "silence");
		refreshScene();
		assertTrue(islands.getEntitiesOfClass(BellTrailGuard.class).isEmpty());
		assertTrue(islands.getRespawnPointList().isEmpty());
	}

	@Test
	public void abandonedGuardStopsFollowingAndLeavesTheWorldWithItsOwner() {
		before(Step.BELL_GUARD);
		player.setQuest(Step.BELL_GUARD.slot, "fight");
		move(islands);
		BellTrailGuard guard = guard(Encounter.WARDEN, true);
		guard.setPosition(105, 30);
		player.setPosition(104, 30);
		guard.setTarget(player);
		islands.remove(player);
		guard.logic();
		assertNull(guard.getAttackTarget());
		assertFalse("Leaving removes the abandoned private encounter", islands.has(guard.getID()));
	}

}
