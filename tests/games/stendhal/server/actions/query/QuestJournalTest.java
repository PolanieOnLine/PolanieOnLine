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
package games.stendhal.server.actions.query;

import static org.junit.Assert.*;

import java.lang.reflect.Field;
import java.util.*;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.*;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.QuestRewardPreview;
import games.stendhal.common.constants.Events;
import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.rp.StendhalQuestSystem;
import games.stendhal.server.core.rule.quest.StarterQuestLine;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.npc.NPCList;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.quest.BuiltQuest;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.quests.*;
import games.stendhal.server.maps.quests.AbstractQuest;
import games.stendhal.server.maps.quests.QuestRewards;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPEvent;
import marauroa.common.game.RPObject;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class QuestJournalTest {
	private final StendhalQuestSystem system=StendhalQuestSystem.get();
	private List<IQuest> loaded;
	private List<IQuest> previous;
	private final Map<String,SpeakerNPC> previousNpcs=new HashMap<>();
	private static final String[] SLOTS={"meet_pietrek","pomoc_adasiowi","scythe_fryderyk","wegiel_na_opal"};

	@SuppressWarnings("unchecked")
	private void isolateStory() throws Exception {
		MockStendhalRPRuleProcessor.get();
		Field field=StendhalQuestSystem.class.getDeclaredField("quests");field.setAccessible(true);
		loaded=(List<IQuest>)field.get(null);previous=new ArrayList<>(loaded);loaded.clear();
		int id=100;
		for(String name:new String[]{"Pietrek","Adaś","Fryderyk","Stasek"}) {
			previousNpcs.put(name,NPCList.get().remove(name));
			SpeakerNPC npc=new SpeakerNPC(name);npc.setID(new RPObject.ID(id++,"main-quest-test"));
			npc.addGreeting();NPCList.get().add(npc);
		}
		system.loadQuest(new MeetPietrek());
		system.loadQuest(new BuiltQuest(new PomocChlopcowi().story()));
		system.loadQuest(new ScytheForFryderyk());system.loadQuest(new WegielNaOpal());
		system.loadQuest(new AbstractQuest() {
			public String getSlotName(){return "starter_test_side";}
			public String getName(){return "Poboczne testowe";}
			public void addToWorld(){fillQuestInfo(getName(),"Side quest",false);}
			public List<String> getHistory(Player player){return Collections.emptyList();}
		});
	}
	@After public void restoreStory() {
		if (loaded == null) {
			return;
		}
		loaded.clear();loaded.addAll(previous);
		for(Map.Entry<String,SpeakerNPC> entry:previousNpcs.entrySet()) {
			NPCList.get().remove(entry.getKey());if(entry.getValue()!=null)NPCList.get().add(entry.getValue());
		}
	}

	@Test public void freshCharacterSeesFirstObjectiveWithoutAcceptingOrReceivingAnything() throws Exception {
		isolateStory();
		Player player=PlayerTestHelper.createPlayer("main-journal-fresh");
		assertEquals(Collections.singletonList("Spotkanie Pietrka"),system.getMainQuests(player));
		assertTrue(system.getQuestProgressDetails(player,"Spotkanie Pietrka").get(0).contains("domku bohaterów"));
		assertTrue(system.getSideQuests(player).isEmpty());
		assertFalse(player.hasQuest("meet_pietrek"));assertEquals(0,player.getTotalNumberOf("puklerz"));
	}

	@Test public void manuscriptDisplayTitlesResolveTheirChapterInTheJournalResponse() throws Exception {
		isolateStory();
		Player player=PlayerTestHelper.createPlayer("main-journal-manuscript");player.setQuest("meet_pietrek","done");
		RPAction request=new RPAction();request.put("progress_type","Zadania główne");request.put("item","Pomoc Adasiowi");
		new ProgressStatusQueryAction().onAction(player,request);
		RPEvent result=null;
		for(RPEvent event:player.events()) if(Events.PROGRESS_STATUS_CHANGE.equals(event.getName()))result=event;
		assertNotNull(result);assertTrue(result.get("description").contains(StarterQuestLine.CHAPTER));
		assertTrue(result.getList("data").get(0).contains("Adasiem"));
		assertFalse(player.hasQuest("pomoc_adasiowi"));
	}

	@Test public void alreadyStartedMainTasksStayVisibleAndLegacyOpenListIsPreserved() throws Exception {
		isolateStory();
		Player player=PlayerTestHelper.createPlayer("main-journal-partial");
		player.setQuest("pomoc_adasiowi","done;0;1");player.setQuest("scythe_fryderyk","start");
		player.setQuest("starter_test_side","start");
		assertEquals(Arrays.asList("Spotkanie Pietrka","Kosa Fryderyka"),system.getMainQuests(player));
		assertEquals(Collections.singletonList("Poboczne testowe"),system.getSideQuests(player));
		assertTrue(system.getOpenQuests(player).containsAll(Arrays.asList("Kosa Fryderyka","Poboczne testowe")));
	}

	@Test public void completedStagesLeadToNextTaskAndCoalObjectiveUsesActualInventory() throws Exception {
		isolateStory();
		Player player=PlayerTestHelper.createPlayer("main-journal-steps");
		player.setQuest(SLOTS[0],"done");assertEquals(Collections.singletonList("Pomoc Adasiowi"),system.getMainQuests(player));
		player.setQuest(SLOTS[1],"done;0;1");assertEquals(Collections.singletonList("Kosa Fryderyka"),system.getMainQuests(player));
		player.setQuest(SLOTS[2],"done");assertEquals(Collections.singletonList("Węgiel na Opał"),system.getMainQuests(player));
		player.setQuest(SLOTS[3],"węgiel=50");
		assertTrue(StarterQuestLine.objective(player,SLOTS[3]).contains("0/50"));
		StackableItem coal=(StackableItem)SingletonRepository.getEntityManager().getItem("węgiel",ItemRarity.COMMON);
		coal.setQuantity(50);player.getSlot("bag").add(coal);
		assertTrue(StarterQuestLine.objective(player,SLOTS[3]).startsWith("Zanieś"));
		assertEquals("węgiel=50",player.getQuest(SLOTS[3]));assertEquals(50,player.getTotalNumberOf("węgiel"));
		player.getSlot("bag").remove(coal.getID());player.getSlot("bank").add(coal);
		assertTrue("Banked items cannot be handed to Stasek",StarterQuestLine.objective(player,SLOTS[3]).contains("0/50"));
	}

	@Test public void oldCompletedCharactersKeepTheirStatesAndReceiveNoRewardsAgain() throws Exception {
		isolateStory();
		Player player=PlayerTestHelper.createPlayer("main-journal-old");
		for(String slot:SLOTS)player.setQuest(slot,"done");
		assertTrue(system.getMainQuests(player).isEmpty());assertEquals(4,system.getCompletedQuests(player).size());
		for(String slot:SLOTS) {system.getQuestProgressDetails(player,system.getQuestFromSlot(slot).getName());assertEquals("done",player.getQuest(slot));}
		assertEquals(0,player.getTotalNumberOf("puklerz"));assertEquals(0,player.getTotalNumberOf("buty skórzane"));
	}

	@Test public void rejectedAndCombatProgressGetUsefulCurrentObjectives() throws Exception {
		isolateStory();
		Player player=PlayerTestHelper.createPlayer("main-journal-objectives");
		player.setQuest("meet_pietrek","start;szczur,1,0,0,0");
		assertTrue(StarterQuestLine.objective(player,"meet_pietrek").startsWith("Pokonaj"));
		player.incSoloKillCount("szczur");assertTrue(StarterQuestLine.objective(player,"meet_pietrek").startsWith("Wróć"));
		player.setQuest("meet_pietrek","done");player.setQuest("pomoc_adasiowi","rejected");
		assertEquals(Collections.singletonList("Pomoc Adasiowi"),system.getMainQuests(player));
		assertEquals(StarterQuestLine.ADAS,StarterQuestLine.objective(player,"pomoc_adasiowi"));
	}

	@Test public void journalOffersMainAndSideCategories() throws Exception {
		isolateStory();
		final Player player=PlayerTestHelper.createPlayer("main-journal-categories");
		new ProgressStatusQueryAction().onAction(player,new RPAction());
		RPEvent result=null;
		for(final RPEvent event:player.events()) if(Events.PROGRESS_STATUS_CHANGE.equals(event.getName()))result=event;
		assertNotNull(result);
		assertEquals("Zadania główne",result.getList("data").get(0));
		assertTrue(result.getList("data").contains("Zadania poboczne"));
		assertTrue(result.getList("data").contains("Ukończone zadania"));
	}

	private Player player;
	private Fixture side, main, unknown;
	@BeforeClass public static void init() throws Exception { QuestHelper.setUpBeforeClass(); }
	private void setup() {
		player = PlayerTestHelper.createPlayer("side-reward-reader");
		side = load("preview_side", false, true);
		main = load("preview_main", true, true);
		unknown = load("preview_unknown", false, false);
	}
	private Fixture load(String slot, boolean isMain, boolean hasRewards) {
		Fixture q = new Fixture(slot, isMain, hasRewards);
		SingletonRepository.getStendhalQuestSystem().loadQuest(q);
		player.setQuest(slot, "start"); return q;
	}
	@After public void cleanup() {
		if (side == null) {
			return;
		}
		for (Fixture q : Arrays.asList(side, main, unknown)) SingletonRepository.getStendhalQuestSystem().unloadQuest(q);
	}
	private RPEvent details(String category, String title) {
		RPAction request = new RPAction(); request.put("progress_type", category); request.put("item", title);
		new ProgressStatusQueryAction().onAction(player, request);
		RPEvent found = null;
		for (RPEvent event : player.events()) if (event.has("item") && title.equals(event.get("item"))) found = event;
		assertNotNull(found); return found;
	}
	@Test public void sideAndCompletedQuestsUseTheExistingRewardProtocol() {
		setup();
		QuestRewardPreview rewards = QuestRewardPreview.read(details("Zadania poboczne", side.getName()));
		assertNotNull("Side quest preview must not be limited to main quests", rewards);
		assertEquals(50, rewards.xp); assertEquals(20, rewards.coins); assertFalse(rewards.completed);
		player.setQuest(side.getSlotName(), "done");
		rewards = QuestRewardPreview.read(details("Ukończone zadania", side.getName()));
		assertNotNull(rewards); assertTrue(rewards.completed);
		assertNotNull(QuestRewardPreview.read(details("Zadania główne", main.getName())));
	}
	@Test public void missingMetadataNeverInventsRewardsAndReadingNeverPaysThemOut() {
		setup();
		int xp = player.getXP(), money = player.getNumberOfEquipped("money");
		assertNull(QuestRewardPreview.read(details("Zadania poboczne", unknown.getName())));
		for (int i = 0; i < 3; i++) details("Zadania poboczne", side.getName());
		assertEquals(xp, player.getXP()); assertEquals(money, player.getNumberOfEquipped("money"));
		assertEquals("start", player.getQuest(side.getSlotName()));
	}
	@Test public void variableRewardsRemainAnOverviewAndOldServersDefaultToFixedRewards() {
		setup();
		QuestRewardPreview preview = new QuestRewards(200, 0).variable().note("Losowo od 1 do 4 grillowanych steków.").build();
		RPEvent event = new games.stendhal.server.events.ProgressStatusEvent("Zadania poboczne", Collections.emptyList());
		preview.write(event, true);
		assertTrue(QuestRewardPreview.read(event).variable);
		assertEquals(0, QuestRewardPreview.read(event).items.size());
		event.remove("reward_variable");
		assertFalse(QuestRewardPreview.read(event).variable);
	}
	private static class Fixture extends AbstractQuest {
		private final String slot;
		Fixture(String slot, boolean isMain, boolean hasRewards) {
			this.slot = slot; fillQuestInfo(slot, "Opis zadania.", false);
			if (isMain) questInfo.setMainQuest("Rozdział", 1, "Rozpocznij.");
			if (hasRewards) questInfo.setRewards(new QuestRewards(50, 20).build());
		}
		@Override public String getSlotName() { return slot; }
		@Override public String getName() { return slot; }
		@Override public void addToWorld() { }
		@Override public boolean removeFromWorld() { return true; }
		@Override public List<String> getHistory(Player p) { return Collections.singletonList("Przyjęto zadanie."); }
	}
}
