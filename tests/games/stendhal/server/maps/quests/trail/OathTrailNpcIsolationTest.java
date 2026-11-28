package games.stendhal.server.maps.quests.trail;

import static org.junit.Assert.*;
import static utilities.SpeakerNPCTestHelper.getReply;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.navigation.NavigationGoal;
import games.stendhal.server.core.rp.StendhalQuestSystem;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.NPCList;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.player.Player;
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

public class OathTrailNpcIsolationTest {
	private final Map<String, SpeakerNPC> previousNpcs = new HashMap<>();
	private final List<StendhalRPZone> zones = new ArrayList<>();
	private List<IQuest> loaded, previousQuests;

	@BeforeClass
	public static void init() throws Exception {
		QuestHelper.setUpBeforeClass();
	}

	@Before
	@SuppressWarnings("unchecked")
	public void isolate() throws Exception {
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
	public void originalHunterCanLoadBeforeTheStoryGuard() {
		checkBothNpcs(true);
	}

	@Test
	public void originalHunterCanLoadAfterTheStoryGuard() {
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
}
