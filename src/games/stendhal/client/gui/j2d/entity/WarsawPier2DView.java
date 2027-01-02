/***************************************************************************
 *                    (C) Copyright 2027 - PolanieOnLine                   *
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

import java.awt.Graphics2D;

import games.stendhal.client.ZoneInfo;
import games.stendhal.client.entity.IEntity;
import games.stendhal.client.sprite.Sprite;
import games.stendhal.client.sprite.SpriteStore;

/** The pier is a floor decoration. Only its centre column is walkable. */
final class WarsawPier2DView extends Entity2DView<IEntity> {
	private static final int TILE = 32;
	private Sprite leftPost;
	private Sprite rightPost;
	private Sprite boards;
	private Sprite end;

	@Override
	protected void buildRepresentation(final IEntity entity) {
		final SpriteStore store = SpriteStore.get();
		final ZoneInfo zone = ZoneInfo.get();
		final Sprite tiles = store.getModifiedSprite("data/maps/tileset/pol/mosty/kladka_drewniana.png",
				zone.getZoneColor(), zone.getColorMethod());
		setSprite(store.getTile(tiles, 0, 0, 3 * TILE, TILE));
		leftPost = store.getTile(tiles, 0, 0, TILE / 2, TILE);
		rightPost = store.getTile(tiles, 5 * TILE / 2, 0, TILE / 2, TILE);
		boards = store.getTile(tiles, 0, TILE, 3 * TILE, TILE);
		end = store.getTile(tiles, 0, 2 * TILE, 3 * TILE, TILE);
	}

	@Override
	public int getHeight() {
		return (int) entity.getHeight() * TILE;
	}

	@Override
	protected void drawEntity(final Graphics2D g, final int x, final int y, final int width, final int height) {
		if (height == TILE) {
			getSprite().draw(g, x, y + TILE / 2);
			return;
		}
		for (int offset = TILE / 2; offset < height - TILE / 2; offset += TILE) {
			final Sprite row = offset + TILE == height - TILE / 2 ? end : boards;
			row.draw(g, x, y + offset);
		}
		drawPosts(g, x, y + TILE / 2);
		if (height > 3 * TILE) {
			drawPosts(g, x, y + height / 2 - TILE / 2);
		}
		drawPosts(g, x, y + height - 2 * TILE);
	}

	private void drawPosts(final Graphics2D g, final int x, final int y) {
		leftPost.draw(g, x + 2, y);
		rightPost.draw(g, x + 5 * TILE / 2 - 2, y);
	}

	@Override
	public int getZIndex() {
		return 1;
	}

	@Override
	public boolean isInteractive() {
		return false;
	}
}
