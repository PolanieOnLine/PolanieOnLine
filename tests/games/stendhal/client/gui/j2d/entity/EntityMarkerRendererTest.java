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
package games.stendhal.client.gui.j2d.entity;

import static games.stendhal.client.gui.settings.SettingsProperties.REBORN_BADGES_PROPERTY;
import static org.junit.Assert.*;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import games.stendhal.client.entity.Player;
import games.stendhal.client.gui.j2d.entity.helpers.HorizontalAlignment;
import games.stendhal.client.gui.j2d.entity.helpers.VerticalAlignment;
import games.stendhal.client.gui.wt.core.WtWindowManager;
import games.stendhal.client.sprite.Sprite;
import games.stendhal.common.QuestMarker;
import marauroa.common.game.Definition.Type;
import marauroa.common.game.RPClass;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPObject.ID;

public class EntityMarkerRendererTest {
	@Test
	public void missingUnknownAndPreviousZoneMarkersAreHidden() {
		final RPObject user = new RPObject();
		final RPClass rpClass = new RPClass("quest_marker_renderer_test");
		rpClass.addAttribute(QuestMarker.ATTRIBUTE, Type.MAP);
		user.setRPClass(rpClass);
		assertEquals(QuestMarker.NONE, QuestMarkerRenderer.readMarker(null, "zone", "7"));
		assertEquals(QuestMarker.NONE, QuestMarkerRenderer.readMarker(user, "zone", "7"));
		user.put(QuestMarker.ATTRIBUTE, QuestMarker.ZONE_KEY, "zone");
		user.put(QuestMarker.ATTRIBUTE, "7", "ready");
		assertEquals(QuestMarker.READY, QuestMarkerRenderer.readMarker(user, "zone", "7"));
		assertEquals(QuestMarker.NONE, QuestMarkerRenderer.readMarker(user, "other_zone", "7"));
		assertEquals(QuestMarker.NONE, QuestMarkerRenderer.readMarker(user, "zone", "8"));
		assertEquals(QuestMarker.NONE, QuestMarkerRenderer.readMarker(user, null, "7"));
		user.put(QuestMarker.ATTRIBUTE, "7", "main_available");
		assertEquals(QuestMarker.MAIN_AVAILABLE, QuestMarkerRenderer.readMarker(user, "zone", "7"));
		user.put(QuestMarker.ATTRIBUTE, "7", "main_progress");
		assertEquals(QuestMarker.MAIN_IN_PROGRESS, QuestMarkerRenderer.readMarker(user, "zone", "7"));
		user.put(QuestMarker.ATTRIBUTE, "7", "main_ready");
		assertEquals(QuestMarker.MAIN_READY, QuestMarkerRenderer.readMarker(user, "zone", "7"));
		user.put(QuestMarker.ATTRIBUTE, "7", "unknown");
		assertEquals(QuestMarker.NONE, QuestMarkerRenderer.readMarker(user, "zone", "7"));
	}

	@Test
	public void allGlyphsHaveSmallStablePixelGeometryAndCorrectColors() {
		final QuestMarker[] markers = {QuestMarker.MAIN_AVAILABLE, QuestMarker.AVAILABLE, QuestMarker.REPEATABLE,
				QuestMarker.READY, QuestMarker.IN_PROGRESS, QuestMarker.MAIN_IN_PROGRESS, QuestMarker.MAIN_READY};
		final int[] colors = {0xfff27766, 0xfff4d06f, 0xff79b9eb, 0xff82d878, 0xffa4a49b, 0xfff27766, 0xfff27766};
		for (int i = 0; i < markers.length; i++) {
			final BufferedImage image = render(markers[i]);
			assertEquals(colors[i], image.getRGB(7, 4));
			assertEquals(0xff211b16, image.getRGB(6, 3));
			assertEquals(0, image.getRGB(0, 0));
			final BufferedImage again = render(markers[i]);
			assertArrayEquals(image.getRGB(0, 0, 16, 20, null, 0, 16),
					again.getRGB(0, 0, 16, 20, null, 0, 16));
		}
		final BufferedImage hidden = render(QuestMarker.NONE);
		assertEquals(0, hidden.getRGB(6, 4));
	}

	private BufferedImage render(final QuestMarker marker) {
		final BufferedImage image = new BufferedImage(16, 20, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = image.createGraphics();
		try {
			QuestMarkerRenderer.draw(graphics, marker, 2, 3);
		} finally {
			graphics.dispose();
		}
		return image;
	}

	private static final String ZONE = "reborn_badge_test";

	@Test
	public void readsExactPublicRebornCount() {
		final Player player = createPlayer(12);
		assertEquals(12, RebornBadgeRenderer.getDisplayedRebornCount(player));
	}

	@Test
	public void centersShieldAndNicknameAsSingleNameplate() {
		final Player player = createPlayer(6);
		final int x = 30;
		final int width = 32;
		final Rectangle nameplate = RebornBadgeRenderer.getNameplateBounds(
				player, x, 30, width, 6);
		final Rectangle badge = RebornBadgeRenderer.getBadgeBounds(
				player, x, 30, width, 6);

		assertEquals(nameplate.x, badge.x);
		assertEquals(18, badge.width);
		assertEquals(18, badge.height);

		final int entityCenterTwice = 2 * x + width;
		final int nameplateCenterTwice = 2 * nameplate.x + nameplate.width;
		assertTrue(Math.abs(entityCenterTwice - nameplateCenterTwice) <= 1);
	}

	@Test
	public void drawsLargeReadableShieldOnTitleLine() {
		final Player player = createPlayer(6);
		final int x = 70;
		final int y = 30;
		final int width = 32;
		final int titleOffset = 6;
		final BufferedImage image = new BufferedImage(192, 64,
				BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = image.createGraphics();
		try {
			assertTrue(RebornBadgeRenderer.drawNameplate(player, graphics,
					x, y, width, titleOffset));
		} finally {
			graphics.dispose();
		}

		final Rectangle badge = RebornBadgeRenderer.getBadgeBounds(player,
				x, y, width, titleOffset);
		final int shieldAlpha = image.getRGB(
				badge.x + badge.width / 2,
				badge.y + badge.height / 2) >>> 24;
		assertTrue(shieldAlpha > 0);

		int brightPixels = 0;
		for (int py = badge.y; py < badge.y + badge.height; py++) {
			for (int px = badge.x; px < badge.x + badge.width; px++) {
				final int rgb = image.getRGB(px, py);
				final int red = rgb >> 16 & 0xff;
				final int green = rgb >> 8 & 0xff;
				final int blue = rgb & 0xff;
				if (red > 230 && green > 225 && blue > 180) {
					brightPixels++;
				}
			}
		}
		assertTrue(brightPixels >= 4);

		// The previous implementation rendered the badge to the right and below
		// the player name. That area must stay unused by the badge.
		final int oldFloatingAlpha = image.getRGB(x + width + 10,
				y + titleOffset + 10) >>> 24;
		assertEquals(0, oldFloatingAlpha);
	}

	@Test
	public void globalSettingHidesBadgesForAllPlayers() {
		final WtWindowManager windowManager = WtWindowManager.getInstance();
		final String previous = windowManager.getProperty(REBORN_BADGES_PROPERTY,
				"true");
		final Player player = createPlayer(6);
		final BufferedImage image = new BufferedImage(64, 64,
				BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = image.createGraphics();
		try {
			windowManager.setProperty(REBORN_BADGES_PROPERTY, "false");
			assertFalse(RebornBadgeRenderer.isBadgeDisplayEnabled());
			assertFalse(RebornBadgeRenderer.drawNameplate(player, graphics,
					10, 30, 16, 6));
		} finally {
			windowManager.setProperty(REBORN_BADGES_PROPERTY, previous);
			graphics.dispose();
		}
	}

	@Test
	public void leavesStandardTitleRenderingForPlayersWithoutReborns() {
		final Player player = createPlayer(0);
		final BufferedImage image = new BufferedImage(64, 64,
				BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = image.createGraphics();
		try {
			assertFalse(RebornBadgeRenderer.drawNameplate(player, graphics,
					10, 30, 16, 6));
		} finally {
			graphics.dispose();
		}
	}

	private Player createPlayer(final int reborns) {
		final RPObject object = new RPObject();
		object.put("type", "player");
		object.put("name", "badge-player");
		if (reborns > 0) {
			object.put("reborn_badge", reborns);
		}
		object.setID(new ID(1001, ZONE));

		final Player player = new Player();
		player.initialize(object);
		return player;
	}

	@Test
	public void moodIconsUseLoweredLeftAndRightAnchors() throws Exception {
		final RecordingView view = new RecordingView();
		final TestPlayer player = new TestPlayer();
		final RPEntity2DView<Player>.AbstractStatusIconManager away = manager(view, Player.PROP_AWAY);
		final RPEntity2DView<Player>.AbstractStatusIconManager grumpy = manager(view, Player.PROP_GRUMPY);
		player.away = true;
		player.grumpy = true;
		away.check(Player.PROP_AWAY, player);
		away.apply();
		grumpy.check(Player.PROP_GRUMPY, player);
		grumpy.apply();
		assertEquals(new Point(26, 6), view.position(sprite(away)));
		assertEquals(new Point(0, 6), view.position(sprite(grumpy)));
	}

	@Test
	public void togglingEitherMoodDoesNotLoseOrAccumulateConfiguredOffsets() throws Exception {
		final RecordingView view = new RecordingView();
		final TestPlayer player = new TestPlayer();
		final RPEntity2DView<Player>.AbstractStatusIconManager away = manager(view, Player.PROP_AWAY);
		final RPEntity2DView<Player>.AbstractStatusIconManager grumpy = manager(view, Player.PROP_GRUMPY);
		for (int repeat = 0; repeat < 3; repeat++) {
			player.away = true;
			player.grumpy = true;
			away.check(Player.PROP_AWAY, player);
			away.apply();
			grumpy.check(Player.PROP_GRUMPY, player);
			grumpy.apply();
			assertEquals(new Point(26, 6), view.position(sprite(away)));
			assertEquals(new Point(0, 6), view.position(sprite(grumpy)));
			player.away = false;
			away.check(Player.PROP_AWAY, player);
			away.apply();
			assertNull(view.position(sprite(away)));
			assertEquals(new Point(0, 6), view.position(sprite(grumpy)));
			player.grumpy = false;
			grumpy.check(Player.PROP_GRUMPY, player);
			grumpy.apply();
			assertTrue(view.positions.isEmpty());
		}
	}

	@Test
	public void playerKillerIconStillStacksBesideGrumpyAndReturnsWhenGrumpyIsHidden() throws Exception {
		final RecordingView view = new RecordingView();
		final TestPlayer player = new TestPlayer();
		final RPEntity2DView<Player>.AbstractStatusIconManager grumpy = manager(view, Player.PROP_GRUMPY);
		final RPEntity2DView<Player>.AbstractStatusIconManager skull = manager(view, Player.PROP_PLAYER_KILLER);
		player.grumpy = true;
		player.killer = true;
		grumpy.check(Player.PROP_GRUMPY, player);
		grumpy.apply();
		skull.check(Player.PROP_PLAYER_KILLER, player);
		skull.apply();
		assertEquals(new Point(sprite(grumpy).getWidth(), 0), view.position(sprite(skull)));
		player.grumpy = false;
		grumpy.check(Player.PROP_GRUMPY, player);
		grumpy.apply();
		assertEquals(new Point(0, 0), view.position(sprite(skull)));
	}

	@SuppressWarnings("unchecked")
	private RPEntity2DView<Player>.AbstractStatusIconManager manager(final RecordingView view,
			final Object property) throws Exception {
		final Field managers = RPEntity2DView.class.getDeclaredField("iconManagers");
		managers.setAccessible(true);
		for (final Object value : (List<?>) managers.get(view)) {
			final Field observed = value.getClass().getSuperclass().getDeclaredField("property");
			observed.setAccessible(true);
			if (observed.get(value) == property) {
				return (RPEntity2DView<Player>.AbstractStatusIconManager) value;
			}
		}
		throw new AssertionError("Missing mood manager");
	}

	private Sprite sprite(final RPEntity2DView<Player>.AbstractStatusIconManager manager) throws Exception {
		final Field field = manager.getClass().getSuperclass().getDeclaredField("sprite");
		field.setAccessible(true);
		return (Sprite) field.get(manager);
	}

	private static final class RecordingView extends Player2DView<Player> {
		private final Map<Sprite, Point> positions = new IdentityHashMap<>();
		@Override public int getWidth() { return 48; }
		@Override public void attachSprite(final Sprite sprite, final HorizontalAlignment horizontal,
				final VerticalAlignment vertical, final int x, final int y) {
			assertEquals(VerticalAlignment.TOP, vertical);
			positions.put(sprite, new Point(horizontal == HorizontalAlignment.RIGHT
					? getWidth() - sprite.getWidth() + x : x, y));
		}
		@Override public void detachSprite(final Sprite sprite) { positions.remove(sprite); }
		private Point position(final Sprite sprite) { return positions.get(sprite); }
	}

	private static final class TestPlayer extends Player {
		private boolean away, grumpy, killer;
		@Override public boolean isAway() { return away; }
		@Override public boolean isGrumpy() { return grumpy; }
		@Override public boolean isBadBoy() { return killer; }
	}
}
