/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.ItemRarity;
import games.stendhal.common.constants.ItemTooltip;
import games.stendhal.server.core.engine.RPClassGenerator;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.rule.damage.ParryService;
import games.stendhal.server.core.rule.damage.WeaponAffixCombatService;
import games.stendhal.server.entity.item.Item;
import marauroa.common.game.Definition;
import marauroa.common.game.RPClass;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class ItemRaritySnapshotTest {
	@BeforeClass
	public static void createRPClasses() {
		new RPClassGenerator().createRPClassesWithoutBaking();
		ItemTestHelper.generateRPClasses();
	}

	@Test
	public void preservesLifeStealAffixSeedAndMigrationMetadata() {
		final java.util.Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("lifesteal", "0.075");
		final Item source = new Item("snapshot life steal", "sword", "test", attributes);
		source.setRarity(ItemRarity.EPIC);
		source.put("lifesteal_effectiveness", 20);
		source.put("lifesteal_version", 1);
		source.put("lifesteal_legacy", "lifesteal", "0.09");
		source.put(ItemAffixState.ATTRIBUTE, "lifesteal_effectiveness", "20");
		ItemAffixState.setSeed(source, 123456L);
		final String encoded = ItemRaritySnapshot.encode(source);
		final Item restored = new Item("snapshot life steal", "sword", "test", attributes);

		ItemRaritySnapshot.restore(restored, encoded);

		assertEquals(ItemAffixState.getValues(source), ItemAffixState.getValues(restored));
		assertEquals(ItemAffixState.getSeed(source), ItemAffixState.getSeed(restored));
		assertEquals(source.getMap("lifesteal_legacy"), restored.getMap("lifesteal_legacy"));
		assertEquals(1, restored.getInt("lifesteal_version"));
		assertEquals(0.09, ItemLifestealService.getEffectiveLifesteal(restored), 0.000001);
		assertEquals(encoded, ItemRaritySnapshot.encode(restored));
	}

	@Test
	public void readsVersionTwoLifeStealWithoutReapplyingItsOldMultiplier() throws IOException {
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		final DataOutputStream output = new DataOutputStream(bytes);
		output.writeByte(2);
		output.writeUTF("epic");
		output.writeUTF("default");
		output.writeInt(1000);
		output.writeInt(1);
		output.writeUTF("lifesteal");
		output.writeDouble(1.2);
		output.writeInt(1);
		output.writeUTF("lifesteal");
		output.writeDouble(0.36);
		output.close();
		final Item item = new Item("old snapshot", "sword", "test",
				java.util.Collections.singletonMap("lifesteal", "0.30"));

		ItemRaritySnapshot.restore(item, Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray()));

		assertEquals(0.30, item.getDouble("lifesteal"), 0.000001);
		assertEquals(null, item.getRarityModifier("lifesteal"));
		assertFalse(ItemAffixState.hasAny(item));
	}

	@Test
	public void restoresFinalValuesWithoutApplyingModifiersAgain() {
		final Item source = eligibleItem();
		final ItemRarityModifiers fixed = ItemRarityModifiers.builder()
				.attackMultiplier(1.30)
				.defenseMultiplier(1.15)
				.valueMultiplier(2.0)
				.build();
		new ItemRarityService(new Random(1L)).initialize(source,
				ItemCreationContext.builder(ItemCreationContext.Source.ADMIN)
						.withForcedRarity(ItemRarity.LEGENDARY)
						.withModifiers(fixed).randomizeModifiers(false).build());
		// A supported instance stat may exist without originating in the rarity
		// modifier map (for example after an older gameplay upgrade).
		source.put("skill_atk", 7);
		final String snapshot = ItemRaritySnapshot.encode(source);

		final Item restored = eligibleItem();
		// Simulate a later XML definition which removed def and added range.
		restored.remove("def");
		restored.put("range", 99);
		ItemRaritySnapshot.restore(restored, snapshot);

		assertEquals(ItemRarity.LEGENDARY, restored.getRarity());
		assertEquals(source.getInt("atk"), restored.getInt("atk"));
		assertEquals(source.getInt("def"), restored.getInt("def"));
		assertEquals(7, restored.getInt("skill_atk"));
		assertFalse(restored.has("range"));
		assertEquals(source.getValue(), restored.getValue());
		assertEquals(source.getRarityModifiers(), restored.getRarityModifiers());
		assertFalse(restored.isPersistent());
		assertEquals(snapshot, ItemRaritySnapshot.encode(restored));
	}

	@Test
	public void blankSnapshotLeavesLegacyItemUntouched() {
		final Item item = eligibleItem();
		ItemRaritySnapshot.restore(item, "");
		assertFalse(item.has(Item.RARITY_ID));
		assertEquals(100, item.getInt("atk"));
		assertEquals(50, item.getInt("def"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void malformedSnapshotIsRejected() {
		ItemRaritySnapshot.restore(eligibleItem(), "not-a-snapshot");
	}

	@Test
	public void restoresLegacyVersionOneSnapshot() throws IOException {
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		final DataOutputStream output = new DataOutputStream(bytes);
		output.writeByte(1);
		output.writeUTF("rare");
		output.writeUTF("default");
		output.writeInt(1200);
		output.writeInt(2);
		output.writeUTF("atk");
		output.writeDouble(1.2);
		output.writeBoolean(true);
		output.writeInt(120);
		output.writeUTF("value");
		output.writeDouble(1.2);
		output.writeBoolean(false);
		output.close();

		final Item item = eligibleItem();
		item.remove("atk");
		ItemRaritySnapshot.restore(item, Base64.getUrlEncoder().withoutPadding()
				.encodeToString(bytes.toByteArray()));

		assertEquals(ItemRarity.RARE, item.getRarity());
		assertEquals(120, item.getInt("atk"));
		assertEquals(1200, item.getValue());
		assertEquals(Double.valueOf(1.2), item.getRarityModifier("atk"));
	}

	private Item eligibleItem() {
		final Item item = new Item("guardian sword", "sword", "guardian",
				new HashMap<String, String>());
		item.setEquipableSlots(Arrays.asList("rhand"));
		item.put("atk", 100);
		item.put("def", 50);
		item.configureRarity(Boolean.TRUE, "default", 500);
		return item;
	}

	private Item ciupaga(final ItemRarity rarity, final long seed) {
		PlayerTestHelper.createPlayer("ciupaga_transfer");
		return SingletonRepository.getEntityManager().getItem("ciupaga", ItemCreationContext
				.builder(ItemCreationContext.Source.QUEST).withRarity(rarity)
				.randomizeModifiers(false).withAffixSeed(seed).build());
	}

	@Test
	public void rareToEpicUpgradeKeepsTheOldAffixAndOnlyFillsOneSlot() {
		final Item source = ciupaga(ItemRarity.RARE, 91L);
		final Item target = SingletonRepository.getEntityManager().getItem("złota ciupaga", ItemCreationContext.restore());
		ItemRarityTransferSnapshot.apply(target, ItemRarityTransferSnapshot.encode(source), ItemRarity.EPIC);
		assertSame(ItemRarity.EPIC, target.getRarity());
		assertEquals(2, ItemAffixState.getValues(target).size());
		assertTrue(ItemAffixState.getValues(target).entrySet().containsAll(ItemAffixState.getValues(source).entrySet()));
		assertEquals(ItemAffixState.getSeed(source), ItemAffixState.getSeed(target));
		final Item repeated = SingletonRepository.getEntityManager().getItem("złota ciupaga", ItemCreationContext.restore());
		ItemRarityTransferSnapshot.apply(repeated, ItemRarityTransferSnapshot.encode(source), ItemRarity.EPIC);
		assertEquals(ItemAffixState.getValues(target), ItemAffixState.getValues(repeated));
	}

	@Test
	public void legendaryCiupagaKeepsAllAffixesAcrossTheWholeUpgradeChain() {
		Item source = ciupaga(ItemRarity.LEGENDARY, 91L);
		final java.util.Map<String, String> original = ItemAffixState.getValues(source);
		for (final String name : Arrays.asList("złota ciupaga", "złota ciupaga z wąsem",
				"złota ciupaga z dwoma wąsami", "złota ciupaga z trzema wąsami")) {
			final Item target = SingletonRepository.getEntityManager().getItem(name, ItemCreationContext.restore());
			ItemRarityTransferSnapshot.apply(target, ItemRarityTransferSnapshot.encode(source), ItemRarity.EPIC);
			assertSame(ItemRarity.LEGENDARY, target.getRarity());
			assertEquals(original, ItemAffixState.getValues(target));
			source = target;
		}
	}

	@Test
	public void keepsLifeStealAffixWhenLaterCiupagasHaveIntrinsicLifeSteal() {
		Item source = ciupaga(ItemRarity.COMMON, 91L);
		source.setRarity(ItemRarity.RARE);
		source.put("lifesteal", 0.07);
		source.put(ItemAffixState.ATTRIBUTE, "lifesteal", "0.07");
		ItemAffixState.setSeed(source, 91L);
		for (final String name : Arrays.asList("złota ciupaga", "złota ciupaga z wąsem",
				"złota ciupaga z dwoma wąsami", "złota ciupaga z trzema wąsami")) {
			final Item target = SingletonRepository.getEntityManager().getItem(name, ItemCreationContext.restore());
			ItemRarityTransferSnapshot.apply(target, ItemRarityTransferSnapshot.encode(source), ItemRarity.EPIC);
			assertEquals("0.07", ItemAffixState.getValues(target).get("lifesteal"));
			assertEquals(target.getDefinitionLifesteal() + 0.07, target.getDouble("lifesteal"), 0.000001);
			assertEquals(0.07, Double.parseDouble(target.getMap(ItemTooltip.ATTRIBUTE)
					.get(ItemTooltip.AFFIX_LIFESTEAL)), 0.000001);
			assertEquals(target.getDefinitionLifesteal(), Double.parseDouble(target.getMap(ItemTooltip.ATTRIBUTE)
					.get(ItemTooltip.BASE_LIFESTEAL)), 0.000001);
			final Item restored = SingletonRepository.getEntityManager().getItem(name, ItemCreationContext.restore());
			ItemAffixState.restore(restored, target);
			assertEquals(target.getDouble("lifesteal"), restored.getDouble("lifesteal"), 0.000001);
			assertEquals(2, ItemAffixState.getValues(target).size());
			source = target;
		}
	}

	@Test
	public void transferringToLifeStealWeaponReplacesIncompatibleGrantInsteadOfOverwritingItsStat() {
		final Item source = sword("grant source", 40, 100);
		source.setRarity(ItemRarity.RARE);
		source.put("lifesteal", 0.07);
		source.put(ItemAffixState.ATTRIBUTE, "lifesteal", "0.07");
		ItemAffixState.setSeed(source, 654L);
		final java.util.Map<String, String> attributes = new java.util.HashMap<String, String>();
		attributes.put("lifesteal", "0.075");
		attributes.put("atk", "50");
		final Item target = new Item("authored target", "sword", "test", attributes);
		target.setEquipableSlots(Arrays.asList("rhand", "bag"));

		ItemRarityTransferSnapshot.apply(target, ItemRarityTransferSnapshot.encode(source));

		assertEquals(0.075, target.getDouble("lifesteal"), 0.000001);
		assertFalse(ItemAffixState.has(target, "lifesteal"));
		assertEquals(1, ItemAffixState.getValues(target).size());
		assertTrue(target.getRarityModifier("lifesteal") == null);
	}

	@Test
	public void effectivenessCannotFollowAWeaponIntoADefinitionWithoutLifeSteal() {
		final Item source = ItemAffixBalanceServiceTest.weapon(0.10);
		source.setRarity(ItemRarity.RARE);
		source.put("lifesteal_effectiveness", 20);
		source.put(ItemAffixState.ATTRIBUTE, "lifesteal_effectiveness", "20");
		final Item target = sword("plain target", 50, 100);

		ItemRarityTransferSnapshot.apply(target, ItemRarityTransferSnapshot.encode(source));

		assertFalse(target.has("lifesteal_effectiveness"));
		assertFalse(ItemAffixState.has(target, "lifesteal_effectiveness"));
		assertEquals(1, ItemAffixState.getValues(target).size());
	}

	@Test
	public void appliesExactRollToStrongerTargetBaseAndPreservesAffixAndUpgrade() {
		final Item source = sword("mithril source", 100, 100);
		new ItemRarityService(new Random(1)).initialize(source,
				ItemCreationContext.builder(ItemCreationContext.Source.QUEST)
						.withRarity(ItemRarity.EPIC)
						.withModifiers(ItemRarityModifiers.builder()
								.attackMultiplier(1.13)
								.valueMultiplier(1.80).build())
						.build());
		source.put(ParryService.PARRY_CHANCE_ATTRIBUTE, 0.12);
		source.put(ItemAffixState.ATTRIBUTE,
				ParryService.PARRY_CHANCE_ATTRIBUTE, "0.12");
		ItemAffixState.setSeed(source, 987654321L);
		source.put(Item.MAX_UPGRADE_LEVEL_ATTRIBUTE, 4);
		source.setUpgradeLevel(3);

		final Item target = sword("dark mithril target", 200, 200);
		target.put(Item.MAX_UPGRADE_LEVEL_ATTRIBUTE, 4);
		ItemRarityTransferSnapshot.apply(target,
				ItemRarityTransferSnapshot.encode(source));

		assertSame(ItemRarity.EPIC, target.getRarity());
		assertEquals(226, target.getInt("atk"));
		assertEquals(360, target.getValue());
		assertEquals(Double.valueOf(1.13), target.getRarityModifier("atk"));
		assertEquals(0.12,
				target.getDouble(ParryService.PARRY_CHANCE_ATTRIBUTE), 0.0000001);
		assertEquals("0.12", ItemAffixState.getValues(target).get(
				ParryService.PARRY_CHANCE_ATTRIBUTE));
		assertEquals(Long.valueOf(987654321L), ItemAffixState.getSeed(target));
		assertEquals(3, target.getUpgradeLevel());
	}

	@Test
	public void legacyItemWithoutRarityBecomesDeterministicCommon() {
		final Item source = sword("legacy source", 100, 100);
		final Item target = sword("common target", 200, 200);

		ItemRarityTransferSnapshot.apply(target,
				ItemRarityTransferSnapshot.encode(source));

		assertSame(ItemRarity.COMMON, target.getRarity());
		assertEquals(200, target.getInt("atk"));
		assertEquals(200, target.getValue());
		assertFalse(ItemAffixState.hasAny(target));
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsMalformedTransfer() {
		ItemRarityTransferSnapshot.apply(sword("target", 10, 10), "broken");
	}

	private Item sword(final String name, final int attack, final int value) {
		final Item item = new Item(name, "sword", "test", null);
		item.put("atk", attack);
		item.setEquipableSlots(Arrays.asList("lhand", "bag"));
		item.configureRarity(Boolean.TRUE, ItemRarityProfile.DEFAULT_ID, value);
		return item;
	}

	@Test
	public void restoresMapAndMaterializedParryValue() {
		final Item saved = sword();
		saved.put(ParryService.PARRY_CHANCE_ATTRIBUTE, 0.12);
		saved.put(ItemAffixState.ATTRIBUTE,
				ParryService.PARRY_CHANCE_ATTRIBUTE, "0.12");
		final Item restored = sword();

		ItemAffixState.restore(restored, saved);

		assertTrue(ItemAffixState.has(restored,
				ParryService.PARRY_CHANCE_ATTRIBUTE));
		assertEquals("0.12", ItemAffixState.getValues(restored).get(
				ParryService.PARRY_CHANCE_ATTRIBUTE));
		assertEquals(0.12,
				restored.getDouble(ParryService.PARRY_CHANCE_ATTRIBUTE), 0.0000001);
	}

	@Test
	public void restoresLegendarySignatureMarker() {
		final Item saved = sword();
		saved.put(WeaponAffixCombatService.LEGENDARY_DEEP_WOUNDS_ATTRIBUTE, 1.0);
		saved.put(ItemAffixState.ATTRIBUTE,
				WeaponAffixCombatService.LEGENDARY_DEEP_WOUNDS_ATTRIBUTE, "1.0");
		final Item restored = sword();

		ItemAffixState.restore(restored, saved);

		assertTrue(ItemAffixState.has(restored,
				WeaponAffixCombatService.LEGENDARY_DEEP_WOUNDS_ATTRIBUTE));
		assertEquals(1.0, restored.getDouble(
				WeaponAffixCombatService.LEGENDARY_DEEP_WOUNDS_ATTRIBUTE), 0.0);
	}

	@Test
	public void everyLegendaryMaterializedAttributeIsDeclaredOnItemRPClass() {
		final Set<String> names = new HashSet<String>();
		for (final Definition definition
				: RPClass.getRPClass("item").getDefinitions()) {
			names.add(definition.getName());
		}

		for (final ItemAffixDefinition definition
				: LegendaryItemAffixRegistry.getInstance().getDefinitions()) {
			if (!definition.hasMaterializedAttribute()) {
				assertFalse(names.contains(definition.getAttribute()));
				continue;
			}
			assertTrue("legendary attribute missing from item RPClass: "
					+ definition.getAttribute(),
					names.contains(definition.getAttribute()));
		}
	}

	@Test
	public void legacyMaterializedValueSurvivesWithoutBecomingRolledAffix() {
		final Item saved = sword();
		saved.put(ParryService.PARRY_CHANCE_ATTRIBUTE, 0.09);
		final Item restored = sword();

		ItemAffixState.restore(restored, saved);

		assertEquals(0.09,
				restored.getDouble(ParryService.PARRY_CHANCE_ATTRIBUTE), 0.0000001);
		assertFalse(ItemAffixState.hasAny(restored));
	}

	@Test
	public void unknownAffixIdIsPreservedButNotMaterialized() {
		final Item saved = sword();
		saved.put(ItemAffixState.ATTRIBUTE, "future_affix", "42");
		final Item restored = sword();

		ItemAffixState.restore(restored, saved);

		assertEquals("42", ItemAffixState.getValues(restored).get("future_affix"));
		assertFalse(restored.has("future_affix"));
	}

	private Item sword() {
		return new Item("affix state sword", "sword", "test", null);
	}

	@Test
	public void explicitSeedIsPersistedOnGeneratedItem() {
		final Item item = sword(ItemRarity.RARE);
		final ItemCreationContext context = ItemCreationContext.builder(
				ItemCreationContext.Source.ADMIN)
				.generateAffixes(true).withAffixSeed(123456789L).build();

		new ItemAffixGenerator(new Random(1L)).generate(item, context);

		assertEquals(Long.valueOf(123456789L), ItemAffixState.getSeed(item));
	}

	@Test
	public void automaticSeedCanReplayTheCompleteAffixRoll() {
		final Item first = sword(ItemRarity.RARE);
		new ItemAffixGenerator(new Random(77L)).generate(first,
				ItemCreationContext.drop());
		final Long seed = ItemAffixState.getSeed(first);
		assertNotNull(seed);

		final Item second = sword(ItemRarity.RARE);
		final ItemCreationContext replay = ItemCreationContext.builder(
				ItemCreationContext.Source.ADMIN).generateAffixes(true)
				.withAffixSeed(seed.longValue()).build();
		new ItemAffixGenerator(new Random(999L)).generate(second, replay);

		assertEquals(seed, ItemAffixState.getSeed(second));
		assertEquals(ItemAffixState.getValues(first),
				ItemAffixState.getValues(second));
	}

	@Test
	public void restorePreservesAffixSeedWithoutRerolling() {
		final Item saved = sword(ItemRarity.RARE);
		ItemAffixState.setSeed(saved, -987654321L);
		final Item restored = sword(ItemRarity.RARE);

		ItemAffixState.restore(restored, saved);

		assertEquals(Long.valueOf(-987654321L), ItemAffixState.getSeed(restored));
	}

	@Test
	public void affixSeedIsDeclaredOnItemRPClass() {
		final Set<String> names = new HashSet<String>();
		for (final Definition definition
				: RPClass.getRPClass("item").getDefinitions()) {
			names.add(definition.getName());
		}
		assertTrue(names.contains(ItemAffixState.SEED_ATTRIBUTE));
	}

	private Item sword(final ItemRarity rarity) {
		final Item item = new Item("seed test sword", "sword", "test", null);
		item.setRarity(rarity);
		return item;
	}
}
