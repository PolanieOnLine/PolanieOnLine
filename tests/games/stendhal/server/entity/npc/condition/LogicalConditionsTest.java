/* Copyright (C) 2003-2011 - Stendhal; GPL version 2 or later. */
package games.stendhal.server.entity.npc.condition;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.Log4J;
import utilities.PlayerTestHelper;

public class LogicalConditionsTest {
	private static final ChatCondition TRUE = new AlwaysTrueCondition();
	private static final ChatCondition FALSE = new NotCondition(TRUE);

	@BeforeClass
	public static void setupWorld() {
		Log4J.init();
		MockStendlRPWorld.get();
	}

	@Test
	public void constantConditionsReturnTheirTruthValues() {
		final ChatCondition alwaysFalse = new AlwaysFalseCondition();
		assertTrue(TRUE.fire(null, null, null));
		assertFalse(alwaysFalse.fire(null, null, null));

		assertEquals("true", TRUE.toString());
		assertEquals("false", alwaysFalse.toString());
		assertEquivalent(TRUE, new AlwaysTrueCondition(), new AlwaysTrueCondition() { });
		assertEquivalent(alwaysFalse, new AlwaysFalseCondition(), new AlwaysFalseCondition() { });
	}

	@Test
	public void andRequiresEveryConditionToMatch() {
		final Player player = PlayerTestHelper.createPlayer("player");
		assertTrue(new AndCondition().fire(player, null, null));
		assertTrue(new AndCondition(TRUE).fire(player, null, null));
		assertFalse(new AndCondition(TRUE, FALSE).fire(player, null, null));
		assertFalse(new AndCondition(FALSE, TRUE).fire(player, null, null));
		assertFalse(new AndCondition(new AdminCondition()).fire(player, null, null));
	}

	@Test
	public void orRequiresAtLeastOneConditionToMatch() {
		final Player player = PlayerTestHelper.createPlayer("player");
		assertFalse(new OrCondition().fire(player, null, null));
		assertTrue(new OrCondition(TRUE).fire(player, null, null));
		assertTrue(new OrCondition(TRUE, FALSE).fire(player, null, null));
		assertTrue(new OrCondition(FALSE, TRUE).fire(player, null, null));
		assertFalse(new OrCondition(new AdminCondition()).fire(player, null, null));
	}

	@Test
	public void notReversesTheCondition() {
		final ChatCondition notFalse = new NotCondition(new AlwaysFalseCondition());
		assertFalse(FALSE.fire(null, null, null));
		assertTrue(notFalse.fire(null, null, null));
		assertEquals("NOT <true>", FALSE.toString());
		assertEquals("NOT <false>", notFalse.toString());
		assertEquivalent(FALSE, new NotCondition(TRUE), new NotCondition(TRUE) { });
	}

	@Test
	public void andEqualityUsesItsChildren() {
		final AndCondition empty = new AndCondition();
		final AndCondition withNull = new AndCondition((ChatCondition) null);
		assertEquivalent(empty, new AndCondition(), new AndCondition() { });
		assertEquals(withNull, new AndCondition((ChatCondition) null));
		assertEquals(withNull.hashCode(), new AndCondition((ChatCondition) null).hashCode());
		assertNotEquals(withNull, empty);
		assertNotEquals(empty, withNull);
		assertNotEquals(withNull, new AndCondition(FALSE));

		final ChatCondition quest = new QuestInStateCondition("quest", "start");
		final ChatCondition compound = new AndCondition(quest,
				new KilledCondition("dark elf archer", "dark elf captain", "thing"));
		assertNotEquals(compound, quest);
		assertNotEquals(quest, compound);
	}

	@Test
	public void orEqualityUsesItsChildren() {
		final OrCondition empty = new OrCondition();
		final OrCondition withNull = new OrCondition((ChatCondition) null);
		assertEquivalent(empty, new OrCondition(), new OrCondition() { });
		assertEquals(withNull, new OrCondition((ChatCondition) null));
		assertEquals(withNull.hashCode(), new OrCondition((ChatCondition) null).hashCode());
		assertNotEquals(withNull, empty);
		assertNotEquals(empty, withNull);
		assertNotEquals(withNull, new OrCondition(FALSE));
	}

	@Test
	public void compositeDescriptionsIncludeTheirChildren() {
		assertEquals("[]", new AndCondition().toString());
		assertEquals("[true]", new AndCondition(TRUE).toString());
		assertEquals("[true, NOT <true>]", new AndCondition(TRUE, FALSE).toString());
		assertEquals("[NOT <true>]", new AndCondition(FALSE).toString());
		assertEquals("or <[]>", new OrCondition().toString());
		assertEquals("or <[true]>", new OrCondition(TRUE).toString());
		assertEquals("or <[true, NOT <true>]>", new OrCondition(TRUE, FALSE).toString());
		assertEquals("or <[NOT <true>]>", new OrCondition(FALSE).toString());
	}

	private static void assertEquivalent(final ChatCondition condition, final ChatCondition other,
			final ChatCondition subclass) {
		assertTrue(condition.equals(condition));
		assertFalse(condition.equals(null));
		assertNotEquals(condition, Integer.valueOf(100));
		assertEquals(condition, other);
		assertEquals(condition, subclass);
		assertEquals(condition.hashCode(), other.hashCode());
	}
}
