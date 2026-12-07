/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.common;

import static org.junit.Assert.*;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/** Display translations preserve working links and complete joined messages. */
public class MithrilRingTranslationTest {

	@Test public void dedicatedTypedPhrasesReturnToAcceptedPolishTriggers() {
		String[][] phrases = {
			{"księga mithrilu", "mithril book"},
			{"odtworzę księgę", "I will restore the book"},
			{"karty mithrilu", "mithril cards"},
			{"odlew z kamieniem", "casting with a stone"},
			{"odlew z rowkami", "grooved casting"},
			{"gładki odlew", "smooth casting"},
			{"odsłoń kartę", "reveal the card"},
			{"zamknięty krąg", "closed circle"},
			{"znak z kamieniem", "mark with a stone"},
			{"otwarty krąg", "open circle"},
			{"złożenie schematu", "assemble the blueprint"},
			{"składniki mithrilu", "mithril materials"},
			{"próba kowalska", "mithril smithing trial"},
			{"rozgrzej obrączkę", "heat the band"},
			{"uformuj obrączkę", "shape the band"},
			{"zahartuj obrączkę", "temper the band"},
			{"odciśnij znak", "stamp the mark"},
			{"wykuj z mithrilu", "forge in mithril"},
			{"odbierz mithril", "collect mithril"}
		};
		for (String[] phrase : phrases) {
			assertEquals(phrase[1], Translation.getText("en", phrase[0]));
			assertEquals(phrase[0], Translation.getOriginalKeyword("en", phrase[1]));
		}
		assertEquals("mithril smithing trial", Translation.getText("en", "próbę kowalską"));
		assertEquals("mithril book", Translation.getText("en", "księgę mithrilu"));
	}

	@Test public void everyJoinedCardOutcomeTranslatesAndKeepsItsOwnLinkTargets() {
		String[] outcomes = {
			"Masz już tę kartę przy sobie. Gdyby zginęła, odtworzę ją bez powtarzania próby.",
			"Karta czeka na ciebie. Zwolnij miejsce w plecaku i ponownie zapytaj o #'karty mithrilu'.",
			"Otrzymujesz kartę krasnoludzkiej księgi. Jest przypisana do twojej postaci."
		};
		for (String outcome : outcomes) {
			translated(outcome + " Odrys jest na odwrocie karty. Ten sam znak znajdziesz na drzwiach dawnego warsztatu "
					+ "na drugim poziomie krasnoludzkiej kopalni pod Orril, obok schodów do kuźni Hogarta.");
			translated("Pocierasz kartę węglem i zbierasz do butelki odrobinę sadzy. Płomień przy palenisku zmienia kolor na błękitny. "
					+ "Wyblakłe litery stają się czytelne. Nie trzeba się spieszyć. " + outcome
					+ " Pieczęć mistrza to otwarty krąg z trzema promieniami. Zachowaj tę wskazówkę dla Wincentego.");
			translated(outcome + " Dociskasz miękki wosk do pieczęci w skrzyni. Odcisk zachowujesz na odwrocie karty. "
					+ "Zanieś go Wincentemu w Wieliczce. Do rozpoznania stempla przyda się też wskazówka Czarnoksiężnika.");
			translated("Wincenty tłoczy na czystej karcie znak dawnego mistrza. " + outcome
					+ " Masz już cztery karty. Wróć do Amileusza i poproś o #'złożenie schematu'.");
		}
	}

	@Test public void journalCardStatusAndWorkshopInstructionsTranslate() {
		for (String label : new String[] {"Karta kształtu", "Karta stopu", "Karta hartowania", "Karta znaku mistrza"}) {
			translated(label + ": zdobyta.");
			translated(label + ": do odnalezienia.");
			translated(label + ": zdobyta, czeka na odbiór lub odtworzenie.");
		}
		assertEquals("Mithril Signet", Translation.getText("en", "Sygnet z mithrilu"));
		assertEquals("Old Dwarven Workshop", Translation.getText("en", "Stary warsztat krasnoludów"));
		assertEquals("bellows valve", Translation.getText("en", "zawór miecha"));
		assertEquals("Cut off air", Translation.getText("en", "Odetnij powietrze"));
		translated("Twój epicki pierścień jest gotowy i czeka u Wincentego. Zwolnij miejsce w plecaku i powiedz #'odbierz mithril'. Materiały i opłata są już rozliczone.");
		translated("Poproś Wincentego o #'próbę kowalską'. Nie zaczynaj pracy bez jego wskazówek.");
		translated("Oczywiście, że możesz mi pomóc. Powiedz mi tylko #'zadanie'. Mam też krasnoludzką #'księgę mithrilu', którą można odtworzyć od 150. poziomu.");
	}

	@Test public void eachWrongPracticeStepIncludesItsSpecificHintAndWorkingRestartLink() {
		String[][] hints = {
			{"Pracę trzeba zacząć od rozgrzania obrączki.", "Start by heating the band."},
			{"Po rozgrzaniu obrączkę trzeba uformować.", "After heating the band, shape it."},
			{"Po uformowaniu obrączkę trzeba zahartować.", "After shaping the band, temper it."},
			{"Po hartowaniu trzeba odcisnąć znak mistrza.", "After tempering, stamp the master's mark."}
		};
		for (String[] hint : hints) {
			assertEquals(hint[1], Translation.getText("en", hint[0]));
			String source = "Ten krok jest wykonany w złej kolejności. " + hint[0]
					+ " Wincenty daje ci nową próbną obrączkę. Nie tracisz żadnych materiałów. Zacznij od #'rozgrzej obrączkę'.";
			assertEquals("That step is out of order. " + hint[1]
					+ " Wincenty gives you a new practice band. You lose no materials. Start with #'heat the band'.",
					Translation.getText("en", source));
			translated(source);
		}
	}

	@Test public void assembledBlueprintMessagePreservesTheCostAndWorkingTrialLink() {
		String source = "Amileusz składa cztery karty i osadza je w oprawie księgi. Otrzymujesz pełny schemat. "
				+ "Zanieś schemat Wincentemu w kuźni w Wieliczce. Na właściwy pierścień potrzebuje jednej sztabki mithrilu, pięciu sztuk węgla drzewnego "
				+ "i 100000 monet za robotę. Zapytaj o #'próbę kowalską'. Złoty pierścień może posłużyć jako wzór rozmiaru, "
				+ "ale nie jest wymagany ani zużywany. Zamiast niego Wincenty użyje swojego trzpienia.";
		translated(source);
		assertTrue(Translation.getText("en", source).contains("100000 coins"));
	}

	@Test public void everyCatalogueEntryLoadsAndPreservesContextualLinkTargets() throws Exception {
		InputStream stream = Translation.class.getClassLoader().getResourceAsStream("data/languages/en-quests-mithril-ring.txt");
		assertNotNull(stream);
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"))) {
			String line;
			while ((line = reader.readLine()) != null) {
				if (line.isEmpty() || line.startsWith("#")) continue;
				int separator = line.indexOf('=');
				assertTrue(separator > 0);
				String source = line.substring(0, separator);
				assertEquals(line.substring(separator + 1), Translation.getText("en", source));
				translated(source);
			}
		}
	}

	private static void translated(String source) {
		String english = Translation.getText("en", source);
		assertNotEquals(source, english);
		assertFalse("Untranslated Polish in: " + english, Pattern.compile("[ąćęłńóśźżĄĆĘŁŃÓŚŹŻ]").matcher(
				english.replace("Mieczysław", "").replace("Czarnoksiężnik", "").replace("Gdańsk", "").replace("Kraków", "")).find());
		Matcher original = Pattern.compile("#'([^']+)'").matcher(source);
		Matcher rendered = Pattern.compile("#'([^']+)'").matcher(english);
		while (original.find()) {
			assertTrue("Missing translated link in: " + english, rendered.find());
			assertEquals(original.group(1), Translation.getOriginalKeyword("en", rendered.group(1), english));
		}
		assertFalse("Extra translated link in: " + english, rendered.find());
	}
}
