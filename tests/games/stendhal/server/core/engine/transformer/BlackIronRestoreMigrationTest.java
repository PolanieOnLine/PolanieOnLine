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
package games.stendhal.server.core.engine.transformer;

import static org.junit.Assert.*;
import static utilities.SpeakerNPCTestHelper.getReply;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rule.rarity.ItemCreationContext;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.mapstuff.useable.sources.SourceShadow;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.player.PlayerLootedItemsHandler;
import games.stendhal.server.entity.player.UpdateConverter;
import games.stendhal.server.entity.slot.Banks;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.gdansk.museum.MuseumDirectorNPC;
import games.stendhal.server.maps.quests.DailyItemGdanskQuest;
import games.stendhal.server.maps.quests.Gornictwo;
import games.stendhal.server.maps.tatry.kuznice.blacksmith.ZygfrydNPC;
import marauroa.common.game.DetailLevel;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPObject.ID;
import marauroa.common.net.InputSerializer;
import marauroa.common.net.OutputSerializer;
import utilities.NPCTestHelper;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class BlackIronRestoreMigrationTest {
	private static final String[] OLD = { "ruda cieni", "sztabka cieni" };
	private static final String[] NEW = { "ruda czarnego żelaza", "sztabka czarnego żelaza" };
	private static final String[] OLD_DESCRIPTIONS = {
		"Oto ruda cieni. Niczym nie połyskuje.",
		"Oto sztabka cieni. Posiada specyficzne właściwości, potrafi powstrzymywać światło."
	};

	@BeforeClass
	public static void initialize() throws Exception {
		QuestHelper.setUpBeforeClass();
	}

	private Item definition(final int material) {
		return SingletonRepository.getEntityManager().getItem(NEW[material], ItemCreationContext.restore());
	}

	private StackableItem oldStack(final int material, final int quantity, final boolean persistent) {
		final StackableItem item = (StackableItem) definition(material);
		item.put("name", OLD[material]);
		item.setDescription(OLD_DESCRIPTIONS[material]);
		item.put(Item.DEFINITION_DESCRIPTION, OLD_DESCRIPTIONS[material]);
		item.setQuantity(quantity);
		item.setPersistent(persistent);
		return item;
	}

	private Item restore(final Item source) throws Exception {
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		source.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		final RPObject copy = new RPObject();
		copy.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
		return new ItemTransformer().transform(copy);
	}

	@Test
	public void oldNamesAndUnderscoresMapToBlackIronWithoutChangingRecordedAmounts() {
		for (int material = 0; material < OLD.length; material++) {
			assertEquals(NEW[material], UpdateConverter.updateItemName(OLD[material]));
			assertEquals(NEW[material], UpdateConverter.updateItemName(OLD[material].replace(' ', '_')));
			assertEquals(NEW[material] + "=12", UpdateConverter.updateItemName(OLD[material] + "=12"));
			assertEquals(NEW[material], UpdateConverter.updateItemName(NEW[material]));
		}
		assertEquals("zbroja cieni", UpdateConverter.updateItemName("zbroja cieni"));
	}

	@Test
	public void savedStacksKeepTheirQuantityIdentityAndMetadataAcrossRepeatedLogins() throws Exception {
		for (int material = 0; material < OLD.length; material++) {
			for (boolean persistent : new boolean[] { false, true }) {
				Item saved = oldStack(material, 37, persistent);
				final ID id = new ID(850 + material, "black-iron-restore");
				saved.setID(id);
				saved.setBoundTo("black-iron-test");
				saved.setItemData("legacy-material-note");
				saved.put("logid", 12345);
				saved.put("improve", 3);
				saved.put("uses", 7);
				for (int login = 0; login < 3; login++) {
					saved = restore(saved);
					assertNotNull(saved);
					assertEquals(NEW[material], saved.getName());
					assertEquals(definition(material).getDescription(), saved.getDescription());
					assertEquals(definition(material).getDescription(), saved.get(Item.DEFINITION_DESCRIPTION));
					assertEquals(37, ((StackableItem) saved).getQuantity());
					assertEquals(id, saved.getID());
					assertEquals("black-iron-test", saved.get("bound"));
					assertEquals("legacy-material-note", saved.getItemData());
					assertEquals(12345, saved.getInt("logid"));
					assertEquals(3, saved.getUpgradeLevel());
					assertEquals(7, saved.getInt("uses"));
					assertEquals(definition(material).get("subclass"), saved.get("subclass"));
				}
			}
		}
	}

	@Test
	public void legacyDescriptionsAlsoRefreshWhenPersonalMetadataHasNoDefinitionMarker() throws Exception {
		for (int material = 0; material < OLD.length; material++) {
			final Item saved = oldStack(material, 5, true);
			saved.setID(new ID(860 + material, "black-iron-restore"));
			saved.remove(Item.DEFINITION_DESCRIPTION);
			saved.setItemData("keep-this-data");
			final Item restored = restore(saved);
			assertEquals(definition(material).getDescription(), restored.getDescription());
			assertEquals("keep-this-data", restored.getItemData());
		}
	}

	@Test
	public void everyBankReserveHandsAndNestedContainersReceiveTheRenamedStacks() {
		for (int material = 0; material < OLD.length; material++) {
			assertInventoryMigration(material);
		}
	}

	private void assertInventoryMigration(final int material) {
		final Player player = PlayerTestHelper.createPlayer("black-iron-inventory");
		final List<String> slots = new ArrayList<String>(Arrays.asList("bag", "magicbag", "lhand", "rhand", "lhand_set", "rhand_set"));
		for (final Banks bank : Banks.values()) slots.add(bank.getSlotName());
		for (final String slot : slots) {
			player.getSlot(slot).add(oldStack(material, 11, material == 1));
		}
		final Item container = SingletonRepository.getEntityManager().getItem("rzemyk", ItemCreationContext.restore());
		container.setPersistent(true);
		container.getSlot("content").add(oldStack(1, 19, true));
		player.getSlot("bag").add(container);
		for (int login = 0; login < 2; login++) {
			new PlayerTransformer().loadItemsIntoSlots(player);
			for (final String slot : slots) {
				int ore = 0;
				int bars = 0;
				for (final RPObject object : player.getSlot(slot)) {
					assertFalse(OLD[0].equals(object.get("name")) || OLD[1].equals(object.get("name")));
					if (NEW[0].equals(object.get("name"))) ore += object.getInt("quantity");
					if (NEW[1].equals(object.get("name"))) bars += object.getInt("quantity");
					if ("rzemyk".equals(object.get("name"))) {
						assertEquals(1, object.getSlot("content").size());
						assertEquals(NEW[1], object.getSlot("content").getFirst().get("name"));
						assertEquals(19, object.getSlot("content").getFirst().getInt("quantity"));
					}
				}
				assertEquals(slot, material == 0 ? 11 : 0, ore);
				assertEquals(slot, material == 1 ? 11 : 0, bars);
			}
		}
	}

	@Test
	public void activeDeliveryTasksAndSmithOrdersKeepTheirQuantitiesTimesAndProgress() {
		final Player player = PlayerTestHelper.createPlayer("black-iron-quests");
		player.setQuest("daily_museum_gdansk_quest", "ruda cieni=8;1700000000000;3");
		player.setQuest("zygfryd_cast_shadow", "4;sztabka cieni;1700000000001");
		player.setQuest("gornictwo", "dig_shadow");
		for (int login = 0; login < 3; login++) {
			UpdateConverter.updateQuests(player);
			assertEquals("ruda czarnego żelaza=8;1700000000000;3", player.getQuest("daily_museum_gdansk_quest"));
			assertEquals("4;sztabka czarnego żelaza;1700000000001", player.getQuest("zygfryd_cast_shadow"));
			assertEquals("dig_shadow", player.getQuest("gornictwo"));
		}
	}

	@Test
	public void productionMiningAndTradeCountersAreMergedAndNotReset() {
		final RPObject saved = new RPObject(PlayerTestHelper.createPlayer("black-iron-counters"));
		final String map = PlayerLootedItemsHandler.LOOTED_ITEMS;
		for (final String prefix : new String[] { "", "produced.", "mined.", "obtained.", "bought.", "sold.", "improved." }) {
			saved.put(map, prefix + OLD[0], 13);
			saved.put(map, prefix + NEW[0], 2);
			saved.put(map, prefix + OLD[1], 7);
		}
		saved.put(map, "produced.sztabka żelaza", 42);
		for (int login = 0; login < 3; login++) {
			UpdateConverter.updatePlayerRPObject(saved);
			for (final String prefix : new String[] { "", "produced.", "mined.", "obtained.", "bought.", "sold.", "improved." }) {
				assertFalse(saved.has(map, prefix + OLD[0]));
				assertFalse(saved.has(map, prefix + OLD[1]));
				assertEquals(15, saved.getInt(map, prefix + NEW[0]));
				assertEquals(7, saved.getInt(map, prefix + NEW[1]));
			}
			assertEquals(42, saved.getInt(map, "produced.sztabka żelaza"));
		}
		final Player loaded = new Player(saved);
		assertEquals(15, loaded.getQuantityOfMinedItems(NEW[0]));
		assertEquals(7, loaded.getQuantityOfProducedItems(NEW[1]));
		assertEquals(42, loaded.getQuantityOfProducedItems("sztabka żelaza"));
	}

	private StendhalRPZone zone;
	private Player player;

	private void prepareCompatibility() {
		SingletonRepository.getNPCList().clear();
		SingletonRepository.getProducerRegister().getProducers().clear();
		zone = new StendhalRPZone("black_iron_compatibility");
		MockStendlRPWorld.get().addRPZone(zone);
		player = PlayerTestHelper.createPlayer("black-iron-quest-test");
		zone.add(player);
	}

	@After
	public void cleanup() throws Exception {
		if (zone == null) {
			return;
		}
		SingletonRepository.getNPCList().clear();
		SingletonRepository.getProducerRegister().getProducers().clear();
		MockStendlRPWorld.get().removeRPZone(zone.getID());
	}

	private void equipOldMaterial(final String currentName, final String oldName, final int quantity) {
		final StackableItem item = (StackableItem) SingletonRepository.getEntityManager().getItem(currentName);
		item.put("name", oldName);
		item.setQuantity(quantity);
		player.getSlot("bag").add(item);
		new PlayerTransformer().loadItemsIntoSlots(player);
		UpdateConverter.updateQuests(player);
	}

	@Test
	public void smithDeliversAnOrderPlacedBeforeTheRename() {
		prepareCompatibility();
		new ZygfrydNPC().configureZone(zone, null);
		NPCTestHelper.loadProductions("Zygfryd");
		final SpeakerNPC smith = SingletonRepository.getNPCList().get("Zygfryd");
		player.setPosition(7, 5);
		player.setQuest("zygfryd_cast_shadow", "4;sztabka cieni;1700000000001");
		UpdateConverter.updateQuests(player);

		assertTrue(smith.getEngine().step(player, "hi"));
		assertEquals("done", player.getQuest("zygfryd_cast_shadow"));
		assertTrue(player.isEquipped("sztabka czarnego żelaza", 4));
		assertEquals(4, player.getQuantityOfProducedItems("sztabka czarnego żelaza"));
		assertTrue(getReply(smith).contains("czarnego żelaza"));
	}

	@Test
	public void newSmithOrdersUseRestoredOreAndKeepTheSameRecipe() {
		prepareCompatibility();
		new ZygfrydNPC().configureZone(zone, null);
		NPCTestHelper.loadProductions("Zygfryd");
		final SpeakerNPC smith = SingletonRepository.getNPCList().get("Zygfryd");
		player.setPosition(7, 5);
		equipOldMaterial("ruda czarnego żelaza", "ruda cieni", 2);
		assertTrue(PlayerTestHelper.equipWithStackableItem(player, "polano", 4));
		assertTrue(PlayerTestHelper.equipWithMoney(player, 140));

		assertTrue(smith.getEngine().step(player, "hi"));
		assertTrue(smith.getEngine().step(player, "odlej 2 sztabka czarnego żelaza"));
		assertTrue(smith.getEngine().step(player, "tak"));
		assertEquals("2", player.getQuest("zygfryd_cast_shadow", 0));
		assertEquals("sztabka czarnego żelaza", player.getQuest("zygfryd_cast_shadow", 1));
		assertFalse(player.isEquipped("ruda czarnego żelaza"));
		assertFalse(player.isEquipped("polano"));
		assertFalse(player.isEquipped("money"));
	}

	@Test
	public void oldMiningStageAcceptsRestoredOreAndKeepsTheNextStage() {
		prepareCompatibility();
		final SpeakerNPC miner = new SpeakerNPC("Górnik");
		miner.setGender("M");
		miner.setPosition(5, 5);
		zone.add(miner);
		new Gornictwo().addToWorld();
		player.setPosition(5, 6);
		player.setQuest("gornictwo", "dig_shadow");
		equipOldMaterial("ruda czarnego żelaza", "ruda cieni", 12);

		assertTrue(miner.getEngine().step(player, "hi"));
		assertEquals("dig_silver", player.getQuest("gornictwo"));
		assertFalse(player.isEquipped("ruda czarnego żelaza"));
		assertTrue(getReply(miner).contains("czarne żelazo"));
	}

	@Test
	public void museumAcceptsBothFormerMaterialsWithoutResettingCompletedDeliveries() {
		prepareCompatibility();
		new MuseumDirectorNPC().configureZone(zone, null);
		new DailyItemGdanskQuest().addToWorld();
		final SpeakerNPC director = SingletonRepository.getNPCList().get("Mieczysław");
		player.setPosition(24, 4);
		final String[] oldNames = { "ruda cieni", "sztabka cieni" };
		final String[] newNames = { "ruda czarnego żelaza", "sztabka czarnego żelaza" };
		for (int material = 0; material < oldNames.length; material++) {
			player.setQuest("daily_museum_gdansk_quest", oldNames[material] + "=8;1700000000000;3");
			equipOldMaterial(newNames[material], oldNames[material], 9);
			assertTrue(director.getEngine().step(player, "hi"));
			assertTrue(director.getEngine().step(player, "załatwione"));
			assertEquals("done", player.getQuest("daily_museum_gdansk_quest", 0));
			assertEquals("4", player.getQuest("daily_museum_gdansk_quest", 2));
			assertTrue(player.isEquipped(newNames[material], 1));
			assertFalse(player.isEquipped(newNames[material], 2));
			assertTrue(director.getEngine().step(player, "bye"));
		}
	}

	@Test
	public void mineProducesTheNewOreAndRecordsItsNewName() {
		prepareCompatibility();
		final TestOreSource source = new TestOreSource();
		source.setPosition(3, 3);
		zone.add(source);
		source.finish(player);
		assertTrue(player.isEquipped("ruda czarnego żelaza", 1));
		assertEquals(1, player.getQuantityOfMinedItems("ruda czarnego żelaza"));
	}

	private static class TestOreSource extends SourceShadow {
		void finish(final Player miner) {
			super.onFinished(miner, true);
		}
	}
}
