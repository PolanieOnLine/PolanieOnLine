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
package games.stendhal.server.core.rp.achievement.factory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Iterator;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Constants;
import games.stendhal.common.Level;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.maps.challengearena.ChallengeArenaRewardService;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rp.achievement.Achievement;
import games.stendhal.server.core.rp.achievement.AchievementNotifier;
import games.stendhal.server.core.rp.achievement.Category;
import games.stendhal.server.core.rule.glyph.GlyphCraftingService;
import games.stendhal.server.entity.Blood;
import games.stendhal.server.entity.creature.Cat;
import games.stendhal.server.entity.creature.DomesticAnimal;
import games.stendhal.server.entity.creature.Goat;
import games.stendhal.server.entity.creature.Sheep;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.player.RebornSystem;
import games.stendhal.server.events.ReachedAchievementEvent;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.game.RPEvent;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;
import utilities.AchievementTestHelper;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class AchievementFactoryTest extends AchievementTestHelper {
	private static final String[][] REPEATED = {
		{"campfire", "done;done;5"},
		{"icecream_for_annie", "eating;1793199013375"},
		{"chocolate_for_elisabeth", "eating;1793199297473"},
		{"fishsoup_for_hughie", "1793051306906"},
		{"eggs_for_marianne", "done;done;3"}
	};
	private Achievement achievement() {
		for (Achievement candidate : new FriendAchievementFactory().createAchievements()) {
			if (FriendAchievementFactory.ID_CHILD_FRIEND.equals(candidate.getIdentifier())) { return candidate; }
		}
		throw new AssertionError("Missing child friend achievement");
	}
	private void oneTimeQuests(Player player) {
		for (String name : new String[]{"introduce_players", "plink_toy", "toys_collector", "find_jefs_mom", "coded_message"}) {
			player.setKeyedSlot("!quests", name, "done");
		}
		player.setKeyedSlot("!quests", "susi", "2026");
	}
	@Test
	public void recognizesExistingSawmillAndArenaProgress() {
		final Player player = PlayerTestHelper.createPlayer("sawmill-and-arena");
		final Achievement sawmill = new ProductionAchievementFactory().createAchievements().stream()
				.filter(a -> ProductionAchievementFactory.ID_BOARDS.equals(a.getIdentifier())).findFirst().get();
		final ChallengeArenaAchievementFactory factory = new ChallengeArenaAchievementFactory();
		assertEquals(9, factory.createAchievements().size());
		for (final Achievement achievement : factory.createAchievements()) {
			assertEquals(Category.CHALLENGE_ARENA, achievement.getCategory());
		}
		final Achievement arena = factory.createAchievements().stream()
				.filter(a -> ChallengeArenaAchievementFactory.ID_ARENA_LEGEND.equals(a.getIdentifier())).findFirst().get();
		player.incProducedForItem("deski", 99);
		player.incBoughtForItem("deski", 1);
		assertFalse(sawmill.isFulfilled(player));
		player.incProducedForItem("deski", 1);
		assertTrue(sawmill.isFulfilled(player));
		player.setQuest("challenge_arena_weekly_reward", "2026-12-28");
		assertFalse(arena.isFulfilled(player));
		player.setQuest(ChallengeArenaRewardService.STATS_SLOT, "1;5000000;300000;5000000");
		assertTrue(arena.isFulfilled(player));
	}

	@Test
	public void firstAchievementStartsAtOneForEachCharacter() {
		final Player first = createPlayer("first-counter");
		final Player second = createPlayer("second-counter");
		init(first);
		init(second);
		// Isolate the award from unrelated starting achievements in the test world.
		an.onLogin(first);
		an.onLogin(second);
		first.setKeyedSlot("!quests", AchievementNotifier.REACHED_SLOT, "42");
		second.setKeyedSlot("!quests", AchievementNotifier.REACHED_SLOT, null);
		an.awardAchievementIfNotYetReached(first, ProductionAchievementFactory.ID_BOARDS);
		an.awardAchievementIfNotYetReached(second, ProductionAchievementFactory.ID_BOARDS);
		assertEquals("43", first.getQuest(AchievementNotifier.REACHED_SLOT, 0));
		assertEquals("1", second.getQuest(AchievementNotifier.REACHED_SLOT, 0));
	}

	@Test
	public void recognizesNewAchievementsForExistingCharacters() {
		final Player player = createPlayer("existing-crafts");
		player.setQuest("fishermans_license1", "done");
		player.setQuest("fishermans_license2", "done");
		player.incHarvestedForItem("pstrąg", 25);
		player.incProducedForItem("wędzony pstrąg", 25);
		player.incProducedForItem("deski", 50);
		player.incProducedForItem("bełt", 100);
		player.incHarvestedForItem("polano", 50);
		player.incProducedForItem("węgiel drzewny", 100);
		player.incMinedForItem("węgiel", 100);
		player.incMinedForItem("bryłka złota", 100);
		player.incProducedForItem("glif Peruna", 1);
		player.incProducedForItem("glif Swaroga", 1);
		player.incProducedForItem("glif Tytana", 1);
		player.setQuest(ChallengeArenaRewardService.STATS_SLOT, "123;5000000;147271;5000000");
		init(player);
		an.onLogin(player);
		for (final String id : new String[] {"quest.fishing.license", "production.fishing.trout",
				"production.woodwork", "production.coal", "obtain.gold.100", "glyphs.trio",
				"fight.arena.wins.25", "fight.arena.veteran", "fight.arena.speed"}) {
			assertTrue(id, achievementReached(player, id));
		}
	}

	@Test
	public void workshopCountsOldCraftsAndRequiresEveryRecipe() {
		final Player player = createPlayer("workshop");
		for (final String glyph : GlyphCraftingService.getRecipes().keySet()) {
			if (!"glif przodków".equals(glyph)) {
				player.incProducedForItem(glyph, 2);
			}
		}
		init(player);
		an.onLogin(player);
		assertFalse(achievementReached(player, "glyphs.workshop"));
		player.incProducedForItem("glif przodków", 1);
		assertTrue(achievementReached(player, "glyphs.workshop"));
	}

	@Test
	public void fullAltarRequiresAllSevenSlotsAtOnce() {
		final Player player = createPlayer("full-altar");
		init(player);
		final String[] glyphs = {"glif Peruna", "glif Swaroga", "glif Jarowita", "glif Strzyboga",
				"glif daru Mokoszy", "glif krwi", "glif Tytana"};
		for (int i = 0; i < glyphs.length; i++) {
			final String slot = Constants.RUNE_SLOTS[i];
			final Item glyph = SingletonRepository.getEntityManager().getItem(glyphs[i]);
			player.getSlot(slot).add(glyph);
			assertFalse(achievementReached(player, "glyphs.altar"));
			glyph.onEquipped(player, slot);
		}
		assertTrue(achievementReached(player, "glyphs.altar"));
	}

	@Test public void recognizesRealPlinkSlotAndExistingCompletionStates() {
		Player player=PlayerTestHelper.createPlayer("child-friend-existing"); oneTimeQuests(player);
		for (String[] quest : REPEATED) { player.setKeyedSlot("!quests", quest[0], quest[1]); }
		assertTrue(achievement().isFulfilled(player));
		player.setKeyedSlot("!quests", "plink_toy", null);
		assertFalse(achievement().isFulfilled(player));
		player.setKeyedSlot("!quests", "plinks_toy", "done");
		assertTrue(achievement().isFulfilled(player));
	}
	@Test public void remembersEachCompletionBeforeOtherChildrenAreHelpedAndAfterRestore() {
		Player player=PlayerTestHelper.createPlayer("child-friend-repeat");
		for (String[] quest : REPEATED) {
			player.setQuest(quest[0], quest[1]); player.setQuest(quest[0], "start");
		}
		assertFalse(achievement().isFulfilled(player)); oneTimeQuests(player);
		Player restored=new Player(new RPObject(player));
		assertTrue(achievement().isFulfilled(restored));
	}
	@Test public void firstAcceptanceRejectionAndUnknownStatesCannotCompleteTheAchievement() {
		for (String[] missing : REPEATED) {
			for (String invalid : new String[]{"start", "rejected", "unexpected"}) {
				Player player=PlayerTestHelper.createPlayer("child-friend-incomplete"); oneTimeQuests(player);
				for (String[] quest : REPEATED) {
					player.setKeyedSlot("!quests", quest[0], quest == missing ? invalid : quest[1]);
				}
				assertFalse(missing[0] + " " + invalid, achievement().isFulfilled(player));
			}
		}
	}
	@Test public void existingCompletionCountsSurviveAnAlreadyStartedRepeat() {
		Player player=PlayerTestHelper.createPlayer("child-friend-counts"); oneTimeQuests(player);
		for (String[] quest : REPEATED) { player.setKeyedSlot("!quests", quest[0], quest[1]); }
		player.setKeyedSlot("!quests", "campfire", "start;done;5");
		player.setKeyedSlot("!quests", "eggs_for_marianne", "start;done;3");
		assertTrue(achievement().isFulfilled(player));
	}

	private Player player;
	private StendhalRPZone zone;

	@BeforeClass
	public static void init() throws Exception {
		QuestHelper.setUpBeforeClass();
	}

	private void setUpPetOwner() {
		zone = new StendhalRPZone("pet-weight-regression", 20, 20);
		MockStendlRPWorld.get().addRPZone(zone);
		player = PlayerTestHelper.createPlayer("pet-owner");
		zone.add(player);
	}

	@After
	public void tearDown() {
		if (zone == null) {
			return;
		}
		MockStendlRPWorld.get().removeZone(zone);
	}

	private Achievement achievement(String id) {
		for (Achievement achievement : new PetsWeightAchievementFactory().createAchievements()) {
			if (id.equals(achievement.getIdentifier())) {
				return achievement;
			}
		}
		throw new AssertionError("Missing achievement " + id);
	}

	private void unresolvedAnimalIsSafe(String attribute, String id) {
		player.put(attribute, 123456);
		assertFalse(achievement(id).isFulfilled(player));
		assertTrue("A missing live object must not erase ownership", player.has(attribute));
	}

	@Test
	public void missingPetDoesNotInterruptAchievementChecks() {
		setUpPetOwner();
		unresolvedAnimalIsSafe("pet", "weight.pet.100");
	}

	@Test
	public void missingSheepDoesNotInterruptAchievementChecks() {
		setUpPetOwner();
		unresolvedAnimalIsSafe("sheep", "weight.sheep.100");
	}

	@Test
	public void missingGoatDoesNotInterruptAchievementChecks() {
		setUpPetOwner();
		unresolvedAnimalIsSafe("goat", "weight.goat.100");
	}

	@Test
	public void achievementsStillRequireAnExistingAnimalOfAtLeast100Weight() {
		setUpPetOwner();
		String[] attributes = { "pet", "sheep", "goat" };
		DomesticAnimal[] animals = { new Cat(), new Sheep(), new Goat() };
		for (int i = 0; i < animals.length; i++) {
			Achievement achievement = achievement("weight." + attributes[i] + ".100");
			assertFalse(achievement.isFulfilled(player));
			DomesticAnimal animal = animals[i];
			zone.add(animal);
			animal.setOwner(player);
			player.put(attributes[i], animal.getID().getObjectID());
			animal.setWeight(99);
			assertFalse(achievement.isFulfilled(player));
			animal.setWeight(100);
			assertTrue(achievement.isFulfilled(player));
		}
	}

	@Test
	public void reusedAnimalIdsDoNotEraseStoredCompanions() {
		setUpPetOwner();
		Blood blood = new Blood();
		zone.add(blood);
		String[] attributes = { "pet", "sheep", "goat" };
		String[] slots = { "#pets", "#flock", "#goat" };
		DomesticAnimal[] animals = { new Cat(), new Sheep(), new Goat() };
		for (int i = 0; i < attributes.length; i++) {
			player.put(attributes[i], blood.getID().getObjectID());
			player.addSlot(new RPSlot(slots[i]));
			player.getSlot(slots[i]).add(animals[i]);
			assertFalse(achievement("weight." + attributes[i] + ".100").isFulfilled(player));
			assertTrue(player.has(attributes[i]));
			assertTrue(player.hasSlot(slots[i]));
			assertTrue(player.getSlot(slots[i]).size() == 1);
		}
	}

	@Test
	public void anotherPlayersAnimalDoesNotCountAsOursWhenAnIdIsReused() {
		setUpPetOwner();
		Player other = PlayerTestHelper.createPlayer("other-owner");
		DomesticAnimal[] animals = { new Cat(), new Sheep(), new Goat() };
		String[] attributes = { "pet", "sheep", "goat" };
		for (int i = 0; i < animals.length; i++) {
			zone.add(animals[i]);
			animals[i].setOwner(other);
			animals[i].setWeight(100);
			player.put(attributes[i], animals[i].getID().getObjectID());
			assertFalse(achievement("weight." + attributes[i] + ".100").isFulfilled(player));
		}
	}

	private void setUpRebornPlayer() throws Exception {
		player = createPlayer("reborn-achievements");
		init(player);

		// These tests focus on achievement awarding, not special item rewards.
		player.put(RebornSystem.ATTR_REWARDS, 7);
	}

	@Test
	public void testAchievementsAreAwardedImmediatelyAfterReborn() throws Exception {
		setUpRebornPlayer();
		final String[] achievementIds = {
			RebornAchievementFactory.ID_NEWBORN,
			RebornAchievementFactory.ID_NEW_ADVENTURE,
			RebornAchievementFactory.ID_COMING,
			RebornAchievementFactory.ID_REPLAY,
			RebornAchievementFactory.ID_NEW_HISTORY
		};
		final int[] expectedHealthBonuses = {1000, 2000, 3000, 4000, 6000};
		final int levelHealth = Level.maxLevel() * 10;

		for (int reborn = 1; reborn <= achievementIds.length; reborn++) {
			assertFalse(achievementReached(player, achievementIds[reborn - 1]));

			player.setLevel(Level.maxLevel());
			player.setBaseHP(100 + levelHealth
					+ (reborn == 1 ? 0 : expectedHealthBonuses[reborn - 2]));
			player.setHP(player.getBaseHP());
			player.clearEvents();

			assertTrue(RebornSystem.performReborn(player) == reborn);
			assertTrue(achievementReached(player, achievementIds[reborn - 1]));
			assertTrue(hasAchievementPopupEvent(player));
			assertTrue(player.getBaseHP() == 100 + expectedHealthBonuses[reborn - 1]);
		}
	}

	private boolean hasAchievementPopupEvent(final Player player) {
		final Iterator<RPEvent> events = player.eventsIterator();
		while (events.hasNext()) {
			if (events.next() instanceof ReachedAchievementEvent) {
				return true;
			}
		}
		return false;
	}
}
