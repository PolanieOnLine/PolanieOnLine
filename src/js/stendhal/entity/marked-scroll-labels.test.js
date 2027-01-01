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

"use strict";
const assert = require("node:assert/strict");
const {readFileSync} = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const {test} = require("node:test");
const ts = require(process.env.STENDHAL_TEST_TYPESCRIPT || "typescript");

function harness() {
	const actions = [], frames = [], tasks = [];
	class Element {
		constructor(tag) { this.tagName = tag; this.children = []; this.attributes = {}; this.listeners = {}; this.style = {}; this.classList = {add() {}}; this.value = ""; }
		appendChild(child) { child.parentElement = this; this.children.push(child); return child; }
		append(...children) { children.forEach(child => this.appendChild(child)); }
		setAttribute(name, value) { this.attributes[name] = value; }
		addEventListener(name, fn) { this.listeners[name] = fn; }
		focus() { this.focused = true; }
		select() { this.selected = true; }
		setCustomValidity(value) { this.validationMessage = value; }
		reportValidity() { return !this.validationMessage; }
	}
	class DialogContentComponent {
		constructor() { this.componentElement = new Element("div"); this.buttons = []; }
		addButton(text, onclick) { const button = new Element("button"); button.textContent = text; button.onclick = onclick; this.buttons.push(button); return button; }
		setFrame(frame) { this.frame = frame; }
		close() { this.frame.close(); }
	}
	class FloatingWindow {
		constructor(title, content) { Object.assign(this, {title, content}); frames.push(this); }
		setId(id) { this.id = id; }
		setResponsiveWidth(value) { this.responsive = value; }
		close() { this.closed = true; this.content.onParentClose?.(); }
	}
	class Entity { buildActions() {} }
	const language = {getText: text => ({"zwój zapisany": "marked scroll", "Zamknij": "Close"}[text] || text)};
	const marauroa = {me: {id: 7}, clientFramework: {sendAction: action => actions.push(action)}};
	const modules = {
		marauroa: {marauroa}, "../util/GameLanguage": {GameLanguage: language}, "../../util/GameLanguage": {GameLanguage: language},
		"./Entity": {Entity}, "../sprite/TextSprite": {TextSprite: class {}},
		"../sprite/ItemRarityEffects": {}, "../data/Paths": {}, "../data/GlyphAppearance": {},
		"../data/ItemRarity": {ItemRarity: {fromId() {}}}, "../SingletonRepo": {},
		"../toolkit/DialogContentComponent": {DialogContentComponent}, "../toolkit/FloatingWindow": {FloatingWindow}
	};
	function load(filename) {
		const exports = {};
		vm.runInNewContext(ts.transpileModule(readFileSync(path.join(__dirname, filename), "utf8"), {
			compilerOptions: {module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022}
		}).outputText, {exports, document: {createElement: tag => new Element(tag)},
			queueMicrotask: fn => tasks.push(fn), require: name => { assert.ok(modules[name], name); return modules[name]; }});
		return exports;
	}
	const helper = load("../util/MarkedScrollLabel.ts");
	modules["../util/MarkedScrollLabel"] = helper; modules["../../util/MarkedScrollLabel"] = helper;
	const {RenameScrollDialog} = load("../ui/dialog/RenameScrollDialog.ts");
	modules["../ui/dialog/RenameScrollDialog"] = {RenameScrollDialog};
	const {ItemMap} = load("ItemMap.ts"); modules["./ItemMap"] = {ItemMap};
	const {Item} = load("Item.ts");
	function item(extra = {}) {
		const value = new Item(); Object.assign(value, {id: 21, class: "scroll", subclass: "marked", name: "zwój zapisany", quantity: "9", dest: "0_ados,12,34", ...extra});
		value._parent = {_name: "bag", _parent: marauroa.me, items: [value], get(id) { return this.items.find(item => item.id === id); }};
		marauroa.me.bag = value._parent;
		value.getIdPath = () => `[${marauroa.me.id}\t${value._parent._name}\t21]`;
		return value;
	}
	return {helper, RenameScrollDialog, ItemMap, actions, frames, marauroa, item, flush: () => { while (tasks.length) tasks.shift()(); }};
}

test("marked scroll labels retain literal names, destination and canonical identity", () => {
	const h = harness(), item = h.item({scroll_label: "Zamknij", dest: "0_ados,12,34 (Old)"});
	assert.equal(item.getDisplayName(), "marked scroll: Zamknij");
	assert.equal(item.getToolTip(), "marked scroll: Zamknij\n0_ados 12,34");
	assert.equal(item.name, "zwój zapisany");
	assert.equal(item.quantity, "9");
	assert.equal(h.item({name: "niezapisany zwój", subclass: "empty", scroll_label: "Zamknij"}).getDisplayName(), "niezapisany zwój");
	assert.equal(h.helper.isMarkedScroll(h.item({subclass: "ados"})), false);
});

test("persistent label wins over legacy labels, including explicit clear", () => {
	const h = harness();
	assert.equal(h.helper.getMarkedScrollLabel(h.item({dest: "zone,1,2 (Olbrzymy)"})), "Olbrzymy");
	assert.equal(h.helper.getMarkedScrollLabel(h.item({dest: "zone,1,2 (Stale)", description: 'Pisze na nim: "Saved".'})), "Saved");
	assert.equal(h.helper.getMarkedScrollLabel(h.item({description: 'Pisze na nim: "Kamil\'s".'})), "Kamil's");
	assert.equal(h.helper.getMarkedScrollLabel(h.item({description: 'Pisze na nim: "Kopalnia "Północ"".'})), 'Kopalnia "Północ"');
	for (const phrase of ["Jest na nim napisane:", "Napis głosi:", "Pisze na nim:"]) {
		assert.equal(h.helper.getMarkedScrollLabel(h.item({description: `${phrase} \"Zamknij\".`})), "Zamknij");
	}
	assert.equal(h.helper.getMarkedScrollLabel(h.item({scroll_label: "", dest: "zone,1,2 (Old)", description: 'Pisze na nim: "Old".'})), "");
});

test("an editor cannot rename a replacement scroll reusing the same inventory id", () => {
	const h = harness(), item = h.item();
	h.RenameScrollDialog.show(item);
	const dialog = h.frames[0].content;
	item._parent.items[0] = {...item};
	assert.equal(h.helper.canRenameMarkedScroll(item, h.marauroa.me), false);
	dialog.input.value = "Wrong scroll";
	dialog.buttons[0].onclick();
	assert.equal(h.actions.length, 0);
});

test("rename menu is available only in the player's carried slots", () => {
	const h = harness(), item = h.item();
	assert.equal(h.ItemMap.getActions(item).filter(action => action.title === "Zmień nazwę").length, 1);
	for (const parent of [undefined, {_name: "bag", _parent: {id: 8}}, {_name: "bank", _parent: h.marauroa.me}, {_name: "trade", _parent: h.marauroa.me}]) {
		item._parent = parent;
		assert.equal(h.ItemMap.getActions(item).some(action => action.title === "Zmień nazwę"), false);
	}
	assert.equal(h.ItemMap.getActions(h.item({name: "niezapisany zwój", subclass: "empty"})).some(action => action.title === "Zmień nazwę"), false);
});

test("eraser batch action addresses the held tool and requires a marked stack in the other hand", () => {
	const h = harness();
	const tool = h.item({name: "zwój czyszczący", class: "tool", subclass: "scrolleraser"});
	const hand = tool._parent;
	hand._name = "lhand";
	h.marauroa.me.lhand = hand;
	let marked = {name: "zwój zapisany", quantity: "25"};
	h.marauroa.me.rhand = {first() { return marked; }};
	const action = h.ItemMap.getActions(tool).find(action => action.title === "Wyczyść wszystkie");
	assert.ok(action);
	action.action(tool);
	assert.deepEqual(JSON.parse(JSON.stringify(h.actions[0])), {type: "clearscrolls", target_path: ["7", "lhand", "21"]});
	marked.quantity = "1";
	assert.equal(h.ItemMap.getActions(tool).some(action => action.title === "Wyczyść wszystkie"), false);
	hand._name = "bag";
	marked.quantity = "25";
	assert.equal(h.ItemMap.getActions(tool).some(action => action.title === "Wyczyść wszystkie"), false);
});

test("menu opens focused floating editor and saves raw label for the whole selected stack once", () => {
	const h = harness(), item = h.item({scroll_label: "Zamknij"});
	h.ItemMap.getActions(item).find(action => action.title === "Zmień nazwę").action(item);
	const frame = h.frames[0], d = frame.content; h.flush();
	assert.equal(frame.title, "Zmień nazwę"); assert.equal(frame.responsive, true);
	assert.equal(d.input.value, "Zamknij"); assert.equal(d.input.focused, true); assert.equal(d.input.selected, true);
	assert.equal(d.input.attributes["data-no-translate"], "");
	d.input.value = "  Olbrzymy 🐺  "; d.buttons[0].onclick(); d.buttons[0].onclick();
	assert.equal(h.actions.length, 1);
	assert.deepEqual(JSON.parse(JSON.stringify(h.actions[0])), {type: "renamescroll", target_path: ["7", "bag", "21"], label: "  Olbrzymy 🐺  "});
	assert.equal(frame.closed, true); assert.equal(item.quantity, "9");
});

test("clear sends an empty label; cancel, Escape and closed windows send nothing", () => {
	for (const mode of ["clear", "cancel", "escape", "close"]) {
		const h = harness(); h.RenameScrollDialog.show(h.item({scroll_label: "Old"}));
		const frame = h.frames[0], d = frame.content;
		if (mode === "clear") { d.input.value = ""; d.buttons[0].onclick(); assert.equal(h.actions[0].label, ""); }
		if (mode === "cancel") d.buttons[1].onclick();
		if (mode === "escape") d.componentElement.listeners.keydown({key: "Escape", preventDefault() {}, stopPropagation() {}});
		if (mode === "close") { frame.close(); d.buttons[0].onclick(); }
		assert.equal(h.actions.length, mode === "clear" ? 1 : 0);
	}
});

test("Unicode limit counts codepoints and rejects invalid text, stale paths and changed owner", () => {
	const h = harness();
	for (const value of ["🐺".repeat(32), "  " + "a".repeat(32) + "  ", ""]) assert.equal(h.helper.isValidMarkedScrollLabel(value), true);
	for (const value of ["🐺".repeat(33), "a\n", "a\u2028b", "a\u2029b", "\u200b", "\ud800", "<", ">", "#", "§"]) assert.equal(h.helper.isValidMarkedScrollLabel(value), false);
	for (const mode of ["invalid", "move", "owner"]) {
		const h = harness(), item = h.item(); h.RenameScrollDialog.show(item); const d = h.frames[0].content;
		if (mode === "invalid") d.input.value = "a".repeat(33);
		if (mode === "move") item._parent._name = "lhand";
		if (mode === "owner") h.marauroa.me = {id: 8};
		d.buttons[0].onclick(); assert.equal(h.actions.length, 0);
	}
});

test("typing and arrow keys stay inside the editor, Enter saves only the input and composition waits", () => {
	const h = harness(); h.RenameScrollDialog.show(h.item()); const d = h.frames[0].content;
	let stopped = 0;
	d.componentElement.listeners.keydown({key: "ArrowLeft", target: d.input, stopPropagation() { stopped++; }});
	assert.equal(stopped, 1);
	d.componentElement.listeners.keydown({key: "Enter", target: d.input, isComposing: true, stopPropagation() {}, preventDefault() {}});
	assert.equal(h.actions.length, 0);
	d.input.value = "Zamknij";
	d.componentElement.listeners.keydown({key: "Enter", target: d.input, stopPropagation() {}, preventDefault() {}});
	assert.equal(h.actions[0].label, "Zamknij");
});
