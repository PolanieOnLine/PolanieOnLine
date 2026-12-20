/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.client;

import static org.junit.Assert.assertEquals;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Collections;

import org.junit.Test;

import games.stendhal.client.gui.j2d.Blend;
import games.stendhal.client.sprite.EmptySprite;
import games.stendhal.client.sprite.ImageSprite;
import games.stendhal.client.sprite.Sprite;

public class RoofLightRendererTest {
	@Test
	public void onlyCharacterPixelsUnderTheLightAreBrightened() {
		final BufferedImage glow = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D mask = glow.createGraphics();
		final Color night = new Color(128, 128, 128);
		mask.setColor(night);
		mask.fillRect(0, 0, glow.getWidth(), glow.getHeight());
		mask.dispose();

		final TileRenderer light = new TileRenderer();
		light.width = 2;
		light.height = 1;
		light.map = new int[] {0, 1};
		light.spriteMap = new Sprite[] {new EmptySprite(32, 32, "empty"), new ImageSprite(glow)};

		final int dark = 0xff404040;
		final int bright = 0xff7f7f7f;
		final BufferedImage body = new BufferedImage(4, 2, BufferedImage.TYPE_INT_ARGB);
		body.setRGB(1, 0, dark);
		body.setRGB(2, 0, dark);
		final Sprite sprite = new ImageSprite(body);

		final BufferedImage frame = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = frame.createGraphics();
		try {
			g.setColor(Color.BLUE);
			g.fillRect(0, 0, frame.getWidth(), frame.getHeight());
			GameScreenSpriteHelper.beginFrame(new PixelArtViewport(g, 1, 0, 0),
					Collections.emptyMap(), light, Blend.createBleach(night));
			try {
				GameScreenSpriteHelper.drawCharacterSprite(g, sprite, 30, 2, 0, 0);
				GameScreenSpriteHelper.drawCharacterSprite(g, sprite, 30, 4, 1, 0);
			} finally {
				GameScreenSpriteHelper.endFrame();
			}
			GameScreenSpriteHelper.drawCharacterSprite(g, sprite, 30, 6, 0, 0);
		} finally {
			g.dispose();
		}
		assertEquals(dark, frame.getRGB(31, 2));
		assertEquals(bright, frame.getRGB(32, 2));
		assertEquals(Color.BLUE.getRGB(), frame.getRGB(33, 2));
		assertEquals(bright, frame.getRGB(31, 4));
		assertEquals(dark, frame.getRGB(32, 6));
	}
}
