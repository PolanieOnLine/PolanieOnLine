/***************************************************************************
 *                (C) Copyright 2015-2024 - Faiumoni e. V.                 *
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU Affero General Public License as        *
 *   published by the Free Software Foundation; either version 3 of the    *
 *   License, or (at your option) any later version.                       *
 *                                                                         *
 ***************************************************************************/

import { singletons } from "../../../SingletonRepo";
import { Paths } from "../../../data/Paths";
import { RenderingContext2D } from "util/Types";

import { stendhal } from "../../../stendhal";


export class OutfitPartSelector {
	private _part: string;
	private _onPartChanged: Function;
	private _index: number;
	private readonly minIndex: number;
	private readonly maxIndex: number;
	private _ctx: RenderingContext2D;
	private _width: number;
	private _height: number;
	private _color?: any;
	private _image?: Promise<CanvasImageSource>;

	constructor(part: string, initialIndex: number, minIndex: number, maxIndex: number, onPartChanged: Function) {
		this._part = part;
		this._onPartChanged = onPartChanged;
		this.minIndex = minIndex;
		this.maxIndex = maxIndex;
		this._index = this.clampIndex(initialIndex);

		const canvas = document.getElementById('setoutfit' + part + 'canvas') as HTMLCanvasElement;
		canvas.style.margin = "5px";
		this._ctx = canvas.getContext("2d")!;
		this._width = canvas.width;
		this._height = canvas.height;
		this._color = undefined;
		this._image = undefined;
	}


	private indexString(index: number) {
		if (index > -1 && index < 100) {
			if (index < 10) {
				return "00" + index;
			} else {
				return "0" + index;
			}
		}
		return "" + index;
	}


	draw() {
		const image = this._getPartSprite(this._part, this._index, this._color);
		this._image = image;
		this._ctx.fillStyle = "white";
		this._ctx.fillRect(0, 0, this._width, this._height);

		image.then((img: CanvasImageSource) => {
			this._ctx.drawImage(img, -48, -128);
			this._onPartChanged();
		});
	}

	get image() {
		return this._image;
	}

	get index() {
		return this.indexString(this._index);
	}

	private clampIndex(index: number) {
		return Number.isInteger(index) ? Math.min(this.maxIndex, Math.max(this.minIndex, index)) : this.minIndex;
	}

	set index(newIndex: string) {
		this._index = this.clampIndex(parseInt(newIndex, 10));
		this.draw();
	}

	set color(newColor: any) {
		this._color = newColor;
		this.draw();
	}

	previous() {
		this._index = this._index > this.minIndex ? this._index - 1 : this.maxIndex;
		this.draw();
		this._onPartChanged();
	}

	next() {
		this._index = this._index < this.maxIndex ? this._index + 1 : this.minIndex;
		this.draw();
		this._onPartChanged();
	}

	_getPartSprite(part: string, index: number, color = null): Promise<CanvasImageSource> {
		let suffix = ".png";
		if (this._part === "body" && stendhal.config.getBoolean("effect.no-nude")) {
			suffix = "-nonude.png";
		}

		// FIXME: need to draw "busty" dress variants for body index 1

		const fname = Paths.sprites + "/outfit/" + part + "/" + this.indexString(index) + suffix;
		if (color != null) {
			return singletons.getSpriteStore().getFilteredWithPromise(fname, "trueColor", color);
		}
		return singletons.getSpriteStore().getWithPromise(fname);
	}
}

