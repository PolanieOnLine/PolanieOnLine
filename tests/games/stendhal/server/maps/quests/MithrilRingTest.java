package games.stendhal.server.maps.quests;

import static org.junit.Assert.*;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Level;
import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.quests.mithrilring.MithrilRingInfo;
import games.stendhal.server.maps.quests.mithrilring.MithrilRingProgress;
import marauroa.common.game.RPObject;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class MithrilRingTest {
	@BeforeClass
	public static void setUpWorld() throws Exception {
		QuestHelper.setUpBeforeClass();
	}

	@Test
	public void journalIsEmptyBeforeTheIndependentQuestStarts() {
		Player player = PlayerTestHelper.createPlayer("RingJournal");
		MithrilRing quest = new MithrilRing();
		assertNotNull("Every quest must provide a journal, including before acceptance", quest.getHistory(player));
		assertTrue(quest.getHistory(player).isEmpty());
		assertEquals(150, quest.getMinLevel());
		assertFalse(quest.isRepeatable(player));
	}

	@Test
	public void bothFirstLeadOrdersWorkWithoutMainStoryProgress() {
		for (boolean museumFirst : new boolean[] {true, false}) {
			Player player = player("LeadOrder" + museumFirst);
			java.util.List<String> otherQuests = new java.util.ArrayList<String>(player.getQuests());
			MithrilRingProgress.start(player);
			give(player, "węgiel drzewny", 1);
			give(player, "butelka", 1);
			if (museumFirst) {
				MithrilRingProgress.selectCast(player, 1);
				MithrilRingProgress.revealAlloy(player);
			} else {
				MithrilRingProgress.revealAlloy(player);
				MithrilRingProgress.selectCast(player, 1);
			}
			assertTrue(MithrilRingProgress.hasPage(player, 0));
			assertTrue(MithrilRingProgress.hasPage(player, 1));
			assertEquals(1, player.getNumberOfEquipped(MithrilRingInfo.PAGES[0]));
			assertEquals(1, player.getNumberOfEquipped(MithrilRingInfo.PAGES[1]));
			assertFalse(player.isEquipped("węgiel drzewny"));
			assertFalse(player.isEquipped("butelka"));
			java.util.List<String> afterQuests = new java.util.ArrayList<String>(player.getQuests());
			afterQuests.remove(MithrilRingInfo.SLOT);
			assertEquals(otherQuests, afterQuests);
		}
	}

	@Test
	public void levelGateAndWrongChoicesCannotAdvanceOrSpendAnything() {
		Player player = player("TooYoung");
		player.setLevel(149);
		MithrilRingProgress.start(player);
		assertFalse(player.hasQuest(MithrilRingInfo.SLOT));
		MithrilRingProgress.selectCast(player, 1);
		assertFalse(player.isEquipped(MithrilRingInfo.PAGES[0]));
		player.setLevel(150);
		MithrilRingProgress.start(player);
		MithrilRingProgress.selectCast(player, 0);
		MithrilRingProgress.selectCast(player, 2);
		MithrilRingProgress.selectStamp(player, 2);
		assertFalse(MithrilRingProgress.hasPage(player, 0));
		assertFalse(MithrilRingProgress.hasPage(player, 3));
		MithrilRingProgress.revealAlloy(player);
		assertFalse(MithrilRingProgress.hasPage(player, 1));
	}

	@Test
	public void lostPagesAndSchemeAreRecoverableAfterReloadWithoutRepeatingCosts() {
		Player player = completePages("RecoverDocs");
		player.drop(MithrilRingInfo.PAGES[1]);
		player = new Player(new RPObject(player));
		MithrilRingProgress.recoverPage(player, 1);
		assertEquals(1, player.getNumberOfEquipped(MithrilRingInfo.PAGES[1]));
		MithrilRingProgress.recoverPage(player, 1);
		assertEquals(1, player.getNumberOfEquipped(MithrilRingInfo.PAGES[1]));
		MithrilRingProgress.assemble(player);
		assertEquals(1, player.getNumberOfEquipped(MithrilRingInfo.SCHEME));
		for (String page : MithrilRingInfo.PAGES) assertFalse(player.isEquipped(page));
		player.drop(MithrilRingInfo.SCHEME);
		player = new Player(new RPObject(player));
		MithrilRingProgress.assemble(player);
		assertEquals(1, player.getNumberOfEquipped(MithrilRingInfo.SCHEME));
		assertEquals(player.getName(), player.getFirstEquipped(MithrilRingInfo.SCHEME).getBoundTo());
	}

	@Test
	public void incorrectPracticeNeverConsumesMaterialsAndCanRestart() {
		Player player = prepared("Practice");
		materials(player);
		MithrilRingProgress.beginPractice(player);
		MithrilRingProgress.practiceStep(player, "heat");
		String mistake = MithrilRingProgress.practiceStep(player, "quench");
		assertTrue("The failed step must explain what should have come next", mistake.contains("Po rozgrzaniu obrączkę trzeba uformować"));
		assertEquals(0, MithrilRingProgress.practiceIndex(player));
		MithrilRingProgress.forge(player);
		assertEquals(2, player.getNumberOfEquipped("sztabka mithrilu"));
		assertEquals(10, player.getNumberOfEquipped("węgiel drzewny"));
		assertEquals(200000, player.getNumberOfEquipped("money"));
		assertFalse(player.isEquipped(MithrilRingInfo.RING));
		practice(player);
		assertEquals(4, MithrilRingProgress.practiceIndex(player));
	}

	@Test
	public void fullBackpackDefersEpicRewardAndRelogCannotChargeOrAwardTwice() {
		Player player = prepared("FullBackpack");
		materials(player);
		give(player, "złoty pierścień", 1);
		MithrilRingProgress.beginPractice(player);
		practice(player);
		// Materials remain as stacks after forging, so they do not free a slot.
		while (!player.getSlot("bag").isFull()) give(player, "karteczka", 1);
		MithrilRingProgress.forge(player);
		assertEquals("ready", MithrilRingProgress.phase(player));
		assertEquals(1, player.getNumberOfEquipped("sztabka mithrilu"));
		assertEquals(5, player.getNumberOfEquipped("węgiel drzewny"));
		assertEquals(100000, player.getNumberOfEquipped("money"));
		assertTrue(player.isEquipped("złoty pierścień"));
		assertFalse(player.isEquipped(MithrilRingInfo.RING));
		player = new Player(new RPObject(player));
		MithrilRingProgress.forge(player);
		assertEquals(100000, player.getNumberOfEquipped("money"));
		player.drop("karteczka");
		MithrilRingProgress.claimRing(player);
		assertEquals("done", player.getQuest(MithrilRingInfo.SLOT));
		Item ring = player.getFirstEquipped(MithrilRingInfo.RING);
		assertNotNull(ring);
		assertEquals(ItemRarity.EPIC, ring.getRarity());
		assertEquals(player.getName(), ring.getBoundTo());
		MithrilRingProgress.claimRing(player);
		MithrilRingProgress.forge(player);
		MithrilRingProgress.start(player);
		assertEquals(1, player.getNumberOfEquipped(MithrilRingInfo.RING));
		assertEquals(100000, player.getNumberOfEquipped("money"));
	}

	@Test
	public void workshopCreditIsPersonalAndPersistsUntilCollection() {
		Player a = player("WorkshopA");
		Player b = player("WorkshopB");
		MithrilRingProgress.start(a);
		MithrilRingProgress.start(b);
		MithrilRingProgress.selectCast(a, 1);
		MithrilRingProgress.collectWorkshopSpoils(a);
		assertFalse(MithrilRingProgress.hasPage(a, 2));
		MithrilRingProgress.markWorkshopVictory(a);
		a = new Player(new RPObject(a));
		MithrilRingProgress.collectWorkshopSpoils(a);
		MithrilRingProgress.collectWorkshopSpoils(b);
		assertTrue(MithrilRingProgress.hasPage(a, 2));
		assertFalse(MithrilRingProgress.hasPage(b, 2));
	}

	@Test
	public void fullBagKeepsAllEarnedPagesAndMageCannotChargeTwice() {
		Player player = player("FullPageBag");
		MithrilRingProgress.start(player);
		give(player, "węgiel drzewny", 3); give(player, "butelka", 3);
		while (!player.getSlot("bag").isFull()) give(player, "karteczka", 1);
		MithrilRingProgress.selectCast(player, 1);
		MithrilRingProgress.revealAlloy(player);
		MithrilRingProgress.markWorkshopVictory(player);
		MithrilRingProgress.collectWorkshopSpoils(player);
		MithrilRingProgress.selectStamp(player, 2);
		for (int i = 0; i < 4; i++) {
			assertTrue(MithrilRingProgress.hasPage(player, i));
			assertFalse(player.isEquipped(MithrilRingInfo.PAGES[i]));
		}
		assertTrue("Journal must distinguish an earned page awaiting physical delivery",
				new MithrilRing().getHistory(player).stream().anyMatch(line -> line.contains("czeka na odbiór")));
		MithrilRingProgress.revealAlloy(player);
		assertEquals(2, player.getNumberOfEquipped("węgiel drzewny"));
		assertEquals(2, player.getNumberOfEquipped("butelka"));
		player = new Player(new RPObject(player));
		for (int i = 0; i < 4; i++) {
			player.drop("karteczka");
			MithrilRingProgress.recoverPage(player, i);
			assertEquals(1, player.getNumberOfEquipped(MithrilRingInfo.PAGES[i]));
		}
		assertTrue(player.getSlot("bag").isFull());
		MithrilRingProgress.assemble(player);
		assertTrue(player.isEquipped(MithrilRingInfo.SCHEME));
	}

	@Test
	public void lostSchemeDuringPracticeKeepsCompletedStepsAfterReload() {
		Player player = prepared("InterruptedPractice");
		MithrilRingProgress.beginPractice(player);
		MithrilRingProgress.practiceStep(player, "heat");
		MithrilRingProgress.practiceStep(player, "shape");
		player.drop(MithrilRingInfo.SCHEME);
		player = new Player(new RPObject(player));
		MithrilRingProgress.assemble(player);
		assertEquals(2, MithrilRingProgress.practiceIndex(player));
		MithrilRingProgress.practiceStep(player, "quench");
		MithrilRingProgress.practiceStep(player, "stamp");
		assertEquals(4, MithrilRingProgress.practiceIndex(player));
	}

	private Player player(String name) {
		Player player = PlayerTestHelper.createPlayer(name);
		player.setXP(Level.getXP(150));
		player.setLevel(150);
		return player;
	}

	private Player completePages(String name) {
		Player player = player(name);
		MithrilRingProgress.start(player);
		MithrilRingProgress.selectCast(player, 1);
		give(player, "węgiel drzewny", 1);
		give(player, "butelka", 1);
		MithrilRingProgress.revealAlloy(player);
		MithrilRingProgress.markWorkshopVictory(player);
		MithrilRingProgress.collectWorkshopSpoils(player);
		MithrilRingProgress.selectStamp(player, 2);
		return player;
	}

	private Player prepared(String name) {
		Player player = completePages(name);
		MithrilRingProgress.assemble(player);
		return player;
	}

	private void materials(Player player) {
		give(player, "sztabka mithrilu", 2);
		give(player, "węgiel drzewny", 10);
		give(player, "money", 200000);
	}

	private void practice(Player player) {
		for (String step : new String[] {"heat", "shape", "quench", "stamp"})
			MithrilRingProgress.practiceStep(player, step);
	}

	private void give(Player player, String name, int quantity) {
		Item item = SingletonRepository.getEntityManager().getItem(name);
		assertNotNull(name, item);
		if (item instanceof StackableItem) ((StackableItem) item).setQuantity(quantity);
		assertTrue("Equip " + name, player.equip("bag", item));
	}
}
