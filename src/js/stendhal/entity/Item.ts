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

import { ItemMap } from "./ItemMap";
import { MenuItem } from "../action/MenuItem";
import { Entity } from "./Entity";
import { TextSprite } from "../sprite/TextSprite";
import { ItemRarityEffects } from "../sprite/ItemRarityEffects";
import { RenderingContext2D } from "util/Types";
import { Paths } from "../data/Paths";
import { glyphColourFilter } from "../data/GlyphAppearance";
import { ItemRarity } from "../data/ItemRarity";
import { singletons } from "../SingletonRepo";
import { GameLanguage } from "../util/GameLanguage";
import { getMarkedScrollLabel, getScrollDestination, isMarkedScroll } from "../util/MarkedScrollLabel";

import { marauroa } from "marauroa"


export class Item extends Entity {
	public static readonly RARITY_ID_ATTRIBUTE = "rarity_id";

	override minimapShow = false;
	override minimapStyle = "rgb(0,255,0)";
	override zIndex = 7000;
	private quantityTextSprite: TextSprite;

	// animation
	private frameTimeStamp = 0;
	private animated: boolean|null = null;
	private xFrames: number|null = null;
	private yFrames: number|null = null;

	constructor() {
		super();
		this.sprite = {
			height: 32,
			width: 32
		};
		this.quantityTextSprite = new TextSprite("", "white", "10px sans-serif");
	}

	override isVisibleToAction(_filter: boolean) {
		return true;
	}

	override buildActions(list: MenuItem[]) {
		super.buildActions(list);

		for (const mi of ItemMap.getActions(this)) {
			if (typeof(mi.index) === "number") {
				list.splice(mi.index, 0, mi);
			} else {
				list.push(mi);
			}
		}
	}

	// default action for items on the ground is to pick them up
	// do not require players to use drag & drop (as the classic client did)
	// because drag & drop is difficult on mobile (especially if the page is zoomed)
	override getDefaultAction() {
		return {
			type: "equip",
			"source_path": this.getIdPath(),
			"target_path": "[" + marauroa.me["id"] + "\tbag]",
			"clicked": "", // useful for changing default target in equip action
			"zone": marauroa.currentZoneName
		} as any;
	}

	override set(key: string, value: any) {
		super.set(key, value);
		if (key === "class" || key === "subclass") {
			const filename = Paths.sprites + "/items/"
				+ this["class"] + "/" + this["subclass"] + ".png";
			if (this.sprite.filename !== filename) {
				this.sprite.filename = filename;
				this.animated = null;
				this.xFrames = null;
				this.yFrames = null;
				this.frameTimeStamp = 0;
				this.sprite.offsetX = 0;
			}
		}
		if (key === "quantity") {
			this.quantityTextSprite = new TextSprite(this.formatQuantity(), "white", "10px sans-serif");
		}
	}

	override draw(ctx: RenderingContext2D) {
		this.stepAnimation();
		this.sprite.offsetY = this.getYFrameIndex() * 32;
		ItemRarityEffects.drawGround(ctx, this, this["x"] * 32, this["y"] * 32);

		this.drawAt(ctx, this["x"] * 32, this["y"] * 32);
	}

	drawAt(ctx: RenderingContext2D, x: number, y: number) {
		if (this.sprite) {
            const filter = this["class"] === "glyph" ? glyphColourFilter(Number(this["glyph_level"] || 0)) : "none";
            if (filter !== "none") {
                ctx.save(); ctx.filter = filter; this.drawSpriteAt(ctx, x, y); ctx.restore();
            } else this.drawSpriteAt(ctx, x, y);
			let textMetrics = this.quantityTextSprite.getTextMetrics(ctx);
			if (!textMetrics) {
				throw new Error("textMetrics is undefined");
			}
			this.quantityTextSprite.draw(ctx, x + (32 - textMetrics.width), y + 6);
		}
	}

	public stepAnimation(currentTimeStamp = Date.now()) {
		if (this.frameTimeStamp == 0) {
			this.frameTimeStamp = currentTimeStamp;
			this.sprite.offsetX = 0;
			this.sprite.offsetY = this.getYFrameIndex() * 32;
		} else if (currentTimeStamp - this.frameTimeStamp >= 100) {
			// FIXME: need proper FPS limit
			this.setXFrameIndex(this.getXFrameIndex() + 1);
			this.frameTimeStamp = currentTimeStamp;
		}
	}

	formatQuantity() {
		if (!this["quantity"] || this["quantity"] === "1") {
			return "";
		}
		if (this["quantity"] > 10000000) {
			return Math.floor(this["quantity"] / 1000000) + "M";
		}
		if (this["quantity"] > 10000) {
			return Math.floor(this["quantity"] / 1000) + "K";
		}
		return this["quantity"];
	}

	override getCursor(_x: number, _y: number) {
		let cursor;
		if (!this._parent) {
			cursor = "itempickupfromslot";
		} else {
			cursor = ItemMap.getCursor(this["class"], this["name"]);
		}
		return "url(" + Paths.sprites + "/cursor/" + cursor + ".png) 1 3, auto";
	}

	public getToolTip(): string {
		if (this["name"] === "money") {
			const quantity = Number(this["quantity"]);
			if (!Number.isSafeInteger(quantity) || quantity < 0) {
				return "";
			}
			const few = quantity % 10 >= 2 && quantity % 10 <= 4
					&& !(quantity % 100 >= 12 && quantity % 100 <= 14);
			const noun = quantity === 1 ? "moneta" : few ? "monety" : "monet";
			return GameLanguage.getText("Łącznie: " + GameLanguage.getText(quantity + " " + noun));
		}
		const lines: string[] = [];
		const rarity = this.getRarity();
		const upgradeLevel = this.getUpgradeValue("improve");
		const maxUpgradeLevel = this.getUpgradeValue("max_improves");
		const title = this.getDisplayName()
				+ (upgradeLevel > 0 ? " +" + upgradeLevel : "");
		if (title) {
			lines.push(title);
		}
		if (rarity || upgradeLevel > 0 || maxUpgradeLevel > 0) {
			if (rarity) {
				lines.push("Rzadkość: " + rarity.polishDisplayName);
			}
			if (upgradeLevel > 0 || maxUpgradeLevel > 0) {
				lines.push("Ulepszenie: +" + upgradeLevel
						+ (maxUpgradeLevel > 0 ? " / +" + maxUpgradeLevel : ""));
			}
		}

		if (this["class"] === "scroll" && this["dest"]) {
			const dest = getScrollDestination(this).split(",");
			if (dest.length > 2) {
				lines.push(dest[0] + " " + dest[1] + "," + dest[2]);
			}
		}
		// The heading is already translated; its player-written suffix must stay literal.
		return lines.map((line, index) => index === 0 && isMarkedScroll(this)
				? line : GameLanguage.getText(line)).join("\n");
	}

	public getRarity(): ItemRarity|undefined {
		return ItemRarity.fromId(this[Item.RARITY_ID_ATTRIBUTE]);
	}

	public getDisplayName(): string {
		if (isMarkedScroll(this)) {
			const label = getMarkedScrollLabel(this);
			return GameLanguage.getText("zwój zapisany") + (label ? ": " + label : "");
		}
		const title = this["title"] || this["_name"] || this["name"];
		return typeof title === "string" ? GameLanguage.getText(title) : "";
	}

	private getUpgradeValue(key: string): number {
		if (this[key] !== undefined) {
			return Number(this[key]) || 0;
		}
		const stats = this["tooltip_stats"];
		return stats && stats[key] !== undefined ? Number(stats[key]) || 0 : 0;
	}

	public isAnimated(): boolean {
		if (!singletons.getSpriteStore().get(this.sprite.filename).height) {
			return false;
		}
		if (this.animated == null) {
			// store animation state
			this.animated = (singletons.getSpriteStore().get(this.sprite.filename).width / 32) > 1;
		}

		return this.animated;
	}

	private setXFrameIndex(idx: number) {
		if (this.xFrames == null) {
			const img = singletons.getSpriteStore().get(this.sprite.filename);
			this.xFrames = img.width / 32;
		}

		if (idx >= this.xFrames) {
			// restart
			idx = 0;
		}

		this.sprite.offsetX = idx * 32;
	}

	private setYFrameIndex(idx: number) {
		if (this.yFrames == null) {
			const img = singletons.getSpriteStore().get(this.sprite.filename);
			this.yFrames = img.height / 32;
		}

		if (idx >= this.yFrames) {
			// restart
			idx = 0;
		}

		this.sprite.offsetY = idx * 32;
	}

	public getXFrameIndex(): number {
		return (this.sprite.offsetX || 0) / 32;
	}

	public getYFrameIndex(): number {
		if (this["class"] === "ring" && this["name"] === "pierścień powrotu") {
			// Match Java's BreakableRing and TeleportationRing2DView: amount
			// selects the glowing first row or the inactive second row, not state.
			return this["amount"] === undefined || Number(this["amount"]) > 0 ? 0 : 1;
		}
		return Number(this["state"]) || 0;
	}

	public override isDraggable(): boolean {
		return true;
	}
}
