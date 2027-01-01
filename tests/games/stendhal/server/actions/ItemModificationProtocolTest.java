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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.Actions;
import games.stendhal.common.constants.Events;
import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rule.item.upgrade.ItemUpgradePreview;
import games.stendhal.server.core.rule.item.upgrade.ItemUpgradeResult;
import games.stendhal.server.core.rule.item.upgrade.ItemUpgradeService;
import games.stendhal.server.core.rule.rarity.ItemAffixDefinition;
import games.stendhal.server.core.rule.rarity.ItemAffixRegistry;
import games.stendhal.server.core.rule.rarity.ItemAffixRerollService;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import games.stendhal.server.core.rule.rarity.LegendaryItemAffixRegistry;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.item.Weapon;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.behaviour.adder.ItemUpgradeAdder;
import games.stendhal.server.entity.npc.behaviour.adder.ItemUpgradeAdder.ItemUpgradeNPC;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.events.AffixRerollEvent;
import games.stendhal.server.events.ItemUpgradeEvent;
import games.stendhal.server.events.ItemUpgradeEventCompatibility;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.tarnow.city.RuneMasterNPC;
import games.stendhal.server.maps.tarnow.enchanter.EnchanterNPC;
import marauroa.common.game.DetailLevel;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPClass;
import marauroa.common.game.RPEvent;
import marauroa.common.game.RPObject;
import marauroa.common.net.InputSerializer;
import marauroa.common.net.OutputSerializer;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;
import utilities.RPClass.ItemTestHelper;

public class ItemModificationProtocolTest {
	@BeforeClass
	public static void setUpClasses() {
		MockStendlRPWorld.get();
		MockStendhalRPRuleProcessor.get();
		ItemTestHelper.generateRPClasses();
		if (!RPClass.hasRPClass(Events.ITEM_UPGRADE)) {
			ItemUpgradeEvent.generateRPClass();
		}
		ItemUpgradeEventCompatibility.generateRPClasses();
	}

	@Test
	public void contextMenuActionStartsConversationAndOpensWindow() {
		final StendhalRPZone zone = new StendhalRPZone(
				"item_upgrade_protocol_context");
		final Player player = PlayerTestHelper.createPlayer("protocol_context");
		player.setPosition(5, 5);
		zone.add(player);
		final Item item = item("context item", 10);
		player.equipToInventoryOnly(item);
		final ItemUpgradeService service = ItemUpgradeService.getInstance();
		PlayerTestHelper.equipWithMoney(player,
				service.calculateUpgradeFee(player, item));
		for (final Map.Entry<String, Integer> material
				: service.getMaterialRequirements(1).entrySet()) {
			PlayerTestHelper.equipWithStackableItem(player, material.getKey(),
					material.getValue());
		}

		final ItemUpgradeNPC npc = new ItemUpgradeNPC("context smith");
		npc.setPosition(5, 8);
		npc.addGreeting();
		new ItemUpgradeAdder().add(npc);
		zone.add(npc);

		final RPAction action = new RPAction();
		action.put(Actions.TYPE, Actions.ITEM_UPGRADE);
		action.put(ItemUpgradeAction.COMMAND, ItemUpgradeAction.OPEN);
		action.put(ItemUpgradeAction.NPC_ID, npc.getID().getObjectID());
		new ItemUpgradeAction().onAction(player, action);

		assertFalse(player.nextTo(npc));
		assertSame(player, npc.getAttending());
		assertTrue(npc.has("job_item_upgrader"));
		final RPEvent openEvent = findUpgradeEvent(player);
		assertEquals("open", openEvent.get("phase"));
		assertEquals("SELECT_ITEM", openEvent.get("status"));
		assertFalse(openEvent.has("selected_path"));

		npc.endConversation();
		assertNull(npc.getAttending());
		player.clearEvents();
		action.put(ItemUpgradeAction.COMMAND, ItemUpgradeAction.PREVIEW);
		action.put(ItemUpgradeAction.TARGET_PATH,
				ItemUpgradeEvent.decodePath(ItemUpgradeEvent.encodePath(item)));
		new ItemUpgradeAction().onAction(player, action);
		final RPEvent previewEvent = findUpgradeEvent(player);
		assertEquals(ItemUpgradeEvent.PHASE_PREVIEW, previewEvent.get("phase"));
		assertEquals(ItemUpgradeEvent.encodePath(item),
				previewEvent.get("selected_path"));
		assertEquals(1, previewEvent.getInt("can_upgrade"));

		player.clearEvents();
		action.put(ItemUpgradeAction.COMMAND, ItemUpgradeAction.UPGRADE);
		action.put(ItemUpgradeAction.REQUEST_TOKEN,
				previewEvent.get("request_token"));
		new ItemUpgradeAction().onAction(player, action);
		final RPEvent resultEvent = findUpgradeEvent(player);
		assertEquals(ItemUpgradeEvent.PHASE_RESULT, resultEvent.get("phase"));
		assertEquals(ItemUpgradeResult.Status.SUCCESS.name(),
				resultEvent.get("status"));
		assertEquals(1, item.getUpgradeLevel());
	}

	@Test
	public void rejectedDistantContextOpenDoesNotCreateAnEmptyWindow() {
		final StendhalRPZone zone = new StendhalRPZone(
				"item_upgrade_protocol_distant_context");
		final Player player = PlayerTestHelper.createPlayer("protocol_distant");
		player.setPosition(2, 2);
		zone.add(player);
		final ItemUpgradeNPC npc = new ItemUpgradeNPC("distant smith");
		npc.setPosition(2, 10);
		npc.addGreeting();
		new ItemUpgradeAdder().add(npc);
		zone.add(npc);

		final RPAction action = new RPAction();
		action.put(Actions.TYPE, Actions.ITEM_UPGRADE);
		action.put(ItemUpgradeAction.COMMAND, ItemUpgradeAction.OPEN);
		action.put(ItemUpgradeAction.NPC_ID, npc.getID().getObjectID());
		new ItemUpgradeAction().onAction(player, action);

		assertNull(npc.getAttending());
		for (final RPEvent event : player.events()) {
			assertNotEquals(Events.ITEM_UPGRADE, event.getName());
		}
	}

	@Test
	public void refreshWithoutSelectionUpdatesExactCandidatePaths() {
		final StendhalRPZone zone = new StendhalRPZone(
				"item_upgrade_protocol_refresh");
		final Player player = PlayerTestHelper.createPlayer("protocol_refresh");
		player.setPosition(5, 5);
		zone.add(player);
		final Item item = item("new candidate", 12);
		player.equipToInventoryOnly(item);
		final ItemUpgradeNPC npc = new ItemUpgradeNPC("refresh smith");
		npc.setPosition(5, 8);
		new ItemUpgradeAdder().add(npc);
		zone.add(npc);

		final RPAction action = new RPAction();
		action.put(Actions.TYPE, Actions.ITEM_UPGRADE);
		action.put(ItemUpgradeAction.COMMAND, ItemUpgradeAction.REFRESH);
		action.put(ItemUpgradeAction.NPC_ID, npc.getID().getObjectID());
		new ItemUpgradeAction().onAction(player, action);

		final RPEvent event = findUpgradeEvent(player);
		assertEquals(ItemUpgradeEvent.PHASE_REFRESH, event.get("phase"));
		assertEquals(ItemUpgradeResult.Status.SELECT_ITEM.name(),
				event.get("status"));
		assertFalse(event.has("selected_path"));
		assertEquals(Arrays.asList(ItemUpgradeEvent.encodePath(item)),
				event.getList("candidate_paths"));
		assertNull(npc.getAttending());
	}

	@Test
	public void clearAndCloseCommandsInvalidatePreviewWithoutUiResponse() {
		final Player player = PlayerTestHelper.createPlayer("protocol_lifecycle");
		final Item item = item("lifecycle item", 14);
		player.equipToInventoryOnly(item);
		final ItemUpgradeService service = ItemUpgradeService.getInstance();
		provideRequirements(player, item, service);

		for (final String command : Arrays.asList(ItemUpgradeAction.CLEAR,
				ItemUpgradeAction.CLOSE)) {
			final ItemUpgradePreview preview = service.createPreview(player, item);
			player.clearEvents();
			final RPAction action = new RPAction();
			action.put(Actions.TYPE, Actions.ITEM_UPGRADE);
			action.put(ItemUpgradeAction.COMMAND, command);
			new ItemUpgradeAction().onAction(player, action);

			assertFalse(player.events().iterator().hasNext());
			assertSame(ItemUpgradeResult.Status.STALE_PREVIEW,
					service.performUpgrade(player, item,
							preview.getRequestToken()).getStatus());
		}
		assertEquals(0, item.getUpgradeLevel());
	}

	@Test
	public void clientRequestDoesNotUseTheServerEventRpClass()
			throws IOException {
		assertNotEquals(Actions.ITEM_UPGRADE, Events.ITEM_UPGRADE);
		assertNotEquals(Actions.ITEM_UPGRADE,
				ItemUpgradeEventCompatibility.LEGACY_EVENT);
		assertFalse(RPClass.hasRPClass(Actions.ITEM_UPGRADE));

		final RPAction action = new RPAction();
		action.put(Actions.TYPE, Actions.ITEM_UPGRADE);
		action.put(ItemUpgradeAction.COMMAND, ItemUpgradeAction.PREVIEW);
		action.put(ItemUpgradeAction.NPC_ID, 77);
		action.put(ItemUpgradeAction.TARGET_PATH,
				Arrays.asList("1", "bag", "2"));

		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		action.writeObject(new OutputSerializer(bytes));
		assertFalse(bytes.size() == 0);
	}

	@Test
	public void previewSerializesExactPathsAndParallelServerValues() {
		final Player player = PlayerTestHelper.createPlayer("protocol_preview");
		new StendhalRPZone("item_upgrade_protocol_preview").add(player);
		final Item first = item("identyczny miecz", 10);
		final Item second = item("identyczny miecz", 30);
		player.equipToInventoryOnly(first);
		player.equipToInventoryOnly(second);
		final ItemUpgradeService service = new ItemUpgradeService(new Random(1));
		final ItemUpgradePreview preview = service.createPreview(player, second);

		final ItemUpgradeEvent event = new ItemUpgradeEvent(77,
				Arrays.asList(first, second), preview, null);
		assertEquals("preview", event.get("phase"));
		assertEquals(77, event.getInt("npc_id"));
		assertEquals(2, event.getList("candidate_paths").size());
		assertNotEquals(event.getList("candidate_paths").get(0),
				event.getList("candidate_paths").get(1));
		assertEquals(ItemUpgradeEvent.encodePath(second), event.get("selected_path"));
		assertEquals(event.getList("stat_names").size(),
				event.getList("current_stat_values").size());
		assertEquals(event.getList("stat_names").size(),
				event.getList("upgraded_stat_values").size());
		assertEquals(event.getList("material_names").size(),
				event.getList("material_classes").size());
		assertEquals(event.getList("material_names").size(),
				event.getList("material_subclasses").size());
		assertEquals("resource", event.getList("material_classes").get(0));
		assertEquals("wood", event.getList("material_subclasses").get(0));
	}

	@Test
	public void invalidAndMovedPathsCannotResolveAStaleItem() {
		final Player player = PlayerTestHelper.createPlayer("protocol_moved");
		new StendhalRPZone("item_upgrade_protocol_moved").add(player);
		final Item item = item("moved item", 10);
		player.equipToInventoryOnly(item);
		final String oldPath = ItemUpgradeEvent.encodePath(item);
		final RPAction action = action(oldPath);
		assertSame(item, ItemUpgradeAction.resolveOwnedItem(player, action));

		item.getContainerSlot().remove(item.getID());
		player.equip("lhand", item);
		assertNull(ItemUpgradeAction.resolveOwnedItem(player, action));
		action.put(ItemUpgradeAction.TARGET_PATH,
				ItemUpgradeEvent.decodePath(ItemUpgradeEvent.encodePath(item)));
		assertSame(item, ItemUpgradeAction.resolveOwnedItem(player, action));

		final RPAction invalid = new RPAction();
		invalid.put(ItemUpgradeAction.TARGET_PATH, Arrays.asList("not-an-id"));
		assertNull(ItemUpgradeAction.resolveOwnedItem(player, invalid));
	}

	@Test
	public void resultAndMaxLevelRefreshAreReportedByServer() {
		final Player player = PlayerTestHelper.createPlayer("protocol_max");
		new StendhalRPZone("item_upgrade_protocol_max").add(player);
		final Item item = item("max refresh", 10);
		item.setUpgradeLevel(2);
		player.equipToInventoryOnly(item);
		final ItemUpgradeService service = new ItemUpgradeService(new Random(1));
		final ItemUpgradePreview preview = service.createPreview(player, item);
		assertSame(ItemUpgradeResult.Status.MAX_LEVEL,
				preview.getBlockingStatus());

		final ItemUpgradeResult result = service.resultForStatus(
				ItemUpgradeResult.Status.MAX_LEVEL);
		final ItemUpgradeEvent event = new ItemUpgradeEvent(8,
				Arrays.asList(item), preview, result);
		assertEquals("result", event.get("phase"));
		assertEquals("MAX_LEVEL", event.get("status"));
		assertEquals(0, event.getInt("can_upgrade"));
	}

	@Test
	public void invalidRequestResultContainsNoClientGameplayValues() {
		final ItemUpgradeService service = new ItemUpgradeService(new Random(1));
		final ItemUpgradeEvent event = new ItemUpgradeEvent(0,
				Arrays.<Item>asList(), null, service.resultForStatus(
						ItemUpgradeResult.Status.INVALID_REQUEST));
		assertEquals("INVALID_REQUEST", event.get("status"));
		assertEquals("result", event.get("phase"));
		assertFalse(event.has("candidate_paths"));
	}

	private static RPAction action(final String path) {
		final RPAction action = new RPAction();
		action.put(ItemUpgradeAction.TARGET_PATH,
				ItemUpgradeEvent.decodePath(path));
		return action;
	}

	private static RPEvent findUpgradeEvent(final Player player) {
		for (final RPEvent event : player.events()) {
			if (Events.ITEM_UPGRADE.equals(event.getName())) {
				return event;
			}
		}
		throw new AssertionError("Missing item-upgrade event");
	}

	private static Weapon item(final String name, final int attack) {
		final Map<String, String> attributes = new LinkedHashMap<String, String>();
		attributes.put("atk", Integer.toString(attack));
		attributes.put("rate", "5");
		attributes.put("damage_min", Integer.toString(attack - 2));
		attributes.put("damage_max", Integer.toString(attack + 2));
		attributes.put(Item.MAX_UPGRADE_LEVEL_ATTRIBUTE, "2");
		final Weapon item = new Weapon(name, "sword", "test", attributes);
		item.setEquipableSlots(Arrays.asList("bag", "lhand"));
		return item;
	}

	private static void provideRequirements(final Player player,
			final Item item, final ItemUpgradeService service) {
		PlayerTestHelper.equipWithMoney(player,
				service.calculateUpgradeFee(player, item));
		for (final Map.Entry<String, Integer> material
				: service.getMaterialRequirements(1).entrySet()) {
			PlayerTestHelper.equipWithStackableItem(player, material.getKey(),
					material.getValue());
		}
	}

	private Player player;
	private SpeakerNPC npc;
	private Item item;
	private final AffixRerollAction action = new AffixRerollAction();
	private int request;

	@BeforeClass public static void initialize() throws Exception {
		QuestHelper.setUpBeforeClass();
		if (!RPClass.hasRPClass(Events.AFFIX_REROLL)) games.stendhal.server.events.AffixRerollEvent.generateRPClass();
	}

	private void setUpReroll() {
		SingletonRepository.getNPCList().remove(EnchanterNPC.NAME);
		final StendhalRPZone zone = new StendhalRPZone("reroll_action_test", 128, 128);
		MockStendlRPWorld.get().addRPZone(zone);
		new EnchanterNPC().configureZone(zone, Collections.emptyMap());
		npc = SingletonRepository.getNPCList().get(EnchanterNPC.NAME);
		player = PlayerTestHelper.createPlayer("przemir_customer"); player.setLanguage("pl");
		player.setPosition(8, 7); zone.add(player);
		item = SingletonRepository.getEntityManager().getItem("ciupaga"); item.setRarity(ItemRarity.RARE);
		final ItemAffixDefinition affix = ItemAffixRegistry.getInstance().get("accuracy_bonus");
		assertTrue(affix.apply(item, new Random(4))); ItemAffixState.record(item, affix);
		assertTrue(player.equipToInventoryOnly(item));
		final StackableItem stone = (StackableItem) SingletonRepository.getEntityManager().getItem("kamień przemiany");
		stone.setQuantity(2); assertTrue(player.equipToInventoryOnly(stone));
	}

	@After public void cleanup() {
		if (npc == null) {
			return;
		}
		SingletonRepository.getNPCList().remove(EnchanterNPC.NAME);
		SingletonRepository.getNPCList().remove("Zoryk Runiczny");
	}

	private RPEvent latest() {
		RPEvent result = null;
		for (final RPEvent event : player.events()) if (Events.AFFIX_REROLL.equals(event.getName())) result = event;
		assertNotNull("Przemir must send a calendar-independent service event", result);
		return result;
	}

	private RPAction command(final RPEvent window, final String operation) {
		final RPAction result = new RPAction();
		result.put("window_id", window.get("window_id")); result.put("npc_id", window.getInt("npc_id"));
		result.put("request_id", "test:" + ++request); result.put("command", operation);
		result.put("target_path", ItemUpgradeEvent.decodePath(ItemUpgradeEvent.encodePath(item)));
		return result;
	}

	private RPEvent quote() {
		AffixRerollAction.open(player, npc);
		final RPAction select = command(latest(), "select"); select.put("affix_id", "accuracy_bonus");
		action.onAction(player, select); assertEquals("READY", latest().get("status"));
		return latest();
	}

	@Test public void openingIncludesPrivateAffixPreviewsForImmediateClientSelection() {
		setUpReroll();
		AffixRerollAction.open(player, npc);
		final RPEvent event = latest();
		assertTrue(event.has("preview_paths"));
		final int index = event.getList("preview_paths").indexOf(ItemUpgradeEvent.encodePath(item));
		assertTrue(index >= 0);
		assertEquals("accuracy_bonus", event.getList("preview_affix_ids").get(index));
		assertTrue(event.getList("preview_affix_labels").get(index).contains("Celność:"));
		assertEquals(event.getList("candidate_paths").size(), event.getList("candidate_locked_affixes").size());
	}

	@Test public void afterUnlockingTheServerPublishesTheMaterialPriceAndItsActualAvailability() {
		setUpReroll();
		final RPEvent preview = quote();
		final RPAction roll = command(preview, "roll");
		roll.put("affix_id", "accuracy_bonus"); roll.put("request_token", preview.get("request_token"));
		action.onAction(player, roll);
		assertEquals("stones", latest().get("payment_mode"));
		assertEquals(Collections.singletonList("kamień przemiany"), latest().getList("cost_names"));
		final RPAction keep = command(latest(), "keep"); keep.put("offer_token", latest().get("offer_token"));
		action.onAction(player, keep);
		AffixRerollAction.open(player, npc);
		final RPAction select = command(latest(), "select"); select.put("affix_id", "accuracy_bonus");
		action.onAction(player, select);
		final RPEvent next = latest();
		assertEquals("MISSING_MATERIALS", next.get("status"));
		assertEquals("materials", next.get("payment_mode"));
		assertEquals(0, next.getInt("stone_cost"));
		assertEquals(0, next.getInt("can_roll"));
		assertEquals(java.util.Arrays.asList("sztabka srebra", "sztabka złota", "kieł tygrysi", "pazury tygrysie", "skóra tygrysa", "monety"), next.getList("cost_names"));
		assertEquals(java.util.Arrays.asList("64", "32", "24", "24", "16", "80000"), next.getList("cost_amounts"));
		assertEquals(6, next.getList("cost_owned").size());
	}

	@Test public void refreshKeepsTheSelectedItemAndAffixAfterAnInventoryMove() {
		setUpReroll();
		final RPEvent selected = quote();
		final RPAction refresh = command(selected, "refresh");
		refresh.put("affix_id", "accuracy_bonus");
		player.getSlot("bag").remove(item.getID());
		player.getSlot("rhand").add(item);
		action.onAction(player, refresh);
		assertEquals("READY", latest().get("status"));
		assertEquals(ItemUpgradeEvent.encodePath(item), latest().get("selected_path"));
		assertEquals("accuracy_bonus", latest().get("selected_affix"));
		assertFalse(latest().get("request_token").isEmpty());
	}

	@Test public void percentageLabelsDoNotExposeFloatingPointTails() {
		setUpReroll();
		assertEquals("Odporność na zatrucie: +7%", AffixRerollEvent.label(player, "resist_poisoned", "0.07000000000000001"));
		assertTrue(AffixRerollEvent.label(player, "critical_damage_bonus", "0.10000000000000002").endsWith("+10%"));
		assertTrue(AffixRerollEvent.label(player, "resist_poisoned", "0.075").endsWith("+7.5%"));
		assertTrue(AffixRerollEvent.label(player, "accuracy_bonus", "7.5").endsWith("+7.5%"));
		assertFalse(AffixRerollEvent.label(player, "flat_attack_bonus", "3").contains("%"));
	}

	@Test public void refreshDropsTheSelectionWhenTheItemIsNoLongerCarried() {
		setUpReroll();
		final RPAction refresh = command(quote(), "refresh");
		player.getSlot("bag").remove(item.getID());
		action.onAction(player, refresh);
		assertEquals("SELECT_ITEM", latest().get("status"));
		assertEquals("", latest().get("selected_path"));
		assertEquals("", latest().get("request_token"));
	}

	@Test public void refreshAfterAPaidRollResumesTheSameOfferWithoutChargingAgain() {
		setUpReroll();
		final RPEvent selected = quote();
		final RPAction roll = command(selected, "roll");
		roll.put("affix_id", "accuracy_bonus");
		roll.put("request_token", selected.get("request_token"));
		action.onAction(player, roll);
		assertEquals("OFFER", latest().get("status"));
		final String offer = latest().get("offer_token");
		final int remaining = latest().getInt("stone_count");
		action.onAction(player, command(latest(), "refresh"));
		assertEquals("OFFER", latest().get("status"));
		assertEquals(offer, latest().get("offer_token"));
		assertEquals(remaining, latest().getInt("stone_count"));
	}

	@Test public void glyphMasterCannotOpenTheAffixService() {
		setUpReroll();
		final StendhalRPZone zone = player.getZone();
		SingletonRepository.getNPCList().remove("Zoryk Runiczny");
		new RuneMasterNPC().configureZone(zone, Collections.emptyMap());
		final SpeakerNPC glyphMaster = SingletonRepository.getNPCList().get("Zoryk Runiczny");
		player.setPosition(60, 17);
		int before = 0;
		for (final RPEvent event : player.events()) if (Events.AFFIX_REROLL.equals(event.getName())) before++;
		AffixRerollAction.open(player, glyphMaster);
		glyphMaster.getEngine().stepTest(player, "hi"); utilities.SpeakerNPCTestHelper.getReply(glyphMaster);
		glyphMaster.getEngine().stepTest(player, "przemiana");
		assertTrue(utilities.SpeakerNPCTestHelper.getReply(glyphMaster).contains("Przemir Zaklinacz"));
		int after = 0;
		for (final RPEvent event : player.events()) if (Events.AFFIX_REROLL.equals(event.getName())) after++;
		assertEquals(before, after);
	}

	@Test public void przemirUnderstandsTheVisibleDialogueKeywordAndItsInflection() {
		setUpReroll();
		for (final String[] choice : new String[][] {{"pl", "przemiana"}, {"pl", "przemianę"}, {"en", "transformation"}, {"es", "transformación"}}) {
			player.setLanguage(choice[0]);
			npc.getEngine().stepTest(player, "hi"); npc.getEngine().stepTest(player, choice[1]);
			assertEquals("open", latest().get("phase"));
			assertEquals(npc.getID().getObjectID(), latest().getInt("npc_id"));
			npc.getEngine().stepTest(player, "bye");
		}
	}

	@Test public void enchanterExplainsPaymentAndThePermanentChoiceInPlainLanguage() {
		setUpReroll();
		npc.getEngine().stepTest(player, "hi"); utilities.SpeakerNPCTestHelper.getReply(npc);
		npc.getEngine().stepTest(player, "kamień");
		final String stones = utilities.SpeakerNPCTestHelper.getReply(npc);
		assertTrue(stones, stones.contains("jeden kamień") && stones.contains("za trzy"));
		npc.getEngine().stepTest(player, "zasady");
		final String rules = utilities.SpeakerNPCTestHelper.getReply(npc);
		assertTrue(rules, rules.contains("tylko ta jedna właściwość"));
		assertTrue(rules, rules.contains("kamienie przepadną w obu przypadkach"));
	}

	@Test public void legendaryQuotesAndOffersPublishTheThreeStonePrice() {
		setUpReroll();
		item.setRarity(ItemRarity.LEGENDARY);
		final ItemAffixDefinition affix = LegendaryItemAffixRegistry.getInstance().get("legendary_deep_wounds");
		assertTrue(affix.apply(item, new Random(3))); ItemAffixState.record(item, affix);
		AffixRerollAction.open(player, npc);
		RPAction select = command(latest(), "select"); select.put("affix_id", affix.getId());
		action.onAction(player, select);
		assertEquals("MISSING_STONE", latest().get("status"));
		assertEquals(3, latest().getInt("stone_cost")); assertEquals(0, latest().getInt("can_roll"));
		for (final marauroa.common.game.RPObject object : player.getSlot("bag")) {
			if (object instanceof StackableItem) ((StackableItem) object).setQuantity(3);
		}
		select = command(latest(), "select"); select.put("affix_id", affix.getId()); action.onAction(player, select);
		assertEquals("READY", latest().get("status")); assertEquals(1, latest().getInt("can_roll"));
		final RPAction roll = command(latest(), "roll"); roll.put("affix_id", affix.getId());
		roll.put("request_token", latest().get("request_token")); action.onAction(player, roll);
		assertEquals("OFFER", latest().get("status")); assertEquals(3, latest().getInt("stone_cost"));
		assertEquals(0, latest().getInt("stone_count")); assertEquals(affix.getId(), latest().get("rerolled_affix"));
	}

	@Test public void paidChoiceResumesAfterCloseAndAnOldWindowCannotChargeAgain() {
		setUpReroll();
		final RPEvent preview = quote(); final RPAction roll = command(preview, "roll");
		roll.put("affix_id", "accuracy_bonus"); roll.put("request_token", preview.get("request_token"));
		action.onAction(player, roll); final RPEvent offer = latest();
		assertEquals("OFFER", offer.get("status")); assertEquals(1, offer.getInt("stone_count"));
		assertEquals(1, offer.getInt("can_accept")); final String token = offer.get("offer_token");
		action.onAction(player, command(offer, "close"));
		AffixRerollAction.open(player, npc); final RPEvent resumed = latest();
		assertEquals("open", resumed.get("phase")); assertEquals(token, resumed.get("offer_token"));
		assertNotEquals(offer.get("window_id"), resumed.get("window_id"));
		action.onAction(player, roll); assertEquals(1, ItemAffixRerollService.getInstance().stones(player));
		final RPAction accept = command(resumed, "accept"); accept.put("offer_token", token);
		action.onAction(player, accept); assertEquals("ACCEPTED", latest().get("status"));
		action.onAction(player, accept); assertEquals("INVALID_REQUEST", latest().get("status"));
		assertEquals(1, ItemAffixRerollService.getInstance().stones(player));
	}

	@Test public void remoteAndForgedNpcRequestsCannotConsumeAStone() {
		setUpReroll();
		final RPEvent preview = quote(); final RPAction roll = command(preview, "roll");
		roll.put("affix_id", "accuracy_bonus"); roll.put("request_token", preview.get("request_token"));
		roll.put("npc_id", player.getID().getObjectID()); action.onAction(player, roll);
		assertEquals("NPC_TOO_FAR", latest().get("status"));
		assertEquals(2, ItemAffixRerollService.getInstance().stones(player));
		final RPEvent fresh = quote(); final RPAction remote = command(fresh, "roll");
		remote.put("affix_id", "accuracy_bonus"); remote.put("request_token", fresh.get("request_token"));
		player.setPosition(80, 80); action.onAction(player, remote);
		assertEquals("NPC_TOO_FAR", latest().get("status"));
		assertEquals(2, ItemAffixRerollService.getInstance().stones(player));
	}

	@Test public void everyRegisteredAffixHasAHumanLabelAndFixedPowersDoNotShowMarkerPercentages() {
		setUpReroll();
		final List<ItemAffixDefinition> definitions = new ArrayList<>(ItemAffixRegistry.getInstance().getDefinitions());
		definitions.addAll(LegendaryItemAffixRegistry.getInstance().getDefinitions());
		for (final ItemAffixDefinition definition : definitions) {
			final String label = AffixRerollEvent.label(player, definition.getId(), "1");
			assertFalse(definition.getId(), label.startsWith("Właściwość przedmiotu"));
			assertFalse(definition.getId(), label.contains("\u2014") || label.contains("\u2013"));
		}
		assertTrue(AffixRerollEvent.label(player, "legendary_tenacity", "1").startsWith("Zaciętość"));
		assertFalse(AffixRerollEvent.label(player, "legendary_deep_wounds", "1").contains("100%"));
		assertTrue(AffixRerollEvent.label(player, "accuracy_bonus", "7").contains("+7%"));
	}

	@Test public void ordinaryCombatAffixesExplainTheirEffectAndKeepTheActualRolledValue() {
		setUpReroll();
		for (final String[] effect : new String[][] {
			{"steady_hand", "minimalne obrażenia"}, {"poison_potency", "obrażenia trucizny"},
			{"bleed_potency", "obrażenia krwawienia"}, {"vigilance", "Pierwsze trafienie"},
			{"ammo_conservation", "nie zużyje amunicji"}, {"armor_crushing", "opancerzeniu przeciwnika"},
			{"critical_hardening", "otrzymywanych obrażeń krytycznych"}, {"spiked_plating", "ciosów wręcz"}
		}) {
			final String label = AffixRerollEvent.label(player, effect[0], "0.075");
			assertTrue(label, label.contains(effect[1]));
			assertTrue(label, label.contains("7.5%"));
			assertFalse(label, label.contains("{0}") || label.contains("{number"));
		}
		player.setLanguage("en");
		assertTrue(AffixRerollEvent.label(player, "steady_hand", "0.075").contains("minimum weapon damage by 7.5%"));
	}

	@Test public void privateServiceEventIsExcludedFromOtherPlayersPerceptions() throws Exception {
		setUpReroll();
		quote();
		for (final DetailLevel level : new DetailLevel[] {DetailLevel.PRIVATE, DetailLevel.NORMAL}) {
			final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			player.writeObject(new OutputSerializer(bytes), level);
			final RPObject restored = new RPObject();
			restored.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
			boolean found = false;
			for (final RPEvent event : restored.events()) if (Events.AFFIX_REROLL.equals(event.getName())) found = true;
			assertEquals(level == DetailLevel.PRIVATE, found);
		}
	}
}
