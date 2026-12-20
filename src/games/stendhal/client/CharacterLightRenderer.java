/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.client;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import games.stendhal.client.sprite.Sprite;

/** Applies local map lighting to the visible pixels of a character. */
final class CharacterLightRenderer {
	private BufferedImage buffer;
	private BufferedImage lightBuffer;

	void draw(final Graphics2D graphics, final Sprite sprite, final int x, final int y,
			final int worldX, final int worldY, final TileRenderer ground, final TileRenderer roof,
			final Composite blend) {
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
		final boolean groundLit = ground != null && ground.hasTiles(left, top, columns, rows);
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
				// Merge the masks first so each pixel is lit once. The roof mask
				// sits above the ground mask, as it does on the map.
				lightBuffer = ensureSize(lightBuffer, width, height);
				final Graphics2D light = clearBuffer(lightBuffer, width, height);
				try {
					light.translate(-worldX, -worldY);
					ground.draw(light, left, top, columns, rows);
					roof.draw(light, left, top, columns, rows);
				} finally {
					light.dispose();
				}
				scratch.drawImage(lightBuffer, 0, 0, width, height, 0, 0, width, height, null);
			} else {
				scratch.translate(-worldX, -worldY);
				(roofLit ? roof : ground).draw(scratch, left, top, columns, rows);
			}
		} finally {
			scratch.dispose();
		}
		graphics.drawImage(buffer, x, y, x + width, y + height, 0, 0, width, height, null);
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
		graphics.setClip(0, 0, width, height);
		graphics.setComposite(AlphaComposite.Clear);
		graphics.fillRect(0, 0, width, height);
		graphics.setComposite(AlphaComposite.SrcOver);
		return graphics;
	}
}
