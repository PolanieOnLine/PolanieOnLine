package games.stendhal.common;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

import org.junit.Test;

import games.stendhal.common.grammar.Grammar;

public class QuestContentTranslationTest {
	@Test public void questTitlesAndMapCaptionsAreEnglish() {
		check("Zbierz Informacje o Wrogu", "Collect Enemy Information");
		check("Prezent Wielkanocny", "Easter Gift");
		check("Przygotowania do Mine Town", "Preparations for Mine Town");
		check("Zagubione latarenki", "Lost Lanterns");
		check("Mapa miasta Zakopane", "Map of Zakopane");
		check("Rysunek Carmen", "Carmen's Drawing");
		check("Rysunek Ilisy", "Ilisa's Drawing");
	}

	@Test public void medicineConstantsAndAsciiRepliesTranslate() {
		check("Masz przy sobie te #zioła do #lekarstwa?", "Do you have the #herbs for the #medicine with you?");
		check("Mam butelkę i wkrótce zaniosę ją Tadowi.", "I have a flask and will take it to Tad soon.");
		check("Tad podziękował mi.", "Tad thanked me.");
		check("Pomożesz mi?", "Will you help me?");
		check("Fleur pracuje na targu w Kirdneh.", "Fleur works at the market in Kirdneh.");
		check("Zapytaj barmanki w Semos.", "Ask the barmaid in Semos.");
		check("Grrr. Pizza zimna. Ruszasz sie jak owca.", "Grrr. The pizza is cold. You move like a sheep.");
		check("Rabujcie co cennego!", "Loot anything valuable!");
	}

	@Test public void runtimeJournalGenderFragmentsProduceEnglishForBothGenders() {
		for (String gender : new String[] {"M", "F"}) {
			check(Grammar.genderVerb(gender, "Dostarczyłem")
				+ " ostatni przedmiot do burmistrza i odebrałem moją nagrodę w ciągu 24 godzin.",
				"I delivered the last item to the mayor and received my reward within the last 24 hours.");
			check("Smoki " + Grammar.genderVerb(gender, "znalazłem") + " i "
				+ Grammar.genderVerb(gender, "dostałem") + " nagrodę.",
				"I found the dragons and received a reward.");
			check(Grammar.genderVerb(gender, "Poszedłem") + " do banku w Nalwor i "
				+ Grammar.genderVerb(gender, "spotkałem") + " Grafindle.",
				"I went to the bank in Nalwor and met Grafindle.");
			// This source intentionally contains a fixed first verb and a gendered second verb.
			check("Pozbyłem się kilku zbójników napadających Zakopane i "
				+ Grammar.genderVerb(gender, "otrzymałem") + " nagrodę od Gazdy Wojtka!",
				"I got rid of some of the bandits raiding Zakopane and received a reward from Gazda Wojtek!");
		}
	}

	@Test public void rewardHooksAndNpcNamesRemainReadable() {
		check("Oddam ci za nie srebrną skrzynię. Niech i tobie coś dobrego przypadnie na święto.",
			"I will give you a silver chest for them. May the festival bring you something good too.");
		check("Masz 3 kanapki, 3 butelki soku z chmielu i 3 szklanki napoju z winogron?",
			"Do you have 3 sandwiches, 3 bottles of beer, and 3 glasses of grape drink?");
		check("Mam kilka zabawek dla Anna, Jens i George do zabawy.",
			"I have some toys for Anna, Jens, and George to play with.");
		check("Przykro mi, ale nie jestem ekspertem w potrawach i napojach. Zapytaj #Stefana.",
			"I am sorry, but I am no expert on food and drink. Ask #Stefan.");
		check("[name], Udało ci się mnie wyleczyć!", "[name], you managed to cure me!");
		check("Zamknij {0}, Udało ci się mnie wyleczyć!", "Zamknij {0}, you managed to cure me!");
		check("Gaździna Jadźka", "Gaździna Jadźka");
		check("Gazda Wojtek", "Gazda Wojtek");
	}

	private static void check(String source, String english) {
		assertEquals(source, english, Translation.getText("en", source));
		assertEquals(source, Translation.getText("pl", source));
	}

	private static final String[][] CASES = {
		{"en-quests.txt", "Wyjdziesz z tego budynku", "(right on the map)|(right on the map)|BANK", "(prawo na mapie)|(prawo na mapie)|BANK"},
		{"en-quests-dialogue-4.txt", "Mama powiedziała, że", "playthings|toys", "zabawki|toys"},
		{"en-quests-rescue.txt", "Poczekaj, hm...", "hostess|Maryśki", "gaździny|Maryśki"},
		{"en-quests-soldiers.txt", "Mapa #skarbów", "treasure|kingdom of the dwarves", "skarbów|królestwa krasnali"},
		{"en-quests-crystals.txt", "Dziękuję. Chciałbym zdobyć pięć", "emotion crystals", "kryształów emocji"},
		{"en-quests-antivenom.txt", "To nie pytanie typu", "yes|no", "tak|nie"},
		{"en-quests-mz.txt", "Dzięki, potrzebuję, abyś przyniósł mi 20", "traps|rodents", "pułapek|gryzonie"},
		{"en-quests-mz.txt", "Nie ukończyłeś testu praktycznego.", "start|wizards", "rozpocząć|czarodziejach"},
		{"en-npcs-ados.txt", "Możesz wejść na #prom", "ferry|status|board", "prom|status|wejdź"},
		{"en-npcs-ados.txt", "Mam nadzieje, że spodoba", "Deathmatch", "Deathmatch"},
		{"en-npcs-ados.txt", "Mój ojciec był bardzo", "human|Nalwor|mother", "człowiekiem|Nalwor|matkę"},
		{"en-npcs-ados.txt", "Moja matka jest #elfem", "elf|Nalwor|father|years", "elfem|Nalwor|ojcu|lat"},
		{"en-npcs-semos.txt", "Witaj. Jestem tutejszym kowalem.", "quest|golden highland axe", "zadanie|złotą ciupagę"},
		{"en-npcs-semos.txt", "Odlewam żelazo oraz", "golden highland axe", "złotą ciupagę"},
		{"en-npcs-semos.txt", "Podejmę się #zadania wykonania", "quest|highland axe|logs|gold bars|coins", "zadania|ciupagę|polana|sztabki złota|money"},
		{"en-npcs-regions.txt", "Na razie nic nie potrzebuję, ale okazjonalnie", "play|games", "grać|gry"},
		{"en-npcs-regions.txt", "Nie wiem jak tobie pomóc. Od paru dni", "play|games", "grać|gry"},
		{"en-npcs-regions.txt", "Mogę odlać żelazo, jeżeli", "iron ore|log|cast|quest|golden highland axe|highland axe|gold bars|logs|money|quest for true knight|golden highland axe", "rudę żelaza|polano|odlej|zadania|złotą ciupagę|ciupagę|sztabki złota|polana|money|misyjkę dla prawdziwego rycerza|złotą ciupagę"}
	};
	@Test public void markedTopicsKeepTheirCountOrderAndMeaning() throws Exception {
		for (String[] fixture : CASES) {
			String source = null;
			for (String line : Files.readAllLines(Paths.get("data/languages", fixture[0]), StandardCharsets.UTF_8)) {
				if (line.startsWith(fixture[1])) { source = line.substring(0, line.indexOf('=')); break; }
			}
			assertNotNull(fixture[1], source);
			String rendered = Translation.getText("en", source);
			List<String> captions = links(rendered);
			assertEquals(fixture[1], Arrays.asList(fixture[2].split("\\|")), captions);
			String[] commands = fixture[3].split("\\|");
			for (int i = 0; i < captions.size(); i++) {
				assertEquals(fixture[1] + ": " + captions.get(i), commands[i],
						Translation.getOriginalKeyword("en", captions.get(i), rendered));
			}
			assertEquals(source, Translation.getText("pl", source));
		}
	}
	private static List<String> links(String text) {
		List<String> result = new ArrayList<>();
		Matcher matcher = Pattern.compile("(?<!#)#(?!#)(?:'([^']+)'|([^\\s,.;:!?]+))").matcher(text);
		int end = -1; boolean quoted = true;
		while (matcher.find()) {
			String label = matcher.group(1) == null ? matcher.group(2) : matcher.group(1);
			if (!quoted && matcher.group(1) == null && text.substring(end, matcher.start()).equals(" "))
				result.set(result.size() - 1, result.get(result.size() - 1) + " " + label);
			else result.add(label);
			quoted = matcher.group(1) != null; end = matcher.end();
		}
		return result;
	}

	@Test public void collectionJournalsTranslateActualGenderAndQuantityForms() {
		String amount = Grammar.quantityplnoun(3, "szynka");
		assertEquals("3 szynki", amount);
		for (String gender : new String[] {"M", "F"}) {
			String found = Grammar.genderVerb(gender, "Znalazłem");
			check(found + " " + amount + " do pomocy Ados i muszę je dostarczyć.",
				"I found 3 pieces of ham to help Ados and must deliver it.");
			check(found + " " + amount + " do pomocy Zakopanemu i muszę je dostarczyć.",
				"I found 3 pieces of ham to help Zakopane and must deliver it.");
			String asked = Grammar.genderVerb(gender, "Zostałem") + " " + Grammar.genderVerb(gender, "poproszony");
			check(asked + ", aby przynieść " + amount + " do muzeum w Kirdneh.",
				"I was asked to bring 3 pieces of ham to the museum in Kirdneh.");
			check(asked + ", aby przynieść " + amount + " do ratusza w Wieliczce.",
				"I was asked to bring 3 pieces of ham to the town hall in Wieliczka.");
			check(asked + ", aby przynieść " + amount + " dla zwierząt.",
				"I was asked to bring 3 pieces of ham for the animals.");
		}
	}

	@Test public void bestiaryQuestionsTranslateTheAssembledCreatureName() {
		check("Jaki jego poziom wynosi szczur?", "What is the level of rat?");
		check("Ile zdrowia posiada szczur?", "How much health does rat have?");
		check("Ile obrony posiada szczur?", "How much defense does rat have?");
		check("Jaki poziom ataku posiada szczur?", "What is the attack level of rat?");
	}

	@Test public void islandJournalUsesActualCombatSuffixAndGrammar() {
		String[] prefixes = {"Opuściłem wyspę.", "Aktualnie przebywam na wyspie"};
		String[] english = {"I left the island", "I am currently on the island"};
		for (int p = 0; p < prefixes.length; p++) {
			for (int count : new int[] {1, 3, 12}) {
				String source = prefixes[p] + " i tam " + Grammar.isare(count) + " "
					+ Grammar.quantityplnoun(count, "potwór") + " pozostały do \u200b\u200bpokonania.";
				check(source, english[p] + " with " + (count == 1 ? "one monster" : count + " monsters") + " still to defeat.");
			}
		}
		check(prefixes[0] + " i pokonałem wszystkich wrogów, których tam spotkałem.",
			"I left the island after defeating all the enemies I encountered there.");
		check(prefixes[1] + " i pokonałem wszystkich wrogów, których tam spotkałem.",
			"I am currently on the island and have defeated all the enemies I encountered there.");
	}

	@Test public void completionJournalsIncludeNestedGenderVerbExpansion() {
		for (String gender : new String[] {"M", "F"}) {
			check(Grammar.genderVerb(gender, "Zabiłem") + " wszystkich żołnierzy blordroughs i za wsparcie "
				+ Grammar.genderVerb(gender, "otrzymałem") + " nagrodę od Mrotho",
				"I killed all the blordrough soldiers and received a reward from Mrotho for my help.");
			check(Grammar.genderVerb(gender, "Wziąłem") + " wcześniej wodę do Xhiphin Zohos i "
				+ Grammar.genderVerb(gender, Grammar.genderVerb(gender, "otrzymałem")) + " od niego trochę mikstur.",
				"I took water to Xhiphin Zohos earlier and received some potions from him.");
		}
	}

	@Test public void bankCountdownPreservesPlayerNameAndUsesOneComma() {
		String name = "Zamknij {0}";
		for (int minutes : new int[] {1, 3, 12}) {
			check(name + ", " + Grammar.plnoun(minutes, "zostało") + " Tobie 2 godziny.",
				name + ", you have 2 hours left.");
		}
	}

	@Test public void fishingLicenseAndRebelGuardsDialogueIsEnglish() {
		String[][] dialogue = {
			{"Wykonałeś dobrą robotę! Teraz jesteś prawdziwym rybakiem i będziesz lepszym, gdy złowisz rybę!", "You did a good job! Now you are a real fisherman, and you will get better as you catch fish!"},
			{"Masz już kartę wędkarską i nie mam dla ciebie zadania.", "You already have a fishing license, and I have no task for you."},
			{"Straż wraz co niektórymi rycerzami się zbuntowali i przejeli zamek. Przydałaby się nam każda pomoc, dasz radę pozbyć się zbuntowanych rycerzy?", "The guards and some of the knights have rebelled and seized the castle. We could use all the help we can get. Can you get rid of the rebel knights?"},
			{"Już się Ciebie pytałem o pozbyciu się zbuntowanej straży i rycerzy!", "I have already asked you to get rid of the rebel guards and knights!"},
			{"Jesteś godzien czci rycerskiej! Pamiętaj, że dalsza droga nie będzie łatwa, na każdym kroku musisz udowadniać swe męstwo i odwagę! Przyjmij nieco złotych dukatów na pokrycie napraw swojego wyposażenia.", "You are worthy of a knight's honor! Remember, the road ahead will not be easy; you must prove your valor and courage at every step! Accept some gold ducats to cover repairs to your equipment."}
		};
		checkDialogue(dialogue);
	}

	@Test public void marriageAndHoneymoonRequirementsAreEnglish() {
		checkDialogue(new String[][] {
			{"Mój słuch nie jest zbyt dobry. Proszę podejdźcie oboje bliżej i powiedzcie mi z kim chcecie się zaręczyć.", "My hearing is not very good. Please both come closer and tell me whom you wish to get engaged to."},
			{"Jak słodko! Proszę zobaczcie nasz katalog i powiedzcie mi numer pokoju, który chcecie.", "How sweet! Please look at our catalogue and tell me the number of the room you would like."},
			{"Każdy z was potrzebuje jednego miejsca w plecaku, aby wziąć zwój. Proszę zróbcie miejsce i zapytajcie mnie ponownie. Dziękuję.", "Each of you needs one free space in your backpack for a scroll. Please make room and ask me again. Thank you."}
		});
	}

	@Test public void questImageTitlesAndChallengeNameMarkerRemainUsable() {
		checkDialogue(new String[][] {
			{"Rysunek Jadźki", "Jadźka's Drawing"},
			{"Jadźka rysuje", "Jadźka Draws"},
			{"Gaździna Jadźka", "Gaździna Jadźka"},
			{"Nie możesz oznaczyć dopóki nie masz łuku i specjalnej amunicji", "You cannot tag anyone until you have a bow and special ammunition"},
			{"Przepraszam cię [name], ale moja intuicja co do skarbów jest niezawodna i podpowiada mi iż nie udało ci się jeszcze dokończyć wyzwania...", "I am sorry, [name], but my instinct for treasure is infallible, and it tells me that you have not completed the challenge yet..."}
		});
	}

	@Test public void challengePreservesPlayerNamesAndHouseBrochureKeepsItsExactUrl() {
		assertEquals("I am sorry, Zamknij {0}, but my instinct for treasure is infallible, and it tells me that you have not completed the challenge yet...",
			Translation.getText("en", "Przepraszam cię Zamknij {0}, ale moja intuicja co do skarbów jest niezawodna i podpowiada mi iż nie udało ci się jeszcze dokończyć wyzwania..."));
		assertEquals("You should ask about the #price before buying and check our brochure at #'https://polanieonline.eu/forum/wiedza?type=guide&q=domek'.",
			Translation.getText("en", "Powinieneś się dowiedzieć o #cenę przed kupnem i sprawdzić naszą broszurę #'https://polanieonline.eu/forum/wiedza?type=guide&q=domek'."));
	}

	private void checkDialogue(String[][] dialogue) {
		for (String[] row : dialogue) {
			assertEquals(row[0], row[1], Translation.getText("en", row[0]));
			assertEquals(row[0], Translation.getText("pl", row[0]));
		}
	}

	@Test public void orbInstructionsAndNewJournalVariantsTranslate() {
		checkDialogue(new String[][] {
			{"Naciśnij prawy przycisk i wybierz Użyj. Dostałeś jakąś wiadomość?", "Right-click and select Use. Did you receive a message?"},
			{"Naciśnij prawy przycisk na kuli i wybierz Użyj.", "Right-click the orb and select Use."},
			{"Znam wszystkie nazwy ryb i jestem teraz lepszym wędkarzem!", "I know all the fish names and am a better fisherman now!"},
			{"Tomi poprosił mnie o \"miecz lodowy\" i wziął ten, który mu przyniosłem!", "Tomi asked me for an \"ice sword\" and took the one I brought him!"},
			{"Pozbyłem się kilku zbójników napadających Zakopane i postaram się pozbyć ich więcej.", "I got rid of some of the bandits raiding Zakopane and will try to get rid of more."},
			{"Rycerz z pod zamku potrzebuje jeszcze raz pomocy i nagrodzi mnie, czy mam mu pomóc?", "The knight outside the castle needs help again and will reward me. Should I help him?"}
		});
	}

	@Test public void remainingStaticQuestResponsesTranslateWithoutChangingLinks() {
		checkDialogue(new String[][] {
			{"Sprawdziłem moje zapiski i na razie nie jesteś nic winny. Właściciele domów są informowani przez postman, gdy przyjdzie czas zapłaty.", "I checked my records, and you owe nothing for now. Homeowners are notified by the postman when payment is due."},
			{"Pomocy! Duergars najechały na więzienie i zamknęły mnie tutaj! Powinienem być Strażnikiem! To chaos.", "Help! Duergars invaded the prison and locked me in here! I am supposed to be a guard! This is chaos."},
			{"Wspaniale! Odkąd zajęli zamek nie mamy dostępu do odpowiedniego wyposażenia i arsenału. Kręcą się za murami tego zamku buntownicy...", "Wonderful! Since they seized the castle, we have had no access to proper equipment or the arsenal. Rebels are lurking behind those castle walls..."},
			{"Ślub możesz wziąć tutaj w tym kościele. Jeżeli chcesz się #zaręczyć to przyprowadź tutaj swojego partnera i powiedz mi #zaręcz #imię.", "You can get married here in this church. If you want to get #engaged, bring your partner here and tell me #engage #name."}
		});
	}

	@Test public void honeymoonPreservesPartnerNameAndDivorceTranslatesNestedFees() {
		assertEquals("Could you ask Zamknij {0} to come to reception and look through our catalogue? Then tell me which room you have chosen.",
			Translation.getText("en", "Czy mógłbyś poprosić Zamknij {0}, aby podeszła do recepcji i zapoznała się z naszym katalogiem. Później powiedz, który pokój wybraliście."));
		String prefix = "Istnieje możliwość zapłacenia za rozwód zamiast utraty doświadczenia. Będzie cię to kosztować 6200 money. ";
		String suffix = " Czy chcesz wziąć rozwód i zapłacić dodatkową opłatę, która uratuje Ciebie od utraty doświadczenia?";
		String englishPrefix = "You can pay for a divorce instead of losing experience. It will cost you 6200 coins. ";
		String englishSuffix = " Would you like to get divorced and pay the extra fee to avoid losing experience?";
		assertEquals(englishPrefix + "Zamknij {0} has 8000 coins to pay the fee." + englishSuffix,
			Translation.getText("en", prefix + "Zamknij {0} posiada 8000 money na opłatę." + suffix));
		assertEquals(englishPrefix + "Zamknij {0} does not have 8000 coins to pay the fee and will lose 3% experience instead." + englishSuffix,
			Translation.getText("en", prefix + "Zamknij {0} nie posiada 8000 money na opłatę i straci zamiast tego 3% doświadczenia." + suffix));
		assertEquals(englishPrefix + englishSuffix, Translation.getText("en", prefix + suffix));
	}

	@Test public void guardCooldownTranslatesTheActualDurationAndMarriageLinksRemainCanonical() {
		assertEquals("On behalf of the king, thank you for your help. The rebel guards and knights may return. Come back in 2 hours.",
			Translation.getText("en", "W imieniu króla dziękuję za pomoc. Zbuntowana straż i rycerze mogą powrócić. Wróć za "
				+ games.stendhal.server.util.TimeUtil.approxTimeUntil(7200) + "."));
		String ceremony = Translation.getText("en",
			"Ślub możesz wziąć tutaj w tym kościele. Jeżeli chcesz się #zaręczyć to przyprowadź tutaj swojego partnera i powiedz mi #zaręcz #imię.");
		assertEquals("zaręcz imię", Translation.getOriginalKeyword("en", "engage name", ceremony));
		String ring = Translation.getText("en",
			"Jeżeli masz partnera to możesz z nim wziąć #ślub. Gdy będziecie małżeństwem to będziecie mogli używać wedding ring, aby być razem. Moc pierścienia bierze się z więzi pomiędzy parą i działa najlepiej, gdy para jest #razem.");
		assertEquals("razem", Translation.getOriginalKeyword("en", "together", ring));
	}
}
