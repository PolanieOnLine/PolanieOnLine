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
package games.stendhal.server.entity.npc.condition;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.function.BiFunction;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import utilities.PlayerTestHelper;

/** @author madmetzger */
@RunWith(Parameterized.class)
public class PlayerItemCountConditionTest {
	@FunctionalInterface
	public interface ItemCounter {
		void add(Player player, String item, int quantity);
	}

	@Parameters(name = "{0}")
	public static Object[][] activities() {
		return new Object[][] {
			activity("produced", "flour", "iron", PlayerProducedNumberOfItemsCondition::new,
					Player::incProducedForItem),
			activity("mined", "gold", "iron", PlayerMinedNumberOfItemsCondition::new,
					Player::incMinedForItem),
			activity("looted", "topór", "sztylecik", PlayerLootedNumberOfItemsCondition::new,
					Player::incLootForItem),
			activity("harvested", "topór", "sztylecik", PlayerHasHarvestedNumberOfItemsCondition::new,
					Player::incHarvestedForItem)
		};
	}

	private static Object[] activity(final String verb, final String item, final String otherItem,
			final BiFunction<Integer, String, ChatCondition> factory, final ItemCounter counter) {
		return new Object[] {verb, item, otherItem, factory, counter};
	}

	private final String verb;
	private final String item;
	private final String otherItem;
	private final BiFunction<Integer, String, ChatCondition> factory;
	private final ItemCounter counter;

	public PlayerItemCountConditionTest(final String verb, final String item, final String otherItem,
			final BiFunction<Integer, String, ChatCondition> factory, final ItemCounter counter) {
		this.verb = verb;
		this.item = item;
		this.otherItem = otherItem;
		this.factory = factory;
		this.counter = counter;
	}

	@Before
	public void setupWorld() {
		MockStendlRPWorld.get();
	}

	@After
	public void resetWorld() {
		MockStendlRPWorld.reset();
	}

	@Test
	public void matchesWhenEnoughOfTheRequestedItemWasCounted() {
		final ChatCondition condition = factory.apply(5, item);
		final Player player = PlayerTestHelper.createPlayer("player");
		assertFalse(condition.fire(player, null, null));

		counter.add(player, otherItem, 12);
		assertFalse(condition.fire(player, null, null));

		counter.add(player, item, 4);
		assertFalse(condition.fire(player, null, null));

		counter.add(player, item, 2);
		assertTrue(condition.fire(player, null, null));
	}

	@Test
	public void describesTheItemAndUsesItInEquality() {
		final ChatCondition condition = factory.apply(1, item);
		final ChatCondition equivalent = factory.apply(1, item);

		assertEquals("player has " + verb + " <1 of [" + item + "]>", condition.toString());
		assertEquals(condition, equivalent);
		assertEquals(condition.hashCode(), equivalent.hashCode());
		assertNotEquals(condition, factory.apply(1, otherItem));
	}
}
