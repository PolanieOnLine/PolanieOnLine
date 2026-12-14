/* Copyright (C) 2003-2010 - Stendhal; GPL version 2 or later. */
package games.stendhal.server.entity.npc.condition;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.Log4J;
import utilities.PlayerTestHelper;

@RunWith(Parameterized.class)
public class QuestProgressConditionTest {
	private static final String QUEST = "questname";

	@Parameters(name = "{0}")
	public static Object[][] conditions() {
		return new Object[][] {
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
					name -> new QuestNotCompletedCondition(name) { }, null, "rejected", "")
		};
	}

	private static Object[] condition(final String label, final Function<String, ChatCondition> factory,
			final Function<String, ChatCondition> subclass, final String... matchingStates) {
		return new Object[] {label, factory, subclass, Arrays.asList(matchingStates)};
	}

	private final String label;
	private final Function<String, ChatCondition> factory;
	private final Function<String, ChatCondition> subclass;
	private final List<String> matchingStates;

	public QuestProgressConditionTest(final String label, final Function<String, ChatCondition> factory,
			final Function<String, ChatCondition> subclass, final List<String> matchingStates) {
		this.label = label;
		this.factory = factory;
		this.subclass = subclass;
		this.matchingStates = matchingStates;
	}

	@BeforeClass
	public static void setupWorld() {
		Log4J.init();
		MockStendlRPWorld.get();
	}

	@AfterClass
	public static void resetWorld() {
		MockStendlRPWorld.reset();
	}

	@Test
	public void matchesQuestProgress() {
		final Player player = PlayerTestHelper.createPlayer("player");
		final ChatCondition condition = factory.apply(QUEST);
		assertEquals("Unset quest", matchingStates.contains(null), condition.fire(player, null, null));

		for (final String state : new String[] {"", "done", "rejected", null}) {
			player.setQuest(QUEST, state);
			assertEquals("Quest state: [" + state + "]", matchingStates.contains(state),
					condition.fire(player, null, null));
		}
	}

	@Test
	public void describesQuest() {
		assertEquals(label + " <" + QUEST + ">", factory.apply(QUEST).toString());
	}

	@Test
	public void equalConditionsHaveTheSameHashCode() {
		final ChatCondition condition = factory.apply(QUEST);
		final ChatCondition equivalent = factory.apply(QUEST);

		assertTrue(condition.equals(condition));
		assertFalse(condition.equals(null));
		assertNotEquals(condition, new Object());
		assertNotEquals(condition, factory.apply("other quest"));
		assertEquals(condition, equivalent);
		assertEquals(condition, subclass.apply(QUEST));
		assertEquals(condition.hashCode(), equivalent.hashCode());
	}
}
