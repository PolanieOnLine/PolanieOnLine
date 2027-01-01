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

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

import games.stendhal.client.sprite.Sprite;

/** Applies local map lighting to the visible pixels of a character. */
final class CharacterLightRenderer {
	private BufferedImage buffer;
	private BufferedImage groundMask;
	private BufferedImage roofMask;

	void draw(final Graphics2D graphics, final Sprite sprite, final int x, final int y,
			final int worldX, final int worldY, final int footY, final TileRenderer ground,
			final TileRenderer roof, final Composite blend) {
		final int width = sprite.getWidth();
		final int height = sprite.getHeight();
		if (width <= 0 || height <= 0) {
			return;
		}
		final int tileSize = IGameScreen.SIZE_UNIT_PIXELS;
		final int left = Math.max(0, Math.floorDiv(worldX, tileSize));
		final int top = Math.max(0, Math.floorDiv(worldY, tileSize));
		final int columns = Math.floorDiv(worldX + width - 1, tileSize) + 1 - left;
		final int rows = Math.floorDiv(worldY + height - 1, tileSize) + 1 - top;
		final int footRow = Math.floorDiv(footY, tileSize);
		final boolean groundLit = ground != null && footRow >= 0 && ground.hasTiles(left, footRow, columns, 1);
		final boolean roofLit = roof != null && roof.hasTiles(left, top, columns, rows);
		if (!groundLit && !roofLit) {
			sprite.draw(graphics, x, y);
			return;
		}

		buffer = ensureSize(buffer, width, height);
		final Graphics2D scratch = clearBuffer(buffer, width, height);
		try {
			sprite.draw(scratch, 0, 0);
			// The map blend preserves the sprite's alpha, including empty pixels.
			scratch.setComposite(blend);
			if (groundLit && roofLit) {
				groundMask = ensureSize(groundMask, width, height);
				roofMask = ensureSize(roofMask, width, height);
				final Graphics2D floorLight = clearBuffer(groundMask, width, height);
				try {
					drawGroundLight(floorLight, ground, worldX, footY, footRow, left, columns, height);
				} finally {
					floorLight.dispose();
				}
				final Graphics2D upperLight = clearBuffer(roofMask, width, height);
				try {
					upperLight.translate(-worldX, -worldY);
					roof.draw(upperLight, left, top, columns, rows);
				} finally {
					upperLight.dispose();
				}
				mergeLightMasks(width, height);
				scratch.drawImage(groundMask, 0, 0, width, height, 0, 0, width, height, null);
			} else if (groundLit) {
				drawGroundLight(scratch, ground, worldX, footY, footRow, left, columns, height);
			} else {
				scratch.translate(-worldX, -worldY);
				roof.draw(scratch, left, top, columns, rows);
			}
		} finally {
			scratch.dispose();
		}
		graphics.drawImage(buffer, x, y, x + width, y + height, 0, 0, width, height, null);
	}

	private void mergeLightMasks(final int width, final int height) {
		final int[] ground = ((DataBufferInt) groundMask.getRaster().getDataBuffer()).getData();
		final int[] roof = ((DataBufferInt) roofMask.getRaster().getDataBuffer()).getData();
		// Dark edges in either mask must not hide another light. Take the
		// maximum in each channel, then apply the map blend once.
		for (int y = 0; y < height; y++) {
			final int groundRow = y * groundMask.getWidth();
			final int roofRow = y * roofMask.getWidth();
			for (int x = 0; x < width; x++) {
				final int below = ground[groundRow + x];
				final int above = roof[roofRow + x];
				ground[groundRow + x] = Math.max(below >>> 24, above >>> 24) << 24
						| Math.max(below & 0x00ff0000, above & 0x00ff0000)
						| Math.max(below & 0x0000ff00, above & 0x0000ff00)
						| Math.max(below & 0x000000ff, above & 0x000000ff);
			}
		}
	}

	private void drawGroundLight(final Graphics2D graphics, final TileRenderer ground,
			final int worldX, final int footY, final int footRow, final int left,
			final int columns, final int spriteHeight) {
		final AffineTransform transform = graphics.getTransform();
		// Project the row under the feet up the sprite, which extends above its footprint.
		graphics.scale(1, spriteHeight);
		graphics.translate(-worldX, -footY);
		try {
			ground.draw(graphics, left, footRow, columns, 1);
		} finally {
			graphics.setTransform(transform);
		}
	}

	private BufferedImage ensureSize(final BufferedImage image, final int width, final int height) {
		final int oldWidth = image == null ? 0 : image.getWidth();
		final int oldHeight = image == null ? 0 : image.getHeight();
		if (oldWidth >= width && oldHeight >= height) {
			return image;
		}
		return new BufferedImage(Math.max(oldWidth, width), Math.max(oldHeight, height), BufferedImage.TYPE_INT_ARGB);
	}

	private Graphics2D clearBuffer(final BufferedImage image, final int width, final int height) {
		final Graphics2D graphics = image.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
				RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
		graphics.setClip(0, 0, width, height);
		graphics.setComposite(AlphaComposite.Clear);
		graphics.fillRect(0, 0, width, height);
		graphics.setComposite(AlphaComposite.SrcOver);
		return graphics;
	}
}
