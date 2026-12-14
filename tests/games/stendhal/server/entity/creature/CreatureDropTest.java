/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
/* (C) Copyright 2026 - PolanieOnLine */
/* Copyright © 2026 - PolanieOnLine */
package games.stendhal.server.entity.creature;

import static org.junit.Assert.*;

import java.awt.geom.Rectangle2D;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import games.stendhal.common.constants.Occasion;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rule.EntityManager;
import games.stendhal.server.core.rule.creature.EliteCreatureService;
import games.stendhal.server.core.rule.damage.HuntingAffixService;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import games.stendhal.server.core.rule.rarity.ItemCreationContext;
import games.stendhal.server.entity.creature.impl.DropItem;
import games.stendhal.server.entity.item.Corpse;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.status.BleedingStatus;
import games.stendhal.server.entity.status.PoisonStatus;
import games.stendhal.server.entity.status.StatusAttacker;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.game.RPClass;
import marauroa.common.game.RPObject;
import utilities.PlayerTestHelper;
import utilities.RPClass.CreatureTestHelper;

public class CreatureDropTest {
	@BeforeClass
	public static void initialize() {
		MockStendlRPWorld.get();
		MockStendhalRPRuleProcessor.get();
		CreatureTestHelper.generateRPClasses();
	}

	@Test
	public void onlyNewlyGeneratedCreatureMoneyGetsTheCappedEquippedBonus() {
		final Player player = player("utility-new-money");
		player.getSlot("cloak").add(affix("cloak", 0.06));
		player.getSlot("pas").add(affix("belts", 0.06));
		player.getSlot("finger").add(affix("ring", 0.06));
		final DropCreature victim = creature(player);
		final StackableItem carried = money(1000);
		victim.addDropItem(carried);
		final StackableItem generated = money(1000);
		victim.generated.add(generated);
		final StackableItem arrows = (StackableItem) SingletonRepository.getEntityManager().getItem("strzała");
		arrows.setQuantity(1000);
		victim.generated.add(arrows);
		HuntingAffixService.onKilled(player, victim);
		victim.dropItemsOn(new Corpse("test", 0, 0));
		assertEquals(1000, carried.getQuantity());
		assertEquals(1150, generated.getQuantity());
		assertEquals(1000, arrows.getQuantity());
	}

	@Test
	public void theActualCorpseBeneficiarySuppliesTheBonusInsteadOfTheFinalBlowPlayer() {
		final Player killer = player("utility-final-hit");
		killer.getSlot("cloak").add(affix("cloak", 0.06));
		final Player beneficiary = PlayerTestHelper.createPlayer("utility-loot-owner");
		beneficiary.initHP(10000);
		killer.getZone().add(beneficiary);
		final DropCreature first = creature(killer);
		first.beneficiary = beneficiary.getName();
		final StackableItem unboosted = money(1000);
		first.generated.add(unboosted);
		HuntingAffixService.onKilled(killer, first);
		first.dropItemsOn(new Corpse("test", 0, 0));
		assertEquals(1000, unboosted.getQuantity());
		beneficiary.getSlot("neck").add(affix("necklace", 0.03));
		final DropCreature second = creature(killer);
		second.beneficiary = beneficiary.getName();
		final StackableItem boosted = money(1000);
		second.generated.add(boosted);
		HuntingAffixService.onKilled(killer, second);
		second.dropItemsOn(new Corpse("test", 0, 0));
		assertEquals(1030, boosted.getQuantity());
	}

	@Test
	public void poisonAndBleedFallbackCreditTheOriginalPlayerAndNeverCreateMoneyFromNothing() {
		final Player player = player("utility-money-status");
		player.getSlot("cloak").add(affix("cloak", 0.06));
		for (int index = 0; index < 2; index++) {
			final DropCreature victim = creature(player);
			final StackableItem generated = money(index == 0 ? 1000 : 0);
			victim.generated.add(generated);
			HuntingAffixService.onKilled(index == 0 ? new PoisonStatus(-10, 1, -10, player)
					: new BleedingStatus(10, 1, 1, player), victim);
			victim.dropItemsOn(new Corpse("test", 0, 0));
			assertEquals(index == 0 ? 1060 : 0, generated.getQuantity());
		}
	}

	@Test
	public void moneyBonusIsSnapshottedAtDeathAndCannotOverflowAStack() {
		final Player player = player("utility-money-snapshot");
		player.getSlot("cloak").add(affix("cloak", 0.06));
		final DropCreature victim = creature(player);
		final StackableItem generated = money(Integer.MAX_VALUE);
		victim.generated.add(generated);
		final StackableItem ordinary = money(1000);
		victim.generated.add(ordinary);
		HuntingAffixService.onKilled(player, victim);
		player.getSlot("cloak").clear();
		victim.dropItemsOn(new Corpse("test", 0, 0));
		assertEquals(Integer.MAX_VALUE, generated.getQuantity());
		assertEquals(1060, ordinary.getQuantity());
	}

	private Player player(final String name) {
		final Player player = PlayerTestHelper.createPlayer(name);
		player.initHP(10000);
		final StendhalRPZone zone = new StendhalRPZone(name, 40, 40);
		zone.add(player);
		player.setPosition(10, 10);
		return player;
	}

	private DropCreature creature(final Player player) {
		final DropCreature creature = new DropCreature();
		creature.setGender("M");
		creature.put("name", "utility loot target");
		creature.initHP(100);
		creature.setHP(0);
		player.getZone().add(creature);
		creature.setPosition(11, 10);
		return creature;
	}

	private StackableItem money(final int quantity) {
		final StackableItem money = new StackableItem("utility money", "money", "test", new HashMap<String, String>());
		if (quantity == 0) {
			money.sub(money.getQuantity());
		} else {
			money.setQuantity(quantity);
		}
		return money;
	}

	private Item affix(final String type, final double value) {
		final Item item = new Item("utility coins", type, "test", new HashMap<String, String>());
		item.put(ItemAffixState.ATTRIBUTE, "coin_bonus", Double.toString(value));
		return item;
	}

	private static final class DropCreature extends Creature {
		private final List<Item> generated = new ArrayList<>();
		private String beneficiary;

		@Override
		public String getCorpseDeserver() {
			return beneficiary;
		}

		@Override
		List<Item> createDroppedItems(final EntityManager manager) {
			return generated;
		}
	}

	@Test
	public void everyEliteNonStackableDropGetsItsOwnTwoRollContext() {
		final Creature creature = creatureWithThreeGuaranteedDrops();
		creature.put("title_type", EliteCreatureService.ELITE_TITLE_TYPE);
		final List<ItemCreationContext> contexts = new ArrayList<ItemCreationContext>();

		final List<Item> drops = creature.createDroppedItems(managerCapturing(contexts));

		assertEquals(3, drops.size());
		assertEquals(3, contexts.size());
		for (final ItemCreationContext context : contexts) {
			assertSame(ItemCreationContext.Source.DROP, context.getSource());
			assertEquals(EliteCreatureService.ELITE_RARITY_ROLLS,
					context.getRarityRolls());
		}
	}

	@Test
	public void normalCreatureDropKeepsOneRoll() {
		final Creature creature = creatureWithThreeGuaranteedDrops();
		final List<ItemCreationContext> contexts = new ArrayList<ItemCreationContext>();

		creature.createDroppedItems(managerCapturing(contexts));

		assertEquals(3, contexts.size());
		for (final ItemCreationContext context : contexts) {
			assertEquals(1, context.getRarityRolls());
		}
	}

	@Test
	public void bossesUseGuaranteedRareProfileForEachDrop() {
		final Creature creature = creatureWithThreeGuaranteedDrops();
		final java.util.Map<String, String> profiles = new HashMap<String, String>();
		profiles.put("boss", "");
		creature.setAIProfiles(profiles);
		final List<ItemCreationContext> contexts = new ArrayList<ItemCreationContext>();
		creature.createDroppedItems(managerCapturing(contexts));
		assertEquals(3, contexts.size());
		for (final ItemCreationContext context : contexts) {
			assertEquals(ItemCreationContext.bossDrop(), context);
		}
	}

	@Test
	public void legendChampionKeepsLootAndUsesBossRarityWithoutChangingTemplate() {
		final Creature template = games.stendhal.server.core.engine.SingletonRepository
				.getEntityManager().getCreature("kamienny golem");
		template.clearDropItemList();
		template.addDropItem("test reward", 100.0, 3);
		final ArenaCreature champion = new ArenaCreature(template, new Rectangle2D.Double(0, 0, 20, 20));
		champion.setGuaranteedRareDrops(true);
		final List<ItemCreationContext> contexts = new ArrayList<ItemCreationContext>();
		champion.createDroppedItems(managerCapturing(contexts));
		assertEquals(3, contexts.size());
		assertEquals(ItemCreationContext.bossDrop(), contexts.get(0));
		contexts.clear();
		template.createDroppedItems(managerCapturing(contexts));
		assertEquals(ItemCreationContext.drop(), contexts.get(0));
	}

	private Creature creatureWithThreeGuaranteedDrops() {
		final Creature creature = new Creature();
		creature.clearDropItemList();
		creature.addDropItem("test reward", 100.0, 3);
		return creature;
	}

	private EntityManager managerCapturing(final List<ItemCreationContext> contexts) {
		return (EntityManager) Proxy.newProxyInstance(
				EntityManager.class.getClassLoader(),
				new Class<?>[] {EntityManager.class}, (proxy, method, args) -> {
					if ("getItem".equals(method.getName()) && args.length == 2
							&& args[1] instanceof ItemCreationContext) {
						contexts.add((ItemCreationContext) args[1]);
						return new Item((String) args[0], "armor", "test",
								Collections.<String, String>emptyMap());
					}
					throw new UnsupportedOperationException(method.getName());
				});
	}

	private static final String[] FILES = {
		"stendhal/giant", "pol/giant", "stendhal/elemental", "pol/elemental",
		"stendhal/troll", "pol/alien", "stendhal/kobold", "stendhal/gnome",
		"stendhal/dwarf", "pol/wraith", "pol/beast", "stendhal/angel",
		"pol/angel", "pol/solemn", "pol/dragon",
		"stendhal/undead_skeleton", "stendhal/undead", "stendhal/hybrid", "stendhal/golem"
	};
	private static final Map<String, Element> DEFINITIONS = new HashMap<>();

	@BeforeClass
	public static void loadDefinitions() throws Exception {
		final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(true);
		factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
		for (final String file : FILES) {
			final NodeList creatures = factory.newDocumentBuilder()
					.parse(Paths.get("data/conf/creatures", file + ".xml").toFile())
					.getElementsByTagNameNS("stendhal", "creature");
			for (int i = 0; i < creatures.getLength(); i++) {
				final Element creature = (Element) creatures.item(i);
				DEFINITIONS.put(creature.getAttribute("name"), creature);
			}
		}
		MockStendlRPWorld.get();
		CreatureTestHelper.generateRPClasses();
	}

	@Test
	public void changedFilesMatchCreatureSchema() throws Exception {
		final Schema schema = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI)
				.newSchema(Paths.get("data/conf/creatures.xsd").toFile());
		for (final String file : FILES) {
			schema.newValidator().validate(new StreamSource(
					Paths.get("data/conf/creatures", file + ".xml").toFile()));
		}
	}

	@Test
	public void largeHumanoidsLoadExactlyOneStunAttacker() {
		final String[] giants = {"cyklop", "kobold olbrzymi", "olbrzymi gnom",
			"olbrzymia panna gnom", "olbrzym", "olbrzym starszy", "olbrzym mistrz",
			"imperialny generał gigant", "mega mag", "szarak gigant",
			"gigantyczne monstrum", "gigantyczna lili"};
		for (final String name : giants) {
			assertFalse(name, creature(name).isBoss());
			assertStun(name, 6.0);
		}
	}

	@Test
	public void otherNonBossStunUsersHaveThreePercentChance() {
		final String[] names = {"aniołek", "kamienny golem", "lodowy golem", "krasnal golem",
			"trol jaskiniowy", "książę szkieletów", "szkielet anioła",
			"kostucha wielka", "kostucha różowa wielka"};
		for (final String name : names) {
			assertFalse(name, creature(name).isBoss());
			assertStun(name, 3.0);
		}
	}

	@Test
	public void giantAndReaperBossesKeepTheirStunChances() {
		for (final String name : new String[] {"gigantyczny krasnal", "kasarkutominubat"}) {
			assertTrue(name, creature(name).isBoss());
			assertStun(name, 5.0);
		}
		for (final String name : new String[] {"amazonka olbrzymia", "czarny olbrzym",
			"lodowy olbrzym", "lodowy starszy olbrzym", "superczłowiek olbrzym",
			"kostucha złota wielka"}) {
			assertTrue(name, creature(name).isBoss());
			assertStun(name, 10.0);
		}
	}

	@Test
	public void angelBossesKeepTenOrTwelvePercentStun() {
		final String[] angels = {"anioł", "upadły anioł", "anioł ciemności",
			"archanioł", "archanioł ciemności"};
		for (final String name : angels) {
			assertTrue(name, creature(name).isBoss());
			assertStun(name, 10.0);
		}
		final String[] stronger = {"serafin", "azazel", "cherubin", "lilith",
			"świąteczny serafin", "świąteczny azazel", "świąteczny cherubin", "świąteczna lilith",
			"Smok Wawelski", "świąteczny Smok Wawelski"};
		for (final String name : stronger) {
			assertTrue(name, creature(name).isBoss());
			assertStun(name, 12.0);
		}
		assertEquals("5", creature("Smok Wawelski").getAIProfile("bleeding_attack"));
		assertEquals("30,50", creature("Smok Wawelski").getAIProfile("heal"));
		assertTrue(creature("Smok Wawelski").getAIProfiles().containsKey("boss"));
		assertEquals("5", creature("lilith").getAIProfile("bleeding_attack"));
	}

	@Test
	public void undeadAndHybridBossesKeepTenPercentStun() {
		final String[] names = {"gashadokuro", "necrosophia", "xenocium",
			"czarny szkielet gigant"};
		for (final String name : names) {
			assertTrue(name, creature(name).isBoss());
			assertStun(name, 10.0);
		}
		assertEquals("5", creature("gashadokuro").getAIProfile("bleeding_attack"));
		assertEquals("5", creature("szkielet anioła").getAIProfile("bleeding_attack"));
		assertEquals("5", creature("książę szkieletów").getAIProfile("bleeding_attack"));
	}

	@Test
	public void allNamedGiantsAndGiantHumanoidsAreCoveredExceptExplicitNonHumanoidExceptions() throws Exception {
		final Set<String> exceptions = new HashSet<>(Arrays.asList("szczur olbrzymi",
			"nietoperz olbrzymi", "nietoperz olbrzymi wampir", "orzeł gigant", "olbrzymia wieża"));
		final Set<String> foundExceptions = new HashSet<>();
		final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(true);
		factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
		int checked = 0;
		try (Stream<Path> files = Files.walk(Paths.get("data/conf/creatures"))) {
			final Iterator<Path> iterator = files.filter(path -> path.toString().endsWith(".xml")).iterator();
			while (iterator.hasNext()) {
				final NodeList definitions = factory.newDocumentBuilder().parse(iterator.next().toFile())
						.getElementsByTagNameNS("stendhal", "creature");
				for (int i = 0; i < definitions.getLength(); i++) {
					final String name = ((Element) definitions.item(i)).getAttribute("name");
					if (!name.matches(".*(gigant|olbrzym).*")) continue;
					if (exceptions.contains(name)) {
						foundExceptions.add(name);
						assertFalse(name, creature(name).getAllStatusAttackers().stream()
								.anyMatch(attacker -> "stunned".equals(attacker.getStatusName())));
					} else {
						assertTrue(name, creature(name).getAllStatusAttackers().stream()
								.anyMatch(attacker -> "stunned".equals(attacker.getStatusName())));
						checked++;
					}
				}
			}
		}
		assertTrue("No giant humanoid definitions were checked", checked >= 15);
		assertEquals(exceptions, foundExceptions);
	}

	@Test
	public void greatReapersKeepOtherAbilitiesAndOrdinaryReapersDoNotGainStun() {
		final String[] great = {"kostucha wielka", "kostucha różowa wielka", "kostucha złota wielka"};
		for (final String name : great) {
			assertEquals(name, "5", creature(name).getAIProfile("bleeding_attack"));
			assertEquals(name, "0.05", creature(name).getAIProfile("lifesteal"));
		}
		assertEquals("35,50", creature("kostucha wielka").getAIProfile("heal"));
		assertEquals("35,50", creature("kostucha różowa wielka").getAIProfile("heal"));
		assertEquals("15,50", creature("kostucha złota wielka").getAIProfile("heal"));
		assertTrue(creature("kostucha złota wielka").getAIProfiles().containsKey("boss"));
		final String[] ordinary = {"kostucha", "kostucha różowa", "kostucha złota"};
		for (final String name : ordinary) {
			assertNull(name, creature(name).getAIProfile("status_attackers"));
		}
	}

	@Test
	public void everyGiantClassHasStunWithoutReplacingOtherAbilities() {
		int checked = 0;
		for (final Element definition : DEFINITIONS.values()) {
			final Element type = (Element) definition.getElementsByTagNameNS("stendhal", "type").item(0);
			final String creatureClass = type.getAttribute("class");
			if ("giant_human".equals(creatureClass) || "giant".equals(creatureClass)) {
				final String name = definition.getAttribute("name");
				assertTrue(name, creature(name).getAIProfile("status_attackers").contains("StunnedStatus,"));
				checked++;
			}
		}
		assertEquals(12, checked);
		assertEquals("5", creature("mega mag").getAIProfile("bleeding_attack"));
		assertEquals("20,50", creature("mega mag").getAIProfile("heal"));
		assertEquals("0.05", creature("gigantyczna lili").getAIProfile("lifesteal"));
		assertTrue(creature("czarny olbrzym").getAIProfiles().containsKey("boss"));
		assertEquals("archer,attack weakest,dual attack", creature("czarny olbrzym").getAIProfile("strategy"));
	}

	@Test
	public void largeAnimalsAndTowerDoNotGainStun() {
		final String[] excluded = {"szczur olbrzymi", "nietoperz olbrzymi",
			"nietoperz olbrzymi wampir", "orzeł gigant", "rekin", "olbrzymia wieża"};
		for (final String name : excluded) {
			assertNull(name, creature(name).getAIProfile("status_attackers"));
			assertFalse(name, creature(name).getAllStatusAttackers().stream()
					.anyMatch(attacker -> "stunned".equals(attacker.getStatusName())));
		}
	}

	@Test
	public void ordinaryAngelFeathersUseEightyEightyFiveAndNinetyPercent() {
		assertDrop("upadły anioł", "pióro upadłego anioła", 80.0);
		assertDrop("anioł", "pióro anioła", 80.0);
		assertDrop("archanioł", "pióro archanioła", 85.0);
		assertDrop("anioł ciemności", "pióro mrocznego anioła", 85.0);
		assertDrop("archanioł ciemności", "pióro archanioła ciemności", 85.0);
		assertDrop("serafin", "pióro serafina", 85.0);
		assertDrop("azazel", "pióro azazela", 85.0);
		assertDrop("cherubin", "pióro cherubina", 90.0);
		assertDrop("lilith", "pióro lilith", 90.0);
	}

	@Test
	public void specifiedAngelsAndSkeletonsNeverDropGiantHearts() {
		final String[] removed = {"serafin", "azazel", "cherubin", "lilith",
			"świąteczny serafin", "świąteczny azazel", "świąteczny cherubin",
			"świąteczna lilith", "książę szkieletów", "szkielet anioła"};
		for (final String name : removed) {
			assertNull(name, configuredDrop(name, "serce olbrzyma"));
			assertNull(name, loadedDrop(name, "serce olbrzyma"));
		}
	}

	@Test
	public void fourSpecifiedGiantsDropOneHeartWithEightyFivePercentChance() {
		final String[] giants = {"lodowy starszy olbrzym", "superczłowiek olbrzym",
			"mega mag", "gigantyczna lili"};
		for (final String name : giants) {
			assertDrop(name, "serce olbrzyma", 85.0);
		}
	}

	@Test
	public void unrelatedMaterialDropsKeepTheirOdds() {
		assertDrop("świąteczny serafin", "pióro serafina", 30.0);
		assertDrop("świąteczny azazel", "pióro azazela", 30.0);
		assertDrop("świąteczny cherubin", "pióro cherubina", 30.0);
		assertDrop("świąteczna lilith", "pióro lilith", 30.0);
		assertDrop("szkielet anioła", "pióro anioła", 0.02);
		assertDrop("anioł", "serce olbrzyma", 85.0);
		assertDrop("archanioł ciemności", "serce olbrzyma", 90.0);
		assertDrop("szarak gigant", "serce olbrzyma", 60.0);
		assertDrop("olbrzym", "serce olbrzyma", 80.0);
	}

	private void assertStun(final String name, final double probability) {
		final NodeList profiles = DEFINITIONS.get(name).getElementsByTagNameNS("stendhal", "profile");
		int profileCount = 0;
		for (int i = 0; i < profiles.getLength(); i++) {
			if ("status_attackers".equals(((Element) profiles.item(i)).getAttribute("name"))) {
				profileCount++;
			}
		}
		assertEquals(name, 1, profileCount);
		final Creature creature = creature(name);
		int count = 0;
		for (final StatusAttacker attacker : creature.getAllStatusAttackers()) {
			if ("stunned".equals(attacker.getStatusName())) {
				assertEquals(name, probability, attacker.getProbability(), 0.0);
				count++;
			}
		}
		assertEquals(name, 1, count);
	}

	private void assertDrop(final String name, final String item, final double probability) {
		final Element configured = configuredDrop(name, item);
		assertNotNull(name + ": " + item, configured);
		assertEquals(probability, Double.parseDouble(configured.getAttribute("probability")), 0.0);
		assertEquals("[1,1]", configured.getAttribute("quantity"));
		final DropItem loaded = loadedDrop(name, item);
		assertNotNull(name + ": " + item, loaded);
		final double effective = Occasion.SECOND_WORLD ? Math.min(100.0, probability * 1.5) : probability;
		assertEquals(effective, loaded.probability, 0.000001);
		assertEquals(1, loaded.min);
		assertEquals(1, loaded.max);
	}

	private Element configuredDrop(final String name, final String item) {
		final Element creature = DEFINITIONS.get(name);
		assertNotNull(name, creature);
		final Element drops = (Element) creature.getElementsByTagNameNS("stendhal", "drops").item(0);
		final NodeList items = drops.getElementsByTagNameNS("stendhal", "item");
		for (int i = 0; i < items.getLength(); i++) {
			final Element drop = (Element) items.item(i);
			if (item.equals(drop.getAttribute("value"))) {
				return drop;
			}
		}
		return null;
	}

	private DropItem loadedDrop(final String name, final String item) {
		for (final DropItem drop : creature(name).dropsItems) {
			if (item.equals(drop.name)) {
				return drop;
			}
		}
		return null;
	}

	private Creature creature(final String name) {
		final Creature result = SingletonRepository.getEntityManager().getCreature(name);
		assertNotNull(name, result);
		return result;
	}

	private static final String PROPERTY = "stendhal.minetown";
	private static final String PUMPKIN = "straszna dynia";
	private boolean eventStateSaved;
	private String previousProperty;
	private final List<String> created = new ArrayList<String>();

	@BeforeClass
	public static void registerPumpkinCorpse() {
		if (!RPClass.hasRPClass("corpse")) {
			Corpse.generateRPClass();
		}
	}

	private void saveEventState() {
		previousProperty = System.getProperty(PROPERTY);
		eventStateSaved = true;
		System.clearProperty(PROPERTY);
	}

	@After
	public void restoreEventState() {
		if (!eventStateSaved) {
			return;
		}
		if (previousProperty == null) {
			System.clearProperty(PROPERTY);
		} else {
			System.setProperty(PROPERTY, previousProperty);
		}
	}

	@Test
	public void inactiveEventDoesNotRollOrCreatePumpkins() {
		saveEventState();
		final ControlledCreature creature = new ControlledCreature();
		assertTrue(creature.createDroppedItems(manager()).isEmpty());
		assertEquals(0, creature.rolls);
		assertTrue(created.isEmpty());
	}

	@Test
	public void exactlyFiveOfOneHundredRollValuesDropOnePumpkin() {
		saveEventState();
		System.setProperty(PROPERTY, "true");
		final ControlledCreature creature = new ControlledCreature();
		int successes = 0;
		for (int roll = 0; roll < 100; roll++) {
			creature.roll = roll;
			final List<Item> drops = creature.createDroppedItems(manager());
			assertEquals(roll < 5 ? 1 : 0, drops.size());
			if (!drops.isEmpty()) {
				successes++;
				assertEquals(PUMPKIN, drops.get(0).getName());
				assertEquals(1, ((StackableItem) drops.get(0)).getQuantity());
			}
		}
		assertEquals(5, successes);
		assertEquals(100, creature.rolls);
		assertEquals(5, created.size());
	}

	@Test
	public void existingCreatureRespondsToEventStartAndStopWithoutChangingDropTable() {
		saveEventState();
		final ControlledCreature creature = new ControlledCreature();
		creature.addDropItem("test reward", 100.0, 1);
		assertEquals(1, creature.createDroppedItems(manager()).size());
		System.setProperty(PROPERTY, "true");
		assertEquals(2, creature.createDroppedItems(manager()).size());
		System.clearProperty(PROPERTY);
		assertEquals(1, creature.createDroppedItems(manager()).size());
		assertEquals(1, creature.dropsItems.size());
		assertEquals("test reward", creature.dropsItems.get(0).name);
		assertEquals(1, creature.rolls);
	}

	@Test
	public void legacyPumpkinEntriesAreDisabledOutsideEventAndNeverStackWithEventRoll() {
		saveEventState();
		final ControlledCreature creature = new ControlledCreature();
		creature.addDropItem(PUMPKIN, 100.0, 10);
		creature.addDropItem(PUMPKIN, 100.0, 10);
		creature.addDropItem("test reward", 100.0, 1);
		assertEquals(1, creature.createDroppedItems(manager()).size());
		System.setProperty(PROPERTY, "true");
		final List<Item> drops = creature.createDroppedItems(manager());
		assertEquals(2, drops.size());
		assertEquals("test reward", drops.get(0).getName());
		assertEquals(PUMPKIN, drops.get(1).getName());
		assertEquals(1, ((StackableItem) drops.get(1)).getQuantity());
		creature.roll = 5;
		assertEquals(1, creature.createDroppedItems(manager()).size());
		assertEquals(2, creature.rolls);
		assertEquals(3, creature.dropsItems.size());
	}

	@Test
	public void missingPumpkinDefinitionKeepsOrdinaryLoot() {
		saveEventState();
		System.setProperty(PROPERTY, "true");
		final ControlledCreature creature = new ControlledCreature() {
			@Override
			protected Item createDroppedItem(final EntityManager manager, final String name) {
				return PUMPKIN.equals(name) ? null : super.createDroppedItem(manager, name);
			}
		};
		creature.addDropItem("test reward", 100.0, 1);
		final List<Item> drops = creature.createDroppedItems(manager());
		assertEquals(1, drops.size());
		assertEquals("test reward", drops.get(0).getName());
	}

	private EntityManager manager() {
		return (EntityManager) Proxy.newProxyInstance(EntityManager.class.getClassLoader(),
				new Class<?>[] { EntityManager.class }, (proxy, method, args) -> {
					if ("getItem".equals(method.getName()) && args.length == 2
							&& args[1] instanceof ItemCreationContext) {
						final String name = (String) args[0];
						created.add(name);
						return PUMPKIN.equals(name)
								? new StackableItem(name, "food", "pumpkin_halloween",
										Collections.singletonMap("quantity", "7"))
								: new Item(name, "armor", "test", Collections.<String, String>emptyMap());
					}
					throw new UnsupportedOperationException(method.getName());
				});
	}

	@Test
	public void pumpkinFitsBesideFourNormalDropsWithoutReplacingThem() {
		saveEventState();
		System.setProperty(PROPERTY, "true");
		final ControlledCreature creature = new ControlledCreature() {
			@Override
			List<Item> createDroppedItems(final EntityManager ignored) {
				return super.createDroppedItems(manager());
			}
		};
		creature.addDropItem("test reward", 100.0, 5);
		final Corpse corpse = new Corpse("animal", 0, 0);
		creature.dropItemsOn(corpse);
		assertEquals(5, corpse.size());
		int pumpkins = 0;
		for (final RPObject object : corpse.getSlot("content")) {
			final Item item = (Item) object;
			assertTrue(item.isFromCorpse());
			if (PUMPKIN.equals(item.getName())) {
				pumpkins++;
			}
		}
		assertEquals(1, pumpkins);
	}

	private static class ControlledCreature extends Creature {
		private int roll;
		private int rolls;

		@Override
		protected int rollMineTownPumpkinChance() {
			rolls++;
			return roll;
		}
	}
}
