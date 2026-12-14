/***************************************************************************
 *                     Copyright © 2023 - Arianne                          *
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
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import utilities.PlayerTestHelper;

@RunWith(Parameterized.class)
public class CommerceMoneyConditionTest {

	@Parameters(name = "{0}")
	public static Object[][] directions() {
		return new Object[][] {
			{ "Earned", true, "npc_sales" },
			{ "Spent", false, "npc_purchases" }
		};
	}

	private final String direction;
	private final boolean sale;
	private final String transactionMap;
	private Player player;

	public CommerceMoneyConditionTest(final String direction, final boolean sale, final String transactionMap) {
		this.direction = direction;
		this.sale = sale;
		this.transactionMap = transactionMap;
	}

	@BeforeClass
	public static void setUpWorld() {
		MockStendlRPWorld.get();
	}

	@Before
	public void setUp() {
		player = PlayerTestHelper.createPlayer("player");
		assertFalse(player.hasMap(transactionMap));
	}

	@Test
	public void reachesThresholdAtAnyOrSpecifiedMerchant() {
		final ChatCondition any = perMerchant(50);
		final ChatCondition specific = perMerchant(50, "foo");
		assertFalse(meets(any));
		assertFalse(meets(specific));

		record("foo", 49);
		assertFalse(meets(any));
		assertFalse(meets(specific));

		record("foo", 1);
		assertTrue(meets(any));
		assertTrue(meets(specific));
	}

	@Test
	public void reachesThresholdSeparatelyAtEverySpecifiedMerchant() {
		final ChatCondition condition = perMerchant(50, "foo", "bar", "baz");
		assertFalse(meets(condition));

		record("foo", 50);
		assertFalse(meets(condition));
		record("bar", 50);
		assertFalse(meets(condition));
		record("baz", 49);
		assertFalse(meets(condition));
		record("baz", 1);
		assertTrue(meets(condition));
	}

	@Test
	public void totalsTransactionsAtAllMerchantsByDefault() {
		final ChatCondition one = total(1);
		assertFalse(meets(one));
		record("foo", 1);
		assertTrue(meets(one));

		final ChatCondition five = total(5);
		assertFalse(meets(five));
		record("bar", 4);
		assertTrue(meets(five));

		final ChatCondition twenty = total(20);
		assertFalse(meets(twenty));
		record("baz", 15);
		assertTrue(meets(twenty));
	}

	@Test
	public void totalsOnlyTransactionsAtSpecifiedMerchants() {
		final ChatCondition oneMerchant = total(5, "foo");
		assertFalse(meets(oneMerchant));
		record("bar", 5);
		record("baz", 5);
		record("foo", 4);
		assertFalse(meets(oneMerchant));
		record("foo", 1);
		assertTrue(meets(oneMerchant));

		final ChatCondition twoMerchants = total(20, "foo", "bar");
		record("baz", 100);
		assertFalse(meets(twoMerchants));
		record("foo", 5);
		record("bar", 4);
		assertFalse(meets(twoMerchants));
		record("bar", 1);
		assertTrue(meets(twoMerchants));
	}

	@Test
	public void describesThresholdsPerMerchant() {
		final String prefix = "Has" + direction + "MoneyCondition: ";
		final ChatCondition any = perMerchant(1);
		assertEquals(prefix + "1", any.toString());
		assertEquals(prefix + "5", perMerchant(5).toString());
		assertEquals(prefix + "foo=10", perMerchant(10, "foo").toString());
		assertDescription(perMerchant(15, "foo", "bar"), "foo=15", "bar=15", "baz=15");
		assertDescription(perMerchant(20, new String[] { "foo", "bar" }), "foo=20", "bar=20", "baz=20");

		final List<String> merchants = Arrays.asList("foo", "bar");
		final ChatCondition specified = sale
				? new HasEarnedMoneyCondition(25, merchants) : new HasSpentMoneyCondition(25, merchants);
		assertDescription(specified, "foo=25", "bar=25", "baz=25");
	}

	@Test
	public void describesTotalThresholdAndIncludedMerchants() {
		final String prefix = "Has" + direction + "TotalMoneyCondition: ";
		final ChatCondition all = total(1);
		assertEquals(prefix + "1", all.toString());
		assertEquals(prefix + "5 foo", total(5, "foo").toString());

		final ChatCondition twoMerchants = total(10, "foo", "bar");
		assertTrue(twoMerchants.toString().startsWith(prefix + "10 "));
		assertDescription(twoMerchants, "foo", "bar", "baz");

		final ChatCondition fromArray = total(20, new String[] { "foo", "baz" });
		assertTrue(fromArray.toString().startsWith(prefix + "20 "));
		assertDescription(fromArray, "foo", "baz", "bar");

		final List<String> merchants = Arrays.asList("bar", "baz");
		final ChatCondition fromList = sale
				? new HasEarnedTotalMoneyCondition(25, merchants) : new HasSpentTotalMoneyCondition(25, merchants);
		assertTrue(fromList.toString().startsWith(prefix + "25 "));
		assertDescription(fromList, "bar", "baz", "foo");
	}

	private void record(final String merchant, final int amount) {
		player.incCommerceTransaction(merchant, amount, sale);
	}

	private boolean meets(final ChatCondition condition) {
		return condition.fire(player, null, null);
	}

	private ChatCondition perMerchant(final int threshold) {
		return sale ? new HasEarnedMoneyCondition(threshold) : new HasSpentMoneyCondition(threshold);
	}

	private ChatCondition perMerchant(final int threshold, final String... merchants) {
		return sale ? new HasEarnedMoneyCondition(threshold, merchants) : new HasSpentMoneyCondition(threshold, merchants);
	}

	private ChatCondition total(final int threshold) {
		return sale ? new HasEarnedTotalMoneyCondition(threshold) : new HasSpentTotalMoneyCondition(threshold);
	}

	private ChatCondition total(final int threshold, final String... merchants) {
		return sale ? new HasEarnedTotalMoneyCondition(threshold, merchants) : new HasSpentTotalMoneyCondition(threshold, merchants);
	}

	private static void assertDescription(final ChatCondition condition, final String first, final String second,
			final String excluded) {
		final String description = condition.toString();
		assertTrue(description, description.contains(first));
		assertTrue(description, description.contains(second));
		assertFalse(description, description.contains(excluded));
	}
}
