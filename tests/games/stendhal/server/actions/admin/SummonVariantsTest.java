/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.server.actions.admin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.actions.CommandCenter;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.creature.RaidCreature;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.Log4J;
import marauroa.common.game.RPAction;
import utilities.PlayerTestHelper;

public class SummonVariantsTest {
	private StendhalRPZone zone;

	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		Log4J.init();
		MockStendlRPWorld.get();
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
}
