/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.client.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Point;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.client.entity.Creature;
import games.stendhal.client.entity.IEntity;
import games.stendhal.client.entity.Item;
import games.stendhal.client.entity.factory.EntityFactory;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.game.RPObject;
import utilities.RPClass.ItemTestHelper;

public class GroundInteractionTest {
	@BeforeClass
	public static void initUI() {
		games.stendhal.client.util.UserInterfaceTestHelper.initUserInterface();
	}
	@Test
	public void groundItemTooltipUsesStructuredRarityPresentation() {
		final RPObject object = ItemTestHelper.createItem("miecz testowy");
		object.put("rarity_id", "epic");
		final IEntity item = EntityFactory.createEntity(object);

		final String tooltip = GroundContainer.buildGroundItemToolTip(item);

		assertTrue(tooltip.contains("Miecz testowy"));
		assertTrue(tooltip.contains("Epicki"));
		assertTrue(tooltip.contains("#9b59b6"));
	}

	@Test
	public void noGroundEntityDoesNotCreateTooltip() {
		assertNull(GroundContainer.buildGroundItemToolTip(null));
	}

	@Test
	public void creatureHoverFollowsLiveArmorUpdatesAndDoesNotGuessForLegacyServers() {
		final RPObject object = new RPObject();
		final Creature creature = new Creature();
		creature.initialize(object);
		assertNull(GroundContainer.buildGroundItemToolTip(creature));
		object.put("armor_type", "light");
		assertEquals("Pancerz lekki", GroundContainer.buildGroundItemToolTip(creature));
		object.put("armor_type", "heavy");
		object.put("base_armor_hp", 1122);
		object.put("armor_hp", 1122);
		creature.initialize(object);
		assertEquals("Pancerz ciężki", GroundContainer.buildGroundItemToolTip(creature));
		object.put("armor_hp", 0);
		creature.initialize(object);
		assertEquals("Pancerz ciężki", GroundContainer.buildGroundItemToolTip(creature));
		object.put("armor_hp", 1122);
		creature.initialize(object);
		object.put("armor_type", "none");
		assertNull(GroundContainer.buildGroundItemToolTip(creature));
		object.put("armor_type", "medium");
		assertEquals("Pancerz średni", GroundContainer.buildGroundItemToolTip(creature));
		object.put("armor_type", "unknown");
		assertNull(GroundContainer.buildGroundItemToolTip(creature));
		object.remove("armor_type");
		assertNull(GroundContainer.buildGroundItemToolTip(creature));
	}

	@Test
	public void detachedItemCannotGenerateADropAction() {
		MockStendlRPWorld.get();
		final RPObject object = new RPObject();
		object.setRPClass("item"); object.put("id", 42);
		object.put("name", "sztylecik");
		final Item item = new Item();
		item.initialize(object);
		// No screen/client is needed: an invalid source must return before using either.
		new GroundContainer(null, null, null).dropEntity(item, -1, new Point(0, 0));
	}
}
