/* $Id$ */
/***************************************************************************
 *                   (C) Copyright 2003-2010 - Stendhal                    *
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

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.Log4J;
import utilities.PlayerTestHelper;

public class QuestStateConditionTest {
	private static final String QUEST = "questname";
	private static final String STATE = "valid";

	@BeforeClass
	public static void setUpWorld() {
		Log4J.init();
		MockStendlRPWorld.get();
		MockStendhalRPRuleProcessor.get();
	}

	@Test
	public void checksMatchingMissingAndDifferentQuestStates() {
		final Player player = PlayerTestHelper.createPlayer("player");
		assertMatches(player, false);

		player.setQuest(QUEST, STATE);
		assertMatches(player, true);
		player.setQuest(QUEST, "");
		assertMatches(player, false);
		player.setQuest(QUEST, null);
		assertMatches(player, false);
		player.setQuest(QUEST, "done");
		assertMatches(player, false);
	}

	@Test
	public void describesTheStateComparison() {
		assertEquals("QuestInState <questname[-1] = valid>", new QuestInStateCondition(QUEST, STATE).toString());
		assertEquals("QuestNotInState <questname[-1] = valid>", new QuestNotInStateCondition(QUEST, STATE).toString());
	}

	@Test
	public void equalityAndHashCodeUseTheState() {
		assertStateEquality(new QuestInStateCondition(QUEST, STATE), new QuestInStateCondition(QUEST, STATE),
				new QuestInStateCondition(QUEST, "done"), new QuestInStateCondition(QUEST, STATE) { });
		assertStateEquality(new QuestNotInStateCondition(QUEST, STATE), new QuestNotInStateCondition(QUEST, STATE),
				new QuestNotInStateCondition(QUEST, "done"), new QuestNotInStateCondition(QUEST, STATE) { });
	}

	private static void assertMatches(final Player player, final boolean matches) {
		assertEquals(matches, new QuestInStateCondition(QUEST, STATE).fire(player, null, null));
		assertEquals(!matches, new QuestNotInStateCondition(QUEST, STATE).fire(player, null, null));
	}

	private static void assertStateEquality(final ChatCondition condition, final ChatCondition same,
			final ChatCondition different, final ChatCondition subclass) {
		assertTrue(condition.equals(condition));
		assertFalse(condition.equals(null));
		assertFalse(condition.equals(new Object()));
		assertEquals(condition, same);
		assertEquals(condition.hashCode(), same.hashCode());
		assertFalse(condition.equals(different));
		assertEquals(condition, subclass);
	}

	private static List<ProgressCase> progressCases() {
		return Arrays.asList(
			condition("QuestStarted", QuestStartedCondition::new,
					name -> new QuestStartedCondition(name) { }, "", "done"),
			condition("QuestNotStarted", QuestNotStartedCondition::new,
					name -> new QuestNotStartedCondition(name) { }, null, "rejected"),
			condition("QuestActive", QuestActiveCondition::new,
					name -> new QuestActiveCondition(name) { }, ""),
			condition("QuestNotActive", QuestNotActiveCondition::new,
					name -> new QuestNotActiveCondition(name) { }, null, "rejected", "done"),
			condition("QuestCompleted", QuestCompletedCondition::new,
					name -> new QuestCompletedCondition(name) { }, "done"),
			condition("QuestNotCompleted", QuestNotCompletedCondition::new,
					name -> new QuestNotCompletedCondition(name) { }, null, "rejected", ""));
	}

	private static ProgressCase condition(final String label, final Function<String, ChatCondition> factory,
			final Function<String, ChatCondition> subclass, final String... matchingStates) {
		return new ProgressCase(label, factory, subclass, Arrays.asList(matchingStates));
	}

	@Test
	public void matchesQuestProgress() {
		for (final ProgressCase progress : progressCases()) {
			final Player player = PlayerTestHelper.createPlayer("player");
			final ChatCondition condition = progress.factory.apply(QUEST);
			assertEquals("Unset quest", progress.matchingStates.contains(null), condition.fire(player, null, null));

			for (final String state : new String[] {"", "done", "rejected", null}) {
				player.setQuest(QUEST, state);
				assertEquals("Quest state: [" + state + "]", progress.matchingStates.contains(state),
						condition.fire(player, null, null));
			}
		}
	}

	@Test
	public void describesQuest() {
		for (final ProgressCase progress : progressCases()) {
			assertEquals(progress.label + " <" + QUEST + ">", progress.factory.apply(QUEST).toString());
		}
	}

	@Test
	public void equalConditionsHaveTheSameHashCode() {
		for (final ProgressCase progress : progressCases()) {
			final ChatCondition condition = progress.factory.apply(QUEST);
			final ChatCondition equivalent = progress.factory.apply(QUEST);

			assertTrue(condition.equals(condition));
			assertFalse(condition.equals(null));
			assertNotEquals(condition, new Object());
			assertNotEquals(condition, progress.factory.apply("other quest"));
			assertEquals(condition, equivalent);
			assertEquals(condition, progress.subclass.apply(QUEST));
			assertEquals(condition.hashCode(), equivalent.hashCode());
		}
	}

	private static final class ProgressCase {
		private final String label;
		private final Function<String, ChatCondition> factory;
		private final Function<String, ChatCondition> subclass;
		private final List<String> matchingStates;

		private ProgressCase(final String label, final Function<String, ChatCondition> factory,
				final Function<String, ChatCondition> subclass, final List<String> matchingStates) {
			this.label = label;
			this.factory = factory;
			this.subclass = subclass;
			this.matchingStates = matchingStates;
		}
	}
}
