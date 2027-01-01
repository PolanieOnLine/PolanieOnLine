/***************************************************************************
 *                    (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU Affero General Public License as        *
 *   published by the Free Software Foundation; either version 3 of the    *
 *   License, or (at your option) any later version.                       *
 *                                                                         *
 ***************************************************************************/

export const BASE_TILE_EDGE_TRIM = 0.02;

export interface TileOverlapMetrics {
	tileOverlap: number;
	overlapOffset: number;
	edgeTrim: number;
}

export function resolveTileScale(tileScale: number): number {
	return tileScale > 0 ? tileScale : 1;
}

export function getTileOverlapMetrics(tileScale: number, baseEdgeTrim = BASE_TILE_EDGE_TRIM, pixelRatio = 1, tileSize = 32): TileOverlapMetrics {
	const clampedScale = resolveTileScale(tileScale);
	const safePixelRatio = pixelRatio > 0 ? pixelRatio : 1;
	const effectivePixelRatio = safePixelRatio * clampedScale;
	const scaledTilePixels = tileSize * effectivePixelRatio;
	const needsOverlap = clampedScale <= 1;
	const alignmentPadding = clampedScale < 1 && Math.abs(scaledTilePixels - Math.round(scaledTilePixels)) > 0.001
		? 1
		: 0;
	const minOverlap = needsOverlap ? Math.max(1, Math.ceil(2 / Math.max(1, effectivePixelRatio))) : 0;
	// A small overlap is also required at 1:1 scale on mobile browsers. Without
	// it Chromium can expose one-pixel seams between independently drawn tiles.
	const tileOverlap = needsOverlap ? Math.max(minOverlap, Math.ceil(2 / clampedScale)) + alignmentPadding : 0;
	const overlapOffset = tileOverlap ? Math.floor(tileOverlap / 2) : 0;
	const edgeTrim = needsOverlap ? Math.max(baseEdgeTrim, baseEdgeTrim / clampedScale) : baseEdgeTrim;

	return {
		tileOverlap,
		overlapOffset,
		edgeTrim
	};
}
