package games.stendhal.server.maps.quests.mithrilring;

import static org.junit.Assert.*;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import games.stendhal.common.Level;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.npc.NPCList;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.player.Player;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class MithrilRingHearthTest {
	private StendhalRPZone zone;
	private Player player, observer;
	private MithrilRingHearth hearth;
	@BeforeClass public static void init() throws Exception { QuestHelper.setUpBeforeClass(); }
	@Before public void setup() {
		NPCList.get().remove(MithrilRingInfo.MAGE);
		zone = new StendhalRPZone("mithril-hearth-test", 15, 15);
		zone.add(new SpeakerNPC(MithrilRingInfo.MAGE));
		MithrilRingHearth.register(zone);
		hearth = (MithrilRingHearth) zone.getEntitiesOfClass(MithrilRingHearth.class).iterator().next();
		player = PlayerTestHelper.createPlayer("HearthReader");
		player.setXP(Level.getXP(150)); player.setLevel(150); player.setPosition(10, 5);
		MithrilRingProgress.start(player); zone.add(player);
	}
	@After public void cleanup() {
		if (observer != null && observer.getZone() == zone) zone.remove(observer);
		if (player.getZone() == zone) zone.remove(player);
		TurnNotifier.get().dontNotify(hearth);
		NPCList.get().remove(MithrilRingInfo.MAGE);
	}
	private void tick() { TurnNotifier.get().logic(TurnNotifier.get().getCurrentTurnForDebugging() + 1); }
	private void give(String name, int amount) {
		Item item = SingletonRepository.getEntityManager().getItem(name);
		if (item instanceof StackableItem) ((StackableItem) item).setQuantity(amount);
		assertTrue(player.equip("bag", item));
	}
	@Test public void successfulReadingChangesTheSharedFlameAndFlickersBackToWarm() {
		observer = PlayerTestHelper.createPlayer("HearthObserver"); zone.add(observer);
		MithrilRingHearth.register(zone);
		assertEquals(1, zone.getEntitiesOfClass(MithrilRingHearth.class).size());
		assertEquals(MithrilRingHearth.WARM, hearth.get("tileset"));
		tick(); assertEquals(1, hearth.getInt("tile_index"));
		give("węgiel drzewny", 2); give("butelka", 2);
		assertTrue(hearth.onUsed(player));
		assertTrue(MithrilRingProgress.hasPage(player, 1));
		assertEquals(MithrilRingHearth.BLUE, hearth.get("tileset"));
		assertTrue(hearth.onUsed(player));
		assertEquals(1, player.getNumberOfEquipped("węgiel drzewny"));
		assertEquals(1, player.getNumberOfEquipped("butelka"));
		for (int i = 0; i < MithrilRingHearth.BLUE_TURNS - 1; i++) tick();
		assertEquals(MithrilRingHearth.BLUE, hearth.get("tileset"));
		tick(); assertEquals(MithrilRingHearth.WARM, hearth.get("tileset"));
		assertEquals(32, hearth.getInt("tileset_tile_width"));
		assertEquals(48, hearth.getInt("tileset_tile_height"));
	}
	@Test public void missingMaterialsOrDistantUseCannotTurnTheFireBlueOrAdvance() {
		assertTrue(hearth.onUsed(player));
		assertFalse(MithrilRingProgress.hasPage(player, 1));
		assertEquals(MithrilRingHearth.WARM, hearth.get("tileset"));
		give("węgiel drzewny", 1); give("butelka", 1); player.setPosition(1, 1);
		assertFalse(hearth.onUsed(player));
		assertEquals(1, player.getNumberOfEquipped("węgiel drzewny"));
	}
	@Test public void animationStopsAndResetsAfterTheLastViewerLeaves() {
		give("węgiel drzewny", 1); give("butelka", 1); hearth.onUsed(player);
		zone.remove(player);
		assertEquals(MithrilRingHearth.WARM, hearth.get("tileset"));
		assertEquals(-1, TurnNotifier.get().getRemainingTurns(hearth));
		zone.add(player); tick();
		assertEquals(1, hearth.getInt("tile_index"));
	}
	@Test public void fireAndWoodAreOneCompactSpriteAtTheInteractionTile() {
		assertEquals("Separate world entities must not shift or cover the flame", 1,
				zone.getEntitiesOfClass(games.stendhal.server.entity.mapstuff.area.AreaEntity.class).size());
		assertEquals(11, hearth.getX());
		assertEquals(5, hearth.getY());
		assertEquals(32, hearth.getInt("tileset_tile_width"));
		assertEquals(48, hearth.getInt("tileset_tile_height"));
		assertEquals(100, hearth.getResistance());
	}
	@Test public void clickingTheFirewoodUsesTheHearthWithoutMovingItsInteractionArea() {
		give("węgiel drzewny", 1); give("butelka", 1);
		player.setPosition(11, 6);
		assertTrue(hearth.onUsed(player));
		assertTrue(MithrilRingProgress.hasPage(player, 1));
		assertEquals(MithrilRingHearth.BLUE, hearth.get("tileset"));
	}
	@Test public void standingNextToTheFlameTipIsNotStandingNextToTheFirewood() {
		give("węgiel drzewny", 1); give("butelka", 1);
		player.setPosition(11, 3);
		assertFalse(hearth.onUsed(player));
		assertFalse(MithrilRingProgress.hasPage(player, 1));
		assertEquals(1, player.getNumberOfEquipped("węgiel drzewny"));
	}
}
