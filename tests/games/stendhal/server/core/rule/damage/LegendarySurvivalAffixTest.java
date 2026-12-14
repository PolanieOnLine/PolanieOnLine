/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.server.core.rule.damage;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rule.rarity.ItemAffixDefinition;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import games.stendhal.server.core.rule.rarity.LegendaryItemAffixRegistry;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.Potion;
import games.stendhal.server.entity.item.consumption.FeederFactory;
import games.stendhal.server.entity.mapstuff.area.DamagingArea;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.game.DetailLevel;
import marauroa.common.game.RPObject;
import marauroa.common.net.InputSerializer;
import marauroa.common.net.OutputSerializer;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class LegendarySurvivalAffixTest {
	@BeforeClass public static void setup() {
		MockStendlRPWorld.get();
		MockStendhalRPRuleProcessor.get();
		ItemTestHelper.generateRPClasses();
		PlayerTestHelper.generatePlayerRPClasses();
	}

	@Test public void vigilanceProtectsOnlyTheFirstDirectHitFromEachAttacker() {
		final Player player = player("vigilance");
		player.getSlot("head").add(affix("helmet", "vigilance", 0.12));
		final Creature attacker = attacker(player);
		assertEquals(88, player.receiveCombatDamage(attacker, 100).getHealthDamage());
		assertEquals(100, player.receiveCombatDamage(attacker, 100).getHealthDamage());
		assertEquals(88, player.receiveCombatDamage(attacker(player), 100).getHealthDamage());
		player.onHealthDamaged(attacker, 100);
		assertEquals(624, player.getHP());
	}

	@Test public void ironResolvePreservesOneHealthAndStoresItsCooldownOnThePlayer() {
		final Player player = player("iron-resolve");
		player.getSlot("armor").add(affix("armor", "legendary_iron_resolve", 1));
		assertEquals(999, player.receiveCombatDamage(attacker(player), 5000).getHealthDamage());
		assertEquals(1, player.getHP());
		assertTrue(player.has("iron_resolve_ready_at"));
		assertTrue(Long.parseLong(player.get("iron_resolve_ready_at")) > System.currentTimeMillis());
	}

	@Test public void vigilanceRefreshesOnlyAfterTenSecondsWithoutThatAttackersHitAndCapsAtTwentyFivePercent() {
		final Player player = player("vigilance-timer");
		player.getSlot("head").add(affix("helmet", "vigilance", 0.50));
		player.getSlot("cloak").add(affix("cloak", "vigilance", 0.50));
		final Creature source = attacker(player);
		assertEquals(75, SurvivalAffixService.reduceDirectHit(player, source, 100, 1000));
		assertEquals(100, SurvivalAffixService.reduceDirectHit(player, source, 100, 10999));
		assertEquals(100, SurvivalAffixService.reduceDirectHit(player, source, 100, 11000));
		assertEquals(75, SurvivalAffixService.reduceDirectHit(player, source, 100, 21000));
	}

	@Test public void ironResolveCooldownSurvivesGearChangesAndReloadingSavedCharacterState() throws Exception {
		final Player player = player("iron-cooldown");
		player.getSlot("armor").add(affix("armor", "legendary_iron_resolve", 1));
		final ArmorPoolService.DamageResult lethal = ArmorPoolService.resolve(player, 5000, 1.0, false);
		assertEquals(999, SurvivalAffixService.guardFatalHit(player, lethal, 1000).getHealthDamage());
		player.getSlot("armor").clear();
		player.getSlot("pas").add(affix("belts", "legendary_iron_resolve", 1));
		assertEquals(1000, SurvivalAffixService.guardFatalHit(player, lethal, 2000).getHealthDamage());
		final Player restored = player("iron-reloaded");
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		player.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		final RPObject saved = (RPObject) new InputSerializer(new ByteArrayInputStream(bytes.toByteArray()))
				.readObject(new RPObject());
		restored.put("iron_resolve_ready_at", saved.get("iron_resolve_ready_at"));
		restored.getSlot("armor").add(affix("armor", "legendary_iron_resolve", 1));
		assertEquals(1000, SurvivalAffixService.guardFatalHit(restored, lethal, 120999).getHealthDamage());
		assertEquals(999, SurvivalAffixService.guardFatalHit(restored, lethal, 121000).getHealthDamage());
	}

	@Test public void environmentalTicksAndSelfDamageDoNotTriggerIronResolve() {
		final Player victim = player("iron-environment");
		victim.getSlot("armor").add(affix("armor", "legendary_iron_resolve", 1));
		final DamagingArea fire = new DamagingArea(1, 1, 1, 5000, 1.0);
		victim.getZone().add(fire);
		victim.receiveCombatDamage(fire, 5000);
		assertFalse(victim.has("iron_resolve_ready_at"));
		final Player self = player("iron-self");
		self.getSlot("armor").add(affix("armor", "legendary_iron_resolve", 1));
		self.receiveCombatDamage(self, 5000);
		assertFalse(self.has("iron_resolve_ready_at"));
	}

	@Test public void woundsBypassIronResolveAndExistingArmorDamageIsPreserved() {
		final Player player = player("iron-wounds");
		player.getSlot("armor").add(affix("armor", "legendary_iron_resolve", 1));
		player.setBaseArmorHP(50);
		player.setArmorHP(50);
		final ArmorPoolService.DamageResult lethal = ArmorPoolService.resolve(player, 5000, 1.0, false);
		final ArmorPoolService.DamageResult saved = SurvivalAffixService.guardFatalHit(player, lethal, 1000);
		assertEquals(50, saved.getArmorDamage());
		assertEquals(999, saved.getHealthDamage());
		player.remove("iron_resolve_ready_at");
		player.onHealthDamaged(attacker(player), 5000);
		assertFalse(player.has("iron_resolve_ready_at"));
	}

	private Player player(final String name) {
		final Player player = PlayerTestHelper.createPlayer(name);
		player.initHP(1000);
		new StendhalRPZone("survival_" + name, 20, 20).add(player);
		player.setPosition(5, 5);
		return player;
	}

	private Creature attacker(final Player player) {
		final Creature creature = new Creature();
		creature.setGender("M");
		creature.put("name", "test attacker");
		creature.initHP(100);
		player.getZone().add(creature);
		creature.setPosition(6, 5);
		return creature;
	}

	private Item affix(final String type, final String id, final double value) {
		final Item item = new Item("survival equipment", type, "test", new HashMap<String, String>());
		item.put(ItemAffixState.ATTRIBUTE, id, Double.toString(value));
		return item;
	}

	@Before
	public void clearCooldowns() {
		WallOfGordService.clearCooldownsForTests();
	}

	@Test
	public void materializesMarkerWithoutChangingDefense() {
		final Item armor = item("armor", 100);

		assertTrue(WallOfGordService.apply(armor, new Random(7L)));
		assertTrue(armor.has(WallOfGordService.ATTRIBUTE));
		assertEquals(100, armor.getInt("def"));
		assertFalse(WallOfGordService.apply(armor, new Random(8L)));
		assertFalse(WallOfGordService.isEligible(item("ring", 3)));
	}

	@Test
	public void onlyQualifyingDirectHitIsReducedByThirtyFivePercent() {
		final Player player = playerWithWall("wall-threshold", 3600);
		final long now = 1000L;

		assertEquals(359, WallOfGordService.reduceDirectCreatureHit(
				player, 359, now));
		assertEquals(234, WallOfGordService.reduceDirectCreatureHit(
				player, 360, now));
	}

	@Test
	public void cooldownBlocksSecondProcUntilEightSeconds() {
		final Player player = playerWithWall("wall-cooldown", 3600);
		final long now = 1000L;

		assertEquals(260, WallOfGordService.reduceDirectCreatureHit(
				player, 400, now));
		assertEquals(900, WallOfGordService.reduceDirectCreatureHit(
				player, 900, now + 7999L));
		assertEquals(585, WallOfGordService.reduceDirectCreatureHit(
				player, 900, now + 8000L));
	}

	@Test
	public void usesCurrentBaseHpAsMaximumHealth() {
		final Player player = playerWithWall("wall-max-hp", 4000);
		final long now = 1000L;

		assertEquals(399, WallOfGordService.reduceDirectCreatureHit(
				player, 399, now));
		assertEquals(260, WallOfGordService.reduceDirectCreatureHit(
				player, 400, now));
	}

	@Test
	public void duplicateWallPiecesDoNotIncreaseReduction() {
		final Player player = playerWithWall("wall-duplicates", 3600);
		final Item shield = item("shield", 20);
		shield.put(WallOfGordService.ATTRIBUTE, 1.0);
		player.getSlot("lhand").add(shield);

		assertEquals(585, WallOfGordService.reduceDirectCreatureHit(
				player, 900, 1000L));
	}

	@Test
	public void playerWithoutWallKeepsIncomingDamage() {
		final Player player = PlayerTestHelper.createPlayer("without-wall");
		player.setBaseHP(3600);
		player.setHP(3600);

		assertEquals(900, WallOfGordService.reduceDirectCreatureHit(
				player, 900, 1000L));
	}

	private Player playerWithWall(final String name, final int maxHp) {
		final Player player = PlayerTestHelper.createPlayer(name);
		player.setBaseHP(maxHp);
		player.setHP(maxHp);
		final Item armor = item("armor", 50);
		armor.put(WallOfGordService.ATTRIBUTE, 1.0);
		player.getSlot("armor").add(armor);
		return player;
	}

	private Item item(final String itemClass, final int defense) {
		final Map<String, String> attributes = new HashMap<String, String>();
		attributes.put("def", Integer.toString(defense));
		return new Item("wall of the gord test", itemClass, "test", attributes);
	}

	@Test
	public void legendarySignatureIsAvailableOnArmourAndPersistsAsAMarker() {
		final ItemAffixDefinition definition = LegendaryItemAffixRegistry.getInstance()
				.get("legendary_life_tide");
		assertNotNull(definition);
		final Item armour = new Item("tide armour", "armor", "test", null);
		assertTrue(definition.apply(armour, new Random(1)));
		assertEquals(1.0, armour.getDouble("legendary_life_tide"), 0);
		assertFalse(definition.isEligible(new Item("sword", "sword", "test", null)));
	}

	@Test
	public void potionOverflowUsesItsRealHealingAndDoesNotRaiseMaximumHealth() {
		final Player player = player("tide-overflow", 10000);
		player.setHP(9500);
		assertEquals(1000, LifeTideService.healFromPotion(player, 1000, 0));
		assertEquals(10500, player.getHP());
		assertEquals(10000, player.getBaseHP());
		LifeTideService.healFromPotion(player, 9000, 1);
		assertEquals(12000, player.getHP());
	}

	@Test
	public void capacityScalesPastTwoThousandAndSupportsHpAboveTheOldShortLimit() {
		final Player player = player("tide-capacity", 32767);
		LifeTideService.healFromPotion(player, 100000, 0);
		assertEquals(39320, player.getHP());
		assertEquals(32767, player.getInt("hp"));
		assertEquals(39320, player.getInt("modified_hp"));
		assertEquals(32767, player.getBaseHP());
	}

	@Test
	public void savedHealthKeepsItsLegacyFormatAndDoesNotStoreTemporaryOverflow() throws Exception {
		final Player player = player("tide-save", 32767);
		LifeTideService.healFromPotion(player, 10000, 0);
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		player.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		final InputSerializer input = new InputSerializer(new ByteArrayInputStream(bytes.toByteArray()));
		final RPObject saved = (RPObject) input.readObject(new RPObject());
		assertEquals(32767, saved.getInt("hp"));
		assertFalse(saved.has("modified_hp"));
		assertEquals(32767, new Player(saved).getHP());
	}

	@Test
	public void actualPotionConsumptionCanHealAFullHealthPlayerAboveMaximum() {
		final Player player = player("tide-potion", 10000);
		final Potion potion = (Potion) SingletonRepository.getEntityManager().getItem("duży eliksir");
		potion.setQuantity(2);
		player.getSlot("bag").add(potion);
		assertTrue(FeederFactory.get(potion).feed(potion, player));
		assertEquals(10000 + Math.min(2000, potion.getAmount()), player.getHP());
		assertEquals(1, potion.getQuantity());
	}

	@Test
	public void ordinaryHealingAndFullHealingPreserveSurplusWithoutAddingToIt() {
		final Player player = player("tide-normal-heal", 10000);
		LifeTideService.healFromPotion(player, 1000, 0);
		assertEquals(0, player.heal(500, true));
		assertEquals(0, player.heal());
		assertEquals(11000, player.getHP());
		player.onHealed(player, 500);
		assertEquals(11000, player.getHP());
	}

	@Test
	public void decayStartsAfterTenSecondsAndRemovesTwentyHpEveryTwoSeconds() {
		final Player player = player("tide-decay", 10000);
		LifeTideService.healFromPotion(player, 1000, 1000);
		LifeTideService.tick(player, 10999);
		assertEquals(11000, player.getHP());
		LifeTideService.tick(player, 11000);
		assertEquals(10980, player.getHP());
		assertEquals(20, player.getInt("life_tide_decay"));
		LifeTideService.tick(player, 12999);
		assertEquals(10980, player.getHP());
		LifeTideService.tick(player, 13000);
		assertEquals(10960, player.getHP());
		assertEquals(40, player.getInt("life_tide_decay"));
		LifeTideService.tick(player, 1000000);
		assertEquals(10000, player.getHP());
		assertEquals(1000, player.getInt("life_tide_decay"));
	}

	@Test
	public void refillingAnExistingSurplusDoesNotPostponeItsDecay() {
		final Player player = player("tide-refill", 10000);
		LifeTideService.healFromPotion(player, 1000, 0);
		LifeTideService.healFromPotion(player, 1000, 9000);
		LifeTideService.tick(player, 10000);
		assertEquals(11980, player.getHP());
	}

	@Test
	public void damageConsumesSurplusAndDecayNeverHurtsOrdinaryHealth() {
		final Player player = player("tide-damage", 10000);
		new StendhalRPZone("life_tide_damage", 10, 10).add(player);
		LifeTideService.healFromPotion(player, 1000, 0);
		player.onDamaged(player, 400);
		assertEquals(10600, player.getHP());
		player.onDamaged(player, 800);
		assertEquals(9800, player.getHP());
		LifeTideService.tick(player, 10000);
		assertEquals(9800, player.getHP());
	}

	@Test
	public void decayMetadataDoesNotCountCombatDamageAndIsNotSaved() throws Exception {
		final Player player = player("tide-decay-wire", 10000);
		new StendhalRPZone("life_tide_decay_wire", 10, 10).add(player);
		LifeTideService.healFromPotion(player, 1000, 0);
		LifeTideService.tick(player, 10000);
		player.onDamaged(player, 100);
		assertEquals(20, player.getInt("life_tide_decay"));
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		player.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		final InputSerializer input = new InputSerializer(new ByteArrayInputStream(bytes.toByteArray()));
		final RPObject saved = (RPObject) input.readObject(new RPObject());
		assertFalse(saved.has("life_tide_decay"));
	}

	@Test
	public void duplicateSignaturesDoNotStackAndInventoryItemsCannotEnableIt() {
		final Player player = player("tide-duplicate", 10000);
		player.getSlot("cloak").add(affixItem("cloak"));
		LifeTideService.healFromPotion(player, 5000, 0);
		assertEquals(12000, player.getHP());
		final Player without = PlayerTestHelper.createPlayer("tide-bag");
		without.initHP(10000);
		without.getSlot("bag").add(affixItem("armor"));
		LifeTideService.healFromPotion(without, 5000, 0);
		assertEquals(10000, without.getHP());
	}

	@Test
	public void unequippingTheAffixClearsSurplusImmediately() {
		final Player player = player("tide-unequip", 10000);
		LifeTideService.healFromPotion(player, 1000, 0);
		final Item armour = (Item) player.getSlot("armor").iterator().next();
		armour.onUnequipped();
		assertEquals(10000, player.getHP());
	}

	@Test
	public void resetAndReloadDiscardTemporarySurplus() {
		final Player player = player("tide-reset", 10000);
		LifeTideService.healFromPotion(player, 1000, 0);
		LifeTideService.reset(player);
		assertEquals(10000, player.getHP());
		LifeTideService.healFromPotion(player, 1000, 1);
		final Player reloaded = new Player(player);
		assertTrue(reloaded.getHP() <= reloaded.getBaseHP());
	}

	private Player player(final String name, final int maximumHP) {
		final Player player = PlayerTestHelper.createPlayer(name);
		player.initHP(maximumHP);
		player.getSlot("armor").add(affixItem("armor"));
		return player;
	}

	private Item affixItem(final String itemClass) {
		final Item item = new Item("tide gear", itemClass, "test", null);
		item.put("legendary_life_tide", 1.0);
		return item;
	}
}
