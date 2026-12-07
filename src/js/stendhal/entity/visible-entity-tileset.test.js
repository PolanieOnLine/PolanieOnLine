"use strict";
const assert = require("node:assert/strict");
const {test} = require("node:test");
const {readFileSync} = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const ts = require("typescript");

function entity() {
	const exports = {};
	const source = ts.transpileModule(readFileSync(path.join(__dirname, "VisibleEntity.ts"), "utf8"), {
		compilerOptions: {module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022}
	}).outputText;
	vm.runInNewContext(source, {exports, require(name) {
		if (name.endsWith("/Paths")) return {Paths: {tileset: "data/maps/tileset", sprites: "data/sprites"}};
		if (name === "./Entity") return {Entity: class {set(key, value) {this[key] = value;}}};
		if (name.endsWith("/stendhal")) return {stendhal: {}};
		throw new Error(name);
	}});
	return new exports.VisibleEntity();
}
function tiles(object, name, index, columns) {
	object.set("tileset", name); object.set("tile_index", index); object.set("tileset_columns", columns);
}
test("existing tiles stay 32x32 when no custom dimensions are supplied", () => {
	const object = entity(); tiles(object, "item/documents/book", 2, 2);
	assert.equal(object.sprite.width, 32); assert.equal(object.sprite.height, 32);
	assert.equal(object.sprite.offsetX, 0); assert.equal(object.sprite.offsetY, 32);
});
test("campfire frames preserve the full 32x48 image and change colour dynamically", () => {
	const object = entity();
	object.set("tileset_tile_width", 32); object.set("tileset_tile_height", 48);
	tiles(object, "object/mithril_ring_hearth", 3, 2);
	assert.equal(object.sprite.width, 32); assert.equal(object.sprite.height, 48);
	assert.equal(object.sprite.offsetX, 32); assert.equal(object.sprite.offsetY, 48);
	object.set("tileset", "object/mithril_ring_hearth_blue"); object.set("tile_index", 0);
	assert.equal(object.sprite.filename, "data/maps/tileset/object/mithril_ring_hearth_blue.png");
	assert.equal(object.sprite.offsetX, 0); assert.equal(object.sprite.width, 32);
	for (const name of ["mithril_ring_hearth", "mithril_ring_hearth_blue"]) {
		const png = readFileSync(path.resolve(__dirname, "../../../../data/maps/tileset/object/" + name + ".png"));
		assert.equal(png.readUInt32BE(16), 64); assert.equal(png.readUInt32BE(20), 96);
	}
});
test("dimension updates refresh an existing sprite and invalid dimensions fall back to 32", () => {
	const object = entity(); tiles(object, "object/mithril_ring_hearth", 1, 4);
	object.set("tileset_tile_width", 48); object.set("tileset_tile_height", 64);
	assert.equal(object.sprite.offsetX, 48); assert.equal(object.sprite.height, 64);
	for (const invalid of [-1, 0, 257, 1.5, "invalid", Infinity]) {
		object.set("tileset_tile_width", invalid); object.set("tileset_tile_height", invalid);
		assert.equal(object.sprite.width, 32); assert.equal(object.sprite.height, 32);
	}
});
