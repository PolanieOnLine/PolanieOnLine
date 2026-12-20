/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.client;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import games.stendhal.client.sprite.Sprite;

/** Applies the roof adjustment layer to the visible pixels of a character. */
final class RoofLightRenderer {
	private BufferedImage buffer;

	void draw(final Graphics2D graphics, final Sprite sprite, final int x, final int y,
			final int worldX, final int worldY, final TileRenderer light, final Composite blend) {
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
		if (!light.hasTiles(left, top, columns, rows)) {
			sprite.draw(graphics, x, y);
			return;
		}

		final int bufferWidth = buffer == null ? 0 : buffer.getWidth();
		final int bufferHeight = buffer == null ? 0 : buffer.getHeight();
		if (bufferWidth < width || bufferHeight < height) {
			buffer = new BufferedImage(Math.max(bufferWidth, width), Math.max(bufferHeight, height),
					BufferedImage.TYPE_INT_ARGB);
		}
		final Graphics2D scratch = buffer.createGraphics();
		try {
			scratch.setClip(0, 0, width, height);
			scratch.setComposite(AlphaComposite.Clear);
			scratch.fillRect(0, 0, width, height);
			scratch.setComposite(AlphaComposite.SrcOver);
			sprite.draw(scratch, 0, 0);
			// The map blend preserves the sprite's alpha, including empty pixels.
			scratch.translate(-worldX, -worldY);
			scratch.setComposite(blend);
			light.draw(scratch, left, top, columns, rows);
		} finally {
			scratch.dispose();
		}
		graphics.drawImage(buffer, x, y, x + width, y + height, 0, 0, width, height, null);
	}
}
