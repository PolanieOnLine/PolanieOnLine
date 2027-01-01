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
const root = path.resolve(__dirname, "../../../../..");
const sourceRoot = path.join(root, "src/js/stendhal");

class TooltipNode {
	constructor() {
		this.children = [];
		this.style = {};
	}
	appendChild(child) {
		this.children.push(child);
	}
	set textContent(text) {
		this.children = [];
		this.text = text;
	}
	get textContent() {
		return (this.text || "") + this.children.map(child => child.textContent).join("");
	}
}
const document = {
	createElement: () => new TooltipNode(),
	createTextNode: text => Object.assign(new TooltipNode(), {text})
};

async function harness() {
	const compile = file => ts.transpileModule(readFileSync(path.join(sourceRoot, file), "utf8"), {
		compilerOptions: {module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022}
	}).outputText;
	const languageExports = {};
	vm.runInNewContext(compile("util/GameLanguage.ts"), {exports: languageExports, console,
		fetch: async url => ({ok: true, text: async () => readFileSync(path.join(root, "data/languages", path.basename(url)), "utf8")})});
	const language = languageExports.GameLanguage;
	await language.load("/data");
	class Item {
		constructor(stats) { this.tooltip_stats = stats; this.name = "canonical_sword"; }
		getDisplayName() { return "Sword"; }
	}
	const exports = {};
	const marauroa = {};
	vm.runInNewContext(compile("ui/component/ItemTooltipPresentation.ts"), {exports, document, require: name => {
		if (name === "marauroa") return {marauroa};
		if (name === "../../entity/Item") return {Item};
		if (name === "../../util/GameLanguage") return {GameLanguage: language};
		if (name === "../../util/MarkedScrollLabel") {
			const helper = {};
			vm.runInNewContext(compile("util/MarkedScrollLabel.ts"), {exports: helper});
			return helper;
		}
		throw new Error(name);
	}});
	return {language, Item, marauroa,
		render: line => {
			const target = new TooltipNode();
			exports.appendStructuredTooltipLine(target, line);
			return target.children[0];
		},
		build: (item, compare=false) => exports.buildStructuredItemTooltip(item, compare)};
}

test("consumable poison retains exact values in Polish, English and Spanish", async () => {
	const h = await harness();
	const item = new h.Item({category: "other", consumable_poison_amount: "80",
		consumable_poison_damage: "5", consumable_poison_frequency_seconds: "7.5",
		consumable_poison_duration_seconds: "120"});
	for (const [language, expected] of [
		["pl", ["Zatrucie po spożyciu: -5 PW co 7,5 s", "Łączna utrata PW: 80", "Czas zatrucia: 120 s"]],
		["en", ["Poisoning after consumption: -5 HP every 7.5 s", "Total HP loss: 80", "Poison duration: 120 s"]],
		["es", ["Envenenamiento al consumir: -5 PV cada 7,5 s", "Pérdida total de PV: 80", "Duración del veneno: 120 s"]]
	]) {
		h.language.synchronize(language);
		const text = h.build(item, false).lines.map(line => line.text).join("\n");
		for (const line of expected) assert.ok(text.includes(line), text);
	}
});

test("the five new affixes have descriptions in Polish, English and Spanish", async () => {
	const h = await harness();
	for (const [language, names] of [
		["pl", ["Pewna ręka", "Zjadliwość", "Krąg obrony", "Hart łowcy", "Ostatni zryw"]],
		["en", ["Steady Hand", "Virulence", "Circle of Defense", "Hunter's Resolve", "Last Stand"]],
		["es", ["Mano firme", "Virulencia", "Círculo defensivo", "Temple del cazador", "Último esfuerzo"]]
	]) {
		h.language.synchronize(language);
		const text = h.build(new h.Item({category: "weapon", steady_hand: "0.1", poison_potency: "0.25",
			legendary_defense_circle: "1", legendary_hunters_pace: "1", legendary_last_stand: "1"}))
			.lines.map(line => line.text).join("\n");
		for (const name of names) assert.ok(text.includes(name), text);
		assert.ok(text.includes("25%"), text);
		assert.ok(text.includes("12%"), text);
		if (language !== "pl") assert.doesNotMatch(text, /obrażenia|potwora|prędkość|nie kumuluje/);
	}
});

test("utility affixes preserve units and full descriptions in Polish, English and Spanish", async () => {
	const h = await harness();
	const item = new h.Item({category: "accessory", kill_recovery: "75", potion_conservation: "0.07",
		single_combat_bonus: "0.04", coin_bonus: "0.06", durability_conservation: "0.15"});
	for (const [language, expected] of [
		["pl", ["Zawziętość: Po zabiciu potwora odzyskujesz 75 PZ; łącznie maksymalnie 200 PZ.",
			"Przezorność: 7% szansy, że użycie eliksiru leczącego go nie zużyje; łącznie maksymalnie 20%.",
			"Przewaga: Podczas walki z dokładnie jednym potworem zadajesz o 4% więcej obrażeń; łącznie maksymalnie 10%.",
			"Łupieżca: Zyskujesz o 6% więcej pieniędzy z pokonanych potworów; łącznie maksymalnie 15%.",
			"Dbałość: 15% szansy na uniknięcie zużycia wytrzymałości broni."]],
		["en", ["Determination: Restore 75 HP after killing a creature; up to 200 HP in total.",
			"Prudence: 7% chance that using a healing potion does not consume it; up to 20% in total.",
			"Advantage: Deal 4% more damage while fighting exactly one creature; up to 10% in total.",
			"Plunderer: Gain 6% more money from defeated creatures; up to 15% in total.",
			"Care: 15% chance to prevent weapon durability loss."]],
		["es", ["Determinación: Recuperas 75 PV al matar a una criatura; hasta 200 PV en total.",
			"Prudencia: 7% de probabilidad de que usar una poción curativa no la consuma; hasta un 20% en total.",
			"Ventaja: Infliges un 4% más de daño mientras luchas contra exactamente una criatura; hasta un 10% en total.",
			"Saqueador: Obtienes un 6% más de dinero de las criaturas derrotadas; hasta un 15% en total.",
			"Cuidado: 15% de probabilidad de evitar la pérdida de durabilidad del arma."]]
	]) {
		h.language.synchronize(language);
		const lines = h.build(item).lines.filter(line => line.affixId);
		assert.deepEqual(Array.from(lines, line => line.text), expected);
	}
});

test("wound and survival affixes retain ordinary and legendary formatting in every language", async () => {
	const h = await harness();
	for (const [language, ordinary, legendary] of [
		["pl", ["Rozdarcie", "Czujność", "Oszczędny strzał"], ["Nieuchronność", "Żelazny upór"]],
		["en", ["Rending", "Vigilance", "Frugal Shot"], ["Inevitability", "Iron Resolve"]],
		["es", ["Desgarro", "Vigilancia", "Disparo ahorrador"], ["Inevitabilidad", "Tesón de hierro"]]
	]) {
		h.language.synchronize(language);
		const lines = h.build(new h.Item({category: "armour", bleed_potency: "0.20", vigilance: "0.12",
			ammo_conservation: "0.20", legendary_inevitability: "1", legendary_iron_resolve: "1"})).lines;
		for (const name of ordinary) {
			assert.ok(lines.some(line => line.kind === "bonus" && line.text.startsWith(name + ":")), name);
		}
		for (const name of legendary) {
			assert.ok(lines.some(line => line.kind === "affix" && line.text.startsWith(name + ":")), name);
		}
		assert.ok(lines.findIndex(line => line.text.startsWith(ordinary[2] + ":"))
			< lines.findIndex(line => line.text.startsWith(legendary[0] + ":")));
	}
});

test("every elemental resistance has a fully translated label", async () => {
	const h = await harness();
	h.language.synchronize("en");
	const stats = {category: "armour"};
	for (const element of ["light", "dark", "fire", "ice", "earth", "water", "cut"]) {
		stats["resistance_" + element] = "105";
	}
	const lines = h.build(new h.Item(stats)).lines.map(line => line.text);
	for (const label of ["light", "dark", "fire", "ice", "nature", "water", "physical damage"]) {
		assert.ok(lines.includes("+5% resistance to " + label), lines.join("\n"));
	}
});

test("equipment attack penalties survive missing or zero other attack values", async () => {
	const h = await harness();
	for (const [attack, expected] of [
		[{atk: "-5"}, "-5 ataku"],
		[{atk: "-5", ratk: "0"}, "-5 ataku"],
		[{ratk: "-4"}, "-4 ataku"],
		[{atk: "0", ratk: "-4"}, "-4 ataku"],
		[{atk: "-5", ratk: "-3"}, "-3 ataku"],
		[{atk: "4", ratk: "7"}, "+7 ataku"]
	]) {
		const item = new h.Item({category: "armour", def: "40", ...attack});
		const text = h.build(item).lines.map(line => line.text).join("\n");
		assert.ok(text.includes(expected), text);
		assert.match(text, /40 pkt\. pancerza/);
	}
});

test("structured scroll tooltips retain the published destination just like Java", async () => {
    const h = await harness();
    const scroll = new h.Item({category: "other"});
    scroll.class = "scroll"; scroll.dest = "int_zakopane_townhall,15,7";
    const lines = h.build(scroll).lines;
    assert.equal(lines.filter(line => line.text === "int_zakopane_townhall 15,7").length, 1);
    assert.equal(lines.at(-1).kind, "footer");
    scroll.class = "ring";
    assert.ok(h.build(scroll).lines.every(line => !line.text.includes("int_zakopane")));
});

test("unchanged comparisons disappear and changed percentages match Java delta formatting", async () => {
    const h = await harness();
    const equipped = new h.Item({category: "armour", def: "62", resistance_light: "110", resistance_dark: "150"});
    h.marauroa.me = {armor: {count: () => 1, getByIndex: () => equipped}};
    const item = new h.Item({category: "armour", equipment_slots: "armor", def: "62",
        resistance_light: "110", resistance_dark: "120"});
    const lines = h.build(item, true).lines;
    assert.equal(lines.find(line => line.text === "62 pkt. pancerza").deltas, undefined);
    assert.equal(lines.find(line => line.text.includes("światło")).deltas, undefined);
    assert.equal(lines.find(line => line.text.includes("mrok")).deltas[0].text, "-30,0");
});

test("damage range preserves its unchanged endpoint without a spurious zero-only comparison", async () => {
    const h = await harness();
    const equipped = new h.Item({category: "weapon", damage_min: "10", damage_max: "20", attacks_per_second: "1"});
    h.marauroa.me = {rhand: {count: () => 1, getByIndex: () => equipped}};
    const item = new h.Item({category: "weapon", equipment_slots: "rhand", damage_min: "10", damage_max: "25", attacks_per_second: "1"});
    const lines = h.build(item, true).lines;
    const range = lines.find(line => line.text.startsWith("[10"));
    assert.equal(range.deltas[0].text, "0");
    assert.equal(range.deltas[1].text, "+5");
    assert.equal(lines.find(line => line.text.includes("ataku na sekundę")).deltas, undefined);
});

test("attack comparison retains equipped penalties and marks a smaller penalty as better", async () => {
	const h = await harness();
	const equipped = new h.Item({category: "accessory", atk: "-5"});
	h.marauroa.me = {finger: {count: () => 1, getByIndex: () => equipped}};
	const item = new h.Item({category: "accessory", equipment_slots: "finger", atk: "-2"});
	const line = h.build(item, true).lines.find(line => line.text === "-2 ataku");
	assert.ok(line, "The tooltip must show the current attack penalty");
	assert.equal(line.deltas[0].text, "+3");
	assert.equal(line.deltas[0].direction, "better");
});

test("zero attack without comparison remains hidden", async () => {
	const h = await harness();
	const item = new h.Item({category: "accessory", atk: "0"});
	assert.ok(h.build(item).lines.every(line => !line.text.includes(" ataku")));
});

test("weapons and accessories use the same signed armor bonus row", async () => {
	const h = await harness();
	for (const category of ["weapon", "accessory"]) {
		const lines = h.build(new h.Item({category, def: "10"})).lines;
		const defense = lines.find(line => line.text === "+10 pancerza");
		assert.ok(defense, category);
		assert.equal(defense.kind, "bonus");
		assert.ok(lines.every(line => line.text !== "Pancerz: 10"));
	}
});

test("life steal uses the other bonuses' row style without an extra label", async () => {
	const h = await harness();
	const item = new h.Item({category: "accessory", def: "10", lifesteal: "0.10",
		base_lifesteal: "0.10", effective_lifesteal: "0.10"});
	const lines = h.build(item).lines;
	const lifeSteal = lines.find(line => line.text === "+10% kradzieży życia");
	const defense = lines.find(line => line.text === "+10 pancerza");
	assert.ok(lifeSteal);
	assert.ok(defense);
	assert.equal(lifeSteal.kind, defense.kind);
	assert.equal(lifeSteal.kind, "bonus");
	assert.ok(lines.every(line => !line.text.includes("Kradzież życia:")));
});

test("life steal is separate from its effectiveness affix and total in Polish and English", async () => {
	const h = await harness();
	const item = new h.Item({category: "weapon", lifesteal: "0.075", base_lifesteal: "0.075",
		affix_lifesteal: "0", effective_lifesteal: "0.09", lifesteal_effectiveness: "20"});
	let text = h.build(item).lines.map(line => line.text).join("\n");
	assert.match(text, /\+9% kradzieży życia \(\+1.5%\)/);
	assert.doesNotMatch(text, /Łączna kradzież życia/);
	assert.match(text, /\+20% skuteczności kradzieży życia/);
	assert.doesNotMatch(text, /\+7.5% kradzieży życia|bazow/i);
	h.language.synchronize("en");
	text = h.build(item).lines.map(line => line.text).join("\n");
	assert.match(text, /\+9% life steal \(\+1.5%\)/);
	assert.doesNotMatch(text, /Total life steal/);
	assert.match(text, /\+20% life steal effectiveness/);
	assert.doesNotMatch(text, /kradzie|skutecz|Łączna/);
});

test("a life steal grant is an affix, not a core stat", async () => {
	const h = await harness();
	const item = new h.Item({category: "weapon", lifesteal: "0.07", base_lifesteal: "0",
		affix_lifesteal: "0.07", effective_lifesteal: "0.07"});
	const text = h.build(item).lines.map(line => line.text).join("\n");
	assert.match(text, /\+7% kradzieży życia/);
	assert.doesNotMatch(text, /Kradzież życia:/);
});

test("a plain item compares missing life steal against the equipped core stat", async () => {
	const h = await harness();
	const equipped = new h.Item({category: "accessory", lifesteal: "0.075", base_lifesteal: "0.075",
		affix_lifesteal: "0", effective_lifesteal: "0.09", lifesteal_effectiveness: "20"});
	h.marauroa.me = {finger: {count: () => 1, getByIndex: () => equipped}};
	const item = new h.Item({category: "accessory", equipment_slots: "finger"});
	const lines = h.build(item, true).lines;
	const total = lines.find(line => line.text === "+0% kradzieży życia");
	assert.ok(total);
	assert.equal(total.deltas[0].text, "-9,0");
	assert.equal(total.deltas[0].direction, "worse");
	assert.equal(lines.filter(line => line.text === "+0% kradzieży życia").length, 1);
});

test("weapon speed descriptions start on their own line in Polish and English", async () => {
	const h = await harness();
	const item = new h.Item({category: "weapon", damage_min: "26", damage_max: "37", attacks_per_second: "1.67"});
	assert.ok(h.build(item).lines.some(line => line.text === "1,67 ataku na sekundę\n(Szybka broń)"));
	h.language.synchronize("en");
	assert.ok(h.build(item).lines.some(line => line.text === "1.67 attacks per second\n(Fast weapon)"));
});

test("weapon and healing tooltips translate labels while retaining exact stats and canonical names", async () => {
	const h = await harness();
	const stats = {category: "weapon", damage_min: "10", damage_max: "20", attacks_per_second: "2",
		damage_type: "fire", range: "4", improve: "4", max_improves: "5", lifesteal: "0.05",
		critical_chance: "7", health: "50", min_level: "10", durability: "100", uses: "3",
		consumable_healing_regen: "3", consumable_healing_frequency_seconds: "2", consumable_healing_duration_seconds: "10"};
	const item = new h.Item({...stats});
	assert.match(h.build(item).lines.map(line => line.text).join("\n"), /obrażeń/);
	h.language.synchronize("en");
	const result = h.build(item);
	const text = result.lines.map(line => line.text).join("\n");
	assert.match(text, /30\.0 damage per second/);
	assert.match(text, /Damage type: Fire/);
	assert.match(text, /life steal/);
	assert.match(text, /Healing: \+3 HP every 2 s/);
	assert.match(text, /Durability: 97\/100/);
	assert.equal(result.upgradeText, "Upgrade: +4 / +5");
	assert.doesNotMatch(text, /[ąćęłńóśźżĄĆĘŁŃÓŚŹŻ]/);
	assert.deepEqual(item.tooltip_stats, stats);
	assert.equal(item.name, "canonical_sword");
	h.language.synchronize("pl");
	assert.equal(h.build(item).upgradeText, "Ulepszenie: +4 / +5");
});

test("flat attack and defense affixes stay out of core stats and retain one comparison row", async () => {
	const h = await harness();
	const equipped = new h.Item({category: "accessory", affix_flat_attack_bonus: "1", affix_flat_defense_bonus: "2"});
	h.marauroa.me = {finger: {count: () => 1, getByIndex: () => equipped}};
	const item = new h.Item({category: "accessory", equipment_slots: "finger", atk: "3", def: "16",
		affix_flat_attack_bonus: "2", affix_flat_defense_bonus: "4", resistance_light: "120", resist_bleeding: "0.12"});
	const lines = h.build(item, true).lines;
	assert.ok(lines.some(line => line.text === "+3 ataku"));
	assert.ok(lines.some(line => line.text === "+16 pancerza"));
	const resistance = lines.findIndex(line => line.text.includes("odporności na krwawienie"));
	assert.ok(resistance >= 0);
	for (const [text, delta] of [["+2 dodatkowego ataku", "+1"], ["+4 dodatkowego pancerza", "+2"]]) {
		assert.equal(lines.filter(line => line.text === text).length, 1);
		const index = lines.findIndex(line => line.text === text);
		assert.ok(index > resistance, "Flat affixes must be below resistance affixes");
		assert.equal(lines[index].deltas[0].text, delta);
		assert.equal(lines[index].deltas[0].direction, "better");
	}
});

test("all legendary affix descriptions and regular item bonuses have readable English display text", async () => {
	const h = await harness(); h.language.synchronize("en");
	const stats = {category: "armour", def: "85", resistance_fire: "107", spiked_plating: "0.25",
		legendary_life_tide: "1",
		hunter_mark: "1", giant_slayer: "1", affix_flat_attack_bonus: "3", accuracy_bonus: "7"};
	for (const key of ["deep_wounds", "armor_breaker", "longshot", "executioner", "duel_master", "crushing_blow",
		"stunning_force", "merciless_reach", "falcon_eye", "first_salvo", "power_overload",
		"arcane_focus", "wall_of_gord", "iron_will", "unyielding_protection", "hero_eye", "guardian_seal"])
		stats["legendary_" + key] = "1";
	const text = h.build(new h.Item(stats)).lines.map(line => line.text).join("\n");
	assert.match(text, /85 armour points/);
	assert.match(text, /Spiked Plating: reflect 25\.0%.*up to 50% in total/);
	assert.match(text, /Life Surge:.*20%.*20 HP every 2 seconds/);
	assert.match(text, /Stunning Force: 15% chance to stun/);
	assert.match(text, /Falcon Eye:/);
	assert.match(text, /critical hit chance/);
	assert.doesNotMatch(text, /[ąćęłńóśźżĄĆĘŁŃÓŚŹŻ]/);
	assert.doesNotMatch(text, /bonusu|pancerza|zdrowia|obrażeń|szansy|Zyskujesz/);
});

test("living water comparison retains the quarter point improvement", async () => {
    const h = await harness();
    const equipped = new h.Item({category: "other", out_of_combat_regen: "0.5"});
    h.marauroa.me = {healing_rune: {count: () => 1, getByIndex: () => equipped}};
    const item = new h.Item({category: "other", equipment_slots: "healing_rune",
        out_of_combat_regen: "0.75", out_of_combat_regen_cap: "14"});
    const line = h.build(item, true).lines.find(line => line.text.includes("regeneracji co 5 s"));
    assert.equal(line.deltas[0].text, "+0,25");
});


test("translated legendary numeric units retain their full cream fragments", async () => {
	const h = await harness();
	const cases = [
		["pl", {
			legendary_iron_will: ["+20 pkt proc."], legendary_guardian_seal: ["+20 pkt proc."],
			legendary_merciless_reach: ["+1 pole"], legendary_falcon_eye: ["4 pól", "+10 pkt proc."]
		}],
		["en", {
			legendary_iron_will: ["+20 percentage points"], legendary_guardian_seal: ["+20 percentage points"],
			legendary_merciless_reach: ["+1 tile"], legendary_falcon_eye: ["4 tiles", "+10 percentage points"],
			legendary_life_tide: ["20%", "10 seconds", "20 HP", "2 seconds"]
		}],
		["es", {
			legendary_iron_will: ["+20 puntos porcentuales"], legendary_guardian_seal: ["+20 puntos porcentuales"],
			legendary_merciless_reach: ["+1 casilla"], legendary_falcon_eye: ["4 casillas", "+10 puntos porcentuales"],
			legendary_life_tide: ["20%", "10 segundos", "20 PV", "2 segundos"]
		}]
	];
	for (const [language, affixes] of cases) {
		h.language.synchronize(language);
		for (const [key, expected] of Object.entries(affixes)) {
			const line = h.build(new h.Item({category: "other", [key]: "1"})).lines
				.find(line => line.kind === "affix");
			const row = h.render(line);
			assert.equal(row.textContent, line.text, "Coloring must preserve the entire translated description");
			const cream = row.children[0].children.filter(child => child.style.color === "#f3e2b8")
				.map(child => child.textContent);
			assert.deepEqual(cream, expected, language + " " + key);
		}
	}
});


test("remaining status affixes describe only supported statuses in every language", async () => {
	const h = await harness();
	for (const [language, protection, recovery, retired] of [
		["pl", "zatrucie, krwawienie, porażenie, dezorientację i ogłuszenie", "ogłuszenia i dezorientacji o 30%", /ociężało|spowolnienie|Pętający Cios/],
		["en", "poison, bleeding, shock, confusion and stun", "stun and confusion duration by 30%", /slow|Binding Strike|ociężało/],
		["es", "veneno, sangrado, descarga, confusión y aturdimiento", "aturdimiento y la confusión un 30%", /ralentiza|Golpe inmovilizador|ociężało/]
	]) {
		h.language.synchronize(language);
		for (const key of ["legendary_iron_will", "legendary_guardian_seal"]) {
			const text = h.build(new h.Item({category: "armour", [key]: "1"})).lines.map(line => line.text).join("\n");
			assert.ok(text.includes(protection), language + ": " + text);
			assert.doesNotMatch(text, retired);
		}
		const text = h.build(new h.Item({category: "armour", legendary_quick_recovery: "1",
			legendary_binding_strike: "1", resist_heavy: "0.25"})).lines.map(line => line.text).join("\n");
		assert.ok(text.includes(recovery), language + ": " + text);
		assert.doesNotMatch(text, retired);
	}
});
