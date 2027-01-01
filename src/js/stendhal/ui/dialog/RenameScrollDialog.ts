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

import { marauroa } from "marauroa";
import { Entity } from "../../entity/Entity";
import { GameLanguage } from "../../util/GameLanguage";
import { canRenameMarkedScroll, getMarkedScrollLabel, isValidMarkedScrollLabel } from "../../util/MarkedScrollLabel";
import { DialogContentComponent } from "../toolkit/DialogContentComponent";
import { FloatingWindow } from "../toolkit/FloatingWindow";

/** A selected stack is identified by its existing path; the server authorizes it. */
export class RenameScrollDialog extends DialogContentComponent {
	private readonly input = document.createElement("input");
	private readonly targetPath: string;
	private readonly owner = marauroa.me;
	private finished = false;

	private constructor(private readonly item: Entity) {
		super("empty-div-template");
		this.targetPath = item.getIdPath();
		this.componentElement.classList.add("rename-scroll-dialog");
		this.input.type = "text";
		this.input.value = getMarkedScrollLabel(item);
		this.input.setAttribute("data-no-translate", "");
		this.input.setAttribute("aria-label", GameLanguage.getText("Nazwa zwoju:"));
		// HTML maxlength counts UTF-16 units, so validate Unicode codepoints instead.
		this.input.addEventListener("input", () => this.validate());
		this.componentElement.appendChild(this.input);
		this.addButton(GameLanguage.getText("Zapisz"), () => this.save());
		this.addButton(GameLanguage.getText("Anuluj"), () => this.close());
		this.componentElement.addEventListener("keyup", event => event.stopPropagation());
		this.componentElement.addEventListener("keydown", (event: KeyboardEvent) => {
			event.stopPropagation();
			if (event.key !== "Escape" && !(event.key === "Enter" && event.target === this.input)) return;
			if (event.isComposing) return;
			event.preventDefault();
			if (event.key === "Escape") this.close();
			else if (event.target === this.input) this.save();
		});
	}

	public static show(item: Entity): void {
		if (!canRenameMarkedScroll(item, marauroa.me)) return;
		const dialog = new RenameScrollDialog(item);
		const frame = new FloatingWindow(GameLanguage.getText("Zmień nazwę"), dialog, 32, 32);
		frame.setId("rename-scroll");
		frame.setResponsiveWidth(true);
		dialog.setFrame(frame);
		queueMicrotask(() => {
			if (dialog.finished) return;
			dialog.input.focus();
			dialog.input.select();
		});
	}

	public override onParentClose(): void {
		this.finished = true;
	}

	private validate(): boolean {
		const valid = isValidMarkedScrollLabel(this.input.value);
		this.input.setCustomValidity(valid ? "" : GameLanguage.getText("Limit nazwy to 32 znaki. Nazwa nie może zawierać < > # § ani znaków sterujących."));
		return valid;
	}

	private save(): void {
		if (this.finished) return;
		if (!this.validate()) {
			this.input.reportValidity();
			return;
		}
		if (this.owner !== marauroa.me || !canRenameMarkedScroll(this.item, this.owner)
				|| this.item.getIdPath() !== this.targetPath) {
			this.close();
			return;
		}
		this.finished = true;
		marauroa.clientFramework.sendAction({type: "renamescroll",
			target_path: this.targetPath.slice(1, -1).split("\t"), label: this.input.value});
		this.close();
	}
}
