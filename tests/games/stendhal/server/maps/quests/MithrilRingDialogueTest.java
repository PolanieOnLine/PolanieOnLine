package games.stendhal.server.maps.quests;

import static org.junit.Assert.*;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import games.stendhal.common.Level;
import games.stendhal.common.QuestMarker;
import games.stendhal.common.QuestRewardPreview;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.NPCList;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.gdansk.museum.MuseumDirectorNPC;
import games.stendhal.server.maps.krakow.archeologist.ArcheologistNPC;
import games.stendhal.server.maps.wieliczka.blacksmith.KowalWincentyNPC;
import games.stendhal.server.maps.zakopane.tower.WizardNPC;
import games.stendhal.server.maps.quests.mithrilring.MithrilRingInfo;
import games.stendhal.server.maps.quests.mithrilring.MithrilRingProgress;
import games.stendhal.server.maps.quests.trail.OathTrailQuest;
import games.stendhal.server.maps.quests.trail.TrailQuestLine.Step;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class MithrilRingDialogueTest {
	private Player player;
	private MithrilRing quest;
	@BeforeClass public static void init() throws Exception { QuestHelper.setUpBeforeClass(); }
	@Before public void setup() {
		NPCList.get().clear();
		new ArcheologistNPC().configureZone(new StendhalRPZone("ring-archeologist", 40, 40), null);
		new MuseumDirectorNPC().configureZone(new StendhalRPZone("ring-museum", 40, 40), null);
		new WizardNPC().configureZone(new StendhalRPZone("ring-mage", 40, 40), null);
		new KowalWincentyNPC().configureZone(new StendhalRPZone("ring-smith", 40, 40), null);
		new ZlotyPierscien().addToWorld();
		new games.stendhal.server.entity.npc.quest.BuiltQuest(new ClearTower().story()).addToWorld();
		new OathTrailQuest(Step.OATH_NAMES).addToWorld();
		quest = new MithrilRing();
		quest.addToWorld();
		player = PlayerTestHelper.createPlayer("MithrilConversation");
		player.setXP(Level.getXP(150)); player.setLevel(150);
	}
	@After public void cleanup() { NPCList.get().clear(); PlayerTestHelper.removeAllPlayers(); }
	private SpeakerNPC npc(String name) { return NPCList.get().get(name); }
	private void say(String name, String text) {
		npc(name).getEngine().setCurrentState(ConversationStates.ATTENDING);
		assertTrue(name + ": " + text, npc(name).getEngine().step(player, text));
	}
	@Test public void actualMuseumAndMageConversationsWorkInEitherOrder() {
		for (boolean museumFirst : new boolean[] {true, false}) {
			player.removeQuest(MithrilRingInfo.SLOT);
			say("Amileusz", "księga mithrilu");
			assertFalse(player.hasQuest(MithrilRingInfo.SLOT));
			say("Amileusz", "odtworzę księgę");
			Item charcoal = SingletonRepository.getEntityManager().getItem("węgiel drzewny");
			Item bottle = SingletonRepository.getEntityManager().getItem("butelka");
			player.equip("bag", charcoal); player.equip("bag", bottle);
			if (museumFirst) {
				museum(); mage();
			} else {
				mage(); museum();
			}
			assertTrue(MithrilRingProgress.hasPage(player, 0));
			assertTrue(MithrilRingProgress.hasPage(player, 1));
			for (String page : MithrilRingInfo.PAGES) player.drop(page);
		}
	}
	@Test public void theMageRoomContainsAVisibleHearth() {
		assertTrue("The colour change must have an actual map object",
				npc("Czarnoksiężnik").getZone().getEntitiesOfClass(games.stendhal.server.entity.mapstuff.area.AreaEntity.class)
				.stream().anyMatch(entity -> "palenisko Czarnoksiężnika".equals(entity.getName())));
	}
	private void museum() {
		say("Mieczysław", "karty mithrilu");
		say("Mieczysław", "odlew z kamieniem");
		assertFalse(MithrilRingProgress.hasPage(player, 0));
		say("Mieczysław", "odlew z rowkami");
	}
	private void mage() {
		say("Czarnoksiężnik", "karty mithrilu");
		say("Czarnoksiężnik", "odsłoń kartę");
		assertFalse(player.hasQuest("clear_tower"));
	}
	@Test public void existingMainStoryAndGoldRingOffersKeepTheirConfirmations() {
		player.setQuest("trail_oath_watch", "done");
		say("Amileusz", "znak oddziału");
		assertEquals(ConversationStates.QUEST_3_OFFERED, npc("Amileusz").getEngine().getCurrentState());
		assertTrue(npc("Amileusz").getEngine().step(player, "tak"));
		assertEquals("clues;0", player.getQuest("trail_oath_names"));
		assertFalse(player.hasQuest(MithrilRingInfo.SLOT));
		player.setQuest("zamowienie_strazy", "done");
		player.addKarma(100);
		player.setSoloKill("kostucha złota");
		say("Kowal Wincenty", "zadanie");
		assertEquals(ConversationStates.QUEST_OFFERED, npc("Kowal Wincenty").getEngine().getCurrentState());
		assertTrue(npc("Kowal Wincenty").getEngine().step(player, "tak"));
		assertEquals("start", player.getQuest("zloty_pierscien"));
		assertFalse(player.hasQuest(MithrilRingInfo.SLOT));
	}
	@Test public void newJournalMetadataAndMarkersMatchTheActualReward() {
		assertEquals(QuestMarker.AVAILABLE, quest.getNPCQuestMarker(player, npc("Amileusz")));
		QuestRewardPreview reward = quest.getQuestInfo(player).getRewards();
		assertNotNull(reward);
		assertEquals(1, reward.items.size());
		assertEquals("pierścień z mithrilu", reward.items.get(0).name);
		assertEquals("epic", reward.items.get(0).rarity);
		assertTrue(reward.items.get(0).bound);
		say("Amileusz", "odtworzę księgę");
		assertEquals(QuestMarker.READY, quest.getNPCQuestMarker(player, npc("Mieczysław")));
		assertEquals(QuestMarker.IN_PROGRESS, quest.getNPCQuestMarker(player, npc("Czarnoksiężnik")));
		player.setQuest(MithrilRingInfo.SLOT, "ready;31;4");
		assertEquals(QuestMarker.READY, quest.getNPCQuestMarker(player, npc("Kowal Wincenty")));
		player.setQuest(MithrilRingInfo.SLOT, "done");
		assertEquals(QuestMarker.NONE, quest.getNPCQuestMarker(player, npc("Kowal Wincenty")));
	}
	@Test public void smithChoicesAndPracticeUseTheActualDialogueAndNeverNeedAGoldRing() {
		player.setQuest(MithrilRingInfo.SLOT, "pages;23;0");
		say("Kowal Wincenty", "karty mithrilu");
		say("Kowal Wincenty", "zamknięty krąg");
		assertFalse(MithrilRingProgress.hasPage(player, 3));
		say("Kowal Wincenty", "otwarty krąg");
		assertTrue(MithrilRingProgress.hasPage(player, 3));
		player.setQuest(MithrilRingInfo.SLOT, "scheme;31;0");
		player.equip("bag", SingletonRepository.getEntityManager().getItem(MithrilRingInfo.SCHEME));
		give("sztabka mithrilu", 1); give("węgiel drzewny", 5); give("money", 100000);
		say("Kowal Wincenty", "próba kowalska");
		say("Kowal Wincenty", "zahartuj obrączkę");
		assertEquals(0, MithrilRingProgress.practiceIndex(player));
		assertTrue(player.isEquipped("sztabka mithrilu"));
		for (String step : new String[] {"rozgrzej obrączkę", "uformuj obrączkę", "zahartuj obrączkę", "odciśnij znak"})
			say("Kowal Wincenty", step);
		assertEquals(4, MithrilRingProgress.practiceIndex(player));
		assertFalse(player.isEquipped("złoty pierścień"));
		say("Kowal Wincenty", "wykuj z mithrilu");
		assertEquals("done", player.getQuest(MithrilRingInfo.SLOT));
		assertEquals(1, player.getNumberOfEquipped(MithrilRingInfo.RING));
		assertFalse(player.isEquipped("sztabka mithrilu"));
		assertFalse(player.isEquipped("money"));
		say("Amileusz", "księga mithrilu");
		assertTrue(utilities.SpeakerNPCTestHelper.getReply(npc("Amileusz")).contains("Drugiego nie wykonamy"));
	}
	@Test public void englishDisplayedPhrasesWorkInTheActualConversationEngine() {
		player.setLanguage("en");
		say("Amileusz", "mithril book");
		say("Amileusz", "I will restore the book");
		say("Mieczysław", "mithril cards");
		say("Mieczysław", "casting with a stone");
		assertFalse(MithrilRingProgress.hasPage(player, 0));
		say("Mieczysław", "grooved casting");
		assertTrue(MithrilRingProgress.hasPage(player, 0));
		give("węgiel drzewny", 1); give("butelka", 1);
		say("Czarnoksiężnik", "mithril cards");
		say("Czarnoksiężnik", "reveal the card");
		assertTrue(MithrilRingProgress.hasPage(player, 1));
		player.setQuest(MithrilRingInfo.SLOT, "scheme;31;0");
		give(MithrilRingInfo.SCHEME, 1);
		say("Kowal Wincenty", "mithril smithing trial");
		for (String step : new String[] {"heat the band", "shape the band", "temper the band", "stamp the mark"})
			say("Kowal Wincenty", step);
		assertEquals(4, MithrilRingProgress.practiceIndex(player));
	}
	private void give(String name, int quantity) {
		Item item = SingletonRepository.getEntityManager().getItem(name);
		if (item instanceof games.stendhal.server.entity.item.StackableItem)
			((games.stendhal.server.entity.item.StackableItem) item).setQuantity(quantity);
		assertTrue(player.equip("bag", item));
	}
}
