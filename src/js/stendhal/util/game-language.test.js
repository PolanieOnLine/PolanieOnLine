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
const repo = path.resolve(__dirname, "../../../..");

test("main story journal translates chapters, objectives and partial progress while preserving commands", async () => {
	const {language} = harness();
	await language.load("/data");
	language.synchronize("en");
	assert.equal(language.getText("Dostawa, której nikt nie zamawiał"), "The Delivery Nobody Ordered");
	assert.equal(language.getText("Aktualny cel: Porozmawiaj z Pietrkiem w domku bohaterów na południu Zakopanego."),
		"Current objective: Talk to Pietrek in the heroes' cottage in southern Zakopane.");
	assert.equal(language.getText("Rozdział: Stara warownia. Julius słyszał o orkach schodzących z gór. Trzeba sprawdzić, czy szykują napad, czy opuszczają warownię z innego powodu."),
		"Chapter: The Old Keep. Julius has heard of orcs coming down from the mountains. Find out whether they are preparing a raid or leaving the keep for another reason.");
	const source = "Wróć do Juliusa przy głównym wejściu do Ados. Powiedz: stara warownia.";
	assert.equal(language.getText(source), "Return to Julius at the main entrance to Ados. Say: stara warownia.");
	assert.equal(language.getText("Aktualny cel: Zbierz węgiel dla Staska: 12/50. Następnie wróć do jego sklepu w Zakopanem C."),
		"Current objective: Collect coal for Stasek: 12/50. Then return to his shop in Zakopane C.");
	assert.equal(language.getText("Pokaż zapiski Staskowi w sklepie w Zakopanem C oraz Jagnie w karczmie w Zakopanem NE. Zapytaj o dowody."),
		"Show the notes to Stasek at his shop in Zakopane C and Jagna at the tavern in Zakopane NE. Ask about the evidence.");
	assert.equal(language.getText("Pokaż zapiski Jagnie w karczmie w Zakopanem NE. Zapytaj o dowody."),
		"Show the notes to Jagna at the tavern in Zakopane NE. Ask about the evidence.");
	assert.equal(language.getText("trail_delivery"), "trail_delivery");
	language.synchronize("pl");
	assert.equal(language.getText(source), source);
});

test("dynamic elite and mist names and corpse descriptions use the English creature catalogue", async () => {
	const {language} = harness();
	await language.load("/data");
	language.synchronize("en");
	assert.equal(language.getText("Elitarny mgielny zielony smok"), "Elite Mist green dragon");
	assert.equal(language.getText("Gdzie"), "Where");
	assert.equal(language.getText("Oto świeże zwłoki dżin. Możesz je #przeszukać, aby zobaczyć co zawierają."),
		"You see a fresh djinn corpse. You can #search it to see what it contains.");
});
const compile = name => ts.transpileModule(readFileSync(path.join(__dirname, name), "utf8"), {
	compilerOptions: {module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022}
}).outputText;

test("localizes arena refunds and the observation player selector", async () => {
	const {language} = harness();
	await language.load("/data");
	language.synchronize("en");
	const pendingRefund = language.getText("Nie udało się rozstawić przeciwników na arenie. Zwolnij miejsce w plecaku i powiedz Mistrzowi Wyzwań #'odbierz nagrody', aby odebrać zwrot wpisowego.");
	assert.equal(pendingRefund, "The arena could not spawn its opponents. Make room in your bag and say #'claim rewards' to the Master of Challenges to get your entry fee back.");
	assert.equal(language.getOriginalKeyword("claim rewards", pendingRefund), "odbierz nagrody");
	assert.equal(language.getText("Gracz do obserwacji"), "Player to watch");
});

function harness(document, extra = {}) {
	const exports = {};
	const fetched = [];
	vm.runInNewContext(compile("GameLanguage.ts"), {exports, document, NodeFilter: {SHOW_TEXT: 4},
		console, fetch: async url => {
			fetched.push(url);
			return {ok: true, text: async () => readFileSync(path.join(repo, "data/languages", path.basename(url)), "utf8")};
		}, ...extra});
	return {language: exports.GameLanguage, fetched};
}

test("repeatable quest counters translate as fragments and inside mayor journal entries", async () => {
	const {language} = harness();
	await language.load("/data");
	language.synchronize("en");
	assert.equal(language.getText("1 raz"), "1 time");
	assert.equal(language.getText("2 razy"), "2 times");
	assert.equal(language.getText("12 razy"), "12 times");
	assert.equal(language.getText("Pomogłem Semos 2 razy do tej pory."), "I have helped Semos 2 times so far.");
	assert.equal(language.getText("Pomogłam Kuźnicom 12 razy do tej pory."), "I have helped Kuźnice 12 times so far.");
	language.synchronize("pl");
	assert.equal(language.getText("12 razy"), "12 razy");
});

test("reads the bundled PL/EN/ES dictionaries and preserves missing text", async () => {
	const {language, fetched} = harness();
	await language.load("/data");
	const loadedRequests = fetched.length;
	assert.equal(language.getText("Rarity"), "Rzadkość");
	language.synchronize("en");
	assert.equal(language.getText("Zamknij"), "Close");
	assert.equal(language.getText("Brak tłumaczenia"), "Brak tłumaczenia");
	language.synchronize("es");
	assert.equal(language.getLanguage(), "es");
	assert.equal(language.getText("Zamknij"), "Cerrar");
	assert.equal(language.getText("Brak tłumaczenia"), "Brak tłumaczenia");
	assert.equal(language.getOriginalKeyword("listo", language.getText("Kontynuuj polowanie. Powiedz #załatwione, kiedy skończysz.")), "załatwione");
	language.synchronize("de");
	assert.equal(language.getLanguage(), "pl");
	await language.load("/data");
	assert.equal(fetched.length, loadedRequests, "Changing language does not reload catalogues");
	assert.ok(fetched.every(url => url.startsWith("/data/languages/")), "Only bundled game files are requested");
});

test("parser keeps equals signs, Polish accents and skips empty translations", () => {
	const {language} = harness();
	const parsed = language.parse("\uFEFF# comment\r\n  # comment\nźródło=value=extra\nmissing=   \nwrong\n");
	assert.equal(parsed.get("źródło"), "value=extra");
	assert.equal(parsed.has("missing"), false);
	assert.equal(parsed.size, 1);
});

test("release service and activity messages translate nested text but preserve player names and counts", async () => {
	const {language} = harness();
	await language.load("/data"); language.synchronize("en");
	assert.equal(language.getText("Gratulacje Zamknij dostałeś 12 punkt. Wygrałeś pyszną kanapkę!"),
		"Congratulations Zamknij, you scored 12 points. You won a delicious sandwich!");
	assert.equal(language.getText("Wciąż zajmuje się twoim zleceniem 3 skórzany kirys. Wróć za 2 godziny, aby odebrać."),
		"I am still working on your order for 3 leather cuirasses. Come back in 2 hours to collect it.");
	assert.equal(language.getText("Gratulacje! Zamknij wygrał grę."), "Congratulations! Zamknij won the game.");
	assert.equal(language.getText("Witaj w #'PolanieOnLine'! Odwiedź stronę - #polanieonline.eu! Pamiętaj, aby nikomu ~'nie udostępniać' hasła do swojego konta! Jeżeli znalazłeś jakieś błędy w grze to zgłoś to nam do ~'supportu'."),
		"Welcome to #'PolanieOnLine'! Visit our website - #polanieonline.eu! Remember ~'never to share' your account password with anyone! If you find any bugs in the game, please report them to ~'support'.");
});

test("Polish NPC link labels resolve to canonical keywords without changing arbitrary input", async () => {
	const {language} = harness();
	await language.load("/data");
	assert.equal(language.getKeywordLabel("memory"), "pamięć");
	assert.equal(language.getOriginalKeyword("pamięć"), "memory");
	assert.equal(language.getOriginalKeyword("nieznane hasło"), "nieznane hasło");
});

test("NPC link targets use their sentence context instead of unrelated UI or quest labels", async () => {
	const {language} = harness();
	await language.load("/data"); language.synchronize("en");
	for (const [source, caption, canonical] of [
		["Kontynuuj polowanie. Powiedz #załatwione, kiedy skończysz.", "done", "załatwione"],
		["Najpierw zakończ obecne polowanie albo powiedz #rezygnuję. Przerwane zadanie nie daje nagrody.", "cancel", "rezygnuję"],
		["Masz aktywne polowanie: wilk, 8 sztuk. Powiedz #załatwione lub #rezygnuję.", "cancel", "rezygnuję"],
		["Słowo już padło. Teraz nie mnie masz przekonywać. Zakonnik czeka na murze w północnej części zamku od strony wschodniej, by przyjąć twoją #wartę. To on ma zobaczyć, czy wytrwasz przy obowiązku.", "watch", "wartę"],
		["Mogę pokazać Tobie #mapę lub pokazać gdzie jest #bank, #biblioteka, #oberża, #świątynia, #kowal, #piekarnia, #publiczna #skrzynia lub gdzie jest stara #wioska.", "public chest", "publiczna skrzynia"],
	]) {
		const rendered = language.getText(source);
		assert.equal(language.getOriginalKeyword(caption, rendered), canonical);
		assert.equal(language.getOriginalKeyword(caption, "  " + rendered + "  "), canonical);
		assert.equal(language.getOriginalKeyword(caption, "Journal\n" + rendered + "\n"), canonical);
	}
	assert.equal(language.getOriginalKeyword("Cancel", "A player said #Cancel."), "Cancel");
});

test("full wait messages translate short numeric duration units without consuming a time list", async () => {
	const {language} = harness();
	await language.load("/data");
	language.synchronize("en");
	assert.equal(language.getText("Muzeum może Cię prosić o przyniesienie przedmiotu tylko raz w tygodniu. Wróć za 3 dni."),
		"The museum can ask you to bring an item only once a week. Return in 3 days.");
	assert.equal(language.getText("Nie skończyłem jeszcze naprawy twego pierścienia życia. Powróć proszę za 2 godziny, 12 minut."),
		"I haven't finished fixing your ring of life. Please check back in 2 hours, 12 minutes.");
});

test("switching a settings label twice does not change an input or its saved value", async () => {
	const parent = {closest: () => null};
	const excluded = {closest: () => ({})};
	const label = {textContent: "  Zamknij  ", parentElement: parent};
	const input = {textContent: "Zamknij", parentElement: excluded};
	const selector = {value: "pl"};
	const attributes = new Map([["title", "Zamknij"]]);
	const tooltip = {closest: () => null, getAttribute: key => attributes.get(key) ?? null, setAttribute: (key, value) => attributes.set(key, value)};
	const caption = {textContent: "Ustawienia"};
	const button = {value: "Zamknij", closest: () => null};
	const root = {querySelector: () => selector, querySelectorAll: query => query.startsWith("[title]") ? [tooltip] : query.startsWith("input[") ? [button] : [],
		closest: selector => selector === ".windowcontent" ? ({parentElement: {querySelector: () => caption}}) : null};
	const document = {querySelectorAll: () => [root], createTreeWalker: () => {
		let index = 0; const nodes = [label, input];
		return {nextNode: () => nodes[index++] || null};
	}};
	const {language} = harness(document);
	await language.load("/data");
	language.synchronize("en");
	assert.equal(label.textContent, "  Close  ");
	assert.equal(input.textContent, "Zamknij");
	assert.equal(selector.value, "en");
	assert.equal(attributes.get("title"), "Close");
	assert.equal(caption.textContent, "Settings");
	assert.equal(button.value, "Close");
	language.synchronize("pl");
	assert.equal(label.textContent, "  Zamknij  ");
	assert.equal(attributes.get("title"), "Zamknij");
	assert.equal(caption.textContent, "Ustawienia");
	assert.equal(button.value, "Zamknij");
});

test("the UI mutation observer preserves protected scroll labels and native tooltip attributes", async () => {
	let observer;
	const label = {textContent: "Zamknij", parentElement: {closest: () => ({})}};
	const ordinary = {textContent: "Zamknij", parentElement: {closest: () => null}};
	const attributes = new Map([["title", "zwój zapisany: Zamknij"], ["aria-label", "zwój zapisany: Zamknij"]]);
	const slot = {closest: () => ({}), getAttribute: key => attributes.get(key) ?? null,
		setAttribute: (key, value) => attributes.set(key, value)};
	const root = {closest: () => null, querySelectorAll: selector => selector.startsWith("[title]") ? [slot] : []};
	const document = {querySelectorAll: () => [], createTreeWalker: () => {
		let index = 0; const nodes = [label, ordinary]; return {nextNode: () => nodes[index++] || null};
	}};
	const {language} = harness(document, {MutationObserver: class {
		constructor(callback) { observer = callback; } observe() {} disconnect() {}
	}});
	await language.load("/data"); language.synchronize("en"); language.registerUI(root);
	assert.equal(label.textContent, "Zamknij"); assert.equal(ordinary.textContent, "Close");
	ordinary.textContent = "Zamknij"; observer(); await Promise.resolve();
	assert.equal(label.textContent, "Zamknij"); assert.equal(ordinary.textContent, "Close");
	assert.equal(attributes.get("title"), "zwój zapisany: Zamknij");
	assert.equal(attributes.get("aria-label"), "zwój zapisany: Zamknij");
	language.unregisterUI(root);
});

test("the same NPC event is displayed per viewer while player chat is untouched", async () => {
	const {language} = harness();
	await language.load("/data");
	const exports = {};
	vm.runInNewContext(compile("../event/TextEvent.ts"), {exports, require: name => {
		if (name === "marauroa") return {RPEvent: class {}};
		if (name === "util/GameLanguage") return {GameLanguage: language};
		throw new Error(name);
	}});
	const event = new exports.TextEvent();
	event.text = "Witaj.";
	const replies = [];
	const npc = {type: "npc", say: text => replies.push(text)};
	event.execute(npc);
	language.synchronize("en");
	event.execute(npc);
	assert.deepEqual(replies, ["Witaj.", "Hello."]);
	assert.equal(event.text, "Witaj.");
	event.execute({type: "player", say: text => assert.equal(text, "Witaj.")});
});

test("achievement notifications translate title and requirement but keep the category and event data canonical", async () => {
	const {language} = harness();
	await language.load("/data");
	language.synchronize("en");
	const exports = {}, rendered = [];
	vm.runInNewContext(compile("../event/ReachedAchievementEvent.ts"), {exports, require: name => {
		if (name === "marauroa") return {RPEvent: class {}};
		if (name === "util/GameLanguage") return {GameLanguage: language};
		if (name === "stendhal") return {stendhal: {ui: {gamewindow: {addAchievementNotif: (...args) => rendered.push(args)}}}};
		throw new Error(name);
	}});
	const event = new exports.ReachedAchievementEvent();
	event.category = "quest.special.daily_item";
	event.title = "Pomocnik Ados";
	event.description = "Ukończono dzienne zadanie na przedmiot 10 razy";
	event.execute({});
	assert.deepEqual(rendered[0], ["quest.special.daily_item", "Ados Helper", "Completed the daily item quest 10 times"]);
	assert.equal(event.title, "Pomocnik Ados");
	assert.equal(event.description, "Ukończono dzienne zadanie na przedmiot 10 razy");
	language.synchronize("pl");
	event.execute({});
	assert.deepEqual(rendered[1], ["quest.special.daily_item", "Pomocnik Ados", "Ukończono dzienne zadanie na przedmiot 10 razy"]);
});
