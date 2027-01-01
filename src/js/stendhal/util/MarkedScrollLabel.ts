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

// Match common.Constants.CARRYING_SLOTS; bank and trade roots are not carried.
const CARRIED_SLOTS = new Set(["pouch", "bag", "magicbag", "portfolio", "keyring", "back", "belt", "neck",
	"head", "cloak", "lhand", "armor", "rhand", "finger", "fingerb", "glove", "pas", "legs", "feet",
	"neck_set", "head_set", "cloak_set", "lhand_set", "armor_set", "rhand_set", "finger_set",
	"fingerb_set", "glove_set", "pas_set", "legs_set", "feet_set", "offensive_rune", "defensive_rune",
	"resistance_rune", "utility_rune", "healing_rune", "control_rune", "special_rune"]);

export const MARKED_SCROLL_LABEL_MAX_LENGTH = 32;

export function isMarkedScroll(item: any): boolean {
	return item?.["class"] === "scroll" && item["subclass"] === "marked";
}

/** An explicit empty attribute suppresses legacy labels after clearing. */
export function getMarkedScrollLabel(item: any): string {
	if (!isMarkedScroll(item)) return "";
	if (typeof item["scroll_label"] === "string") return item["scroll_label"].trim();
	const description = typeof item["description"] === "string" ? item["description"] : "";
	const inscription = /(?:Jest na nim napisane:|Napis głosi:|Pisze na nim:)\s*"(.*)"/u.exec(description);
	if (inscription) return inscription[1].trim();
	const destination = typeof item["dest"] === "string" ? item["dest"] : "";
	const alias = /^.*?,\s*-?\d+,\s*-?\d+\s+\((.*)\)\s*$/u.exec(destination);
	return alias ? alias[1].trim() : "";
}

/** Keep the teleport location visible, without repeating its legacy alias. */
export function getScrollDestination(item: any): string {
	const destination = typeof item?.["dest"] === "string" ? item["dest"] : "";
	return isMarkedScroll(item)
		? destination.replace(/^(.*?,\s*-?\d+,\s*-?\d+)\s+\(.*\)\s*$/u, "$1")
		: destination;
}

export function canRenameMarkedScroll(item: any, player: any): boolean {
	if (!isMarkedScroll(item) || !player) return false;
	// Bank/trade slots and containers on the ground are deliberately excluded.
	let current = item;
	const seen = new Set<any>();
	while (current?._parent && !seen.has(current)) {
		seen.add(current);
		const slot = current._parent;
		if (typeof slot.get !== "function" || slot.get(current.id) !== current
				|| slot._parent?.[slot._name] !== slot) return false;
		if (slot._parent === player) return CARRIED_SLOTS.has(slot._name);
		if (slot._name !== "content") return false;
		current = slot._parent;
	}
	return false;
}

export function isValidMarkedScrollLabel(label: string): boolean {
	return Array.from(label.trim()).length <= MARKED_SCROLL_LABEL_MAX_LENGTH
		&& !/[\p{Cc}\p{Cf}\p{Cs}\p{Zl}\p{Zp}<>#§]/u.test(label);
}
