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
package games.stendhal.client;

/** Immutable native-pixel position captured for one displayed entity frame. */
public final class EntityRenderPosition {
	private final double pixelX;
	private final double pixelY;
	private final double width;

	public EntityRenderPosition(final double pixelX, final double pixelY, final double width) {
		this.pixelX = pixelX;
		this.pixelY = pixelY;
		this.width = width;
	}

	public double getPixelX() { return pixelX; }
	public double getPixelY() { return pixelY; }
	public double getWidth() { return width; }
}
