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
package games.stendhal.server.actions;

import static org.junit.Assert.*;

import java.awt.Point;
import java.awt.geom.Rectangle2D;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import org.junit.After;
import org.junit.Test;

import games.stendhal.common.tiled.StendhalMapStructure;
import games.stendhal.server.core.config.zone.TMXLoader;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.mapstuff.portal.Portal;
import games.stendhal.server.entity.mapstuff.useable.ProductionWorksite;
import games.stendhal.server.entity.mapstuff.useable.UseableEntity;
import games.stendhal.server.entity.npc.NPCList;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.behaviour.ProductionRecipe;
import games.stendhal.server.entity.npc.behaviour.adder.MultiProducerAdder;
import games.stendhal.server.entity.npc.behaviour.adder.ProducerAdder;
import games.stendhal.server.entity.npc.behaviour.impl.MultiProducerBehaviour;
import games.stendhal.server.entity.npc.behaviour.impl.ProducerBehaviour;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.krakow.woodcutter.CharcoalBurnerNPC;
import games.stendhal.server.maps.zakopane.blacksmith.DwojakiElwirkaNPC;
import games.stendhal.server.maps.zakopane.hospital.GazdzinaJadzkaNPC;
import marauroa.common.game.Definition.DefinitionClass;
import marauroa.common.game.DetailLevel;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPClass;
import marauroa.common.game.RPEvent;
import marauroa.common.game.RPObject;
import marauroa.common.net.InputSerializer;
import marauroa.common.net.OutputSerializer;
import utilities.PlayerTestHelper;

/** Exercises the window against the actual persistent charcoal recipe. */
public class ProductionActionTest {
	private static final String SLOT = "smolislaw_burn_charcoal";
	private static int sequence;
	private Player player;
	private SpeakerNPC npc;
	private UseableEntity worksite;
	private ActionListener handler;

	private void setUpCharcoal() throws Exception {
		NPCList.get().remove("Smolisław");
		SingletonRepository.getProducerRegister().getProducers().removeIf(p -> p.first().equals("Smolisław"));
		StendhalRPZone zone = new StendhalRPZone("production_window_" + ++sequence, 128, 128);
		MockStendlRPWorld.get().addRPZone(zone);
		new CharcoalBurnerNPC().configureZone(zone, null);
		npc = NPCList.get().get("Smolisław");
		for (RPObject entity : zone) {
			if (entity instanceof UseableEntity && entity.has("name") && "charcoal_mound".equals(entity.get("name"))) {
				worksite = (UseableEntity) entity;
			}
		}
		assertNotNull("The charcoal mound is an interactive world object", worksite);
		player = PlayerTestHelper.createPlayer("producer-" + sequence);
		player.setPosition(56, 57);
		zone.add(player);
		handler = (ActionListener) Class.forName("games.stendhal.server.actions.ProductionAction")
				.getDeclaredConstructor().newInstance();
	}

	@After public void tearDown() { NPCList.get().remove("Smolisław"); }

	private RPEvent send(String command, int amount, RPEvent previous) {
		RPAction action = new RPAction();
		action.put("npc_id", worksite.getID().getObjectID());
		action.put("command", command);
		action.put("amount", amount);
		action.put("request_id", "test-" + command + "-" + amount);
		if (previous != null) action.put("window_id", previous.get("window_id"));
		handler.onAction(player, action);
		RPEvent latest = null;
		for (RPEvent event : player.events()) {
			if ("production_event".equals(event.getName())) latest = event;
		}
		assertNotNull("Window receives an authoritative response", latest);
		return latest;
	}

	private void resources(int wood, int money) {
		assertTrue(PlayerTestHelper.equipWithStackableItem(player, "polano", wood));
		assertTrue(PlayerTestHelper.equipWithMoney(player, money));
	}

	@Test public void opensWithRealSpritesAndBatchCosts() throws Exception {
		setUpCharcoal();
		resources(50, 100);
		RPEvent data = send("open", 10, null);
		assertEquals("open", data.get("phase"));
		assertEquals("węgiel drzewny", data.get("name"));
		assertFalse(data.get("subclass").isEmpty());
		assertEquals(300, data.getInt("duration"));
		assertEquals("20", data.getList("material_values").get(0));
		assertEquals("50", data.getList("material_values").get(1));
		assertEquals("idle", data.get("order_state"));
		assertEquals(worksite.getID().getObjectID(), data.getInt("npc_id"));
	}

	@Test public void productionEventSerializesWithThePlayerAndRemainsPrivate() throws Exception {
		setUpCharcoal();
		resources(20, 50);
		RPEvent opened = send("open", 10, null);
		player.put("economy_correction_1432", "schema-test", "1");
		for (DetailLevel level : new DetailLevel[] {DetailLevel.FULL, DetailLevel.PRIVATE, DetailLevel.NORMAL}) {
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			player.writeObject(new OutputSerializer(bytes), level);
			RPObject restored = new RPObject();
			restored.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
			RPEvent production = null;
			for (RPEvent event : restored.events()) if ("production_event".equals(event.getName())) production = event;
			if (level == DetailLevel.NORMAL) {
				assertNull("Other players must not receive the owner's production data", production);
			} else {
				assertNotNull("Production can be sent and saved with the actual player schema", production);
				assertEquals(opened.get("window_id"), production.get("window_id"));
				assertEquals(opened.getList("material_values"), production.getList("material_values"));
				if (level == DetailLevel.FULL) {
					assertEquals("1", restored.get("economy_correction_1432", "schema-test"));
				}
			}
		}
		RPClass schema = RPClass.getRPClass("player");
		assertEquals("The new event must follow the last existing definition",
				schema.getCode(DefinitionClass.ATTRIBUTE, "economy_correction_1432") + 1,
				schema.getCode(DefinitionClass.RPEVENT, "production_event"));
	}

	@Test public void usingTheMoundOpensTheWindowOnlyWhenStandingNextToIt() throws Exception {
		setUpCharcoal();
		assertTrue(worksite.onUsed(player));
		assertEquals("open", send("open", 1, null).get("phase"));
		player.setPosition(10, 10);
		assertFalse(worksite.onUsed(player));
	}

	@Test public void startsOnlyOnceAndRechecksResources() throws Exception {
		setUpCharcoal();
		resources(60, 150);
		RPEvent data = send("open", 10, null);
		send("start", 10, data);
		String order = player.getQuest(SLOT);
		send("start", 10, data);
		assertEquals(order, player.getQuest(SLOT));
		assertEquals(40, player.getNumberOfEquipped("polano"));
		assertEquals(100, player.getNumberOfEquipped("money"));
	}

	@Test public void missingResourcesAndInvalidAmountsDoNotChargeAnything() throws Exception {
		setUpCharcoal();
		resources(20, 49);
		RPEvent data = send("open", 10, null);
		send("start", 10, data);
		send("start", 0, data);
		send("start", 1001, data);
		assertFalse(player.hasQuest(SLOT));
		assertEquals(20, player.getNumberOfEquipped("polano"));
		assertEquals(49, player.getNumberOfEquipped("money"));
	}

	@Test public void reopeningRestoresOldOrderAndCollectsOnlyOnce() throws Exception {
		setUpCharcoal();
		player.setQuest(SLOT, "10;węgiel drzewny;" + (System.currentTimeMillis() - 301000));
		RPEvent data = send("open", 1, null);
		assertEquals("ready", data.get("order_state"));
		assertEquals(10, data.getInt("order_amount"));
		send("collect", 1, data);
		send("collect", 1, data);
		assertEquals("done", player.getQuest(SLOT));
		assertEquals(10, player.getNumberOfEquipped("węgiel drzewny"));
	}

	@Test public void cannotCollectEarlyOrCreateAnOrderRemotely() throws Exception {
		setUpCharcoal();
		resources(20, 50);
		RPEvent data = send("open", 10, null);
		send("start", 10, data);
		send("collect", 10, data);
		assertEquals(0, player.getNumberOfEquipped("węgiel drzewny"));
		player.setQuest(SLOT, "done");
		player.setPosition(10, 10);
		RPEvent rejected = send("start", 10, data);
		assertEquals("too_far", rejected.get("status"));
		assertEquals("done", player.getQuest(SLOT));
	}

	@Test public void aStaleConversationConfirmationCannotReplaceWindowOrder() throws Exception {
		setUpCharcoal();
		resources(40, 100);
		npc.getEngine().step(player, "hi");
		npc.getEngine().step(player, "wypal 5 węgla drzewnego");
		RPEvent data = send("open", 10, null);
		send("start", 10, data);
		String order = player.getQuest(SLOT);
		npc.getEngine().step(player, "tak");
		assertEquals(order, player.getQuest(SLOT));
		assertEquals(20, player.getNumberOfEquipped("polano"));
	}

	private int request;

	private void setUpGeneral() {
		StendhalRPZone zone = new StendhalRPZone("general_production_" + ++sequence, 32, 32);
		MockStendlRPWorld.get().addRPZone(zone);
		npc = new SpeakerNPC("Window producer " + sequence); npc.setPosition(5, 5); zone.add(npc);
		player = PlayerTestHelper.createPlayer("window customer " + sequence); player.setPosition(5, 6); zone.add(player);
	}

	private ProducerBehaviour single(String slot, String name, int batch, int limit, int wait, String quest) {
		Map<String, Integer> resources = new HashMap<>(); resources.put("polano", 2);
		ProducerBehaviour behaviour = new ProducerBehaviour(slot, Arrays.asList("make"), name, batch, resources, 30);
		behaviour.setUnitsPerTime(limit); behaviour.setWaitingTime(wait);
		new ProducerAdder().addProducer(npc, behaviour, quest, null); return behaviour;
	}

	private RPEvent send(String command, int amount, String recipe, RPEvent previous) {
		ProductionRecipe.ensureWorksite(npc);
		ProductionWorksite worksite = null;
		for (Object object : npc.getZone()) if (object instanceof ProductionWorksite && ((ProductionWorksite) object).getProducer() == npc) worksite = (ProductionWorksite) object;
		assertNotNull("Producer has a separate clickable worksite", worksite);
		player.setPosition(worksite.getX(), worksite.getY() + 1);
		RPAction action = new RPAction(); action.put("npc_id", worksite.getID().getObjectID()); action.put("command", command);
		action.put("amount", amount); action.put("request_id", "request-" + ++request);
		if (recipe != null) action.put("recipe", recipe);
		if (previous != null) action.put("window_id", previous.get("window_id"));
		new ProductionAction().onAction(player, action);
		RPEvent latest = null;
		for (RPEvent event : player.events()) if ("production_event".equals(event.getName())) latest = event;
		assertNotNull("Producer worksite opens a production window", latest); return latest;
	}

	@Test public void npcListsMultipleRecipesAndKeepsEachOrdersExistingSlot() {
		setUpGeneral();
		single("window_iron", "sztabka żelaza", 1, 1000, 0, null);
		single("window_gold", "sztabka złota", 1, 1000, 0, null);
		PlayerTestHelper.equipWithStackableItem(player, "polano", 20);
		RPEvent opened = send("open", 1, null, null);
		assertEquals(2, opened.getList("recipe_ids").size());
		int index = opened.getList("recipe_names").indexOf("sztabka złota");
		String gold = opened.getList("recipe_ids").get(index);
		RPEvent preview = send("refresh", 3, gold, opened);
		assertEquals("sztabka złota", preview.get("name"));
		send("start", 3, gold, opened);
		assertTrue(player.getQuest("window_gold").startsWith("3;sztabka złota;"));
		assertFalse(player.hasQuest("window_iron"));
		assertEquals(14, player.getNumberOfEquipped("polano"));
	}

	@Test public void batchesChargeResourcesPerBatchAndRejectFractions() {
		setUpGeneral();
		single("window_arrows", "strzała", 5, 0, 0, null);
		PlayerTestHelper.equipWithStackableItem(player, "polano", 10);
		RPEvent opened = send("open", 1, null, null);
		assertEquals(5, opened.getInt("amount_step"));
		assertEquals(5, opened.getInt("amount"));
		assertEquals(30, opened.getInt("duration"));
		assertEquals("2", opened.getList("material_values").get(0));
		send("start", 6, null, opened);
		assertFalse(player.hasQuest("window_arrows"));
		send("start", 10, null, opened);
		assertEquals(6, player.getNumberOfEquipped("polano"));
	}

	@Test public void questRequirementAndCooldownCannotBeBypassedByTheWindow() {
		setUpGeneral();
		single("window_daily", "zwój kalavan", 1, 7, 24, "window_unlock");
		PlayerTestHelper.equipWithStackableItem(player, "polano", 10);
		RPEvent opened = send("open", 1, null, null);
		assertEquals(0, opened.getInt("can_start"));
		send("start", 1, null, opened); assertFalse(player.hasQuest("window_daily"));
		player.setQuest("window_unlock", "done");
		player.setQuest("window_daily", "done;1;" + System.currentTimeMillis());
		RPEvent preview = send("refresh", 1, null, opened);
		assertEquals(0, preview.getInt("can_start"));
		send("start", 1, null, opened);
		assertTrue(player.getQuest("window_daily").startsWith("done;"));
		assertEquals(10, player.getNumberOfEquipped("polano"));
	}

	@Test public void staleDialogueConfirmationAndForgedRecipeCannotReplaceAWindowOrder() {
		setUpGeneral();
		single("window_guarded", "sztabka żelaza", 1, 1000, 0, null);
		PlayerTestHelper.equipWithStackableItem(player, "polano", 20);
		npc.getEngine().step(player, "hi"); npc.getEngine().step(player, "make 2 sztabka żelaza");
		RPEvent opened = send("open", 1, null, null);
		send("start", 3, "other_npc|sztabka złota", opened);
		assertFalse(player.hasQuest("window_guarded"));
		send("start", 3, null, opened); String order = player.getQuest("window_guarded");
		npc.getEngine().step(player, "yes");
		assertEquals(order, player.getQuest("window_guarded"));
		assertEquals(14, player.getNumberOfEquipped("polano"));
	}

	@Test public void worksiteAppearsAfterNpcPlacementAndIsRemovedWithItsOwner() {
		setUpGeneral();
		SpeakerNPC early = new SpeakerNPC("Early producer " + sequence) {
			@Override protected void createDialog() {
				Map<String, Integer> costs = new HashMap<>(); costs.put("polano", 1);
				new ProducerAdder().addProducer(this, new ProducerBehaviour("early_order", Arrays.asList("make"), "chleb", costs, 30), null);
			}
		};
		early.setPosition(15, 15); StendhalRPZone zone = npc.getZone(); zone.add(early);
		ProductionRecipe.ensureWorksite(early); ProductionRecipe.ensureWorksite(early);
		int count = 0; ProductionWorksite found = null;
		for (Object object : zone) if (object instanceof ProductionWorksite && ((ProductionWorksite) object).getProducer() == early) { count++; found = (ProductionWorksite) object; }
		assertEquals(1, count); assertEquals(2, (int) found.getWidth()); assertEquals(1, (int) found.getHeight());
		assertEquals("production_table_cooking", found.get("name"));
		zone.remove(early); assertFalse(zone.has(found.getID()));
	}

	@Test public void zoneUnloadCleansUpWorksitesWithoutInvalidatingItsEntityIteration() {
		setUpGeneral();
		single("window_unload", "sztabka żelaza", 1, 1000, 0, null);
		ProductionRecipe.ensureWorksite(npc);
		npc.getZone().onRemoved();
		// onRemoved iterates active entities, whose owned worksites may be removed.
	}

	@Test public void elwirkasTableCanBeReachedFromTheActualCustomerEntrance() throws Exception {
		setUpGeneral();
		StendhalRPZone zone = new StendhalRPZone("customer_access_" + sequence, 32, 32);
		StendhalMapStructure map = TMXLoader.load("data/maps/interiors/zakopane/blacksmith.tmx");
		zone.addCollisionLayer(zone.getName() + ".collision", map.getLayer("collision"));
		MockStendlRPWorld.get().addRPZone(zone);
		Portal entrance = new Portal(); entrance.setPosition(15, 14); zone.add(entrance);
		NPCList.get().remove("Elwirka");
		new DwojakiElwirkaNPC().configureZone(zone, null);
		SpeakerNPC elwirka = NPCList.get().get("Elwirka");
		try {
			Map<String, Integer> costs = new HashMap<>(); costs.put("ziemniaki", 3);
			new ProducerAdder().addProducer(elwirka, new ProducerBehaviour("customer_dwojaki", Arrays.asList("ugotuj"), "dwojaki", costs, 300), null);
			ProductionRecipe.ensureWorksite(elwirka);
			ProductionWorksite table = null;
			for (Object object : zone) if (object instanceof ProductionWorksite && ((ProductionWorksite) object).getProducer() == elwirka) table = (ProductionWorksite) object;
			assertNotNull(table);
			ArrayDeque<Point> pending = new ArrayDeque<>(); HashSet<Point> seen = new HashSet<>();
			pending.add(new Point(15, 14)); Point approach = null;
			while (!pending.isEmpty()) {
				Point p = pending.remove();
				if (p.x < 0 || p.y < 0 || p.x >= zone.getWidth() || p.y >= zone.getHeight()
						|| zone.collides(p.x, p.y) || table.getArea().intersects(p.x, p.y, 1, 1) || !seen.add(p)) continue;
				if (new Rectangle2D.Double(p.x - .25, p.y - .25, 1.5, 1.5).intersects(table.getArea())) { approach = p; break; }
				pending.add(new Point(p.x - 1, p.y)); pending.add(new Point(p.x + 1, p.y));
				pending.add(new Point(p.x, p.y - 1)); pending.add(new Point(p.x, p.y + 1));
			}
			assertNotNull("Customers entering at (15,14) must be able to approach Elwirka's table at " + table.getX() + "," + table.getY(), approach);
			player.getZone().remove(player); player.setPosition(approach.x, approach.y); zone.add(player);
			assertTrue("Using the table from the accessible customer floor opens production", table.onUsed(player));
		} finally { NPCList.get().remove("Elwirka"); }
	}

	@Test public void multiProducerRestoresAndCollectsTheActualOrderedProductAfterSelectionChanges() {
		setUpGeneral();
		HashMap<String, Map<String, Integer>> costs = new HashMap<>();
		HashMap<String, Integer> times = new HashMap<>(); HashMap<String, Boolean> bound = new HashMap<>();
		for (String name : Arrays.asList("sztabka żelaza", "sztabka złota")) {
			Map<String, Integer> resources = new HashMap<>(); resources.put("polano", 1);
			costs.put(name, resources); times.put(name, 30); bound.put(name, false);
		}
		new MultiProducerAdder().addMultiProducer(npc, new MultiProducerBehaviour("window_multi", Arrays.asList("make"),
				new HashSet<>(costs.keySet()), costs, times, bound), null);
		player.setQuest("window_multi", "4;sztabka złota;" + (System.currentTimeMillis() - 121000));
		RPEvent opened = send("open", 1, null, null);
		assertEquals("sztabka złota", opened.get("order_name"));
		assertEquals("ready", opened.get("order_state"));
		String iron = opened.getList("recipe_ids").get(opened.getList("recipe_names").indexOf("sztabka żelaza"));
		RPEvent preview = send("refresh", 1, iron, opened);
		assertEquals("sztabka złota", preview.get("order_name"));
		send("collect", 1, iron, opened);
		assertEquals(4, player.getNumberOfEquipped("sztabka złota"));
		assertEquals(0, player.getNumberOfEquipped("sztabka żelaza"));
		assertEquals("done", player.getQuest("window_multi"));
	}

	@Test public void jadzkasHerbalTableStaysByTheScreenAndLeavesTheWardPassable() throws Exception {
		setUpGeneral();
		StendhalRPZone zone = new StendhalRPZone("int_zakopane_hospital", 40, 19);
		StendhalMapStructure map = TMXLoader.load("data/maps/interiors/zakopane/hospital.tmx");
		zone.addCollisionLayer(zone.getName() + ".collision", map.getLayer("collision"));
		MockStendlRPWorld.get().addRPZone(zone);
		Portal entrance = new Portal(); entrance.setPosition(6, 18); zone.add(entrance);
		NPCList.get().remove("Gaździna Jadźka");
		new GazdzinaJadzkaNPC().configureZone(zone, null);
		SpeakerNPC jadzka = NPCList.get().get("Gaździna Jadźka");
		try {
			ProductionRecipe.ensureWorksite(jadzka);
			ProductionWorksite table = null;
			for (Object object : zone) if (object instanceof ProductionWorksite) table = (ProductionWorksite) object;
			assertNotNull(table);
			assertEquals("production_table_herbal_hospital", table.get("name"));
			assertEquals(17, table.getX());
			assertEquals(8, table.getY());
			assertEquals(2, (int) table.getWidth());
			assertFalse(table.getArea().intersects(20, 10, 15, 1));
			player.getZone().remove(player); player.setPosition(17, 9); zone.add(player);
			assertTrue(table.onUsed(player));
		} finally { NPCList.get().remove("Gaździna Jadźka"); }
	}
}
