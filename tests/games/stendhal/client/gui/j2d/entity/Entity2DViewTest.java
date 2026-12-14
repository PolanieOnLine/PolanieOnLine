/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
/* (C) Copyright 2026 - PolanieOnLine */
package games.stendhal.client.gui.j2d.entity;

import static org.junit.Assert.*;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import org.junit.Test;

import games.stendhal.client.entity.Entity;
import games.stendhal.client.sprite.ImageSprite;
import games.stendhal.client.sprite.ItemRarityOutline;
import games.stendhal.common.constants.ItemRarity;

public class Entity2DViewTest {
	@Test
	public void topLayerRoundsOnlyFinalDevicePositionWithoutBilinearFiltering() {
		final TestEntity entity = new TestEntity(0.2, 0.3);
		final TestView view = new TestView();
		view.initialize(entity);
		view.applyChanges();

		final BufferedImage image = new BufferedImage(64, 64,
				BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = image.createGraphics();
		try {
			graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
					RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			view.drawTop(graphics);
		} finally {
			graphics.dispose();
		}

		assertEquals(0.0, view.translateX, 0.0001);
		assertEquals(1.0, view.translateY, 0.0001);
		assertSame(RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR,
				view.interpolationHint);
	}

	@Test
	public void bodyAndNameplateSharePositionAtFractionalZoomAndHiDpi() {
		for (final double scale : new double[] {1.0, 1.25, 1.5, 2.0}) {
			final TestView view = new TestView();
			view.initialize(new TestEntity(0.2, 0.3));
			final BufferedImage image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
			final Graphics2D graphics = image.createGraphics();
			try {
				graphics.scale(scale, scale);
				graphics.translate(-0.37, 0.24);
				view.draw(graphics);
				final double bodyX = view.translateX;
				final double bodyY = view.translateY;
				assertSame(RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR, view.interpolationHint);
				view.drawTop(graphics);
				assertEquals(bodyX, view.translateX, 0.000001);
				assertEquals(bodyY, view.translateY, 0.000001);
				assertEquals(Math.round(bodyX + 6 * scale), bodyX + 6 * scale, 0.000001);
				assertEquals(Math.round(bodyY + 9 * scale), bodyY + 9 * scale, 0.000001);
			} finally {
				graphics.dispose();
			}
		}
	}

	private static final class TestEntity extends Entity {
		private TestEntity(final double x, final double y) {
			this.x = x;
			this.y = y;
		}
	}

	private static final class TestView extends Entity2DView<TestEntity> {
		private double translateX;
		private double translateY;
		private Object interpolationHint;

		@Override
		protected void buildRepresentation(final TestEntity entity) {
			// The test only needs positioning; no sprite is required.
		}

		@Override
		protected void draw(final Graphics2D graphics, final int x,
				final int y, final int width, final int height) {
			drawTop(graphics, x, y, width, height);
		}

		@Override
		protected void drawTop(final Graphics2D graphics, final int x,
				final int y, final int width, final int height) {
			translateX = graphics.getTransform().getTranslateX();
			translateY = graphics.getTransform().getTranslateY();
			interpolationHint = graphics.getRenderingHint(
					RenderingHints.KEY_INTERPOLATION);
		}
	}

	@Test
	public void groundOutlineHasOnlyFourImmediateNeighborsAndDoesNotCoverTheSprite() {
		final BufferedImage source = new BufferedImage(5, 5, BufferedImage.TYPE_INT_ARGB);
		source.setRGB(2, 2, 0xffffffff);
		final BufferedImage outline = ItemRarityOutline.create(source, ItemRarity.RARE);
		assertEquals(7, outline.getWidth());
		assertEquals(7, outline.getHeight());
		int count = 0;
		for (int y = 0; y < 7; y++) {
			for (int x = 0; x < 7; x++) {
				final int alpha = outline.getRGB(x, y) >>> 24;
				final boolean neighbor = Math.abs(x - 3) + Math.abs(y - 3) == 1;
				assertEquals(neighbor ? 255 : 0, alpha);
				if (alpha > 0) { count++; }
			}
		}
		assertEquals(4, count);
		assertEquals(0xffffffff, source.getRGB(2, 2));
	}

	@Test
	public void groundOutlinePreservesInventoryHueOpacityAndDrawingCoordinates() {
		final BufferedImage source = new BufferedImage(5, 5, BufferedImage.TYPE_INT_ARGB);
		source.setRGB(2, 2, 0xffffffff);
		final int[] alphas = {255, 128, 179, 102};
		final ItemRarity[] rarities = {ItemRarity.COMMON, ItemRarity.RARE, ItemRarity.EPIC, ItemRarity.LEGENDARY};
		for (int i = 0; i < rarities.length; i++) {
			final BufferedImage target = new BufferedImage(12, 12, BufferedImage.TYPE_INT_ARGB);
			final Graphics2D graphics = target.createGraphics();
			try {
				ItemRarityOutline.paint(graphics, new ImageSprite(source), rarities[i], 4, 4);
			} finally { graphics.dispose(); }
			final Color pixel = new Color(target.getRGB(5, 6), true);
			final Color color = Color.decode(rarities[i].getColorHex());
			assertTrue(Math.abs(alphas[i] - pixel.getAlpha()) <= 1);
			// Alpha compositing may round an unpremultiplied color by one unit.
			assertTrue(Math.abs(color.getRed() - pixel.getRed()) <= 1);
			assertTrue(Math.abs(color.getGreen() - pixel.getGreen()) <= 1);
			assertTrue(Math.abs(color.getBlue() - pixel.getBlue()) <= 1);
			assertEquals(0, target.getRGB(6, 6));
			assertEquals(0, target.getRGB(4, 6));
		}
	}

	@Test
	public void transparentPixelsAndMissingRarityDoNotGenerateAnOutline() {
		final BufferedImage source = new BufferedImage(5, 5, BufferedImage.TYPE_INT_ARGB);
		source.setRGB(2, 2, 0x10ffffff);
		assertEquals(0, ItemRarityOutline.create(source, ItemRarity.RARE).getRGB(2, 3));
		source.setRGB(2, 2, 0x11ffffff);
		assertNotEquals(0, ItemRarityOutline.create(source, ItemRarity.RARE).getRGB(2, 3));
		assertEquals(0, ItemRarityOutline.create(source, null).getRGB(2, 3));
	}
}
