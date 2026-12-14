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
}
