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
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.transformer.ItemTransformer;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.item.StatusResistantItem;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.status.StatusType;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.game.DetailLevel;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;
import marauroa.common.net.InputSerializer;
import marauroa.common.net.OutputSerializer;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class ItemAffixRerollServiceTest {
	@BeforeClass public static void setup() { MockStendlRPWorld.get(); ItemTestHelper.generateRPClasses(); }
	private ItemAffixRerollService service() { return new ItemAffixRerollService(new Random(42)); }
	@Test public void legendaryAffixesAlwaysFollowOrdinaryAffixes() {
		final Item item = new Item("test affix order", "armor", "test", Collections.emptyMap());
		final Map<String, String> values = new LinkedHashMap<>();
		values.put("resist_poisoned", "0.08");
		values.put("resist_shocked", "0.12");
		values.put("legendary_life_tide", "1");
		values.put("giant_slayer", "1");
		for (Map.Entry<String, String> value : values.entrySet()) item.put(ItemAffixState.ATTRIBUTE, value.getKey(), value.getValue());
		final java.util.List<String> ids = service().affixes(item);
		assertEquals(4, ids.size());
		assertEquals("legendary_life_tide", ids.get(ids.size() - 1));
	}
	private Player player() { return PlayerTestHelper.createPlayer("reroller"); }
	private Item sword() {
		final Item item = new Item("test reroll", "sword", "test", Collections.singletonMap("atk", "12"));
		item.setEquipableSlots(Arrays.asList("bag", "rhand")); item.setRarity(ItemRarity.LEGENDARY);
		item.put("max_improves", 3); item.setUpgradeLevel(2);
		item.put("damage_min", 10); item.put("damage_max", 14); item.put("rate", 5);
		item.put("bound", "reroller"); item.setRarityModifier("atk", 1.25);
		apply(item, "accuracy_bonus"); apply(item, "critical_chance"); apply(item, "legendary_deep_wounds");
		return item;
	}
	private void apply(final Item item, final String id) {
		final ItemAffixDefinition def = ItemAffixRerollService.definition(id);
		assertTrue(def.apply(item, new Random(2))); ItemAffixState.record(item, def);
	}
	private void stones(final Player player) {
		final StackableItem stone = new StackableItem(ItemAffixRerollService.STONE, "resource", "transformation_stone", null);
		stone.setEquipableSlots(Collections.singletonList("bag")); stone.setQuantity(3); player.equipToInventoryOnly(stone);
	}
	@Test public void paidLegendaryRollNeverOffersTheSameFixedEffect() {
		for (int seed = 0; seed < 100; seed++) {
			final Player player = player();
			final Item item = sword();
			// Legacy saves may spell the same numeric value differently.
			item.put(ItemAffixState.ATTRIBUTE, "legendary_deep_wounds", seed % 2 == 0 ? "1" : "1.0");
			player.equipToInventoryOnly(item);
			stones(player);
			final ItemAffixRerollService service = new ItemAffixRerollService(new Random(seed));
			assertEquals("OFFER", service.roll(player, item, "legendary_deep_wounds",
					service.select(player, item, "legendary_deep_wounds")));
			final Map<String, String> offer = ItemAffixRerollService.state(item);
			assertNotEquals("Seed " + seed, "legendary_deep_wounds", offer.get("new_id"));
			assertEquals(0, service.stones(player));
		}
	}
	@Test public void ordinaryRerollsCanRetainTheAffixOnlyWithADifferentValue() {
		for (final String id : new String[] {"accuracy_bonus", "steady_hand"}) {
			final Item item = sword();
			if (!ItemAffixState.has(item, id)) apply(item, id);
			final double original = Double.parseDouble(ItemAffixState.getValues(item).get(id));
			boolean changedValue = false;
			for (int seed = 0; seed < 200; seed++) {
				final Item result = new ItemAffixRerollService(new Random(seed)).replacement(item, id);
				assertNotNull(result);
				if (ItemAffixState.has(result, id)) {
					assertNotEquals(id + " seed=" + seed, original,
							Double.parseDouble(ItemAffixState.getValues(result).get(id)), 0.0000001);
					changedValue = true;
				}
			}
			assertTrue("A different value of " + id + " must remain eligible", changedValue);
		}
	}
	@Test public void legendaryRollRequiresThreeStonesAndChargesOnlyOnce() {
		final Player p = player(); final Item item = sword(); p.equipToInventoryOnly(item); stones(p);
		StackableItem stack = null;
		for (final marauroa.common.game.RPObject object : p.getSlot("bag")) {
			if (object instanceof StackableItem) stack = (StackableItem) object;
		}
		assertNotNull(stack); stack.setQuantity(2);
		final ItemAffixRerollService s = service(); final String quote = s.select(p, item, "legendary_deep_wounds");
		assertEquals("MISSING_STONE", s.roll(p, item, "legendary_deep_wounds", quote));
		assertEquals(2, s.stones(p)); assertFalse(s.hasPending(item));
		stack.setQuantity(3);
		assertEquals("OFFER", s.roll(p, item, "legendary_deep_wounds", quote));
		assertEquals(0, s.stones(p));
		assertEquals("OFFER", s.roll(p, item, "legendary_deep_wounds", quote));
		assertEquals(0, s.stones(p));
		assertEquals("legendary_deep_wounds", item.getMap("tooltip_stats").get("rerolled_affix"));
		assertEquals("KEPT", s.finish(p, item, ItemAffixRerollService.state(item).get("token"), false));
		assertEquals("legendary_deep_wounds", item.getMap("tooltip_stats").get("rerolled_affix"));
	}

	@Test public void legendaryPaymentCanUseSeveralStoneStacks() {
		final Player p = player(); final Item item = sword(); p.equipToInventoryOnly(item);
		for (int i = 0; i < 3; i++) {
			final StackableItem stone = new StackableItem(ItemAffixRerollService.STONE, "resource", "transformation_stone", null);
			stone.setQuantity(1); p.getSlot("bag").add(stone);
		}
		final ItemAffixRerollService s = service();
		assertEquals("OFFER", s.roll(p, item, "legendary_deep_wounds", s.select(p, item, "legendary_deep_wounds")));
		assertEquals(0, s.stones(p));
	}

	@Test public void onlyTheBoundOwnerCanSpendTransformationStones() {
		final Player player = player();
		final Item item = sword();
		player.equipToInventoryOnly(item);
		final StackableItem foreign = new StackableItem(ItemAffixRerollService.STONE, "resource", "transformation_stone", null);
		foreign.setQuantity(3);
		foreign.setBoundTo("other_character");
		player.getSlot("bag").add(foreign);
		final ItemAffixRerollService service = service();
		final String quote = service.select(player, item, "legendary_deep_wounds");
		assertEquals(0, service.stones(player));
		assertEquals("MISSING_STONE", service.roll(player, item, "legendary_deep_wounds", quote));
		final StackableItem own = new StackableItem(ItemAffixRerollService.STONE, "resource", "transformation_stone", null);
		own.setQuantity(3);
		own.setBoundTo(player.getName());
		player.getSlot("bag").add(own);
		assertEquals(3, service.stones(player));
		assertEquals("OFFER", service.roll(player, item, "legendary_deep_wounds", quote));
		assertEquals(0, service.stones(player));
		assertEquals(3, foreign.getQuantity());
	}

	@Test public void paidOfferKeepsOldStatsUntilAcceptedAndCannotBeReplayed() {
		final Player player = player(); final Item item = sword(); player.equipToInventoryOnly(item); stones(player);
		final ItemAffixRerollService service = service(); final Map<String,String> before = ItemAffixState.getValues(item);
		final String token = service.select(player, item, "accuracy_bonus"); assertFalse(token.isEmpty());
		assertEquals("OFFER", service.roll(player,item,"accuracy_bonus",token)); assertEquals(2,service.stones(player));
		assertEquals(before,ItemAffixState.getValues(item)); assertTrue(service.validPending(player,item));
		final String offer = ItemAffixRerollService.state(item).get("token");
		assertEquals("OFFER",service.roll(player,item,"accuracy_bonus",token)); assertEquals(2,service.stones(player));
		assertEquals("ACCEPTED",service.finish(player,item,offer,true));
		assertEquals("INVALID_REQUEST",service.finish(player,item,offer,true)); assertEquals(2,service.stones(player));
		assertEquals(before.get("critical_chance"),ItemAffixState.getValues(item).get("critical_chance"));
		assertEquals(before.get("legendary_deep_wounds"),ItemAffixState.getValues(item).get("legendary_deep_wounds"));
		assertEquals(12,item.getInt("atk")); assertEquals(2,item.getUpgradeLevel()); assertEquals("reroller",item.get("bound"));
		assertEquals(ItemRarity.LEGENDARY,item.getRarity()); assertEquals(Double.valueOf(1.25),item.getRarityModifiers().get("atk"));
		assertEquals(ItemAffixRerollService.state(item).get("locked"), item.getMap("tooltip_stats").get("rerolled_affix"));
		assertEquals(3,ItemAffixState.getValues(item).size()); assertEquals(1,service.affixes(item).size());
	}
	@Test public void wrongTokenOrChangedItemCostsNothing() {
		final Player player=player(); final Item item=sword(); player.equipToInventoryOnly(item); stones(player);
		final ItemAffixRerollService s=service(); String token=s.select(player,item,"accuracy_bonus");
		assertEquals("INVALID_REQUEST",s.roll(player,item,"accuracy_bonus","wrong")); assertEquals(3,s.stones(player));
		item.put("atk",99); assertEquals("INVALID_REQUEST",s.roll(player,item,"accuracy_bonus",token)); assertEquals(3,s.stones(player));
	}
	@Test public void keepChargesOnceAndLocksTheOriginalSlot() {
		final Player p=player(); final Item item=sword(); p.equipToInventoryOnly(item); stones(p); final ItemAffixRerollService s=service();
		String token=s.select(p,item,"accuracy_bonus"); s.roll(p,item,"accuracy_bonus",token);
		assertEquals("KEPT",s.finish(p,item,ItemAffixRerollService.state(item).get("token"),false));
		assertEquals(Collections.singletonList("accuracy_bonus"),s.affixes(item)); assertEquals(2,s.stones(p));
		assertEquals("",s.select(p,item,"critical_chance"));
	}
	@Test public void savedOfferSurvivesCopyAndServiceRestart() {
		final Player p=player(); final Item item=sword(); p.equipToInventoryOnly(item); stones(p); final ItemAffixRerollService s=service();
		s.roll(p,item,"accuracy_bonus",s.select(p,item,"accuracy_bonus"));
		final String token=ItemAffixRerollService.state(item).get("token");
		final Item restored=new Item(item); item.getContainerSlot().remove(item.getID()); p.equipToInventoryOnly(restored);
		final ItemAffixRerollService restarted=service(); assertTrue(restarted.validPending(p,restored));
		assertEquals("ACCEPTED",restarted.finish(p,restored,token,true)); assertEquals(2,restarted.stones(p));
	}
	@Test public void changedPaidOfferCannotApplyButCanBeKept() {
		final Player p=player(); final Item item=sword(); p.equipToInventoryOnly(item); stones(p); final ItemAffixRerollService s=service();
		s.roll(p,item,"accuracy_bonus",s.select(p,item,"accuracy_bonus")); final String token=ItemAffixRerollService.state(item).get("token");
		item.put("atk",55); assertEquals("CHANGED_ITEM",s.finish(p,item,token,true)); assertEquals(55,item.getInt("atk"));
		assertEquals("KEPT",s.finish(p,item,token,false));
	}
	@Test public void removingFlatAttackRestoresOwnAttackAndLifestealRestoresOwnValue() {
		final Item ring=new Item("ring","ring","test",Collections.singletonMap("atk","4")); apply(ring,"flat_attack_bonus");
		ItemAffixRerollService.remove(ring,"flat_attack_bonus"); assertEquals(4,ring.getInt("atk")); assertFalse(ring.has("flat_attack_bonus"));
		final Item life=new Item("life","sword","test",Collections.singletonMap("lifesteal","0.03"));
		life.put("lifesteal",0.08); life.put(ItemAffixState.ATTRIBUTE,"lifesteal","0.05");
		ItemAffixRerollService.remove(life,"lifesteal"); assertEquals(0.03,life.getDouble("lifesteal"),0.000001);
	}
	@Test public void signatureAndMapOnlySlotsStayInTheirOwnPool() {
		final Item item=sword(); final ItemAffixRerollService s=service();
		for(int i=0;i<100;i++) {
			final Item rerolled=s.replacement(item,"legendary_deep_wounds");
			assertEquals(""+i,3,ItemAffixState.getValues(rerolled).size());
			int signatures=0; for(String id:ItemAffixState.getValues(rerolled).keySet()) if(LegendaryItemAffixRegistry.getInstance().get(id)!=null) signatures++;
			assertEquals(1,signatures);
		}
		apply(item,"steady_hand"); final Item replaced=s.replacement(item,"steady_hand"); assertEquals(4,ItemAffixState.getValues(replaced).size());
		assertFalse(replaced.has("steady_hand"));
	}
	@Test public void boundEquipmentCannotBeChangedByAnotherCharacter() {
		final Player other = PlayerTestHelper.createPlayer("other_reroller");
		final Item item = sword(); other.equipToInventoryOnly(item); stones(other);
		final ItemAffixRerollService s = service();
		assertEquals("", s.select(other, item, "accuracy_bonus"));
		assertEquals("INVALID_ITEM", s.roll(other, item, "accuracy_bonus", "anything"));
		assertEquals(3, s.stones(other));
	}
	@Test public void transferredPendingOfferCanOnlyBeDiscardedByItsNewOwner() {
		final Player first = player(); final Item item = sword(); item.remove("bound");
		first.equipToInventoryOnly(item); stones(first); final ItemAffixRerollService s = service();
		s.roll(first, item, "accuracy_bonus", s.select(first, item, "accuracy_bonus"));
		final String token = ItemAffixRerollService.state(item).get("token");
		final Map<String, String> original = ItemAffixState.getValues(item);
		final Player recipient = PlayerTestHelper.createPlayer("recipient_reroller");
		item.getContainerSlot().remove(item.getID()); recipient.equipToInventoryOnly(item);
		assertSame(item, s.pending(recipient));
		assertFalse(s.validPending(recipient, item));
		assertEquals("CHANGED_ITEM", s.finish(recipient, item, token, true));
		assertEquals("KEPT", s.finish(recipient, item, token, false));
		assertEquals(original, ItemAffixState.getValues(item));
		assertFalse(s.hasPending(item));
		assertEquals(Collections.singletonList("accuracy_bonus"), s.affixes(item));
	}
	@Test public void nativeStatusResistanceRemainsIneligibleDuringRerolls() {
		final StatusResistantItem ring = new StatusResistantItem("native resistance ring", "ring", "test", Collections.singletonMap("atk", "2"));
		ring.initializeStatusResistancesList(Collections.singletonMap(StatusType.POISONED, 0.5));
		apply(ring, "flat_attack_bonus"); final ItemAffixRerollService s = service();
		for (int attempt = 0; attempt < 150; attempt++) {
			final Item replacement = s.replacement(ring, "flat_attack_bonus");
			assertFalse("Authored resistance must stay outside the random pool", ItemAffixState.has(replacement, "resist_poisoned"));
		}
	}
	@Test public void lockAndPaidMetadataSurviveSnapshotAndTransferCancelsPending() {
		final Player p=player(); final Item item=sword(); p.equipToInventoryOnly(item); stones(p); final ItemAffixRerollService s=service();
		s.roll(p,item,"accuracy_bonus",s.select(p,item,"accuracy_bonus"));
		final Item saved=sword(); ItemRaritySnapshot.restore(saved,ItemRaritySnapshot.encode(item));
		assertEquals(ItemAffixRerollService.state(item),ItemAffixRerollService.state(saved));
		final Item target=new Item("new weapon","sword","test",Collections.singletonMap("atk","20"));
		target.setEquipableSlots(Arrays.asList("bag","rhand"));
		ItemRarityTransferSnapshot.apply(target,ItemRarityTransferSnapshot.encode(item));
		assertEquals("accuracy_bonus",ItemAffixRerollService.state(target).get("locked")); assertFalse(s.hasPending(target));
	}
	@Test public void oldTransferAndQuestSnapshotsStillRestoreWithoutRerollMetadata() {
		final Item source = sword();
		final byte[] transfer = java.util.Base64.getUrlDecoder().decode(ItemRarityTransferSnapshot.encode(source));
		transfer[0] = 1;
		final String legacyTransfer = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(transfer, transfer.length - 2));
		final Item target = new Item("legacy upgraded sword", "sword", "test", Collections.singletonMap("atk", "20"));
		ItemRarityTransferSnapshot.apply(target, legacyTransfer);
		assertEquals(ItemAffixState.getValues(source), ItemAffixState.getValues(target));
		assertTrue(ItemAffixRerollService.state(target).isEmpty());
		final byte[] quest = java.util.Base64.getUrlDecoder().decode(ItemRaritySnapshot.encode(source));
		quest[0] = 3;
		final String legacyQuest = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(quest, quest.length - 4));
		final Item restored = sword();
		ItemRaritySnapshot.restore(restored, legacyQuest);
		assertEquals(ItemAffixState.getValues(source), ItemAffixState.getValues(restored));
		assertTrue(ItemAffixRerollService.state(restored).isEmpty());
	}

	private Item item(final Player player, final ItemRarity rarity, final String id) {
		player.getSlot("bag").setCapacity(30);
		final Item item = new Item("payment test sword", "sword", "test", Collections.singletonMap("atk", "12"));
		item.setEquipableSlots(Collections.singletonList("bag"));
		item.setRarity(rarity);
		final ItemAffixDefinition definition = ItemAffixRerollService.definition(id);
		assertTrue(definition.apply(item, new Random(2)));
		ItemAffixState.record(item, definition);
		player.equipToInventoryOnly(item);
		return item;
	}

	private StackableItem resource(final Player player, final String name, final int quantity) {
		final StackableItem resource = new StackableItem(name, "money".equals(name) ? "money" : "resource",
				ItemAffixRerollService.STONE.equals(name) ? "transformation_stone" : "test", null);
		resource.setQuantity(quantity);
		player.getSlot("bag").add(resource);
		return resource;
	}

	private void keep(final ItemAffixRerollService service, final Player player, final Item item, final String id) {
		assertEquals("OFFER", service.roll(player, item, id, service.select(player, item, id)));
		assertEquals("KEPT", service.finish(player, item, ItemAffixRerollService.state(item).get("token"), false));
	}

	private Map<String, Integer> price(final Object... resources) {
		final Map<String, Integer> result = new LinkedHashMap<String, Integer>();
		for (int index = 0; index < resources.length; index += 2) result.put((String) resources[index], (Integer) resources[index + 1]);
		return result;
	}

	private Map<String, StackableItem> fund(final Player player, final Map<String, Integer> price, final int surplus) {
		final Map<String, StackableItem> result = new LinkedHashMap<String, StackableItem>();
		for (final Map.Entry<String, Integer> entry : price.entrySet()) result.put(entry.getKey(), resource(player, entry.getKey(), entry.getValue() + surplus));
		return result;
	}

	private void assertUntouched(final Map<String, StackableItem> stacks, final Map<String, Integer> price) {
		for (final Map.Entry<String, StackableItem> entry : stacks.entrySet()) assertEquals(entry.getKey(), (int) price.get(entry.getKey()), entry.getValue().getQuantity());
	}

	private Map<String, Integer> ordinaryPrice(final ItemRarity rarity) {
		switch (rarity) {
		case RARE:
			return price("sztabka srebra", 64, "sztabka złota", 32, "kieł tygrysi", 24, "pazury tygrysie", 24, "skóra tygrysa", 16, "money", 80000);
		case EPIC:
			return price("sztabka złota", 48, "sztabka platyny", 24, "pióro anioła", 24, "pióro archanioła", 16, "kieł smoka", 8, "money", 200000);
		case LEGENDARY:
			return price("sztabka mithrilu", 32, "sztabka czarnego żelaza", 24, "pióro serafina", 10, "pióro cherubina", 3, "pióro lilith", 3, "money", 400000);
		default:
			return price("sztabka żelaza", 80, "kieł wilczy", 32, "pazury wilcze", 32, "skóra zwierzęca", 24, "money", 20000);
		}
	}

	@Test public void repeatPricesRequireTheFullRaritySpecificIngotsAndMonsterMaterials() {
		for (final ItemRarity rarity : ItemRarity.values()) {
			final Player player = PlayerTestHelper.createPlayer("price_balance");
			final Item item = item(player, rarity, "accuracy_bonus");
			item.put(ItemAffixRerollService.ATTRIBUTE, "locked", "accuracy_bonus");
			assertEquals(rarity.toString(), ordinaryPrice(rarity), ItemAffixRerollService.cost(item, "accuracy_bonus"));
		}
	}

	@Test public void keepingFirstRollUnlocksMaterialPaymentForEveryItemRarity() {
		for (final ItemRarity rarity : ItemRarity.values()) {
			final Player player = PlayerTestHelper.createPlayer("payment_reroller");
			final Item item = item(player, rarity, "accuracy_bonus");
			final ItemAffixRerollService service = new ItemAffixRerollService(new Random(42));
			final StackableItem stones = resource(player, ItemAffixRerollService.STONE, 4);
			keep(service, player, item, "accuracy_bonus");
			final Map<String, StackableItem> materials = fund(player, ordinaryPrice(rarity), 1);
			keep(service, player, item, "accuracy_bonus");
			assertEquals(rarity.toString(), 3, stones.getQuantity());
			for (final StackableItem stack : materials.values()) assertEquals(rarity.toString(), 1, stack.getQuantity());
		}
	}

	@Test public void legendaryAffixRepeatsUseReducedFeatherCostsAndOneRareFang() {
		final Player player = PlayerTestHelper.createPlayer("legendary_payment");
		final Item item = item(player, ItemRarity.LEGENDARY, "legendary_deep_wounds");
		final ItemAffixRerollService service = new ItemAffixRerollService(new Random(42));
		resource(player, ItemAffixRerollService.STONE, 3);
		keep(service, player, item, "legendary_deep_wounds");
		final Map<String, Integer> price = price("sztabka mithrilu", 96, "sztabka czarnego żelaza", 72, "pióro serafina", 29, "pióro cherubina", 10, "pióro lilith", 10, "kieł złotej kostuchy", 1, "money", 1200000);
		assertEquals(price, ItemAffixRerollService.cost(item, "legendary_deep_wounds"));
		final Map<String, StackableItem> materials = fund(player, price, 1);
		keep(service, player, item, "legendary_deep_wounds");
		assertEquals(0, service.stones(player));
		for (final StackableItem stack : materials.values()) assertEquals(1, stack.getQuantity());
	}

	@Test public void missingLastResourceDoesNotPartiallyConsumeAnything() {
		final Player player = PlayerTestHelper.createPlayer("missing_payment");
		final Item item = item(player, ItemRarity.RARE, "accuracy_bonus");
		final ItemAffixRerollService service = new ItemAffixRerollService(new Random(42));
		resource(player, ItemAffixRerollService.STONE, 1);
		keep(service, player, item, "accuracy_bonus");
		final Map<String, Integer> price = new LinkedHashMap<String, Integer>(ItemAffixRerollService.cost(item, "accuracy_bonus"));
		price.put("money", price.get("money") - 1);
		final Map<String, StackableItem> materials = fund(player, price, 0);
		final String token = service.select(player, item, "accuracy_bonus");
		assertEquals("MISSING_MATERIALS", service.roll(player, item, "accuracy_bonus", token));
		assertUntouched(materials, price);
		assertFalse(service.hasPending(item));
	}

	@Test public void paymentCountsOnlyCarriedOwnedStackableResourcesIncludingNestedStacks() {
		final Player player = PlayerTestHelper.createPlayer("nested_payment");
		player.getSlot("bag").setCapacity(30);
		final Item item = item(player, ItemRarity.COMMON, "accuracy_bonus");
		final ItemAffixRerollService service = new ItemAffixRerollService(new Random(42));
		resource(player, ItemAffixRerollService.STONE, 1);
		keep(service, player, item, "accuracy_bonus");
		final Item bag = new Item("payment bag", "container", "test", Collections.emptyMap());
		bag.addSlot(new RPSlot("content"));
		player.getSlot("bag").add(bag);
		final Map<String, Integer> otherMaterials = new LinkedHashMap<String, Integer>(ItemAffixRerollService.cost(item, "accuracy_bonus"));
		final int ironCost = otherMaterials.remove("sztabka żelaza");
		final StackableItem nestedIron = resource(player, "sztabka żelaza", ironCost - 4);
		player.getSlot("bag").remove(nestedIron.getID());
		bag.getSlot("content").add(nestedIron);
		final StackableItem boundIron = resource(player, "sztabka żelaza", 4);
		boundIron.setBoundTo(player.getName());
		final StackableItem foreignIron = resource(player, "sztabka żelaza", 90);
		foreignIron.setBoundTo("someone_else");
		final StackableItem bankIron = resource(player, "sztabka żelaza", 70);
		player.getSlot("bag").remove(bankIron.getID());
		player.getSlot("bank").add(bankIron);
		final Item fakeIron = new Item("sztabka żelaza", "resource", "test", Collections.emptyMap());
		player.getSlot("bag").add(fakeIron);
		final StackableItem wrongClass = new StackableItem("sztabka żelaza", "food", "test", null);
		wrongClass.setQuantity(80);
		player.getSlot("bag").add(wrongClass);
		fund(player, otherMaterials, 0);
		assertEquals(ironCost, service.count(player, "sztabka żelaza"));
		assertTrue(service.canPay(player, item, "accuracy_bonus"));
		assertEquals("READY", service.priceStatus(player, item, "accuracy_bonus"));
		keep(service, player, item, "accuracy_bonus");
		assertEquals(0, service.count(player, "sztabka żelaza"));
		for (final String name : otherMaterials.keySet()) assertEquals(name, 0, service.count(player, name));
		assertEquals(90, foreignIron.getQuantity());
		assertEquals(70, bankIron.getQuantity());
		assertEquals(80, wrongClass.getQuantity());
		assertSame(player, fakeIron.getContainer());
		assertSame(player, bag.getContainer());
	}

	@Test public void firstUnlockRejectsWrongStoneClassAndSubclass() {
		final Player player = PlayerTestHelper.createPlayer("fake_stone_payment");
		final Item item = item(player, ItemRarity.COMMON, "accuracy_bonus");
		final ItemAffixRerollService service = new ItemAffixRerollService(new Random(42));
		final StackableItem fake = new StackableItem(ItemAffixRerollService.STONE, "resource", "iron", null);
		fake.setQuantity(10);
		player.getSlot("bag").add(fake);
		assertEquals(0, service.count(player, ItemAffixRerollService.STONE));
		assertFalse(service.canPay(player, item, "accuracy_bonus"));
		assertEquals("MISSING_STONE", service.priceStatus(player, item, "accuracy_bonus"));
		final String token = service.select(player, item, "accuracy_bonus");
		assertEquals("MISSING_STONE", service.roll(player, item, "accuracy_bonus", token));
		assertEquals(10, fake.getQuantity());
	}

	@Test public void staleRepeatedRollRequestCannotChargeAnyMaterials() {
		final Player player = PlayerTestHelper.createPlayer("stale_material_payment");
		final Item item = item(player, ItemRarity.EPIC, "accuracy_bonus");
		final ItemAffixRerollService service = new ItemAffixRerollService(new Random(42));
		resource(player, ItemAffixRerollService.STONE, 1);
		keep(service, player, item, "accuracy_bonus");
		final Map<String, Integer> price = ItemAffixRerollService.cost(item, "accuracy_bonus");
		final Map<String, StackableItem> materials = fund(player, price, 0);
		final String token = service.select(player, item, "accuracy_bonus");
		assertEquals("INVALID_REQUEST", service.roll(player, item, "accuracy_bonus", "old-token"));
		item.put("atk", 50);
		assertEquals("INVALID_REQUEST", service.roll(player, item, "accuracy_bonus", token));
		assertUntouched(materials, price);
		assertFalse(service.hasPending(item));
	}

	@Test public void paidRepeatedOfferResumesAfterRestartWithoutAnotherPayment() {
		final Player player = PlayerTestHelper.createPlayer("resume_material_payment");
		final Item item = item(player, ItemRarity.COMMON, "accuracy_bonus");
		final ItemAffixRerollService service = new ItemAffixRerollService(new Random(42));
		resource(player, ItemAffixRerollService.STONE, 1);
		keep(service, player, item, "accuracy_bonus");
		fund(player, ItemAffixRerollService.cost(item, "accuracy_bonus"), 0);
		assertEquals("OFFER", service.roll(player, item, "accuracy_bonus", service.select(player, item, "accuracy_bonus")));
		final Map<String, String> paid = ItemAffixRerollService.state(item);
		final Item restored = new Item(item);
		item.getContainerSlot().remove(item.getID());
		player.getSlot("bag").add(restored);
		final ItemAffixRerollService restarted = new ItemAffixRerollService(new Random(17));
		assertEquals("OFFER", restarted.roll(player, restored, "accuracy_bonus", ""));
		assertEquals(paid, ItemAffixRerollService.state(restored));
		assertEquals(0, restarted.count(player, "money"));
		assertEquals("ACCEPTED", restarted.finish(player, restored, paid.get("token"), true));
		final String locked = ItemAffixRerollService.state(restored).get("locked");
		assertEquals("MISSING_MATERIALS", restarted.priceStatus(player, restored, locked));
		assertEquals("MISSING_MATERIALS", restarted.roll(player, restored, locked, restarted.select(player, restored, locked)));
	}

	@Test public void transferredSlotLockUsesCurrentRarityAndCannotBeUnlockedAgain() {
		final Player player = PlayerTestHelper.createPlayer("upgrade_material_payment");
		final Item item = item(player, ItemRarity.RARE, "accuracy_bonus");
		final ItemAffixRerollService service = new ItemAffixRerollService(new Random(42));
		resource(player, ItemAffixRerollService.STONE, 4);
		keep(service, player, item, "accuracy_bonus");
		final Item upgraded = new Item("upgraded payment sword", "sword", "test", Collections.singletonMap("atk", "20"));
		ItemRarityTransferSnapshot.apply(upgraded, ItemRarityTransferSnapshot.encode(item));
		upgraded.setRarity(ItemRarity.EPIC);
		item.getContainerSlot().remove(item.getID());
		player.getSlot("bag").add(upgraded);
		assertEquals("accuracy_bonus", ItemAffixRerollService.state(upgraded).get("locked"));
		assertEquals("", service.select(player, upgraded, "critical_chance"));
		assertEquals("MISSING_MATERIALS", service.priceStatus(player, upgraded, "accuracy_bonus"));
		fund(player, ItemAffixRerollService.cost(upgraded, "accuracy_bonus"), 0);
		keep(service, player, upgraded, "accuracy_bonus");
		assertEquals(3, service.stones(player));
		assertEquals(0, service.count(player, "money"));
	}

	@Test public void noEligibleReplacementChargesNeitherMaterialsNorMoney() {
		final Player player = PlayerTestHelper.createPlayer("no_replacement_payment");
		final Item item = new Item("unsupported equipment", "resource", "test", Collections.emptyMap());
		item.put(ItemAffixState.ATTRIBUTE, "accuracy_bonus", "0.05");
		item.put(ItemAffixRerollService.ATTRIBUTE, "locked", "accuracy_bonus");
		player.getSlot("bag").add(item);
		final ItemAffixRerollService service = new ItemAffixRerollService(new Random(42));
		final Map<String, Integer> price = ItemAffixRerollService.cost(item, "accuracy_bonus");
		final Map<String, StackableItem> materials = fund(player, price, 0);
		assertEquals("NO_REPLACEMENT", service.roll(player, item, "accuracy_bonus", service.select(player, item, "accuracy_bonus")));
		assertUntouched(materials, price);
		assertFalse(service.hasPending(item));
	}

	@Test public void pendingOfferRecordsThePriceActuallyPaidInsteadOfTheNextRollPrice() {
		final Player player = PlayerTestHelper.createPlayer("quoted_material_payment");
		final Item item = item(player, ItemRarity.COMMON, "accuracy_bonus");
		final ItemAffixRerollService service = new ItemAffixRerollService(new Random(42));
		resource(player, ItemAffixRerollService.STONE, 1);
		assertEquals("OFFER", service.roll(player, item, "accuracy_bonus", service.select(player, item, "accuracy_bonus")));
		assertEquals("1", ItemAffixRerollService.state(item).get("paid." + ItemAffixRerollService.STONE));
		assertEquals(Collections.singletonMap(ItemAffixRerollService.STONE, 1), ItemAffixRerollService.quotedCost(item, "accuracy_bonus"));
		assertEquals("KEPT", service.finish(player, item, ItemAffixRerollService.state(item).get("token"), false));
		assertEquals(Collections.singletonMap("locked", "accuracy_bonus"), ItemAffixRerollService.state(item));
		assertFalse(ItemAffixRerollService.quotedCost(item, "accuracy_bonus").containsKey(ItemAffixRerollService.STONE));
		final Map<String, Integer> price = ItemAffixRerollService.cost(item, "accuracy_bonus");
		fund(player, price, 0);
		assertEquals("OFFER", service.roll(player, item, "accuracy_bonus", service.select(player, item, "accuracy_bonus")));
		for (final Map.Entry<String, Integer> entry : price.entrySet()) {
			assertEquals(entry.getValue().toString(), ItemAffixRerollService.state(item).get("paid." + entry.getKey()));
		}
		assertFalse(ItemAffixRerollService.state(item).containsKey("paid." + ItemAffixRerollService.STONE));
		assertEquals(ordinaryPrice(ItemRarity.COMMON), ItemAffixRerollService.quotedCost(item, "accuracy_bonus"));
	}

	@Test public void savedOfferKeepsItsPreviouslyPaidPriceAfterBalanceChanges() {
		final Player player = PlayerTestHelper.createPlayer("previous_balance_payment");
		final Item item = item(player, ItemRarity.COMMON, "accuracy_bonus");
		final ItemAffixRerollService service = new ItemAffixRerollService(new Random(42));
		resource(player, ItemAffixRerollService.STONE, 1);
		assertEquals("OFFER", service.roll(player, item, "accuracy_bonus", service.select(player, item, "accuracy_bonus")));
		final Map<String, String> saved = ItemAffixRerollService.state(item);
		saved.remove("paid." + ItemAffixRerollService.STONE);
		saved.put("paid.sztabka żelaza", "10");
		saved.put("paid.kieł wilczy", "10");
		saved.put("paid.money", "5000");
		ItemAffixRerollService.replaceState(item, saved);
		final Item restored = new Item(item);
		item.getContainerSlot().remove(item.getID());
		player.getSlot("bag").add(restored);
		final ItemAffixRerollService restarted = new ItemAffixRerollService(new Random(17));
		assertEquals("OFFER", restarted.roll(player, restored, "accuracy_bonus", ""));
		assertEquals(price("sztabka żelaza", 10, "kieł wilczy", 10, "money", 5000), ItemAffixRerollService.quotedCost(restored, "accuracy_bonus"));
		assertEquals(ordinaryPrice(ItemRarity.COMMON), ItemAffixRerollService.cost(restored, "accuracy_bonus"));
		assertEquals(0, restarted.stones(player));
		assertEquals(0, restarted.count(player, "money"));
	}

	@Test public void legacyPendingOfferQuotesOriginalStonePayment() {
		final Player player = PlayerTestHelper.createPlayer("legacy_quoted_payment");
		final Item item = item(player, ItemRarity.LEGENDARY, "legendary_deep_wounds");
		item.put(ItemAffixRerollService.ATTRIBUTE, "locked", "legendary_deep_wounds");
		item.put(ItemAffixRerollService.ATTRIBUTE, "old_id", "legendary_deep_wounds");
		item.put(ItemAffixRerollService.ATTRIBUTE, "token", "saved-offer-token");
		assertEquals(Collections.singletonMap(ItemAffixRerollService.STONE, 3), ItemAffixRerollService.quotedCost(item, ""));
	}

	@Test public void paidEquipmentOffersSurviveRepeatedSerializedLogins() throws Exception {
		for (final String name : new String[] {"pas skórzany", "płaszcz chaosu", "buty z mithrilu",
				"ciupaga", "złota ciupaga z trzema wąsami"}) {
			for (final boolean persistent : new boolean[] {false, true}) {
				assertOfferSurvivesRestore(name, persistent, false);
			}
		}
	}

	@Test public void paidEquipmentOffersWithoutMigrationMarkerStillSurviveLogin() throws Exception {
		assertOfferSurvivesRestore("pas skórzany", false, true);
	}

	private void assertOfferSurvivesRestore(final String name, final boolean persistent,
			final boolean withoutVersion) throws Exception {
		final Player player = PlayerTestHelper.createPlayer("restore_reroller");
		final ItemCreationContext context = ItemCreationContext.builder(ItemCreationContext.Source.DEFAULT)
				.withRarity(ItemRarity.LEGENDARY).randomizeModifiers(false)
				.generateAffixes(true).withAffixSeed(42L).build();
		Item item = SingletonRepository.getEntityManager().getItem(name, context);
		assertNotNull(item);
		item.setPersistent(persistent);
		if (withoutVersion) item.remove(ItemLifestealService.VERSION_ATTRIBUTE);
		assertTrue(player.equipToInventoryOnly(item));
		final StackableItem stones = (StackableItem) SingletonRepository.getEntityManager()
				.getItem(ItemAffixRerollService.STONE);
		stones.setQuantity(3);
		assertTrue(player.equipToInventoryOnly(stones));
		final ItemAffixRerollService service = new ItemAffixRerollService(new Random(42));
		final String id = service.affixes(item).get(0);
		final Map<String, String> original = ItemAffixState.getValues(item);
		assertEquals("OFFER", service.roll(player, item, id, service.select(player, item, id)));
		final Map<String, String> offer = ItemAffixRerollService.state(item);
		final int remaining = service.stones(player);

		for (int login = 0; login < 3; login++) {
			final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			item.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
			final RPObject saved = new RPObject();
			saved.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
			final Item restored = new ItemTransformer().transform(saved);
			item.getContainerSlot().remove(item.getID());
			assertTrue(player.equipToInventoryOnly(restored));
			item = restored;
			assertEquals(original, ItemAffixState.getValues(item));
			assertEquals(offer, ItemAffixRerollService.state(item));
			assertTrue(name + " persistent=" + persistent + " login=" + login,
					new ItemAffixRerollService(new Random(1)).validPending(player, item));
		}
		final ItemAffixRerollService restarted = new ItemAffixRerollService(new Random(1));
		assertEquals("ACCEPTED", restarted.finish(player, item, offer.get("token"), true));
		assertEquals(offer.get("new_value"), ItemAffixState.getValues(item).get(offer.get("new_id")));
		assertEquals(remaining, restarted.stones(player));
		assertFalse(restarted.hasPending(item));
	}
}
