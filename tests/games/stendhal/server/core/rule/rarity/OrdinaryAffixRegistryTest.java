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
package games.stendhal.server.core.rule.rarity;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.entity.item.BreakableWeapon;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.game.DetailLevel;
import marauroa.common.game.RPObject;
import marauroa.common.net.InputSerializer;
import marauroa.common.net.OutputSerializer;
import utilities.RPClass.ItemTestHelper;

public class OrdinaryAffixRegistryTest {
	@BeforeClass public static void setup() { ItemTestHelper.generateRPClasses(); }
	private Item item(final String type) { return new Item("test", type, "test", null); }
	private ItemAffixDefinition definition(final String id) {
		final ItemAffixDefinition definition = ItemAffixRegistry.getInstance().get(id);
		assertNotNull("Missing agreed affix: " + id, definition);
		return definition;
	}
	@Test public void prudenceFitsEveryNonWeaponEquipmentSlot() {
		final ItemAffixDefinition affix = definition("potion_conservation");
		for (final String type : new String[] {"armor","shield","helmet","cloak","boots","legs","glove","belt","ring","necklace"})
			assertTrue(type, affix.isEligible(item(type)));
		assertFalse(affix.isEligible(item("sword")));
		assertFalse(affix.isEligible(item("food")));
	}
	@Test public void advantageAndOtherAffixesKeepTheirAgreedEquipmentRoles() {
		final ItemAffixDefinition advantage = definition("single_combat_bonus");
		for (final String type : new String[] {"armor","shield","helmet","legs","boots"}) assertTrue(type, advantage.isEligible(item(type)));
		assertFalse(advantage.isEligible(item("sword")));
		assertTrue(definition("kill_recovery").isEligible(item("glove")));
		assertTrue(definition("kill_recovery").isEligible(item("belt")));
		assertFalse(definition("kill_recovery").isEligible(item("ring")));
		assertTrue(definition("coin_bonus").isEligible(item("necklace")));
		assertTrue(definition("coin_bonus").isEligible(item("cloak")));
		assertFalse(definition("coin_bonus").isEligible(item("axe")));
	}
	@Test public void careNeedsAnActualPositiveWeaponDurabilityAndDoesNotWasteEquipmentSlots() {
		final ItemAffixDefinition care = definition("durability_conservation");
		final Map<String,String> attributes = new HashMap<>(); attributes.put("durability","1000");
		final Item weapon = new BreakableWeapon("test", "sword", "test", attributes);
		assertTrue(care.isEligible(weapon));
		assertTrue("Przemir preserves durable weapon data on its calculation copy", care.isEligible(new Item(weapon)));
		assertFalse(care.isEligible(item("sword")));
		assertFalse(care.isEligible(item("glove")));
		weapon.put("durability",0); assertFalse(care.isEligible(weapon));
	}
	@Test public void rollsUseTheAgreedRangesWithoutChangingBaseStatsOrDuplicatingSlots() {
		final String[] ids = {"kill_recovery","potion_conservation","single_combat_bonus","coin_bonus","durability_conservation"};
		final String[] types = {"belt","ring","armor","cloak","sword"};
		final double[] min = {50,.05,.03,.03,.10}, max = {100,.08,.05,.06,.20};
		for (int i=0;i<ids.length;i++) for (int seed=0;seed<100;seed++) {
			final Item item = item(types[i]); if(i==4) item.put("durability",1000);
			item.put("def",20); item.put("atk",15);
			final ItemAffixDefinition affix = definition(ids[i]);
			assertFalse(affix.hasMaterializedAttribute());
			assertTrue(affix.apply(item,new Random(seed)));
			final double value = Double.parseDouble(ItemAffixState.getValues(item).get(ids[i]));
			assertTrue(value>=min[i] && value<=max[i]);
			assertFalse(affix.isEligible(item));
			assertEquals(20,item.getInt("def")); assertEquals(15,item.getInt("atk"));
		}
	}

	@BeforeClass
	public static void initialize() {
		MockStendlRPWorld.get();
	}

	@Test
	public void allFiveAffixesAreRegisteredInTheirOwnRarityPools() {
		assertNotNull(ItemAffixRegistry.getInstance().get("steady_hand"));
		assertNotNull(ItemAffixRegistry.getInstance().get("poison_potency"));
		assertNotNull(LegendaryItemAffixRegistry.getInstance().get("legendary_defense_circle"));
		assertNotNull(LegendaryItemAffixRegistry.getInstance().get("legendary_hunters_pace"));
		assertNotNull(LegendaryItemAffixRegistry.getInstance().get("legendary_last_stand"));
	}

	@Test
	public void steadyHandRaisesOnlyTheMinimumAndNeverChangesTheMaximum() {
		final Item weapon = weapon(100, 160);
		weapon.put(ItemAffixState.ATTRIBUTE, "steady_hand", "0.10");
		assertEquals(110, weapon.getDamageMin());
		assertEquals(160, weapon.getDamageMax());
		final Item narrow = weapon(100, 105);
		narrow.put(ItemAffixState.ATTRIBUTE, "steady_hand", "0.10");
		assertEquals(105, narrow.getDamageMin());
		assertEquals(105, narrow.getDamageMax());
	}

	@Test
	public void mapOnlyAffixesSurviveFullSerializationAndRestoreWithoutNewAttributes() throws Exception {
		final Item original = weapon(100, 160);
		assertTrue(AdditionalCombatAffixDefinition.STEADY_HAND.apply(original, new Random(2)));
		final String rolled = original.getMap(ItemAffixState.ATTRIBUTE).get("steady_hand");
		assertFalse(original.has("steady_hand"));
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		original.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		final RPObject saved = (RPObject) new InputSerializer(new ByteArrayInputStream(bytes.toByteArray()))
				.readObject(new RPObject());
		final Item restored = weapon(100, 160);
		ItemAffixState.restore(restored, saved);
		assertEquals(rolled, restored.getMap(ItemAffixState.ATTRIBUTE).get("steady_hand"));
		assertFalse(restored.has("steady_hand"));
		assertEquals(original.getDamageMin(), restored.getDamageMin());
	}

	@Test
	public void equipmentEligibilityMatchesTheProposedSlotsAndDoesNotRepeatAnAffix() {
		assertTrue(AdditionalCombatAffixDefinition.POISON_POTENCY.isEligible(item("glove")));
		assertFalse(AdditionalCombatAffixDefinition.POISON_POTENCY.isEligible(item("boots")));
		assertTrue(AdditionalCombatAffixDefinition.DEFENSE_CIRCLE.isEligible(item("armor")));
		assertTrue(AdditionalCombatAffixDefinition.DEFENSE_CIRCLE.isEligible(item("shield")));
		assertFalse(AdditionalCombatAffixDefinition.DEFENSE_CIRCLE.isEligible(item("ring")));
		final Item boots = item("boots");
		assertTrue(AdditionalCombatAffixDefinition.HUNTERS_RESOLVE.apply(boots, new Random(1)));
		assertFalse(AdditionalCombatAffixDefinition.HUNTERS_RESOLVE.isEligible(boots));
		assertFalse(AdditionalCombatAffixDefinition.HUNTERS_RESOLVE.isEligible(item("cloak")));
		assertTrue(AdditionalCombatAffixDefinition.LAST_STAND.isEligible(item("belt")));
		assertTrue(AdditionalCombatAffixDefinition.LAST_STAND.isEligible(item("gloves")));
		assertFalse(AdditionalCombatAffixDefinition.LAST_STAND.isEligible(item("helmet")));
	}

	private Item weapon(final int minimum, final int maximum) {
		final Map<String, String> attributes = new HashMap<>();
		attributes.put("damage_min", Integer.toString(minimum));
		attributes.put("damage_max", Integer.toString(maximum));
		return new Item("range test", "sword", "test", attributes);
	}

	@Test
	public void resistancesShareOneQuarterOfThePoolRatherThanOneChanceEach() {
		int resistances = 0;
		for (int seed = 0; seed < 4000; seed++) {
			final Item item = new Item("test", "boots", "test", null);
			item.setRarity(ItemRarity.RARE);
			final List<String> rolls = new ItemAffixGenerator(new Random(1)).generate(item,
					ItemCreationContext.builder(ItemCreationContext.Source.ADMIN).generateAffixes(true)
							.withAffixSeed(new Random(seed).nextLong()).build());
			assertEquals(1, rolls.size());
			if (rolls.get(0).startsWith("resist_")) resistances++;
		}
		assertTrue("Resistance frequency: " + resistances, resistances > 850 && resistances < 1150);
	}

	@Test
	public void rerollsUseTheSameResistanceFamilyWeight() {
		int resistances = 0;
		for (int seed = 0; seed < 4000; seed++) {
			final Item item = new Item("test", "boots", "test", null);
			item.put(ItemAffixState.ATTRIBUTE, "potion_conservation", "0.05");
			final Item replacement = new ItemAffixRerollService(new Random(new Random(seed).nextLong()))
					.replacement(item, "potion_conservation");
			assertNotNull(replacement);
			assertEquals(1, ItemAffixState.getValues(replacement).size());
			if (ItemAffixState.getValues(replacement).keySet().iterator().next().startsWith("resist_")) resistances++;
		}
		assertTrue("Reroll resistance frequency: " + resistances, resistances > 850 && resistances < 1200);
	}

	@Test
	public void selectionIsSeededUniqueAndKeepsTheWholeEligiblePool() {
		final Item item = new Item("test", "boots", "test", null);
		final List<ItemAffixDefinition> pool = ItemAffixRegistry.getInstance().getEligible(item);
		final List<ItemAffixDefinition> first = OrdinaryAffixSelection.order(pool, new Random(123));
		assertEquals(first, OrdinaryAffixSelection.order(pool, new Random(123)));
		assertEquals(new HashSet<>(pool), new HashSet<>(first));
		assertEquals(pool.size(), first.size());
	}

	@Test
	public void resistanceOnlyPoolDoesNotDropEligibleOptions() {
		final Item item = new Item("test", "boots", "test", null);
		final List<ItemAffixDefinition> pool = ItemAffixRegistry.getInstance().getEligible(item);
		pool.removeIf(definition -> !definition.getId().startsWith("resist_"));
		assertFalse(pool.isEmpty());
		assertEquals(new HashSet<>(pool), new HashSet<>(OrdinaryAffixSelection.order(pool, new Random(3))));
	}

	@Test
	public void survivalAndWoundAffixesRollOnlyOnApprovedItemsAndSurviveRestoring() {
		final String[][] cases = {
			{"bleed_potency", "0.15", "0.25", "sword,axe,glove,gloves"},
			{"vigilance", "0.08", "0.12", "helmet,cloak"},
			{"ammo_conservation", "0.10", "0.20", "ranged"},
			{"legendary_inevitability", "1", "1", "sword,axe,ranged,wand"},
			{"legendary_iron_resolve", "1", "1", "armor,belt,belts"}
		};
		for (String[] row : cases) {
			final ItemAffixDefinition definition = row[0].startsWith("legendary_")
					? LegendaryItemAffixRegistry.getInstance().get(row[0])
					: ItemAffixRegistry.getInstance().get(row[0]);
			assertNotNull(row[0], definition);
			for (String type : row[3].split(",")) {
				final Item item = new Item("new affix item", type, "test", null);
				assertTrue(row[0] + " on " + type, definition.apply(item, new Random(19)));
				final double value = Double.parseDouble(ItemAffixState.getValues(item).get(row[0]));
				assertTrue(value >= Double.parseDouble(row[1]) && value <= Double.parseDouble(row[2]));
				assertFalse(definition.apply(item, new Random(20)));
				final Item restored = new Item("new affix item", type, "test", null);
				ItemAffixState.restore(restored, item);
				assertEquals(ItemAffixState.getValues(item), ItemAffixState.getValues(restored));
			}
			assertFalse(definition.isEligible(new Item("ring", "ring", "test", null)));
		}
	}
	@Test
	public void newBonusesBelongToTheirApprovedRarityPools() {
		for (String id : new String[] {"armor_crushing", "critical_hardening"}) {
			assertNotNull(id, ItemAffixRegistry.getInstance().get(id));
		}
		for (String id : new String[] {"legendary_cleave", "legendary_tenacity",
				"legendary_breach", "legendary_quick_recovery"}) {
			assertNotNull(id, LegendaryItemAffixRegistry.getInstance().get(id));
		}
	}

	@Test
	public void eligibleAffixesKeepTheirExactRollAfterRestoreAndDoNotRollOnJewellery() {
		for (CombatAffixDefinition definition : CombatAffixDefinition.values()) {
			String itemClass = definition == CombatAffixDefinition.QUICK_RECOVERY ? "helmet"
					: definition == CombatAffixDefinition.HARDENING ? "armor" : "sword";
			Item saved = new Item("expanded affix", itemClass, "test", null);
			assertTrue(definition.getId(), definition.apply(saved, new Random(7)));
			assertFalse("one affix cannot be rolled twice", definition.apply(saved, new Random(8)));
			ItemAffixState.record(saved, definition);
			Item restored = new Item("expanded affix", itemClass, "test", null);
			ItemAffixState.restore(restored, saved);
			assertEquals(saved.get(definition.getAttribute()), restored.get(definition.getAttribute()));
			assertEquals(ItemAffixState.getValues(saved), ItemAffixState.getValues(restored));
			assertFalse(definition.getId(), definition.isEligible(new Item("ring", "ring", "test", null)));
		}
	}

	@Test
	public void lifeTideAndQuickRecoveryOnlyRollOnTheirApprovedEquipment() {
		final ItemAffixDefinition lifeTide = LegendaryItemAffixRegistry.getInstance()
				.get("legendary_life_tide");
		final ItemAffixDefinition quickRecovery = CombatAffixDefinition.QUICK_RECOVERY;
		for (final String itemClass : new String[] {"armor", "helmet", "belt", "belts", "cloak",
				"shield", "legs", "boots", "glove", "gloves", "ring", "necklace", "sword"}) {
			final Item item = new Item("affix pool gear", itemClass, "test", null);
			final boolean lifeTideAllowed = "armor".equals(itemClass) || "helmet".equals(itemClass)
					|| "belt".equals(itemClass) || "belts".equals(itemClass);
			final boolean quickRecoveryAllowed = "helmet".equals(itemClass) || "cloak".equals(itemClass);
			assertEquals("Life Tide on " + itemClass, lifeTideAllowed, lifeTide.isEligible(item));
			assertEquals("Quick Recovery on " + itemClass, quickRecoveryAllowed, quickRecovery.isEligible(item));
			assertEquals(lifeTideAllowed, LegendaryItemAffixRegistry.getInstance().getEligible(item).contains(lifeTide));
			assertEquals(quickRecoveryAllowed, LegendaryItemAffixRegistry.getInstance().getEligible(item).contains(quickRecovery));
		}
	}

	@Test
	public void olderSignaturesRemainRestorableOutsideTheirNewRollPools() {
		for (final String id : new String[] {"legendary_life_tide", "legendary_quick_recovery"}) {
			final ItemAffixDefinition definition = LegendaryItemAffixRegistry.getInstance().get(id);
			final Item saved = new Item("older signature gear", "boots", "test", null);
			saved.put(id, 1.0);
			ItemAffixState.record(saved, definition);
			final Item restored = new Item("older signature gear", "boots", "test", null);
			ItemAffixState.restore(restored, saved);
			assertEquals(1.0, restored.getDouble(id), 0.0);
			assertEquals(ItemAffixState.getValues(saved), ItemAffixState.getValues(restored));
			assertFalse(definition.isEligible(restored));
		}
	}
}
