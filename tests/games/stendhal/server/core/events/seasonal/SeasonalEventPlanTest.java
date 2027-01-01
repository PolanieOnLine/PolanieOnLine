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
package games.stendhal.server.core.events.seasonal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SeasonalEventPlanTest {
	@Test
	public void preparesChristmasEnabledVariant() throws Exception {
		final SeasonalZonePlan plan = SeasonalZonePlan.prepare(ChristmasEventPlan.PROPERTY, true);
		assertNotNull(plan);
		assertEquals(ChristmasEventPlan.PROPERTY, plan.getProperty());
	}

	@Test
	public void preparesChristmasDisabledVariant() throws Exception {
		assertNotNull(SeasonalZonePlan.prepare(ChristmasEventPlan.PROPERTY, false));
	}

	@Test
	public void preparesMineTownEnabledVariant() throws Exception {
		final SeasonalZonePlan plan = SeasonalZonePlan.prepare(MineTownEventPlan.PROPERTY, true);
		assertNotNull(plan);
		assertEquals(MineTownEventPlan.PROPERTY, plan.getProperty());
	}

	@Test
	public void preparesMineTownDisabledVariant() throws Exception {
		assertNotNull(SeasonalZonePlan.prepare(MineTownEventPlan.PROPERTY, false));
	}

	@Test
	public void preparesEasterEnabledVariant() throws Exception {
		final SeasonalZonePlan plan = SeasonalZonePlan.prepare(EasterEventPlan.PROPERTY, true);
		assertNotNull(plan);
		assertEquals(EasterEventPlan.PROPERTY, plan.getProperty());
	}

	@Test
	public void preparesEasterDisabledVariant() throws Exception {
		assertNotNull(SeasonalZonePlan.prepare(EasterEventPlan.PROPERTY, false));
	}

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

	@Test
	public void parsesCanonicalNamesAndAliases() {
		assertEquals(SeasonalEventType.CHRISTMAS, SeasonalEventType.parse("christmas"));
		assertEquals(SeasonalEventType.CHRISTMAS, SeasonalEventType.parse(" XMAS "));
		assertEquals(SeasonalEventType.MINE_TOWN, SeasonalEventType.parse("minetown"));
		assertEquals(SeasonalEventType.MINE_TOWN, SeasonalEventType.parse("mine-town"));
		assertEquals(SeasonalEventType.MINE_TOWN, SeasonalEventType.parse("REVIVAL"));
		assertEquals(SeasonalEventType.MINE_TOWN_CONSTRUCTION,
				SeasonalEventType.parse("minetownconstruction"));
		assertEquals(SeasonalEventType.MINE_TOWN_CONSTRUCTION,
				SeasonalEventType.parse("mine-town-construction"));
		assertEquals(SeasonalEventType.MINE_TOWN_CONSTRUCTION,
				SeasonalEventType.parse("CONSTRUCTION"));
		assertEquals(SeasonalEventType.EASTER, SeasonalEventType.parse("easter"));
	}

	@Test
	public void rejectsUnknownNames() {
		assertNull(SeasonalEventType.parse(null));
		assertNull(SeasonalEventType.parse(""));
		assertNull(SeasonalEventType.parse("easterbunny"));
	}

	@Test
	public void exposesCanonicalMetadata() {
		assertEquals("christmas", SeasonalEventType.CHRISTMAS.getCommandName());
		assertEquals("stendhal.christmas", SeasonalEventType.CHRISTMAS.getProperty());
		assertEquals("Mine Town Revival Weeks", SeasonalEventType.MINE_TOWN.getDisplayName());
		assertEquals("stendhal.minetownconstruction",
				SeasonalEventType.MINE_TOWN_CONSTRUCTION.getProperty());
		assertEquals("stendhal.easter", SeasonalEventType.EASTER.getProperty());
	}

	@Test
	public void readsEnabledStateFromCanonicalProperty() {
		final String property = SeasonalEventType.EASTER.getProperty();
		final String previous = System.getProperty(property);
		try {
			System.clearProperty(property);
			assertFalse(SeasonalEventType.EASTER.isEnabled());

			System.setProperty(property, "true");
			assertTrue(SeasonalEventType.EASTER.isEnabled());
		} finally {
			if (previous == null) {
				System.clearProperty(property);
			} else {
				System.setProperty(property, previous);
			}
		}
	}
}
