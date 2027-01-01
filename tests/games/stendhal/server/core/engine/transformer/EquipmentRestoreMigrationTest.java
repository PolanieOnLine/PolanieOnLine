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
/* (C) Copyright 2003-2026 - Stendhal */
package games.stendhal.server.core.engine.transformer;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Base64;
import java.util.Map;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.ItemRarity;
import games.stendhal.common.constants.ItemTooltip;
import games.stendhal.common.grammar.ItemParser;
import games.stendhal.common.grammar.ItemParserResult;
import games.stendhal.common.parser.ConversationParser;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.events.seasonal.MineTownLanternSpawns;
import games.stendhal.server.core.rule.EntityManager;
import games.stendhal.server.core.rule.glyph.GlyphProgressionService;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import games.stendhal.server.core.rule.rarity.ItemCreationContext;
import games.stendhal.server.core.rule.rarity.ItemRarityTransferSnapshot;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.RingOfTeleportation;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.player.UpdateConverter;
import games.stendhal.server.entity.slot.Banks;
import games.stendhal.server.entity.slot.PlayerSlot;
import marauroa.common.game.DetailLevel;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPObject.ID;
import marauroa.common.game.RPSlot;
import marauroa.common.net.InputSerializer;
import marauroa.common.net.OutputSerializer;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

/** Compatibility covers saved instances as well as old trade commands. */
public class EquipmentRestoreMigrationTest {
	private static final String[][] NAMES = {
		{"lazurowy hełm", "hełm lazurowy"},
		{"lazurowy płaszcz smoczy", "płaszcz smoczy lazurowy"},
		{"lazurowy płaszcz elficki", "płaszcz elficki lazurowy"},
		{"prążkowany płaszcz lazurowy", "płaszcz prążkowany lazurowy"},
		{"szmaragdowy płaszcz smoczy", "płaszcz smoczy szmaragdowy"},
		{"szmaragdowa tarcza smocza", "tarcza smocza szmaragdowa"}
	};

	@Test public void oldNamesMigrateIdempotentlyIncludingQuestQuantities() {
		for (String[] pair : NAMES) {
			assertEquals(pair[1], UpdateConverter.updateItemName(pair[0]));
			assertEquals(pair[1], UpdateConverter.updateItemName(pair[0].replace(' ', '_')));
			assertEquals(pair[1] + "=7", UpdateConverter.updateItemName(pair[0] + "=7"));
			assertEquals(pair[1], UpdateConverter.updateItemName(pair[1]));
		}
	}

	@Test public void legacyFactoryAndTradeNamesResolveOnlyToTheSameOfferedItem() {
		EntityManager manager = SingletonRepository.getEntityManager();
		for (String[] pair : NAMES) {
			assertTrue(manager.isItem(pair[1]));
			assertEquals(pair[1], manager.getItem(pair[0]).getName());
			for (String name : pair) {
				ItemParserResult result = new ItemParser(pair[1]).parse(ConversationParser.parse("sell 2 " + name));
				assertTrue(name, result.wasFound());
				assertEquals(pair[1], result.getChosenItemName());
				assertEquals(2, result.getAmount());
			}
		}
		assertFalse(new ItemParser("polano").parse(ConversationParser.parse("sell lazurowy hełm")).wasFound());
	}

	@Test public void savedCountersAndItemQuestProgressAreMergedWithoutBeingReset() {
		Player player = PlayerTestHelper.createPlayer("name-order-progress");
		RPObject record = new RPObject(player);
		for (String[] pair : NAMES) {
			for (String prefix : new String[] {"", "obtained.", "bought.", "sold.", "improved."}) {
				record.put("looted_items", prefix + pair[0], 2);
				record.put("looted_items", prefix + pair[1], 3);
			}
		}
		for (int login = 0; login < 2; login++) {
			UpdateConverter.updatePlayerRPObject(record);
			for (String[] pair : NAMES) {
				for (String prefix : new String[] {"", "obtained.", "bought.", "sold.", "improved."}) {
					assertEquals(5, record.getInt("looted_items", prefix + pair[1]));
					assertFalse(record.has("looted_items", prefix + pair[0]));
				}
			}
		}
		for (String[] pair : NAMES) {
			player.setQuest("name_order_item", "start;" + pair[0] + "=2");
			UpdateConverter.updateQuests(player);
			assertEquals("start;" + pair[1] + "=2", player.getQuest("name_order_item"));
		}
	}

	@Test public void persistentRenamedItemsKeepTheirInstanceStateAfterRepeatedLogins() throws Exception {
		int identifier = 17001;
		for (String[] pair : NAMES) {
			Item item = SingletonRepository.getEntityManager().getItem(pair[1], ItemRarity.EPIC);
			assertNotNull(pair[1], item);
			final RPObject.ID identity = new RPObject.ID(identifier++, "name-order-restore");
			item.setID(identity);
			item.setPersistent(true); item.put("name", pair[0]); item.put("improve", 2);
			item.setBoundTo("name-order-owner"); item.setItemData("personal-note");
			final int defense = item.getInt("def");
			final Map<String, String> affixes = ItemAffixState.getValues(item);
			for (int login = 0; login < 2; login++) {
				ByteArrayOutputStream bytes = new ByteArrayOutputStream();
				item.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
				RPObject saved = new RPObject();
				saved.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
				item = new ItemTransformer().transform(saved);
				assertNotNull(item); assertEquals(pair[1], item.getName());
				assertEquals(identity, item.getID());
				assertEquals(defense, item.getInt("def"));
				assertEquals("epic", item.get("rarity_id"));
				assertEquals(2, item.getUpgradeLevel());
				assertEquals("name-order-owner", item.get("bound"));
				assertEquals("personal-note", item.getItemData());
				assertEquals(affixes, ItemAffixState.getValues(item));
			}
		}
	}

	@Test
	public void inheritedLifeStealSurvivesNativeBonusAndRepeatedLogins() throws Exception {
		for (final boolean persistent : new boolean[] {false, true}) {
			final Item source = definition("ciupaga");
			source.setRarity(ItemRarity.RARE);
			source.put("lifesteal", 0.07);
			source.put(ItemAffixState.ATTRIBUTE, "lifesteal", "0.07");
			ItemAffixState.setSeed(source, 191L);
			Item upgraded = definition("złota ciupaga z wąsem");
			ItemRarityTransferSnapshot.apply(upgraded, ItemRarityTransferSnapshot.encode(source), ItemRarity.EPIC);
			upgraded.setID(new RPObject.ID(619, "lifesteal_test"));
			upgraded.setPersistent(persistent);
			final Map<String, String> affixes = ItemAffixState.getValues(upgraded);
			for (int login = 0; login < 3; login++) {
				upgraded = restore(upgraded);
				assertEquals(0.12, upgraded.getDouble("lifesteal"), 0.000001);
				assertEquals(affixes, ItemAffixState.getValues(upgraded));
			}
		}
	}
	@BeforeClass public static void classes() throws Exception {
		QuestHelper.setUpBeforeClass();
	}

	@Test public void guaranteedSlotIsCompensatedOnceWithoutRerollingOtherAffixes() throws Exception {
		for (final boolean persistent : new boolean[] {false, true}) {
			final Item old = definition("miecz chaosu");
			final double authored = old.getDouble("lifesteal");
			old.setID(new RPObject.ID(610, "lifesteal_test"));
			old.setRarity(ItemRarity.EPIC);
			old.setRarityModifier("lifesteal", 1.2);
			old.put("lifesteal", authored * 1.2);
			old.put(ItemAffixState.ATTRIBUTE, "lifesteal", old.get("lifesteal"));
			old.put("critical_chance", 4.0);
			old.put(ItemAffixState.ATTRIBUTE, "critical_chance", "4.0");
			ItemAffixState.setSeed(old, 1234L);
			old.put("improve", 1);
			old.put("bound", "owner");
			old.setPersistent(persistent);

			final Item first = restore(old);
			assertEquals(authored, first.getDouble("lifesteal"), 0.000001);
			assertNull(first.getRarityModifier("lifesteal"));
			assertFalse(ItemAffixState.has(first, "lifesteal"));
			assertEquals(2, ItemAffixState.getValues(first).size());
			assertEquals("4.0", ItemAffixState.getValues(first).get("critical_chance"));
			assertEquals(1, first.getUpgradeLevel());
			assertEquals("owner", first.getBoundTo());
			assertEquals(old.get("lifesteal"), first.getMap("lifesteal_legacy").get("lifesteal"));
			final Map<String, String> firstAffixes = ItemAffixState.getValues(first);
			final Item second = restore(first);
			assertEquals(firstAffixes, ItemAffixState.getValues(second));
			assertEquals(authored, second.getDouble("lifesteal"), 0.000001);
			assertEquals(first.getMap("lifesteal_legacy"), second.getMap("lifesteal_legacy"));
		}
	}

	@Test public void commonRecoversAuthoredLifeStealWithoutReceivingAffixes() throws Exception {
		final Item old = definition("miecz chaosu");
		final double authored = old.getDouble("lifesteal");
		old.setID(new RPObject.ID(611, "lifesteal_test"));
		old.setRarity(ItemRarity.COMMON);
		old.remove("lifesteal");
		final Item restored = restore(old);
		assertEquals(authored, restored.getDouble("lifesteal"), 0.000001);
		assertFalse(ItemAffixState.hasAny(restored));
	}

	@Test public void realRandomGrantRemainsAnAffixAndIsNeverCompensated() throws Exception {
		final Item old = definition("miecz zaczepny");
		old.setID(new RPObject.ID(612, "lifesteal_test"));
		old.setRarity(ItemRarity.RARE);
		old.put("lifesteal", 0.07);
		old.put(ItemAffixState.ATTRIBUTE, "lifesteal", "0.07");
		final Item restored = restore(restore(old));
		assertEquals(0.07, restored.getDouble("lifesteal"), 0.000001);
		assertEquals(ItemAffixState.getValues(old), ItemAffixState.getValues(restored));
	}

	@Test public void unrecordedIntrinsicValueDoesNotGrantFreeAffixes() throws Exception {
		final Item old = definition("miecz chaosu");
		old.setID(new RPObject.ID(613, "lifesteal_test"));
		old.setRarity(ItemRarity.RARE);
		old.setRarityModifier("lifesteal", 1.1);
		old.put("lifesteal", 0.33);
		final Item restored = restore(old);
		assertEquals(0.30, restored.getDouble("lifesteal"), 0.000001);
		assertFalse(ItemAffixState.hasAny(restored));
	}

	@Test public void nestedPersistentContainerMigratesItsWeaponOnlyOnce() throws Exception {
		final Item bag = definition("rzemyk");
		bag.setID(new RPObject.ID(614, "lifesteal_test"));
		bag.setPersistent(true);
		final Item weapon = definition("miecz chaosu");
		weapon.setID(new RPObject.ID(615, "lifesteal_test"));
		weapon.setRarity(ItemRarity.RARE);
		weapon.put("lifesteal", 0.33);
		weapon.setRarityModifier("lifesteal", 1.1);
		weapon.put(ItemAffixState.ATTRIBUTE, "lifesteal", "0.33");
		bag.getSlot("content").add(weapon);
		final Item first = restore(bag);
		final Item second = restore(first);
		assertEquals(1, second.getSlot("content").size());
		final Item firstWeapon = (Item) first.getSlot("content").getFirst();
		final Item secondWeapon = (Item) second.getSlot("content").getFirst();
		assertEquals(0.30, secondWeapon.getDouble("lifesteal"), 0.000001);
		assertEquals(1, ItemAffixState.getValues(secondWeapon).size());
		assertFalse(ItemAffixState.has(secondWeapon, "lifesteal"));
		assertEquals(ItemAffixState.getValues(firstWeapon), ItemAffixState.getValues(secondWeapon));
	}

	private static Item definition(final String name) {
		return SingletonRepository.getEntityManager().getItem(name, ItemCreationContext.restore());
	}

	static Item restore(final Item source) throws Exception {
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		source.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		final RPObject saved = new RPObject();
		saved.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
		return new ItemTransformer().transform(saved);
	}

	@Test
	public void knowledgeRestoreKeepsOwnerDeathProtectionAndExperienceTooltip() throws IOException {
		final Item saved = SingletonRepository.getEntityManager().getItem("glif wiedzy", ItemCreationContext.quest());
		saved.setID(new ID(203, "glyph_restore_test"));
		saved.setBoundTo("knowledge-owner");
		final Item restored = new ItemTransformer().transform(serializedCopy(saved));
		assertEquals("knowledge-owner", restored.getBoundTo());
		assertTrue(restored.isUndroppableOnDeath());
		assertEquals("10", restored.getMap(ItemTooltip.ATTRIBUTE).get(ItemTooltip.COMBAT_EXPERIENCE_BONUS));
		assertNull(restored.getRarity());
	}

	@Test
	public void existingGlyphRefreshesDefinitionStatsAndDropsLegacyRarity()
			throws IOException {
		final Item current = SingletonRepository.getEntityManager().getItem(
				"glif kryzysu", ItemCreationContext.restore());
		final String currentDescription = current.getDescription();

		final Item saved = SingletonRepository.getEntityManager().getItem(
				"glif kryzysu", ItemCreationContext.restore());
		saved.setID(new ID(201, "glyph_restore_test"));
		saved.put("critical_chance", 3.0);
		saved.put("description", "stary opis glifu");
		saved.put(Item.RARITY_ID, "rare");
		saved.put(Item.RARITY_PROFILE, "default");
		saved.put(Item.RARITY_MODIFIERS, "critical_chance", "1.10");

		final Item restored = new ItemTransformer().transform(serializedCopy(saved));

		assertEquals(6.0,
				restored.getDouble("critical_chance"), 0.0);
		assertEquals(currentDescription, restored.getDescription());
		assertFalse(restored.has(Item.RARITY_ID));
		assertFalse(restored.hasMap(Item.RARITY_MODIFIERS));
		assertNull(restored.getRarity());
	}

	@Test
	public void strzybogRestorePublishesCurrentRateReductionWithoutRarity()
			throws IOException {
		final Item saved = SingletonRepository.getEntityManager().getItem(
				"glif Strzyboga", ItemCreationContext.restore());
		saved.setID(new ID(202, "glyph_restore_test"));
		saved.put("rate_increase", 7);
		saved.put(Item.RARITY_ID, "rare");
		saved.put(Item.RARITY_PROFILE, "default");

		final Item restored = new ItemTransformer().transform(serializedCopy(saved));

		assertEquals(0.4, restored.getDouble("glyph_attack_rate_reduction"), 0.00001);
		assertEquals("0.4", restored.getMap(ItemTooltip.ATTRIBUTE)
				.get(ItemTooltip.RATE_INCREASE));
		assertFalse(restored.has(Item.RARITY_ID));
		assertNull(restored.getRarity());
	}

	@Test
	public void newGlyphsStartAtOneAndRestoredLevelsKeepIdentityAndDoNotCompound() throws IOException {
		final Item fresh = SingletonRepository.getEntityManager().getItem("glif daru Mokoszy", ItemCreationContext.quest());
		assertEquals(1, fresh.getInt("glyph_level"));
		assertEquals(100, fresh.getInt("health"));
		for (int level = 1; level <= 3; level++) {
			fresh.setID(new ID(204, "glyph_restore_test"));
			fresh.setBoundTo("glyph-owner");
			GlyphProgressionService.applyLevel(fresh, level);
			Item restored = new ItemTransformer().transform(serializedCopy(fresh));
			restored = new ItemTransformer().transform(serializedCopy(restored));
			assertEquals(level, restored.getInt("glyph_level"));
			assertEquals(new int[] {100, 250, 500}[level - 1], restored.getInt("health"));
			assertEquals(fresh.getID(), restored.getID());
			assertEquals("glyph-owner", restored.getBoundTo());
			assertEquals(Integer.toString(level), restored.getMap(ItemTooltip.ATTRIBUTE).get(ItemTooltip.GLYPH_LEVEL));
		}
	}

	@Test
	public void loginChangesOnlyEquippedHealthDeltaAndNeverRepeatsIt() throws Exception {
		final Player player = PlayerTestHelper.createPlayer("glyph-login");
		player.setBaseHP(1500); player.setHP(1500);
		final Item legacy = SingletonRepository.getEntityManager().getItem("glif daru Mokoszy", ItemCreationContext.restore());
		legacy.setID(new ID(205, "glyph_restore_test"));
		legacy.put("health", 500);
		RPSlot raw = serializedSlot(legacy, "healing_rune");
		final Method load = PlayerTransformer.class.getDeclaredMethod("loadSlotContent",
				Player.class, RPSlot.class,
				PlayerSlot.class);
		load.setAccessible(true);
		PlayerSlot target = new PlayerSlot("healing_rune");
		load.invoke(new PlayerTransformer(), player, raw, target);
		assertEquals(1, target.size());
		assertEquals(1100, player.getBaseHP()); assertEquals(1100, player.getHP());
		raw = serializedSlot(target.iterator().next(), "healing_rune");
		target = new PlayerSlot("healing_rune");
		load.invoke(new PlayerTransformer(), player, raw, target);
		assertEquals(1100, player.getBaseHP()); assertEquals(1100, player.getHP());
		raw = serializedSlot(legacy, "bag");
		load.invoke(new PlayerTransformer(), player, raw, new PlayerSlot("bag"));
		assertEquals(1100, player.getBaseHP());
		player.setBaseHP(40000); player.setHP(1000);
		GlyphProgressionService.restoreEquippedHealth(player,
				(Item) target.iterator().next(), legacy, "healing_rune");
		assertEquals(39600, player.getUncappedBaseHP()); assertEquals(1000, player.getHP());
	}

	private RPSlot serializedSlot(RPObject item, String name) throws IOException {
		RPObject owner = new RPObject(); owner.setID(new ID(206, "glyph_restore_test"));
		RPSlot slot = new RPSlot(name);
		owner.addSlot(slot); slot.add(serializedCopy(item)); return slot;
	}

	@Test
	public void binaryGlyphWrittenBeforeProgressionStillLoadsWithLegacyShortField() throws IOException {
		// Captured with the pre-progression Item RPClass, not the current serializer.
		final byte[] bytes = Base64.getDecoder().decode("BAAAAGl0ZW0LAAAA//8FAAAAYm91bmQMbGVnYWN5LW93bmVy//8LAAAAZGVzY3JpcHRpb24SAGxlZ2FjeS1kZXNjcmlwdGlvbv//BAAAAHR5cGUEaXRlbf//DQAAAHJhdGVfaW5jcmVhc2UBAP//AQAAAHgAAP//CAAAAHN1YmNsYXNzDmdseXBoX3N0cnp5Ym9n//8EAAAAbmFtZQ5nbGlmIFN0cnp5Ym9nYf//AQAAAHkAAP//BgAAAHpvbmVpZBJnbHlwaF9yZXN0b3JlX3Rlc3T//wIAAABpZM8AAAD//wUAAABjbGFzcwVnbHlwaAEAAAAAAAAAAAAAAAAAAAAAAAA=");
		RPObject saved = new RPObject();
		saved.readObject(new InputSerializer(new ByteArrayInputStream(bytes)));
		assertEquals(1, saved.getInt("rate_increase"));
		assertEquals("legacy-owner", saved.get("bound"));
		Item restored = new ItemTransformer().transform(saved);
		assertEquals("glif Strzyboga", restored.getName());
		assertEquals("legacy-owner", restored.getBoundTo());
		assertEquals(0.4, restored.getDouble("glyph_attack_rate_reduction"), 0.00001);
		assertFalse(restored.has("rate_increase"));
		assertEquals(1, restored.getInt("glyph_level"));
	}

	private RPObject serializedCopy(final RPObject source) throws IOException {
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		source.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		final RPObject copy = new RPObject();
		copy.readObject(new InputSerializer(
				new ByteArrayInputStream(bytes.toByteArray())));
		return copy;
	}

	@After
	public void cleanup() {
		PlayerTestHelper.removeAllPlayers();
	}

	private Item ordinary() {
		return SingletonRepository.getEntityManager().getItem("latarenka");
	}

	private StackableItem festival(final String marker, final int quantity) {
		final StackableItem item = (StackableItem) SingletonRepository.getEntityManager()
				.getItem(MineTownLanternSpawns.LANTERN_NAME);
		item.setItemData(marker);
		item.setQuantity(quantity);
		return item;
	}

	private Item restoreSeasonalItem(final Item source) throws IOException {
		source.setID(new RPObject.ID(301, "lantern_restore_test"));
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		source.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		final RPObject copy = new RPObject();
		copy.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
		return new ItemTransformer().transform(copy);
	}

	@Test
	public void markedLegacyLanternMigratesAndKeepsInstanceData() throws IOException {
		for (final boolean persistent : new boolean[] { false, true }) {
			final Item old = ordinary();
			old.setItemData(MineTownLanternSpawns.itemData());
			old.setDescription("Oto zguba Wolrada.");
			old.setBoundTo("collector");
			if (persistent) { old.put("persistent", 1); }
			final Item restored = restoreSeasonalItem(old);
			assertTrue(restored instanceof StackableItem);
			assertEquals(MineTownLanternSpawns.LANTERN_NAME, restored.getName());
			assertEquals(1, restored.getQuantity());
			assertEquals(Integer.MAX_VALUE, ((StackableItem) restored).getCapacity());
			assertEquals(old.getItemData(), restored.getItemData());
			assertEquals(old.getDescription(), restored.getDescription());
			assertEquals(old.getBoundTo(), restored.getBoundTo());
			assertEquals(old.getItemSubclass(), restored.getItemSubclass());
			assertEquals(restored.getName(), restoreSeasonalItem(restored).getName());
		}
	}

	@Test
	public void ordinaryAndUnrelatedMarkedLanternsRemainNonStackable() throws IOException {
		assertFalse(ordinary() instanceof StackableItem);
		assertFalse(restoreSeasonalItem(ordinary()) instanceof StackableItem);
		final Item unrelated = ordinary();
		unrelated.setItemData("another_quest");
		assertFalse(restoreSeasonalItem(unrelated) instanceof StackableItem);
	}

	@Test
	public void restoredStackPreservesQuantityAndSplittingPreservesEdition() throws IOException {
		final StackableItem original = festival(MineTownLanternSpawns.itemData(), 8);
		original.setDescription("Oto zguba Wolrada.");
		final StackableItem restored = (StackableItem) restoreSeasonalItem(original);
		final Player player = PlayerTestHelper.createPlayer("lantern_split_collector");
		assertTrue(player.equipToInventoryOnly(restored));
		final StackableItem split = restored.splitOff(3);
		assertEquals(5, restored.getQuantity());
		assertEquals(3, split.getQuantity());
		assertEquals(original.getItemData(), split.getItemData());
		assertEquals(original.getDescription(), split.getDescription());
		assertTrue(restored.isStackable(split));
		assertFalse(restored.isStackable(festival("minetown_lantern_old_edition", 1)));
		final StackableItem unmarked = (StackableItem) SingletonRepository.getEntityManager()
				.getItem(MineTownLanternSpawns.LANTERN_NAME);
		assertFalse(restored.isStackable(unmarked));
	}

	@Test
	public void pickedLanternsMergeAndQuestCountsUnitsNotSlots() {
		final Player player = PlayerTestHelper.createPlayer("lantern_stack_collector");
		for (int i = 0; i < 5; i++) {
			assertTrue(player.equipToInventoryOnly(festival(MineTownLanternSpawns.itemData(), 1)));
		}
		assertEquals(1, player.getAllEquipped(MineTownLanternSpawns.LANTERN_NAME).size());
		assertTrue(player.isEquippedWithItemdata(MineTownLanternSpawns.LANTERN_NAME,
				MineTownLanternSpawns.itemData(), 5));
		assertFalse(player.isEquippedWithItemdata(MineTownLanternSpawns.LANTERN_NAME,
				MineTownLanternSpawns.itemData(), 6));
	}

	private static int nextItemId = 1000;
	private static final String[] BLOCKED_ZONES = {
		"int_zakopane_mill_0", "int_zakopane_mill_1",
		"6_zakopane_clouds", "alt_6_zakopane_clouds"
	};

	@Test
	public void restoresRingWithoutForbiddenTargetOrLossOfBindingAndCooldown() throws IOException {
		for (final String zone : BLOCKED_ZONES) {
			for (final boolean active : new boolean[] { false, true }) {
				final RingOfTeleportation saved = savedRing(zone, active);
				final Item restored = new ItemTransformer().transform(persisted(saved));
				assertCleared(restored);
				assertEquals("ring-migration-test", restored.getBoundTo());
				assertEquals(123456789, restored.getInt("frequency"));
				assertEquals(98765, restored.getInt("logid"));
				assertCleared(new ItemTransformer().transform(persisted(restored)));
			}
		}
	}

	@Test
	public void leavesOtherSavedDestinationsIntact() throws IOException {
		for (final String zone : new String[] { "0_semos_plains_n", "7_kikareukin_clouds", "0_zakopane_se" }) {
			final RingOfTeleportation restored = (RingOfTeleportation) new ItemTransformer()
					.transform(persisted(savedRing(zone, true)));
			assertEquals(zone + " 10 20", restored.getItemData());
			assertEquals(1, restored.getInt("amount"));
			assertEquals(1, restored.getInt("state"));
			assertEquals(123456789, restored.getInt("frequency"));
		}
	}

	@Test
	public void loginCleansBagEquippedBankAndNestedRings() throws IOException {
		final Player player = PlayerTestHelper.createPlayer("ring-migration-test");
		player.getSlot("bag").add(persisted(savedRing(BLOCKED_ZONES[0], true)));
		player.getSlot("finger").add(persisted(savedRing(BLOCKED_ZONES[1], true)));
		for (final Banks bank : Banks.values()) {
			final String name = bank.getSlotName();
			if (!player.hasSlot(name)) {
				player.addSlot(new RPSlot(name));
			}
			player.getSlot(name).add(persisted(savedRing(BLOCKED_ZONES[2], true)));
		}
		final Item container = SingletonRepository.getEntityManager()
				.getItem("skórzana zbroja", ItemCreationContext.restore());
		container.addSlot(new RPSlot("content"));
		container.getSlot("content").add(savedRing(BLOCKED_ZONES[3], true));
		player.getSlot("bag").add(persisted(container));

		new PlayerTransformer().loadItemsIntoSlots(player);

		assertEquals(2, player.getSlot("bag").size());
		assertCleared((Item) player.getSlot("bag").getFirst());
		assertCleared((Item) player.getSlot("finger").getFirst());
		for (final Banks bank : Banks.values()) {
			assertEquals(1, player.getSlot(bank.getSlotName()).size());
			assertCleared((Item) player.getSlot(bank.getSlotName()).getFirst());
		}
		boolean checkedNestedRing = false;
		for (final RPObject object : player.getSlot("bag")) {
			if (object.hasSlot("content")) {
				assertEquals(1, object.getSlot("content").size());
				assertCleared((Item) object.getSlot("content").getFirst());
				checkedNestedRing = true;
			}
		}
		assertTrue("The nested ring must remain in its container", checkedNestedRing);
	}

	private static RingOfTeleportation savedRing(final String zone, final boolean active) {
		final RingOfTeleportation ring = (RingOfTeleportation) SingletonRepository.getEntityManager()
				.getItem("pierścień powrotu", ItemCreationContext.restore());
		if (active) {
			ring.activeRing();
		}
		ring.setItemData(zone + " 10 20");
		ring.setBoundTo("ring-migration-test");
		ring.put("frequency", 123456789);
		ring.put("logid", 98765);
		return ring;
	}

	private static void assertCleared(final Item item) {
		assertNotNull(item);
		assertTrue(item instanceof RingOfTeleportation);
		final RingOfTeleportation ring = (RingOfTeleportation) item;
		assertNull(ring.getItemData());
		assertEquals(0, ring.getInt("amount"));
		assertEquals(0, ring.getInt("state"));
		assertEquals("", ring.getSavedPositionForTooltip());
	}

	private static RPObject persisted(final Item item) throws IOException {
		if (!item.has("id")) {
			item.setID(new RPObject.ID(nextItemId++, "ring_migration_test"));
		}
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		item.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		final RPObject result = new RPObject();
		result.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
		return result;
	}
}
