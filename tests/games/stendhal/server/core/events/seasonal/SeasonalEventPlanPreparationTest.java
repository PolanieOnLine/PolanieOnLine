/***************************************************************************
 *                   Copyright © 2026 - PolanieOnLine                      *
 ***************************************************************************/
package games.stendhal.server.core.events.seasonal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SeasonalEventPlanPreparationTest {
	@FunctionalInterface
	private interface PreparePlan {
		PreparedSeasonalEventPlan prepare(boolean enabled) throws Exception;
	}

	@Test
	public void preparesEasterVariantsWithoutChangingTheSetting() throws Exception {
		assertPreparation(EasterEventPlan.PROPERTY, EasterEventPlan::prepare);
	}

	@Test
	public void preparesMineTownVariantsWithoutChangingTheSetting() throws Exception {
		assertPreparation(MineTownEventPlan.PROPERTY, MineTownEventPlan::prepare);
	}

	@Test
	public void preparesConstructionVariantsWithoutChangingTheSetting() throws Exception {
		assertPreparation(MineTownConstructionEventPlan.PROPERTY, MineTownConstructionEventPlan::prepare);
	}

	@Test
	public void preparesConstructionAroundActiveMineTownWithoutChangingEitherSetting() throws Exception {
		final String mineTown = MineTownEventPlan.PROPERTY;
		final String construction = MineTownConstructionEventPlan.PROPERTY;
		final String previousMineTown = System.getProperty(mineTown);
		final String previousConstruction = System.getProperty(construction);
		try {
			System.setProperty(mineTown, "true");
			System.clearProperty(construction);

			assertNotNull(MineTownConstructionEventPlan.prepare(true));
			assertNotNull(MineTownConstructionEventPlan.prepare(false));

			assertEquals("true", System.getProperty(mineTown));
			assertNull(System.getProperty(construction));
		} finally {
			restoreProperty(construction, previousConstruction);
			restoreProperty(mineTown, previousMineTown);
		}
	}

	private static void assertPreparation(final String property, final PreparePlan plan) throws Exception {
		final String previousValue = System.getProperty(property);
		try {
			System.clearProperty(property);
			assertTrue(plan.prepare(true).isEnabled());
			assertNull(System.getProperty(property));

			System.setProperty(property, "true");
			assertFalse(plan.prepare(false).isEnabled());
			assertEquals("true", System.getProperty(property));
		} finally {
			restoreProperty(property, previousValue);
		}
	}

	private static void restoreProperty(final String property, final String value) {
		if (value == null) {
			System.clearProperty(property);
		} else {
			System.setProperty(property, value);
		}
	}
}
