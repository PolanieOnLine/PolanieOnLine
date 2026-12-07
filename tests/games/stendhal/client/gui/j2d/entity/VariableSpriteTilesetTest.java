package games.stendhal.client.gui.j2d.entity;

import static org.junit.Assert.*;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.junit.Test;
import games.stendhal.client.entity.StatefulEntity;
import games.stendhal.client.sprite.Sprite;
import marauroa.common.game.RPObject;

public class VariableSpriteTilesetTest {
	private RPObject object(String tileset, int index, int columns) {
		RPObject object = new RPObject();
		object.put("tileset", tileset); object.put("tile_index", index); object.put("tileset_columns", columns);
		object.put("class", "questuseable"); object.put("type", "block");
		return object;
	}
	private Sprite render(RPObject object) {
		StatefulEntity entity = new StatefulEntity(); entity.initialize(object);
		VariableSpriteEntity2DView<StatefulEntity> view = new VariableSpriteEntity2DView<StatefulEntity>();
		view.initialize(entity); view.buildRepresentation(entity);
		return view.getSprite();
	}
	@Test public void existingMapTilesKeepTheirDefaultSize() {
		Sprite sprite = render(object("item/documents/book", 2, 2));
		assertEquals(32, sprite.getWidth()); assertEquals(32, sprite.getHeight());
	}
	@Test public void orangeAndBlueFlamesUseCompleteNonSquareFrames() throws Exception {
		for (String name : new String[] {"mithril_ring_flame", "mithril_ring_flame_blue"}) {
			RPObject object = object("object/" + name, 3, 4);
			object.put("tileset_tile_width", 48); object.put("tileset_tile_height", 64);
			Sprite sprite = render(object);
			assertEquals(48, sprite.getWidth()); assertEquals(64, sprite.getHeight());
			BufferedImage sheet = ImageIO.read(new File("data/maps/tileset/object/" + name + ".png"));
			BufferedImage actual = new BufferedImage(48, 64, BufferedImage.TYPE_INT_ARGB);
			Graphics2D graphics = actual.createGraphics(); sprite.draw(graphics, 0, 0); graphics.dispose();
			for (int y = 0; y < 64; y++) for (int x = 0; x < 48; x++) {
				int expected = sheet.getRGB(144 + x, y), pixel = actual.getRGB(x, y);
				int alpha = expected >>> 24;
				assertEquals("Frame must not be cropped or shifted", alpha, pixel >>> 24);
				// Compatible translucent images may round premultiplied colour channels.
				for (int shift : new int[] {0, 8, 16}) {
					int expectedChannel = Math.round(((expected >>> shift) & 255) * alpha / 255f);
					int actualChannel = Math.round(((pixel >>> shift) & 255) * alpha / 255f);
					assertTrue(Math.abs(expectedChannel - actualChannel) <= 1);
				}
			}
		}
	}
	@Test public void invalidDimensionsFallbackAndOutOfBoundsFramesAreEmpty() {
		RPObject object = object("object/mithril_ring_flame", 0, 4);
		object.put("tileset_tile_width", -1); object.put("tileset_tile_height", 99999);
		assertEquals(32, render(object).getWidth()); assertEquals(32, render(object).getHeight());
		object.put("tileset_tile_width", 48); object.put("tileset_tile_height", 64); object.put("tile_index", 4);
		assertEquals(1, render(object).getWidth()); assertEquals(1, render(object).getHeight());
	}
	@Test public void perceptionUpdatesRefreshColourAndFrameWithoutReopeningTheView() {
		RPObject object = object("object/mithril_ring_flame", 0, 4);
		object.put("tileset_tile_width", 48); object.put("tileset_tile_height", 64);
		StatefulEntity entity = new StatefulEntity(); entity.initialize(object);
		UseableEntity2DView<StatefulEntity> view = new UseableEntity2DView<StatefulEntity>();
		view.initialize(entity); view.applyChanges();
		Sprite warm = view.getSprite();
		RPObject changes = new RPObject(); changes.put("tileset", "object/mithril_ring_flame_blue"); changes.put("tile_index", 2);
		object.put("tileset", changes.get("tileset")); object.put("tile_index", 2);
		entity.onChangedAdded(object, changes); view.applyChanges();
		assertNotSame(warm, view.getSprite());
		assertEquals(48, view.getSprite().getWidth()); assertEquals(64, view.getSprite().getHeight());
		BufferedImage image = new BufferedImage(48, 64, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics(); view.getSprite().draw(graphics, 0, 0); graphics.dispose();
		java.awt.Color colour = new java.awt.Color(image.getRGB(24, 40), true);
		assertTrue("The refreshed flame must visibly become blue", colour.getBlue() > colour.getRed());
	}
}
