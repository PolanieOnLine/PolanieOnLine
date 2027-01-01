/***************************************************************************
 *                    (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.maps.quests.trail;

import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.rule.rarity.ItemCreationContext;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.npc.ConversationStates;
import java.util.Arrays;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.quests.trail.TrailQuestLine.Step;

/**
 * Restore the dead commander's good name and fulfil the promise made to his
 * men.
 */
public final class OathTrailQuest extends TrailQuest {
	public OathTrailQuest(Step step) {
		super(step);
		if (!TrailQuestLine.OATH_CHAPTER.equals(step.chapter))
			throw new IllegalArgumentException("Not an oath quest");
	}

	@Override
	protected void addDialogs() {
		switch (step) {
		case OATH_WATCH:
			offer("Szukaj ich na polach na północny zachód od Krakowa, tam, gdzie stary trakt skręca na północ. "
					+ "Wartownik stoi po wschodniej stronie drogi. Bądź ostrożny. Najpierw zasłania przejście bronią, dopiero potem patrzy, kto idzie.");
			reply(step.npc, (player, sentence, speaker) -> {
				if (report(player, speaker, "report"))
					return;
				request(player, speaker,
						"Widywałem już różne rzeczy na drogach, ale ci #'polegli wartownicy' nie dają mi spokoju. "
								+ "Zatrzymują wozy i wypytują o dowódcę. Pod ich zbrojami widać ziemię, jakby byli z mgły. "
								+ "Nie chcę, żeby ktoś rzucił się na nich z widłami. Spróbujesz dowiedzieć się, na kogo czekają?");
			}, "polegli wartownicy", "poległych wartowników",
					"poleglych wartownikow", "rozmawiałem z Wszemirem", "rozmawiałam z Wszemirem",
					"rozmawialem z Wszemirem", "rozmawialam z Wszemirem", "wracam od Wszemira");
			reply(OathTrailProgress.SENTRY, (player, sentence, speaker) -> {
				if (OathTrailProgress.advance(player, step, "witness",
						"report"))
					speaker.say(
							"Dość. Umiesz utrzymać broń, ale nie jesteś z naszego oddziału. "
									+ "Jestem Wszemir. Dowódca Borzywoj został przy przeprawie, żeby wozy zdążyły odejść. "
									+ "Obiecano nam, że po wszystkim wróci i zabierze nas do domu. Wciąż go nie ma. Znasz go?");
				else
					remind(player, speaker);
			}, "polegli wartownicy", "poległych wartowników", "kim jesteście", "kim jestescie");
			addCommanderQuestions();
			break;
		case OATH_NAMES:
			offer("Na północno-zachodnich polach, kawałek na zachód od wartownika, poszukaj resztek tarczy i kamienia z imionami. "
					+ "Odrysuj znak oraz litery. Nie chcę zgadywać, któremu oddziałowi przypisano te wydarzenia.");
			reply(step.npc, (player, sentence, speaker) -> {
				if (report(player, speaker, "report"))
					return;
				request(player, speaker,
						"Wagabundus przysłał wieść o dawnych wojownikach. Imię Borzywoj coś mi mówi, "
								+ "ale w starych zapiskach ludzie często mieszali nazwiska z przydomkami. Obejrzysz #'znak oddziału' i spis poległych? "
								+ "Wtedy porównam je z tym, co mam w księgach.");
			}, "znak oddziału", "znak oddzialu", "znaku oddziału",
					"mam odrysowane znaki", "mam znak i imiona");
			addEvidenceQuestions();
			break;
		case OATH_GRAVE:
			offer("Idź na zachodnie pola pod Krakowem. Samotny grób jest w północno-wschodniej części tych pól. "
					+ "Pamiętam krzywo osadzony kamień i tarczę pod nim. Przyjrzyj się napisowi, ale jeszcze nie ruszaj szczątków.");
			reply(step.npc, (player, sentence, speaker) -> {
				if (report(player, speaker, "report"))
					return;
				request(player, speaker,
						"Borzywoj... Widziałem jego #'samotny grób'. Napisano tam, że porzucił swoich ludzi. "
								+ "A przecież Wszemir mówi, że został przy przeprawie. Jedno do drugiego nie pasuje. Sprawdzisz tę mogiłę?");
			}, "samotny grób", "samotny grob", "samotnym grobie",
					"obejrzałem grób", "obejrzałam grób", "obejrzalem grob", "obejrzalam grob", "wracam z mogiły");
			break;
		case OATH_TRUTH:
			offer("Niedaleko samotnego grobu, nieco na południe, zostały kamienie dawnego posterunku. "
					+ "Wartownicy chowali rozkazy w metalowych tubach, między kamieniami. Może pergamin nie rozsypał się jeszcze do końca.");
			reply(step.npc, (player, sentence, speaker) -> {
				if (report(player, speaker, "report"))
					return;
				request(player, speaker,
						"Pozostał przy przeprawie, a jednak nazwano go zdrajcą... Tak łatwo skrzywdzić człowieka jednym zdaniem. "
								+ "Potrzebujemy czegoś więcej niż kolejnej opowieści. Odszukasz #'ostatni rozkaz', który dostał Borzywoj?");
			}, "ostatni rozkaz", "ostatnim rozkazie", "mam rozkaz", "znalazłem rozkaz", "znalazlam rozkaz");
			break;
		case OATH_BANNER:
			offer("Chorągiew została na zachodnich polach, na południe od grobu Borzywoja. Pilnuje jej nasz chorąży. "
					+ "Przysięgał nie oddać jej żywym i słowa nie złamie, nawet teraz. Musisz go pokonać. Dopiero potem zabierz płótno i wróć do mnie.");
			reply(step.npc, (player, sentence, speaker) -> {
				if (report(player, speaker, "report"))
					return;
				request(player, speaker,
						"Znam te słowa. Borzywoj powtarzał je, kiedy wysyłał nas na trakt. A więc nie odszedł bez nas... "
								+ "To my nie wróciliśmy po niego. Jeśli ma spocząć z oddziałem, potrzebna jest #'chorągiew oddziału'. Przyniesiesz ją?");
			}, "chorągiew oddziału", "choragiew oddzialu", "chorągwi oddziału",
					"mam chorągiew", "mam choragiew", "przynoszę chorągiew", "przynosze choragiew");
			break;
		case OATH_BURIAL:
			offer("Wróć do samotnego grobu i przygotuj szczątki Borzywoja do przeniesienia. "
					+ "Wspólna mogiła jest na północno-zachodnich polach, kawałek na północ od Wszemira. "
					+ "Najpierw złóż tam dowódcę, potem umieść chorągiew przy kamieniu obok. Porozmawiaj z Wszemirem, gdy skończysz. "
					+ "Ja zaniosę tarczę Amileuszowi, żeby ją oczyścił. To jedyne, co jeszcze może posłużyć żywym.");
			reply(step.npc, (player, sentence, speaker) -> {
				if (player.isQuestInState(step.slot, "ready")
						&& OathTrailProgress.active(player, step)) {
					reward(player, speaker);
					return;
				}
				request(player, speaker,
						"Znamy ich imiona i wiemy już, co się stało. Na tym jednak nie możemy skończyć. "
								+ "Ludzie dali im słowo, że pochowają ich razem. Doprowadzisz #'wspólny pochówek' do końca? Przygotowałem płótno na szczątki dowódcy.");
			}, "wspólny pochówek", "wspolny pochowek", "wspólnym pochówku",
					"oddział odszedł", "oddzial odszedl", "wracam od mogiły", "wracam od mogily");
			reply(OathTrailProgress.SENTRY, (player, sentence, speaker) -> {
				if (OathTrailProgress.advance(player, step, "release", "ready"))
					speaker.say("Już nie słyszę, jak nawołują przy drodze. "
							+ "Dowódca jest z nimi. Mogą odejść. Dziękuję ci. Ja zostanę przy mogile, ale z własnej woli. "
							+ "Ktoś musi przypomnieć przechodniom, czyje imiona wyryto w kamieniu. Powiedz Wagabundusowi, że słowo zostało dotrzymane.");
				else
					remind(player, speaker);
			}, "dotrzymane słowo", "dotrzymane slowo", "dotrzymanym słowie",
					"dotrzymałem obietnicy", "dotrzymałam obietnicy", "dowódca spoczywa z oddziałem");
			break;
		default:
			throw new IllegalArgumentException("Not an oath quest");
		}
	}

	private void addCommanderQuestions() {
		npcs.get("Wagabundus").add(ConversationStates.ATTENDING,
				Arrays.asList("Borzywoj", "co wiesz o Borzywoju", "kim był Borzywoj", "kim byl Borzywoj"),
				(player, sentence, speaker) -> player.hasQuest(Step.OATH_WATCH.slot),
				ConversationStates.ATTENDING, null, (player, sentence, speaker) -> {
					if (player.isQuestCompleted(Step.OATH_TRUTH.slot))
						speaker.say("Borzywoj wykonał rozkaz i został przy przeprawie do końca. Niesłusznie go oskarżono. Jego ludzie powinni poznać prawdę.");
					else if (player.isQuestCompleted(Step.OATH_GRAVE.slot))
						speaker.say("Napis na mogile przeczy temu, co mówi Wszemir. Samym domysłem nie oczyścimy imienia dowódcy. Amileusz potrzebuje jego ostatniego rozkazu.");
					else if (player.isQuestCompleted(Step.OATH_WATCH.slot)
							|| player.isQuestInState(Step.OATH_WATCH.slot, "report"))
						speaker.say("A więc to na Borzywoja czekają. Amileusz zna stare oddziały i ich znaki. Może ustali, co stało się z dowódcą.");
					else
						speaker.say("Nie wiem jeszcze, kto dowodził tymi ludźmi. Najpierw porozmawiaj z wartownikami. Bez ich opowieści będziemy tylko zgadywać.");
				});
		npcs.get(OathTrailProgress.SENTRY).add(ConversationStates.ATTENDING,
				Arrays.asList("nie znam go", "nie wiem kim jest", "nie znam Borzywoja", "nie"),
				(player, sentence, speaker) -> player.isQuestInState(Step.OATH_WATCH.slot, "report"),
				ConversationStates.ATTENDING,
				"Może Wagabundus będzie wiedział więcej. Znajdziesz go na południe od Krakowa. Powiedz mu, że wciąż czekamy na dowódcę.", null);
	}

	private void addEvidenceQuestions() {
		npcs.get("Amileusz").add(ConversationStates.ATTENDING,
				Arrays.asList("zdrajca", "zdrada", "czy Borzywoj był zdrajcą"),
				(player, sentence, speaker) -> player.hasQuest(Step.OATH_NAMES.slot),
				ConversationStates.ATTENDING, null, (player, sentence, speaker) -> speaker.say(
						player.isQuestCompleted(Step.OATH_TRUTH.slot)
								? "Rozkaz potwierdza, że Borzywoj osłaniał odwrót. To nie była ucieczka. Ktoś osądził go, nie znając całej historii."
								: "Tak zapisano przy jego nazwisku, ale zapis też może krzywdzić. Zanim go osądzimy, musimy znaleźć dowody."));
		npcs.get("Amileusz").add(ConversationStates.ATTENDING,
				Arrays.asList("znak na tarczy", "co oznacza ten znak", "trzy nacięcia", "trzy naciecia"),
				(player, sentence, speaker) -> player.hasQuest(Step.OATH_NAMES.slot),
				ConversationStates.ATTENDING, null, (player, sentence, speaker) -> speaker.say(
						(OathTrailProgress.mask(player) & 1) != 0
								? "Trzy nacięcia pod grotem włóczni. Taki znak nosili ludzie osłaniający dawną przeprawę. "
										+ ((OathTrailProgress.mask(player) & 2) != 0
												? "Imiona z kamienia potwierdzają, że to ten sam oddział."
												: "Porównajmy jeszcze imiona poległych.")
								: "Bez odrysu niewiele ci powiem. Obejrzyj resztki tarczy na zachód od Wszemira i zapamiętaj kształt znaku."));
	}

	private boolean report(Player player, EventRaiser speaker, String state) {
		if (!OathTrailProgress.active(player, step)
				|| !player.isQuestInState(step.slot, state))
			return false;
		complete(player, speaker, state);
		return true;
	}

	private void reward(Player player, EventRaiser speaker) {
		Item item = SingletonRepository.getEntityManager().getItem(
				"magiczna tarcza płytowa",
				ItemCreationContext.builder(
						ItemCreationContext.Source.QUEST).withQuestRarity(
								ItemRarity.RARE).generateAffixes(true).build());
		item.setBoundTo(player.getName());
		item.setDescription(
				"Oto magiczna tarcza płytowa Borzywoja. Na oczyszczonym obrzeżu wyryto: Pozostał przy przeprawie do końca.");
		if (!player.equip("bag", item)) {
			speaker.say(
					"Tarcza Borzywoja czeka na ciebie, ale nie zmieści się w pełnym plecaku. Zostaw trochę miejsca i wróć.");
			return;
		}
		complete(player, speaker, "ready");
	}

	@Override
	protected void remind(Player player, EventRaiser speaker) {
		if (player.isQuestCompleted(step.slot)) {
			speaker.say("Dziękuję. Nie zapomnę twojej pomocy.");
			return;
		}
		if (!player.hasQuest(step.slot)) {
			speaker.say(!player.isQuestCompleted(step.previousSlot())
					? "Nie znam jeszcze całej tej historii. Zajmijmy się najpierw tym, co już zaczęliśmy."
					: player.getLevel() < 100
							? "Na tym trakcie łatwo stracić życie. Nabierz jeszcze doświadczenia, zanim weźmiesz na siebie sprawę poległych."
							: "Wróć do tego, kto prosił cię o pomoc. Powinien wiedzieć, że ruszasz w drogę.");
			return;
		}
		String state = player.getQuest(step.slot, 0);
		boolean atSentry = OathTrailProgress.SENTRY.equals(
				TrailSceneRegistry.speakerName(speaker.getEntity()));
		switch (step) {
		case OATH_WATCH:
			if ("report".equals(state)) {
				speaker.say(atSentry
						? "Wróć do Wagabundusa na południe od Krakowa. Powiedz mu, że wciąż czekamy na Borzywoja i obiecaną drogę do domu."
						: "Wróciłeś z traktu. Co usłyszałeś od #'poległych wartowników'?");
			} else if ("witness".equals(state)) {
				speaker.say(atSentry
						? "Wartownik opuścił broń. Możesz teraz zapytać mnie o #'poległych wartowników'."
						: "Wartownik już cię przepuścił. Porozmawiaj z Wszemirem przy dawnym trakcie na północno-zachodnich polach.");
			} else {
				speaker.say(atSentry
						? "Nasz wartownik nie ufa obcym. Jeśli zdołasz go pokonać, porozmawiamy."
						: "Wszemir czeka na północno-zachodnich polach. Dopóki jego wartownik zastępuje ci drogę, nie uzna cię za kogoś, komu warto zaufać.");
			}
			break;
		case OATH_NAMES:
			if ("report".equals(state)) {
				speaker.say("Masz już znak i imiona. Pokaż mi #'znak oddziału', a porównam go z księgami.");
			} else if (OathTrailProgress.mask(player) == 1) {
				speaker.say("Znak z tarczy już znasz. Obejrzyj jeszcze kamień z imionami na zachód od Wszemira.");
			} else if (OathTrailProgress.mask(player) == 2) {
				speaker.say("Imiona już znasz. Brakuje jeszcze znaku z resztek tarczy, na zachód od Wszemira.");
			} else {
				speaker.say("Potrzebuję znaku z resztek tarczy i imion wyrytych na kamieniu. Oba są na zachód od Wszemira.");
			}
			break;
		case OATH_GRAVE:
			speaker.say("report".equals(state)
					? "Co było na mogile? Opowiedz mi o tym, co kryje #'samotny grób'."
					: "Samotny grób leży na zachodnich polach, w ich północno-wschodniej części. Zobacz, co zostało pod późniejszym napisem.");
			break;
		case OATH_TRUTH:
			speaker.say("report".equals(state)
					? "Masz już #'ostatni rozkaz'. Pokaż go, sprawdzę, co naprawdę polecono Borzywojowi."
					: "Przy samotnym grobie, nieco na południe, zostały kamienie posterunku. Szukaj między nimi tuby na rozkazy.");
			break;
		case OATH_BANNER:
			speaker.say("report".equals(state)
					? "Przynosisz #'chorągiew oddziału'? Pokaż ją, chcę zobaczyć, czy to nasze barwy."
					: "banner".equals(state)
							? "Chorąży został pokonany. Zabierz chorągiew z miejsca, którego pilnował, na południu zachodnich pól."
							: "Chorąży wciąż trzyma wartę na południu zachodnich pól. Pokonaj go, a potem zabierz chorągiew, której bronił.");
			break;
		case OATH_BURIAL:
			speaker.say("remains".equals(state)
					? "Najpierw przygotuj szczątki z samotnego grobu Borzywoja. Jego ludzie spoczywają na północno-zachodnich polach."
					: "burial".equals(state)
							? "1".equals(player.getQuest(step.slot, 1))
									? "Dowódca spoczywa już z oddziałem. Teraz umieść chorągiew przy kamieniu po wschodniej stronie wspólnej mogiły."
									: "Złóż szczątki dowódcy we wspólnej mogile na północno-zachodnich polach. Dopiero potem umieść chorągiew przy kamieniu obok."
							: "release".equals(state)
									? atSentry
											? "Dowódca jest już z naszymi ludźmi. Porozmawiaj ze mną o #'dotrzymanym słowie', żebym mógł zwolnić ich z warty."
											: "Wszemir czeka przy trakcie. Porozmawiaj z nim o #'dotrzymanym słowie'."
									: atSentry
											? "Moi towarzysze odeszli. Wróć do Wagabundusa na południe od Krakowa i opowiedz mu o #'wspólnym pochówku'."
											: "Słowo zostało dotrzymane. Zostaw miejsce w plecaku i porozmawiaj ze mną o #'wspólnym pochówku'. Mam dla ciebie podziękowanie.");
			break;
		default:
			throw new IllegalArgumentException("Not an oath quest");
		}
	}

	@Override
	protected String completedText() {
		switch (step) {
		case OATH_WATCH:
			return "Borzywoj? Dawno nie słyszałem tego imienia. Amileusz w Krakowie zna dawne znaki i uzbrojenie. "
					+ "Zapytaj go o #'znak oddziału'. Może znajdzie coś o tych ludziach.";
		case OATH_NAMES:
			return "Znak się zgadza. To ludzie, którzy osłaniali dawną przeprawę. Przy nazwisku dowódcy zapisano dezercję, "
					+ "ale jego śmierci nie wyjaśniono. Wagabundus zna te trakty. Zapytaj go o #'samotny grób'.";
		case OATH_GRAVE:
			return "A więc starszy napis mówi coś zupełnie innego. Ktoś oskarżył go później. "
					+ "Amileusz powinien o tym usłyszeć. Zapytaj go o #'ostatni rozkaz'.";
		case OATH_TRUTH:
			return "To rozkaz utrzymania przeprawy do odejścia ostatniego wozu. Borzywoj został tam, gdzie miał zostać. "
					+ "Ludzie ocaleli i poszli dalej, a po oddział już nie wrócili. Pokaż to Wszemirowi i zapytaj o #'chorągiew oddziału'.";
		case OATH_BANNER:
			return "Poznaję to płótno. Pod nim staliśmy przy przeprawie. Teraz może wrócić do Borzywoja. "
					+ "Wagabundus zna obyczaje żywych. Poproś go o #'wspólny pochówek'.";
		case OATH_BURIAL:
			return "Dobrze, że wracasz. Od rana nikt nie słyszał nawoływań na trakcie. "
					+ "Dopilnuję, żeby tym razem opowiadano prawdę o Borzywoju. Amileusz oczyścił jego tarczę. "
					+ "Weź ją i 600 monet. Niech służy komuś, kto dotrzymuje słowa.";
		default:
			throw new IllegalArgumentException("Not an oath quest");
		}
	}
}
