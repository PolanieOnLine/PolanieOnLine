/***************************************************************************
 *                    (C) Copyright 2025 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU Affero General Public License as        *
 *   published by the Free Software Foundation; either version 3 of the    *
 *   License, or (at your option) any later version.                       *
 *                                                                         *
 ***************************************************************************/

import { BASE_TILE_EDGE_TRIM, getTileOverlapMetrics } from "./TileOverlap";

import { stendhal } from "../stendhal";
import { TileStore } from "../data/TileStore";

export interface TileLayerOptions {
	composite?: GlobalCompositeOperation;
}

function resolvePixelRatio(): number {
	if (typeof window !== "undefined" && typeof window.devicePixelRatio === "number") {
		return window.devicePixelRatio || 1;
	}
	return 1;
}

function snapToPixel(value: number, effectiveScale: number): number {
	if (!effectiveScale) {
		return value;
	}
	return Math.round(value * effectiveScale) / effectiveScale;
}

export default class TileLayerPainter {

	public static drawLayerByName(ctx: CanvasRenderingContext2D, name: string, tileOffsetX: number,
			tileOffsetY: number, targetTileWidth: number, targetTileHeight: number, options?: TileLayerOptions): boolean {
		const index = stendhal.data.map.layerNames.indexOf(name);
		if (index < 0) {
			return false;
		}
		const layer = stendhal.data.map.layers[index];
		if (!layer) {
			return false;
		}
		ctx.save();
		const composite = options?.composite;
		if (typeof(composite) !== "undefined") {
			ctx.globalCompositeOperation = composite;
		}
		TileLayerPainter.drawLayerTiles(ctx, layer, tileOffsetX, tileOffsetY, targetTileWidth, targetTileHeight);
		ctx.restore();
		return true;
	}

	private static drawLayerTiles(ctx: CanvasRenderingContext2D, layer: number[], tileOffsetX: number,
			tileOffsetY: number, targetTileWidth: number, targetTileHeight: number): void {
		const map = stendhal.data.map;
		const canvas = ctx.canvas;
		const tileScale = typeof (stendhal.ui?.gamewindow?.getTileScale) === "function"
			? stendhal.ui.gamewindow.getTileScale()
			: (map.tileWidth ? targetTileWidth / map.tileWidth : 1);
		const viewportSize = typeof (stendhal.ui?.gamewindow?.getWorldViewportSize) === "function"
			? stendhal.ui.gamewindow.getWorldViewportSize()
			: {
				width: canvas.width,
				height: canvas.height,
			};
		const pixelRatio = resolvePixelRatio();
		const { tileOverlap, overlapOffset, edgeTrim } = getTileOverlapMetrics(
			tileScale,
			BASE_TILE_EDGE_TRIM,
			pixelRatio,
			map.tileWidth
		);
		const effectiveScale = tileScale * pixelRatio;
		const drawTileWidth = snapToPixel(targetTileWidth + tileOverlap, effectiveScale);
		const drawTileHeight = snapToPixel(targetTileHeight + tileOverlap, effectiveScale);
		const yStart = Math.max(0, tileOffsetY);
		const xStart = Math.max(0, tileOffsetX);
		const yMax = Math.min(tileOffsetY + viewportSize.height / targetTileHeight + 1, map.zoneSizeY);
		const xMax = Math.min(tileOffsetX + viewportSize.width / targetTileWidth + 1, map.zoneSizeX);

		for (let y = yStart; y < yMax; y++) {
			for (let x = xStart; x < xMax; x++) {
				let gid = layer[y * map.zoneSizeX + x];
				const flip = gid & 0xE0000000;
				gid &= 0x1FFFFFFF;
				if (gid <= 0) {
					continue;
				}
				const tilesetIndex = map.getTilesetForGid(gid);
				const tileset = map.aImages[tilesetIndex];
				if (!tileset || tileset.height <= 0) {
					continue;
				}
				const base = map.firstgids[tilesetIndex];
				const idx = TileStore.get().getLandscapeFrame(map.tilesetFilenames[tilesetIndex], gid - base);
				TileLayerPainter.drawTile(
					ctx,
					tileset,
					idx,
					snapToPixel(x * targetTileWidth - overlapOffset, effectiveScale),
					snapToPixel(y * targetTileHeight - overlapOffset, effectiveScale),
					drawTileWidth,
					drawTileHeight,
					flip,
					edgeTrim
				);
			}
		}
	}

	private static drawTile(ctx: CanvasRenderingContext2D, tileset: HTMLImageElement, idx: number, screenX: number, screenY: number,
			destWidth: number, destHeight: number, flip: number, edgeTrim: number): void {
		const tilesetWidth = tileset.width;
		const tilesPerRow = Math.floor(tilesetWidth / stendhal.data.map.tileWidth);
		const sourceX = (idx % tilesPerRow) * stendhal.data.map.tileWidth + edgeTrim;
		const sourceY = Math.floor(idx / tilesPerRow) * stendhal.data.map.tileHeight + edgeTrim;
		const sourceWidth = stendhal.data.map.tileWidth - edgeTrim * 2;
		const sourceHeight = stendhal.data.map.tileHeight - edgeTrim * 2;

		if (flip === 0) {
			ctx.drawImage(tileset, sourceX, sourceY, sourceWidth, sourceHeight, screenX, screenY, destWidth, destHeight);
			return;
		}

		ctx.save();
		ctx.translate(screenX, screenY);

		if ((flip & 0x80000000) !== 0) {
			ctx.scale(-1, 1);
			ctx.translate(-destWidth, 0);
		}
		if ((flip & 0x40000000) !== 0) {
			ctx.scale(1, -1);
			ctx.translate(0, -destHeight);
		}
		if ((flip & 0x20000000) !== 0) {
			ctx.transform(0, 1, 1, 0, 0, 0);
		}

		ctx.drawImage(tileset, sourceX, sourceY, sourceWidth, sourceHeight, 0, 0, destWidth, destHeight);

		ctx.restore();
	}
}

export const drawLayerByName = TileLayerPainter.drawLayerByName;
