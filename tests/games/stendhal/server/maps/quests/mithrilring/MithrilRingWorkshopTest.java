package games.stendhal.server.maps.quests.mithrilring;

import static org.junit.Assert.*;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import org.junit.Before;
import org.junit.After;
import org.junit.BeforeClass;
import games.stendhal.common.Level;
import games.stendhal.common.tiled.LayerDefinition;
import games.stendhal.common.tiled.StendhalMapStructure;
import games.stendhal.server.core.config.zone.TMXLoader;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.item.Corpse;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.creature.Cat;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;
import marauroa.common.game.RPObject;

public class MithrilRingWorkshopTest {
	private StendhalRPZone mine, template;
	private Player first, second, helper, watcher;
	private MithrilRingWorkshop.Room directRoom;

	@BeforeClass public static void init() throws Exception { QuestHelper.setUpBeforeClass(); }

	@Before public void prepare() throws Exception {
		mine = new StendhalRPZone("-2_orril_dwarf_mine", 64, 128);
		template = new StendhalRPZone("-3_orril_dwarf_blacksmith", 32, 32);
		StendhalMapStructure map = TMXLoader.load("data/maps/Level -3/orril/dwarf_blacksmith.tmx");
		map.build();
		template.addTilesets(template.getName() + ".tilesets", map.getTilesets());
		for (String layer : new String[] {"0_floor","1_terrain","2_object","3_roof","4_roof_add"})
			template.addLayer(template.getName() + "." + layer, map.getLayer(layer));
		template.addCollisionLayer(template.getName() + ".collision", map.getLayer("collision"));
		template.addProtectionLayer(template.getName() + ".protection", map.getLayer("protection"));
		MockStendlRPWorld.get().addRPZone(mine);
		MockStendlRPWorld.get().addRPZone(template);
		first = player("workshop-one"); second = player("workshop-two");
		helper = player("workshop-helper"); watcher = player("workshop-watcher");
	}

	private Player player(String name) {
		Player p = PlayerTestHelper.createPlayer(name); p.setXP(Level.getXP(150)); p.setLevel(150); p.initHP(32000);
		mine.add(p); p.setPosition(36,104);
		MockStendhalRPRuleProcessor.get().addPlayer(p); return p;
	}

	@After public void cleanup() {
		for (Player p : new Player[] {first,second,helper,watcher})
			if (p != null && p.getZone() != null) p.getZone().remove(p);
		MockStendhalRPRuleProcessor.get().clearPlayers();
		if (directRoom != null) { directRoom.dispose(); MockStendlRPWorld.get().removeZone(directRoom.zone); }
		MockStendlRPWorld.get().removeZone(template); MockStendlRPWorld.get().removeZone(mine);
	}

	private MithrilRingWorkshop.Room room() {
		directRoom = new MithrilRingWorkshop.Room(mine, "mithril-workshop-test-room");
		MockStendlRPWorld.get().addRPZone(directRoom.zone);
		for (Player p : new Player[] {first,second,helper,watcher}) {
			mine.remove(p); directRoom.members.add(p); directRoom.zone.add(p); p.setPosition(18,11);
		}
		return directRoom;
	}

	private MithrilRingWorkshop.WorkshopProp prop(StendhalRPZone zone, MithrilRingWorkshop.Kind kind) {
		for (Entity entity : zone.getEntitiesOfClass(MithrilRingWorkshop.WorkshopProp.class))
			if (((MithrilRingWorkshop.WorkshopProp) entity).kind == kind)
				return (MithrilRingWorkshop.WorkshopProp) entity;
		throw new AssertionError("Missing workshop prop " + kind);
	}

	@Test public void shieldOverkillAndPoisonCannotSkipTheBellows() {
		MithrilRingWorkshop.Room room = room();
		int health = room.guardian.getHP();
		room.guardian.receiveCombatDamage(first, Integer.MAX_VALUE);
		assertEquals(0, room.guardian.getArmorHP());
		assertEquals(health, room.guardian.getHP());
		assertTrue(room.guardian.retreating);
		room.guardian.onHealthDamaged(first, Integer.MAX_VALUE);
		room.guardian.damage(Integer.MAX_VALUE, first);
		assertEquals(health, room.guardian.getHP());
		room.guardian.setPosition(21,8);
		for (int i=0; i<6; i++) room.guardian.logic();
		assertTrue("Uncut bellows must renew armor", room.guardian.getArmorHP() > 0);
		second.setPosition(22,8);
		assertTrue(prop(room.zone, MithrilRingWorkshop.Kind.VENT).onUsed(second));
		assertEquals(0, room.guardian.getArmorHP());
		room.guardian.onHealthDamaged(first, 100);
		assertEquals(health-100, room.guardian.getHP());
	}

	@Test public void valveCannotBePreemptedAndCanBeUsedThroughoutRetreat() {
		MithrilRingWorkshop.Room room = room();
		second.setPosition(22,8);
		MithrilRingWorkshop.WorkshopProp valve = prop(room.zone, MithrilRingWorkshop.Kind.VENT);
		assertFalse(valve.onUsed(second));
		room.guardian.receiveCombatDamage(first, Integer.MAX_VALUE);
		// No narrow arrival window: close the valve while the guardian is still walking.
		assertTrue(valve.onUsed(second));
		room.guardian.setPosition(21,8);
		for (int i=0; i<65; i++) room.guardian.logic();
		assertEquals(0, room.guardian.getArmorHP());
		assertTrue(room.guardian.airCut);
	}

	@Test public void uninvolvedHelperCannotOpenAnEmptyWorkshop() {
		MithrilRingWorkshop.register(mine);
		assertFalse(prop(mine, MithrilRingWorkshop.Kind.DOOR).onUsed(helper));
		assertSame(mine, helper.getZone());
	}
	private void activate(Player player) { player.setQuest("mithril_ring", "pages;1;0"); }

	private void enter(Player player, int x, int y) {
		player.setPosition(36,104);
		assertTrue(prop(mine, MithrilRingWorkshop.Kind.DOOR).onUsed(player));
		player.setPosition(x,y);
	}

	private MithrilRingWorkshop.Guardian guardian(StendhalRPZone zone) {
		return (MithrilRingWorkshop.Guardian) zone.getEntitiesOfClass(MithrilRingWorkshop.Guardian.class).iterator().next();
	}

	@Test public void multipleParticipantsReceivePersonalCreditRegardlessOfHelpersLastHit() {
		activate(first); activate(second); activate(watcher);
		MithrilRingWorkshop.register(mine);
		enter(first,18,11); enter(second,22,8); enter(helper,20,11); enter(watcher,18,13);
		StendhalRPZone zone = first.getZone();
		assertSame(zone, second.getZone()); assertSame(zone, helper.getZone());
		MithrilRingWorkshop.Guardian guardian = guardian(zone);
		guardian.receiveCombatDamage(first, Integer.MAX_VALUE);
		assertTrue(prop(zone, MithrilRingWorkshop.Kind.VENT).onUsed(second));
		watcher.setPosition(23,9);
		assertFalse("Touching an already closed valve is not participation",
				prop(zone, MithrilRingWorkshop.Kind.VENT).onUsed(watcher));
		watcher.setPosition(18,13);
		guardian.onHealthDamaged(helper, Integer.MAX_VALUE);
		guardian.onDead(helper, true);
		for (Player p : new Player[] {first,second,watcher,helper}) {
			p.setPosition(17,12);
			assertTrue(prop(zone, MithrilRingWorkshop.Kind.CHEST).onUsed(p));
		}
		assertTrue(MithrilRingProgress.hasPage(first,2));
		assertTrue(MithrilRingProgress.hasPage(second,2));
		assertFalse(MithrilRingProgress.hasPage(watcher,2));
		assertFalse(helper.hasQuest("mithril_ring"));
		assertEquals(1, first.getNumberOfEquipped(MithrilRingInfo.PAGES[2]));
		prop(zone,MithrilRingWorkshop.Kind.CHEST).onUsed(first);
		assertEquals(1, first.getNumberOfEquipped(MithrilRingInfo.PAGES[2]));
		assertEquals(Level.getXP(150), first.getXP());
	}

	@Test public void brokenShieldMakesTheGuardianWalkToTheBellows() {
		MithrilRingWorkshop.Room room = room();
		room.guardian.receiveCombatDamage(first,Integer.MAX_VALUE);
		for (int i=0; i<80 && (room.guardian.getX()!=21 || room.guardian.getY()!=8); i++)
			room.guardian.logic();
		assertEquals(21,room.guardian.getX()); assertEquals(8,room.guardian.getY());
	}

	@Test public void poisonDamageCountsAsParticipationForItsActualSource() {
		MithrilRingWorkshop.Room room = room();
		activate(first);
		room.guardian.airCut = true;
		room.guardian.setArmorHP(0);
		int before = room.guardian.getHP();
		games.stendhal.server.entity.status.PoisonStatus poison =
				new games.stendhal.server.entity.status.PoisonStatus(-100, 1, -100, first);
		room.guardian.getStatusList().inflictStatus(poison, first);
		new games.stendhal.server.entity.status.PoisonStatusTurnListener(room.guardian.getStatusList()).onTurnReached(1);
		assertEquals(before - 100, room.guardian.getHP());
		assertTrue("Poison's actual source must receive participation", room.participants.contains(first));
		room.guardian.onHealthDamaged(helper, Integer.MAX_VALUE);
		room.guardian.onDead(helper, true);
		assertTrue(MithrilRingProgress.collectWorkshopSpoils(first), MithrilRingProgress.hasPage(first, 2));
	}

	@Test public void leavingBeforeVictoryLosesParticipationAndLastExitResetsTheRoom() {
		activate(first); activate(second);
		MithrilRingWorkshop.register(mine);
		enter(first,18,11); enter(second,22,8); enter(helper,20,11);
		StendhalRPZone zone = first.getZone();
		MithrilRingWorkshop.Guardian guard = guardian(zone);
		guard.receiveCombatDamage(first,100);
		zone.remove(first); mine.add(first);
		// A return without a new contribution must not preserve old participation.
		enter(first,18,11);
		guard.receiveCombatDamage(helper,Integer.MAX_VALUE);
		prop(zone,MithrilRingWorkshop.Kind.VENT).onUsed(second);
		guard.onHealthDamaged(helper,Integer.MAX_VALUE); guard.onDead(helper,true);
		first.setPosition(17,12); prop(zone,MithrilRingWorkshop.Kind.CHEST).onUsed(first);
		assertFalse(MithrilRingProgress.hasPage(first,2));
		for (Player p : new Player[] {first,second,helper}) { zone.remove(p); mine.add(p); }
		assertNull(MockStendlRPWorld.get().getZone(zone.getName()));
		enter(first,18,11);
		assertNotSame(zone,first.getZone());
		assertEquals(3000, guardian(first.getZone()).getArmorHP());
	}

	@Test public void logoutAfterVictoryKeepsThePersonalUnclaimedSpoils() {
		activate(first); MithrilRingWorkshop.register(mine); enter(first,22,8);
		StendhalRPZone zone = first.getZone(); MithrilRingWorkshop.Guardian guard = guardian(zone);
		guard.receiveCombatDamage(first,Integer.MAX_VALUE);
		prop(zone,MithrilRingWorkshop.Kind.VENT).onUsed(first);
		guard.onHealthDamaged(first,Integer.MAX_VALUE); guard.onDead(first,true);
		zone.remove(first);
		assertEquals("-2_orril_dwarf_mine",first.get("zoneid"));
		first = new Player(new RPObject(first)); mine.add(first);
		enter(first,17,12);
		prop(first.getZone(),MithrilRingWorkshop.Kind.CHEST).onUsed(first);
		assertTrue(MithrilRingProgress.hasPage(first,2));
	}

	@Test public void closingTheLastMembershipPreservesDeathDropsAndPets() {
		activate(first); MithrilRingWorkshop.register(mine); enter(first,18,11);
		StendhalRPZone zone = first.getZone();
		Corpse corpse = new Corpse(first,"strażnik"); zone.add(corpse);
		Item loose = SingletonRepository.getEntityManager().getItem("polano"); loose.setPosition(18,13); zone.add(loose);
		Cat cat = new Cat(); cat.setPosition(18,12); zone.add(cat);
		zone.remove(first); mine.add(first);
		assertSame(mine,corpse.getZone()); assertSame(mine,loose.getZone()); assertSame(mine,cat.getZone());
		assertNull(MockStendlRPWorld.get().getZone(zone.getName()));
	}

	@Test
	public void entranceReturnAndCombatStationsAreReachableInExistingMaps() throws Exception {
		Set<Integer> room = flood("data/maps/Level -3/orril/dwarf_blacksmith.tmx", 32, 32, 6, 9);
		for (int[] point : new int[][] {{5,9},{18,12},{21,8},{23,8},{17,13}})
			assertTrue("Workshop station unreachable", room.contains(point[1] * 32 + point[0]));
		Set<Integer> mine = flood("data/maps/Level -2/orril/dwarf_mine.tmx", 64, 128, 37, 105);
		for (int[] point : new int[][] {{35,103},{36,103},{36,104}})
			assertTrue("Mine entry unreachable", mine.contains(point[1] * 64 + point[0]));
	}

	private static Set<Integer> flood(String map, int width, int height, int x, int y) throws Exception {
		LayerDefinition collision = TMXLoader.load(map).getLayer("collision");
		collision.build();
		Set<Integer> found = new HashSet<>();
		ArrayDeque<Integer> pending = new ArrayDeque<>();
		found.add(y * width + x); pending.add(y * width + x);
		while (!pending.isEmpty()) {
			int p = pending.remove();
			for (int[] d : new int[][] {{1,0},{-1,0},{0,1},{0,-1}}) {
				int nx = p % width + d[0], ny = p / width + d[1], next = ny * width + nx;
				if (nx >= 0 && nx < width && ny >= 0 && ny < height
						&& collision.getTileAt(nx, ny) == 0 && found.add(next)) pending.add(next);
			}
		}
		return found;
	}
}
