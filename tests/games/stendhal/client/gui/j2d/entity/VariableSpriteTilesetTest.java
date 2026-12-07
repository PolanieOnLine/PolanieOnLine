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
	@Test public void orangeAndBlueCampfiresUseCompleteNonSquareFrames() throws Exception {
		for (String name : new String[] {"mithril_ring_hearth", "mithril_ring_hearth_blue"}) {
			RPObject object = object("object/" + name, 3, 2);
			object.put("tileset_tile_width", 32); object.put("tileset_tile_height", 48);
			Sprite sprite = render(object);
			assertEquals(32, sprite.getWidth()); assertEquals(48, sprite.getHeight());
			BufferedImage sheet = ImageIO.read(new File("data/maps/tileset/object/" + name + ".png"));
			BufferedImage actual = new BufferedImage(32, 48, BufferedImage.TYPE_INT_ARGB);
			Graphics2D graphics = actual.createGraphics(); sprite.draw(graphics, 0, 0); graphics.dispose();
			for (int y = 0; y < 48; y++) for (int x = 0; x < 32; x++) {
				int expected = sheet.getRGB(32 + x, 48 + y), pixel = actual.getRGB(x, y);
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
		RPObject object = object("object/mithril_ring_hearth", 0, 2);
		object.put("tileset_tile_width", -1); object.put("tileset_tile_height", 99999);
		assertEquals(32, render(object).getWidth()); assertEquals(32, render(object).getHeight());
		object.put("tileset_tile_width", 32); object.put("tileset_tile_height", 48); object.put("tile_index", 4);
		assertEquals(1, render(object).getWidth()); assertEquals(1, render(object).getHeight());
	}
	@Test public void campfireWoodAndStonesStayStillAcrossAllFramesAndColours() throws Exception {
		BufferedImage reference = ImageIO.read(new File("data/maps/tileset/object/mithril_ring_hearth.png"));
		for (String name : new String[] {"mithril_ring_hearth", "mithril_ring_hearth_blue"}) {
			BufferedImage sheet = ImageIO.read(new File("data/maps/tileset/object/" + name + ".png"));
			for (int frame = 0; frame < 4; frame++) for (int y = 0; y < 48; y++) for (int x = 0; x < 32; x++) {
				// These two wood pixels touch the flame and must remain part of the static base.
				boolean woodAtFlameRoot = (x == 17 && y == 25) || (x == 16 && y == 26);
				if (x >= 9 && x < 24 && y < 27 && !woodAtFlameRoot) continue;
				assertEquals("Wood and stones must not flicker or change with the flame colour",
						reference.getRGB(x, y), sheet.getRGB(frame % 2 * 32 + x, frame / 2 * 48 + y));
			}
		}
	}
	@Test public void changingFireColourKeepsTheExactSameFlameSilhouette() throws Exception {
		BufferedImage warm = ImageIO.read(new File("data/maps/tileset/object/mithril_ring_hearth.png"));
		BufferedImage blue = ImageIO.read(new File("data/maps/tileset/object/mithril_ring_hearth_blue.png"));
		for (int y = 0; y < warm.getHeight(); y++) for (int x = 0; x < warm.getWidth(); x++) {
			assertEquals("A colour change must not redraw or move the fire", warm.getRGB(x, y) >>> 24, blue.getRGB(x, y) >>> 24);
		}
	}
	@Test public void perceptionUpdatesRefreshColourAndFrameWithoutReopeningTheView() {
		RPObject object = object("object/mithril_ring_hearth", 0, 2);
		object.put("tileset_tile_width", 32); object.put("tileset_tile_height", 48);
		StatefulEntity entity = new StatefulEntity(); entity.initialize(object);
		UseableEntity2DView<StatefulEntity> view = new UseableEntity2DView<StatefulEntity>();
		view.initialize(entity); view.applyChanges();
		Sprite warm = view.getSprite();
		RPObject changes = new RPObject(); changes.put("tileset", "object/mithril_ring_hearth_blue"); changes.put("tile_index", 2);
		object.put("tileset", changes.get("tileset")); object.put("tile_index", 2);
		entity.onChangedAdded(object, changes); view.applyChanges();
		assertNotSame(warm, view.getSprite());
		assertEquals(32, view.getSprite().getWidth()); assertEquals(48, view.getSprite().getHeight());
		BufferedImage image = new BufferedImage(32, 48, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics(); view.getSprite().draw(graphics, 0, 0); graphics.dispose();
		java.awt.Color colour = new java.awt.Color(image.getRGB(16, 20), true);
		assertTrue("The refreshed flame must visibly become blue", colour.getBlue() > colour.getRed());
	}
}
