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

public class CharacterLightRendererTest {
	private static final Color NIGHT = new Color(128, 128, 128);
	private static final int DARK = 0xff404040;
	private static final int BRIGHT = 0xff7f7f7f;

	@Test
	public void onlyCharacterPixelsUnderTheLightAreBrightened() {
		final TileRenderer light = layer(null, mask(32));

		final BufferedImage body = new BufferedImage(4, 2, BufferedImage.TYPE_INT_ARGB);
		body.setRGB(1, 0, DARK);
		body.setRGB(2, 0, DARK);
		final Sprite sprite = new ImageSprite(body);

		final BufferedImage frame = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = frame.createGraphics();
		try {
			g.setColor(Color.BLUE);
			g.fillRect(0, 0, frame.getWidth(), frame.getHeight());
			GameScreenSpriteHelper.beginFrame(new PixelArtViewport(g, 1, 0, 0),
					Collections.emptyMap(), null, light, Blend.createBleach(NIGHT));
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
		assertEquals(DARK, frame.getRGB(31, 2));
		assertEquals(BRIGHT, frame.getRGB(32, 2));
		assertEquals(Color.BLUE.getRGB(), frame.getRGB(33, 2));
		assertEquals(BRIGHT, frame.getRGB(31, 4));
		assertEquals(DARK, frame.getRGB(32, 6));
	}

	@Test
	public void groundAndRoofCanLightTheSameSpriteWithoutDoublingTheLight() {
		final Sprite glow = mask(32);
		final TileRenderer ground = layer(glow, glow, null, null);
		final TileRenderer roof = layer(null, mask(16), glow, null);
		final BufferedImage sprite = new BufferedImage(100, 1, BufferedImage.TYPE_INT_ARGB);
		for (int x = 0; x < sprite.getWidth(); x++) {
			sprite.setRGB(x, 0, DARK);
		}

		final BufferedImage frame = new BufferedImage(100, 1, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = frame.createGraphics();
		try {
			new CharacterLightRenderer().draw(graphics, new ImageSprite(sprite),
					0, 0, 0, 0, ground, roof, Blend.createBleach(NIGHT));
		} finally {
			graphics.dispose();
		}
		assertEquals(BRIGHT, frame.getRGB(10, 0)); // Ground only
		assertEquals(BRIGHT, frame.getRGB(40, 0)); // Both masks
		assertEquals(BRIGHT, frame.getRGB(56, 0)); // Ground through the transparent roof
		assertEquals(BRIGHT, frame.getRGB(74, 0)); // Roof only
		assertEquals(DARK, frame.getRGB(98, 0));
	}

	private Sprite mask(final int litWidth) {
		final BufferedImage glow = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D mask = glow.createGraphics();
		mask.setColor(NIGHT);
		mask.fillRect(0, 0, litWidth, glow.getHeight());
		mask.dispose();
		return new ImageSprite(glow);
	}

	private TileRenderer layer(final Sprite... tiles) {
		final TileRenderer light = new TileRenderer();
		light.width = tiles.length;
		light.height = 1;
		light.map = new int[tiles.length];
		light.spriteMap = new Sprite[tiles.length];
		for (int i = 0; i < tiles.length; i++) {
			if (tiles[i] != null) {
				light.map[i] = 1;
				light.spriteMap[i] = tiles[i];
			} else {
				light.spriteMap[i] = new EmptySprite(32, 32, "empty");
			}
		}
		return light;
	}
}
