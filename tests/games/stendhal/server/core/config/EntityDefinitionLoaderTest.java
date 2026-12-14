/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.server.core.config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.net.URI;
import java.util.List;

import org.junit.Test;

import games.stendhal.server.core.rule.defaultruleset.DefaultCreature;
import games.stendhal.server.core.rule.defaultruleset.DefaultItem;

public class EntityDefinitionLoaderTest {
	@Test
	public void legendaryIceElementalDefaultsToFullyVisible() throws Exception {
		final List<DefaultCreature> definitions = new CreaturesXMLLoader().load(
				new URI("/data/conf/creatures/stendhal/elemental.xml"));
		DefaultCreature ice = null;
		for (final DefaultCreature creature : definitions) {
			if ("legendarny żywioł lodu".equals(creature.getCreatureName())) ice = creature;
		}
		assertNotNull(ice);
		assertEquals(100, ice.getVisibility());
	}

	@Test
	public void eachDefinitionHasItsOwnVisibilityAndExplicitZeroIsPreserved() throws Exception {
		final List<DefaultCreature> definitions = new CreaturesXMLLoader().load(new URI(
				"/games/stendhal/server/core/config/testcreaturevisibility.xml"));
		final int[] expected = {100, 25, 100, 0, 100};
		assertEquals(expected.length, definitions.size());
		for (int i = 0; i < expected.length; i++) {
			assertEquals("Creature " + i, expected[i], definitions.get(i).getVisibility());
		}
	}

	@Test
	public void readsRarityMetadataAndResetsOptionalDefinitionValues()
			throws Exception {
		final List<DefaultItem> items = new ItemsXMLLoader().load(
				new URI("testrarityitems.xml"));

		assertEquals(3, items.size());
		assertEquals(Boolean.FALSE, items.get(0).getRarityEnabled());
		assertEquals("boss", items.get(0).getRarityProfile());
		assertEquals(123, items.get(0).getValue());
		assertEquals(4.0, items.get(0).getWeight(), 0.0);

		assertNull(items.get(1).getRarityEnabled());
		assertEquals("default", items.get(1).getRarityProfile());
		assertEquals(0, items.get(1).getValue());
		assertEquals(0.0, items.get(1).getWeight(), 0.0);
		assertFalse(items.get(1).getAttributes().isEmpty());

		assertEquals(Boolean.TRUE, items.get(2).getRarityEnabled());
	}
}
