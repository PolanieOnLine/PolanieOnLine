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
package games.stendhal.server.entity.item.scroll;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WhiteBalloonScrollTest {
	@Test
	public void normalAndAlternativeZakopaneCloudsBelongToTimedArea() {
		assertTrue(WhiteBalloonScroll.isZakopaneCloudZone("6_zakopane_clouds"));
		assertTrue(WhiteBalloonScroll.isZakopaneCloudZone("alt_6_zakopane_clouds"));
	}

	@Test
	public void otherAlternativeZonesAreNotZakopaneClouds() {
		assertFalse(WhiteBalloonScroll.isZakopaneCloudZone("alt_6_kikareukin_islands"));
	}
}
