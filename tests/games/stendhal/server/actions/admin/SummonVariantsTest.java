/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.server.actions.admin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.actions.CommandCenter;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rp.StendhalRPAction;
import games.stendhal.server.core.rule.rarity.ItemAffixDefinition;
import games.stendhal.server.core.rule.rarity.ItemAffixRegistry;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import games.stendhal.server.core.rule.rarity.ItemCreationContext;
import games.stendhal.server.core.rule.rarity.ItemRarityService;
import games.stendhal.server.entity.Blood;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.creature.Duszek;
import games.stendhal.server.entity.creature.Goat;
import games.stendhal.server.entity.creature.RaidCreature;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;
import utilities.RPClass.ItemTestHelper;

public class SummonVariantsTest {
	private StendhalRPZone zone;

	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		QuestHelper.setUpBeforeClass();
		MockStendhalRPRuleProcessor.get().clearPlayers();
	}

	private void setUpCreatureZone() {
		zone = new StendhalRPZone("elite-summon-test") {
			@Override
			public synchronized boolean collides(final Entity entity,
					final double x, final double y) {
				return false;
			}
		};
	}

	@After
	public void tearDown() {
		MockStendhalRPRuleProcessor.get().clearPlayers();
	}

	@Test
	public void adminCanForceEligibleCreatureToEliteVariant() {
		setUpCreatureZone();
		final Player player = createAdmin();
		final RPAction action = summonAction("kamienny golem");
		action.put("elite", "true");

		CommandCenter.execute(player, action);

		final Creature creature = (Creature) zone.getEntityAt(0, 0);
		assertNotNull(creature);
		assertTrue(creature instanceof RaidCreature);
		assertEquals("elite", creature.get("title_type"));
		assertEquals("Elitarny kamienny golem", creature.get("title"));
		assertEquals("kamienny golem", creature.getName());
	}

	@Test
	public void eliteOptionCannotBeAppliedToItem() {
		setUpCreatureZone();
		final Player player = createAdmin();
		final RPAction action = summonAction("sztylecik");
		action.put("elite", "true");

		CommandCenter.execute(player, action);

		assertNull(zone.getEntityAt(0, 0));
	}

	@Test
	public void invalidEliteValueDoesNotSummonAnything() {
		setUpCreatureZone();
		final Player player = createAdmin();
		final RPAction action = summonAction("kamienny golem");
		action.put("elite", "sometimes");

		CommandCenter.execute(player, action);

		assertNull(zone.getEntityAt(0, 0));
	}

	private Player createAdmin() {
		final Player player = PlayerTestHelper.createPlayer("elite-admin");
		MockStendhalRPRuleProcessor.get().addPlayer(player);
		zone.add(player);
		player.setPosition(1, 1);
		player.put("adminlevel", 5000);
		return player;
	}

	private RPAction summonAction(final String name) {
		final RPAction action = new RPAction();
		action.put("type", "summon");
		action.put("creature", name);
		action.put("x", 0);
		action.put("y", 0);
		return action;
	}

	@Test
	public void testSummonFixedRareItemIntoPlayerBag() {
		final Player admin = PlayerTestHelper.createPlayer("admin");
		final Player target = PlayerTestHelper.createPlayer("target");
		MockStendhalRPRuleProcessor.get().addPlayer(admin);
		MockStendhalRPRuleProcessor.get().addPlayer(target);

		final RPAction action = new RPAction();
		action.put("target", target.getName());
		action.put("slot", "bag");
		action.put("item", "sztylecik");
		action.put("rarity", "rare");
		action.put("attack-multiplier", "1.08");

		new SummonAtAction().perform(admin, action);

		final Item item = (Item) target.getSlot("bag").getFirst();
		assertNotNull(item);
		assertEquals(ItemRarity.RARE, item.getRarity());
		assertEquals(Double.valueOf(1.08), item.getRarityModifier("atk"));
	}

	private Player player;

	private void setUpCompanionZone() {
		zone = new StendhalRPZone("companion-summon-test", 20, 20);
		MockStendlRPWorld.get().addRPZone(zone);
		player = PlayerTestHelper.createPlayer("companion-admin");
		zone.add(player);
		player.setPosition(2, 2);
	}

	@After
	public void removeCompanionZone() {
		if (zone != null && "companion-summon-test".equals(zone.getName())) {
			MockStendlRPWorld.get().removeZone(zone);
		}
	}

	private RPAction summon(String type) {
		RPAction action = new RPAction();
		action.put("creature", type);
		action.put("x", 5);
		action.put("y", 5);
		return action;
	}

	@Test
	public void summonedGhostBecomesThePlayersCompanion() {
		setUpCompanionZone();
		new SummonAction().perform(player, summon("duszek"));
		assertTrue(player.getPet() instanceof Duszek);
		assertSame(player, player.getPet().getOwner());
		assertSame(player.getPet(), zone.getEntityAt(5, 5));
	}

	@Test
	public void summoningAnotherGhostPreservesTheExistingCompanion() {
		setUpCompanionZone();
		new SummonAction().perform(player, summon("duszek"));
		Duszek ghost = (Duszek) player.getPet();
		assertNotNull(ghost);
		RPAction another = summon("duszek");
		another.put("x", 8);
		new SummonAction().perform(player, another);
		assertSame(ghost, player.getPet());
		assertNull(zone.getEntityAt(8, 5));
	}

	@Test
	public void itemAndEliteOptionsDoNotCreateAGhostOrReserveItsSlot() {
		setUpCompanionZone();
		RPAction action = summon("duszek");
		action.put("rarity", "legendary");
		new SummonAction().perform(player, action);
		assertFalse(player.hasPet());
		assertNull(zone.getEntityAt(5, 5));
		action.remove("rarity");
		action.put("elite", "true");
		new SummonAction().perform(player, action);
		assertFalse(player.hasPet());
		assertNull(zone.getEntityAt(5, 5));
	}

	@Test
	public void unresolvedPetDoesNotBreakSummoningOrRemovingAGoat() {
		setUpCompanionZone();
		player.put("pet", 123456);
		new SummonAction().perform(player, summon("goat"));
		Goat goat = player.getGoat();
		assertNotNull(goat);
		RPAction destroy = new RPAction();
		destroy.put("target", "#" + goat.getID().getObjectID());
		new DestroyAction().perform(player, destroy);
		assertFalse(player.hasGoat());
		assertNull(player.getGoat());
		assertTrue(player.hasPet());
	}

	@Test
	public void orphanedPetReferenceDoesNotPreventSummoningANewCompanion() {
		setUpCompanionZone();
		player.put("pet", 123456);
		new SummonAction().perform(player, summon("duszek"));
		assertTrue(player.getPet() instanceof Duszek);
		assertSame(player, player.getPet().getOwner());
	}

	@Test
	public void storedCompanionIsNotMistakenForAnOrphanedReference() {
		setUpCompanionZone();
		player.put("pet", 123456);
		player.addSlot(new RPSlot("#pets"));
		Duszek saved = new Duszek();
		player.getSlot("#pets").add(saved);
		new SummonAction().perform(player, summon("duszek"));
		assertSame(saved, player.getSlot("#pets").getFirst());
		assertTrue(player.hasPet());
		assertNull(zone.getEntityAt(5, 5));
	}

	@Test
	public void companionInAnotherZoneIsNotMistakenForAnOrphanedReference() {
		setUpCompanionZone();
		StendhalRPZone other = new StendhalRPZone("companion-other-zone", 20, 20);
		MockStendlRPWorld.get().addRPZone(other);
		try {
			Duszek ghost = new Duszek();
			other.add(ghost);
			ghost.setOwner(player);
			player.put("pet", 123456);
			new SummonAction().perform(player, summon("duszek"));
			assertSame(player, ghost.getOwner());
			assertTrue(player.hasPet());
			assertNull(zone.getEntityAt(5, 5));
		} finally {
			MockStendlRPWorld.get().removeZone(other);
		}
	}

	@Test
	public void missingGoatAndSheepReferencesDoNotBlockNewAnimals() {
		setUpCompanionZone();
		player.put("goat", 123456);
		new SummonAction().perform(player, summon("goat"));
		assertNotNull(player.getGoat());
		player.put("sheep", 123456);
		RPAction action = summon("sheep");
		action.put("x", 8);
		new SummonAction().perform(player, action);
		assertNotNull(player.getSheep());
	}

	@Test
	public void aBloodPuddleWithTheOldGoatIdDoesNotBlockSummoning() {
		setUpCompanionZone();
		Blood blood = new Blood();
		blood.setPosition(10, 10);
		zone.add(blood);
		player.put("goat", blood.getID().getObjectID());
		new SummonAction().perform(player, summon("goat"));
		assertNotNull(player.getGoat());
		assertSame(blood, zone.getEntityAt(10, 10));
	}

	@Test
	public void genuineCompanionsRemainAttachedAfterChangingZones() {
		setUpCompanionZone();
		new SummonAction().perform(player, summon("duszek"));
		Duszek ghost = (Duszek) player.getPet();
		RPAction goatAction = summon("goat");
		goatAction.put("x", 8);
		new SummonAction().perform(player, goatAction);
		Goat goat = player.getGoat();
		assertNotNull(ghost);
		assertNotNull(goat);
		StendhalRPZone other = new StendhalRPZone("companion-transfer", 20, 20);
		MockStendlRPWorld.get().addRPZone(other);
		try {
			assertTrue(StendhalRPAction.placeat(other, player, 10, 10));
			assertSame(ghost, player.getPet());
			assertSame(goat, player.getGoat());
			assertSame(other, ghost.getZone());
			assertSame(other, goat.getZone());
			assertSame(player, ghost.getOwner());
			assertSame(player, goat.getOwner());
		} finally {
			MockStendlRPWorld.get().removeZone(other);
		}
	}

	@Test(expected = IllegalArgumentException.class)
	public void normalDropsCannotRequestMaximizedAffixes() {
		ItemCreationContext.builder(ItemCreationContext.Source.DROP).maximizeAffixes(true).build();
	}

	@Test(expected = IllegalArgumentException.class)
	public void restoreCannotRequestMaximizedAffixes() {
		ItemCreationContext.builder(ItemCreationContext.Source.RESTORE).maximizeAffixes(true).build();
	}

	@Test
	public void maxModeIsExplicitAndDoesNotChangeOrdinaryContexts() {
		final RPAction action = new RPAction();
		action.put("affixes", "max");
		final ItemCreationContext maximum = ItemCreationCommandOptions.fromAction(action);
		assertTrue(maximum.isMaximizeAffixes());
		assertTrue(maximum.isGenerateAffixes());
		assertFalse(maximum.equals(ItemCreationContext.admin()));
		action.put("affixes", "random");
		assertFalse(ItemCreationCommandOptions.fromAction(action).isMaximizeAffixes());
		assertFalse(ItemCreationContext.drop().isMaximizeAffixes());
	}

	@Test
	public void maxAffixesUseLegalMaximumsAndSurviveRestore() {
		final Map<String, Double> maximums = new HashMap<String, Double>();
		maximums.put("lifesteal", 0.10);
		maximums.put("accuracy_bonus", 8.0);
		maximums.put("critical_chance", 6.0);
		maximums.put("critical_damage_bonus", 0.15);
		maximums.put("bleed_on_hit", 0.08);
		maximums.put("execute_damage", 0.15);
		maximums.put("armor_penetration", 0.15);
		maximums.put("armor_crushing", 0.15);
		maximums.put("steady_hand", 0.10);
		maximums.put("poison_potency", 0.25);
		maximums.put("bleed_potency", 0.25);
		final Set<String> selected = new HashSet<String>();
		final Random seeds = new Random(7L);
		for (int roll = 0; roll < 64; roll++) {
			final long seed = seeds.nextLong();
			final RPAction action = new RPAction();
			action.put("rarity", "legendary");
			action.put("affixes", "MAX");
			action.put("seed", Long.toString(seed));
			action.put("stat-multiplier", "1.35");
			final Item item = randomlyRolledItem(action, 0.5);
			assertEquals(27, item.getInt("atk"));
			assertEquals(Long.valueOf(seed), ItemAffixState.getSeed(item));
			assertEquals(4, ItemAffixState.getValues(item).size());
			for (String id : ItemAffixState.getValues(item).keySet()) {
				final ItemAffixDefinition definition = ItemAffixRegistry.getInstance().get(id);
				if (definition != null) {
					assertTrue("Unexpected axe affix: " + id, maximums.containsKey(id));
					assertEquals(id, maximums.get(id), Double.parseDouble(ItemAffixState.getValues(item).get(id)), 0.000001);
					if (definition.hasMaterializedAttribute()) {
						assertEquals(id, maximums.get(id), item.getDouble(definition.getAttribute()), 0.000001);
					}
					selected.add(id);
				}
			}
			final Item restored = new Item("topór", "axe", "test", null);
			ItemAffixState.restore(restored, new RPObject(item));
			assertEquals(ItemAffixState.getValues(item), ItemAffixState.getValues(restored));
		}
		assertEquals("Affix types must remain random", maximums.keySet(), selected);
	}

	@Test
	public void summonWithoutRarityGeneratesAffixesForTheRolledTier() {
		final RPAction action = new RPAction();
		action.put("type", "summon");
		action.put("creature", "topór");
		final double[] rolls = {0.0, 0.75, 0.95, 0.99};
		final ItemRarity[] rarities = {ItemRarity.COMMON, ItemRarity.RARE,
				ItemRarity.EPIC, ItemRarity.LEGENDARY};
		final int[] affixCounts = {0, 1, 2, 4};
		for (int index = 0; index < rolls.length; index++) {
			final Item item = randomlyRolledItem(action, rolls[index]);
			assertEquals(rarities[index], item.getRarity());
			assertEquals("Affixes for randomly rolled " + rarities[index],
					affixCounts[index], ItemAffixState.getValues(item).size());
		}
	}

	@Test
	public void summonWithoutRarityStillHonoursExplicitlyDisabledAffixes() {
		final RPAction action = new RPAction();
		action.put("affixes", "none");
		for (double roll : new double[] {0.75, 0.95}) {
			final Item item = randomlyRolledItem(action, roll);
			assertTrue(item.getRarity() == ItemRarity.RARE || item.getRarity() == ItemRarity.EPIC);
			assertTrue(ItemAffixState.getValues(item).isEmpty());
			assertFalse(ItemAffixState.hasSeed(item));
		}
	}

	private Item randomlyRolledItem(final RPAction action, final double roll) {
		ItemTestHelper.generateRPClasses();
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("atk", "20");
		attributes.put("damage_min", "18");
		attributes.put("damage_max", "24");
		attributes.put("rate", "10");
		final Item item = new Item("topór", "axe", "test", attributes);
		item.setEquipableSlots(Arrays.asList("rhand", "bag"));
		final Random random = new Random(7L) {
			private static final long serialVersionUID = 1L;
			@Override public double nextDouble() { return roll; }
		};
		new ItemRarityService(random).initialize(item, ItemCreationCommandOptions.fromAction(action));
		return item;
	}

	@Test
	public void testFixedModifiersDisableRandomizationButKeepEpicAffixes() {
		final RPAction action = new RPAction();
		action.put("rarity", "EPIC");
		action.put("attack-multiplier", "1.15");
		action.put("value-multiplier", "1.50");

		final ItemCreationContext context = ItemCreationCommandOptions.fromAction(action);
		assertEquals(ItemCreationContext.Source.ADMIN, context.getSource());
		assertEquals(ItemRarity.EPIC, context.getRarity());
		assertFalse(context.isRandomizeModifiers());
		assertTrue(context.isGenerateAffixes());
		assertEquals(Double.valueOf(1.15), context.getModifiers().getAttackMultiplier());
		assertEquals(Double.valueOf(1.50), context.getModifiers().getValueMultiplier());
	}

	@Test
	public void testForcedRareEpicAndLegendaryAutomaticallyEnableAffixes() {
		assertForcedRarityGeneratesAffixes("rare", ItemRarity.RARE);
		assertForcedRarityGeneratesAffixes("epic", ItemRarity.EPIC);
		assertForcedRarityGeneratesAffixes("legendary", ItemRarity.LEGENDARY);
	}

	@Test
	public void testForcedCommonDoesNotEnableAffixes() {
		final RPAction action = new RPAction();
		action.put("rarity", "common");

		assertFalse(ItemCreationCommandOptions.fromAction(action).isGenerateAffixes());
	}

	@Test
	public void testRandomAffixesAndSeedAreForwarded() {
		final RPAction action = new RPAction();
		action.put("rarity", "epic");
		action.put("affixes", "random");
		action.put("seed", "123456789");

		final ItemCreationContext context = ItemCreationCommandOptions.fromAction(action);

		assertTrue(context.isGenerateAffixes());
		assertEquals(Long.valueOf(123456789L), context.getAffixSeed());
	}

	@Test
	public void testAffixesNoneExplicitlyDisablesRareOrEpicAffixes() {
		final RPAction action = new RPAction();
		action.put("rarity", "epic");
		action.put("affixes", "none");

		assertFalse(ItemCreationCommandOptions.fromAction(action).isGenerateAffixes());
	}

	@Test(expected = IllegalArgumentException.class)
	public void testLegendaryCannotDisableAffixes() {
		final RPAction action = new RPAction();
		action.put("rarity", "legendary");
		action.put("affixes", "none");
		ItemCreationCommandOptions.fromAction(action);
	}

	@Test(expected = IllegalArgumentException.class)
	public void testBuilderCannotDisableForcedAdminLegendaryAffixes() {
		ItemCreationContext.builder(ItemCreationContext.Source.ADMIN)
				.withForcedRarity(ItemRarity.LEGENDARY)
				.generateAffixes(false)
				.build();
	}

	@Test
	public void testBuilderCanExplicitlyDisableForcedAdminEpicAffixes() {
		final ItemCreationContext context = ItemCreationContext
				.builder(ItemCreationContext.Source.ADMIN)
				.withForcedRarity(ItemRarity.EPIC)
				.generateAffixes(false)
				.build();
		assertFalse(context.isGenerateAffixes());
	}

	@Test(expected = IllegalArgumentException.class)
	public void testSeedCannotBeCombinedWithDisabledAffixes() {
		final RPAction action = new RPAction();
		action.put("rarity", "epic");
		action.put("affixes", "none");
		action.put("seed", "42");
		ItemCreationCommandOptions.fromAction(action);
	}

	@Test(expected = IllegalArgumentException.class)
	public void testInvalidSeedIsRejected() {
		final RPAction action = new RPAction();
		action.put("rarity", "epic");
		action.put("affixes", "random");
		action.put("seed", "not-a-number");
		ItemCreationCommandOptions.fromAction(action);
	}

	@Test(expected = IllegalArgumentException.class)
	public void testUnknownRarityIsRejected() {
		final RPAction action = new RPAction();
		action.put("rarity", "mythic");
		ItemCreationCommandOptions.fromAction(action);
	}

	@Test(expected = IllegalArgumentException.class)
	public void testNonFiniteMultiplierIsRejected() {
		final RPAction action = new RPAction();
		action.put("rarity", "legendary");
		action.put("attack-multiplier", "NaN");
		ItemCreationCommandOptions.fromAction(action);
	}

	@Test(expected = IllegalArgumentException.class)
	public void testFixedModifiersRequireRarity() {
		final RPAction action = new RPAction();
		action.put("attack-multiplier", "1.20");
		ItemCreationCommandOptions.fromAction(action);
	}

	@Test(expected = IllegalArgumentException.class)
	public void testFixedAndRandomModifiersConflict() {
		final RPAction action = new RPAction();
		action.put("rarity", "rare");
		action.put("attack-multiplier", "1.10");
		action.put("randomize-modifiers", "true");
		ItemCreationCommandOptions.fromAction(action);
	}

	private void assertForcedRarityGeneratesAffixes(final String rarityId,
			final ItemRarity expected) {
		final RPAction action = new RPAction();
		action.put("rarity", rarityId);
		final ItemCreationContext context = ItemCreationCommandOptions.fromAction(action);
		assertEquals(expected, context.getRarity());
		assertTrue(context.isGenerateAffixes());
	}
}
