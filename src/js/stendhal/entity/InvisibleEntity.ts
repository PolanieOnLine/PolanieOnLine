/***************************************************************************
 *                   (C) Copyright 2003-2023 - Stendhal                    *
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU Affero General Public License as        *
 *   published by the Free Software Foundation; either version 3 of the    *
 *   License, or (at your option) any later version.                       *
 *                                                                         *
 ***************************************************************************/

import { RenderingContext2D } from "util/Types";
import { Paths } from "../data/Paths";
import { singletons } from "../SingletonRepo";
import { Entity } from "./Entity";

export class InvisibleEntity extends Entity {
	override set(key: string, value: any) {
		super.set(key, value);
		if (key === "name" && value === "warsaw_pier") {
			this.zIndex = 1;
		}
	}

	override draw(ctx: RenderingContext2D) {
		if (this["_name"] !== "warsaw_pier") {
			return;
		}
		const tiles = singletons.getSpriteStore().get(Paths.tileset + "/pol/mosty/kladka_drewniana.png");
		if (!tiles.height) {
			return;
		}
		const height = this.getHeight();
		const x = this["x"] * 32;
		const y = this["y"] * 32 + 16;
		if (height === 1) {
			ctx.drawImage(tiles, 0, 0, 96, 32, x, y, 96, 32);
			return;
		}
		for (let row = 0; row < height - 1; row++) {
			const source = row === height - 2 ? 64 : 32;
			ctx.drawImage(tiles, 0, source, 96, 32, x, y + row * 32, 96, 32);
		}
		const posts = height === 3 ? [0, 48] : [0, 48, 112];
		for (const offset of posts) {
			ctx.drawImage(tiles, 0, 0, 16, 32, x + 2, y + offset, 16, 32);
			ctx.drawImage(tiles, 80, 0, 16, 32, x + 78, y + offset, 16, 32);
		}
	}

	override isVisibleToAction(_filter: boolean) {
		return false;
	}

	override getCursor(_x: number, _y: number) {
		return "url(" + Paths.sprites + "/cursor/walk.png) 1 3, auto";
	}

}
