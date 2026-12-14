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
package utilities.RPClass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import org.junit.Test;

import games.stendhal.server.entity.item.Item;

public class ItemTestHelperTest {

	@Test
	public void createsDefaultAndNamedItems() {
		assertNotNull(ItemTestHelper.createItem());
		final Item item = ItemTestHelper.createItem("test item");
		assertEquals("test item", item.getName());
	}

	@Test
	public void createsConsumableItems() {
		assertNotNull(ConsumableTestHelper.createEater("consume"));
		assertNotNull(ConsumableTestHelper.createImmunizer("consume"));
	}
}
