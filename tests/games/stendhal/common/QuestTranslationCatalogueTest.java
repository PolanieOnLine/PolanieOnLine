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
package games.stendhal.common;

import static org.junit.Assert.*;

import java.io.File;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.*;

import games.stendhal.common.grammar.Grammar;
import games.stendhal.common.parser.ConversationParser;
import games.stendhal.common.parser.Sentence;

/** Exercises current Polish quest text, not obsolete upstream quest states. */
public class QuestTranslationCatalogueTest {
	@Test public void repeatedCiupagaOffersAndJournalInstructionsTranslate() {
		String source = "Dobrze. Wróć, gdy zechcesz przekuć kolejną ciupagę.";
		assertEquals("All right. Return when you want to reforge another axe.", Translation.getText("en", source));
		assertEquals("De acuerdo. Vuelve cuando quieras reforjar otra hacha.", Translation.getText("es", source));
		String pending = "Już pracujemy nad twoją ciupagą. Przynieś komplet materiałów albo zapytaj o #nagrodę, jeśli już je oddałeś.";
		String en = Translation.getText("en", pending);
		assertEquals("We are already working on your axe. Bring all the materials, or ask about your #reward if you have already delivered them.", en);
		assertEquals("nagrodę", Translation.getOriginalKeyword("en", "reward", en));
	}

	@Test public void translatesCurrentCustomQuestTitlesAndDescriptions() {
		assertEquals("Highlander Collector III", Translation.getText("en", "Góralski Kolekcjoner III"));
		assertEquals("Social Rank: Magnate", Translation.getText("en", "Status Społeczny: Magnat"));
		assertEquals("Janisław offers young warriors rewards for hunting creatures.",
				Translation.getText("en", "Janisław proponuje wszystkim młodym wojom upolowanie stworzeń w zamian za nagrodę."));
	}

	@Test public void bothPlayerGendersReceiveTheSameEnglishJournalMeaning() {
		String suffix = " z Monogenes i on zaproponował mi mapę. Zawsze mogę spytać się jego o mapę i ją dostanę.";
		String expected = "I spoke to Monogenes and he offered me a map. I can always ask him for one.";
		assertEquals(expected, Translation.getText("en", "Rozmawiałem" + suffix));
		assertEquals(expected, Translation.getText("en", "Rozmawiałam" + suffix));
		assertEquals("I met eDragon, the old guardian of the barons' customs.",
				Translation.getText("en", "Spotkałam eDragona, starego strażnika zwyczaju baronów."));
	}

	@Test public void currentRankTrialsPreserveMaterialAmountsAndWaitDurations() {
		assertEquals("The fund must be established in full. It requires 150000 coins together. I will not take part of the sum. Return when you can truly set that amount aside from your own wealth.",
				Translation.getText("en", "Fundusz musi powstać w całości. Potrzeba 150000 monet razem. Nie zabieram części. Wróć, gdy naprawdę możesz odłożyć tę sumę poza własny majątek."));
		assertEquals("It is still cooling. Return in about 12 minutes. Patience is part of authority too.",
				Translation.getText("en", "Jeszcze stygnie. Wróć za około 12 minut. Cierpliwość też jest częścią władzy."));
	}

	@Test public void fixedKeywordMarkupIsRetained() {
		assertEquals("I once had a nice #'leather cuirass', but it was destroyed during the last robbery. If you find a new one, I will reward you.",
				Translation.getText("en", "Kiedyś miałem fajny #'skórzany kirys', ale uległ zniszczeniu podczas ostatniego napadu. Jeśli znajdziesz nowy, dam ci nagrodę."));
		assertEquals("Ah, I see you have an §'olive drink'. Is it for me?",
				Translation.getText("en", "Ach, rozumiem, masz §'napój z oliwką'. Czy to dla mnie?"));
	}

	@Test public void huntingAntiRerollRulesAreTranslated() {
		String source = "Propozycja dla każdej trudności jest zapamiętana na 7 dni. Ukończenie polowania pozwala od razu wylosować nowe. Zabójstwa na arenach nie zaliczają polowania.";
		assertEquals("The offer for each difficulty is saved for 7 days. Completing a hunt lets you draw new offers immediately. Arena kills do not count towards the hunt.", Translation.getText("en", source));
		assertEquals("You have declined the quest. Declining does not draw a new offer. You can choose another difficulty.", Translation.getText("en", "Nie przyjmujesz zadania. Odrzucenie nie losuje nowej propozycji. Możesz wybrać inną trudność."));
		assertEquals("The hunt was abandoned without a reward. Abandoning does not draw a new offer. Choose #easy, #medium, or #hard.", Translation.getText("en", "Polowanie przerwane bez nagrody. Rezygnacja nie losuje nowej propozycji. Wybierz #łatwe, #średnie lub #trudne."));
		assertEquals("Hunting reward rules have changed. Review the new offer and confirm it again.", Translation.getText("en", "Zmieniono zasady nagród za polowania. Sprawdź nową ofertę i potwierdź ją ponownie."));
	}
	@Test public void polishLanguageKeepsQuestTextAndStatesUntouched() {
		assertEquals("Status Społeczny: Magnat", Translation.getText("pl", "Status Społeczny: Magnat"));
		assertEquals("hunting_offer", Translation.getText("en", "hunting_offer"));
		assertEquals("start;12;done", Translation.getText("en", "start;12;done"));
	}

	@Test public void miningUsesCurrentBlackIronRequirementsAndBothGenders() {
		assertEquals("I must mine 12 pieces of black iron ore.",
				Translation.getText("en", "Muszę wydobyć 12 sztuk rudy czarnego żelaza."));
		String source = "To naprawdę czarne żelazo! Dziękuję. Teraz potrzebuję 10 sztuk rudy srebra, 7 polan i kilofa stalowego. Przygotuję z nich mocniejszy kilof, którym będziesz szybciej ";
		String expected = "That really is black iron! Thank you. Now I need 10 pieces of silver ore, 7 logs, and a steel pickaxe. I will use them to make a stronger pickaxe that lets you mine faster.";
		assertEquals(expected, Translation.getText("en", source + "kopał."));
		assertEquals(expected, Translation.getText("en", source + "kopała."));
	}

	@Test public void witchJournalPreservesAmountsAndCompletesBothGenderVariants() {
		assertEquals("I should return in 60 minutes. Keyword: ingredients",
				Translation.getText("en", "Mam wrócić za 60 minut. Hasło: składniki"));
		String expected = "I killed the blue dragon and brought its hide to Benigna as proof that I defeated it alone!";
		assertEquals(expected, Translation.getText("en", "Zabiłem błękitnego smoka i zaniosłem Benignie jego skórę w dowód, że pokonałem go samodzielnie!"));
		assertEquals(expected, Translation.getText("en", "Zabiłam błękitnego smoka i zaniosłam Benignie jego skórę w dowód, że pokonałem go samodzielnie!"));
	}

	@Test public void veterinarianTranslatesRandomDiseaseWithoutChangingTheKeywordValue() {
		assertEquals("The horses have equine influenza. You will also need medicine. Return to Dr. Wojciech and tell him #'equine influenza'.",
				Translation.getText("en", "Konie chorują na grypa końska. Będziesz jeszcze potrzebował lekarstwa. Wróć do Dr. Wojciecha i powiedz mu #'grypa końska'."));
		assertEquals("grypa końska", Translation.getOriginalKeyword("en", "equine influenza"));
		assertEquals("I managed to deliver 12 meals to Groongo.",
				Translation.getText("en", "Udało mi się zanieść 12 posiłków dla Groongo."));
	}

	@Test public void actionAppendedWaitingTimesTranslateAsCompleteSentences() {
		assertEquals("The hammers still beat upon your highland axe. Return in about 2 and a half hours.",
				Translation.getText("en", "Młoty nadal biją nad twoją ciupagą. Wróć za około 2 i pół godziny."));
		assertEquals("I have not finished the knife yet. Please return in less than 2 minutes.",
				Translation.getText("en", "Jeszcze nie skończyłem noża. Proszę wróć za mniej niż 2 minuty."));
		assertEquals("The holy water will be ready in 4 minutes.",
				Translation.getText("en", "Woda święcona będzie gotowa 4 minuty."));
	}

	@Test public void currentGrammarGeneratedSingleAndRepeatedFlowerCountsAreTranslated() {
		for (int amount : new int[] {1, 2, 5, 21}) {
			String expected = "I have brought Princess Tywysoga " + amount + " precious " + (amount == 1 ? "flower." : "flowers.");
			for (String gender : new String[] {"M", "F"}) {
				String source = Grammar.genderVerb(gender, "Zaniosłem") + " już Księżniczce Tywysodze " + Grammar.quantityplnoun(amount, "cenny kwiat") + ".";
				assertEquals(expected, Translation.getText("en", source));
			}
		}
	}

	@Test public void completedMiningAssessmentKeepsTheNumericSkillValue() {
		assertEquals("Your mining experience is fairly good. You have some experience and a basic knowledge of minerals. I would put your mining level at #57!",
				Translation.getText("en", "Twoje doświadczenie w górnictwie jest w miarę dobre, posiadasz trochę już doświadczenia oraz szczątkową wiedzę na temat minerałów kopalnianych. Na moje oko to twój poziom górnictwa wynosi #57!"));
		assertEquals("I am still hard at work. Come back in about 12 minutes.",
				Translation.getText("en", "Wciąż ciężko pracuję. Wróć za około 12 minut."));
	}

	@Test public void barioAndOrcShamanJournalUseActualGenderVerbResults() {
		for (String gender : new String[] {"M", "F"}) {
			String source = Grammar.genderVerb(gender, "Spotkałem") + " zmarźniętego krasnala, który ukrywa się pod ziemią w okolicy Ados. Poprosił mnie, żebym " + Grammar.genderVerb(gender, "przyniósł") + "  mu 10 płaszczy elfickich lazurowych.";
			assertEquals("I met a freezing dwarf hiding underground near Ados. He asked me to bring 10 azure elf cloaks.", Translation.getText("en", source));
			source = Grammar.genderVerb(gender, "Powiedziałem") + " Szamanowi o wykonaniu zadania, a w zamian " + Grammar.genderVerb(gender, "otrzymałem") + " potężną maczugę cierniową.";
			assertEquals("I told the Shaman that the task was complete and received a powerful club of thorns.", Translation.getText("en", source));
		}
	}

	@Test public void fishingListsUseTheExactQuantityAndVerbHelpers() {
		for (int amount : new int[] {1, 2, 5}) {
			String source = "Brakuje wciąż " + Grammar.quantityplnoun(amount, "ryba") + Grammar.isare(amount) + " to: #pstrąg. Czy masz przy sobie którąś z tych ryb?";
			String expected = amount == 1 ? "One fish is still missing: #trout. Do you have it with you?" : amount + " fish are still missing: #trout. Do you have any of them with you?";
			assertEquals(expected, Translation.getText("en", source));
		}
		assertEquals("Let me know when you find it. Goodbye.", Translation.getText("en", "Daj mi znać, gdy znajdziesz " + Grammar.itthem(1) + ". Do widzenia."));
		assertEquals("Let me know when you find them. Goodbye.", Translation.getText("en", "Daj mi znać, gdy znajdziesz " + Grammar.itthem(2) + ". Do widzenia."));
	}

	@Test public void requiredItemAndJoinedRepliesTranslateActualDisplayValues() {
		String item = Grammar.quantityplnoun(2, "jabłko");
		assertEquals("You already have a task to bring 2 apples. Say #done when you have it!",
				Translation.getText("en", "Już dostałeś zadanie by przynieść " + item + ". Powiedz #załatwione jeżeli przyniesiesz!"));
		String list = Grammar.enumerateCollection(java.util.Arrays.asList(item, Grammar.quantityplnoun(3, "polano")));
		assertEquals("I need 2 apples and 3 pieces of wood. Do you have any with you?",
				Translation.getText("en", "Potrzebuję " + list + ". Masz coś ze sobą?"));
		assertEquals("Thank you. If you meet other ghosts, please tell me their names.",
				Translation.getText("en", "Dziękuje. Jeżeli spotkasz inne duchy to proszę powiedz mi ich imiona."));
		assertEquals("You already told me that child is all right. Phew...Now I can rest knowing my children are all right.",
				Translation.getText("en", "Już mi mówiłeś, że z tym dzieckiem jest wszystko dobrze. Uff... teraz mogę odsapnąć wiedząc, że z dziećmi jest wszystko w porządku."));
	}

	@Test public void dragonJournalAndSingleGuessUseActualGrammarOutput() {
		for (String gender : new String[] {"M", "F"}) {
			assertEquals("I undertook to find all the dragons.", Translation.getText("en", Grammar.genderVerb(gender, "Podjąłem") + " się znalezienia wszystkich smoków."));
		}
		assertEquals("Let us see... You have 1 guess left... And if I remember correctly, I asked... How many rats do you think you killed?",
				Translation.getText("en", "Zobaczmy... zostało Tobie " + Grammar.quantityplnounCreature(1, "prób") + "... i jeśli dobrze pamiętam to zapytałam się ciebie... ile " + Grammar.pluralCreature("szczur") + " myślisz, że zabiłeś?"));
	}

	@Test public void builtQuestAndGlyphCompletionCountersKeepTheirActualAmounts() {
		for (int amount : new int[] {1, 2, 5}) {
			String built = "Wnętrze góry zostało wyczyszczone ze zbójników [count] [raz].".replace("[count]", String.valueOf(amount)).replace("[raz]", Grammar.plnoun(amount, "raz"));
			String expected = amount == 1 ? "The mountain interior has been cleared of bandits once." : "The mountain interior has been cleared of bandits " + amount + " times.";
			assertEquals(expected, Translation.getText("en", built));
			String glyph = "Omar zrekonstruował dla mnie " + Grammar.quantityplnoun(amount, "raz") + " fragment dawnej matrycy glifu.";
			expected = amount == 1 ? "Omar reconstructed an ancient glyph matrix fragment for me once." : "Omar reconstructed an ancient glyph matrix fragment for me " + amount + " times.";
			assertEquals(expected, Translation.getText("en", glyph));
		}
	}

	@Test public void separatelyStoredHintsAndRiddlesHaveFullEnglishText() {
		assertEquals("Artificial intelligence is no match for natural stupidity.", Translation.getText("en", "Sztuczna inteligencja nie pasuje do naturalnej głupoty."));
		assertEquals("I am sure Giles in Kirdneh can braid a rope for you.", Translation.getText("en", "Jestem pewien, że Giles w Kirdneh może splatać dla ciebie linę."));
		assertEquals("Antithei was in Kościelisko.", Translation.getText("en", "Antithei przebywał na Kościelisku."));
		assertEquals("I burn like fire. My presence brings little joy, and those who provoke me will feel my wrath. What am I?", Translation.getText("en", "Płonę jak ogień. Moja obecność za bardzo nie cieszy, a ci którzy spróbują to poczują mój gniew. Czym jestem?"));
	}

	@Test public void boatRepairJournalExplainsHowToOrderAndDeliverBoards() {
		String order = "Zamów 20 desek przy stole z piłą w tartaku Sambora w Lesie Gdańskim. Na każdą deskę potrzebujesz jednego polana.";
		String delivery = "Zanieś 20 desek Tomaszowi w Krakowie. Przywitaj się z nim, żeby oddać deski.";
		assertEquals("Order 20 boards at the saw bench in Sambor’s sawmill in Gdańsk Forest. You need one log per board.",
				Translation.getText("en", order));
		assertEquals("Take 20 boards to Tomasz in Kraków. Greet him to hand them over.", Translation.getText("en", delivery));
		assertEquals(order, Translation.getText("pl", order));
		assertEquals(delivery, Translation.getText("pl", delivery));
	}
	@Test public void dynamicQuestionsTranslateTheirEmbeddedTextNotPlayerNames() {
		assertEquals("Welcome back! I believe you have studied and can answer the question. Are you ready for the test?",Translation.getText("en","Wróciłaś! Wierzę, że studiowałaś i możesz odpowiedzieć na pytanie. Jesteś gotowy na test?"));
		assertEquals("You are already married to Zamknij! You cannot marry again.",Translation.getText("en","Jesteś już żonaty z Zamknij! Nie możesz jeszcze raz wziąć ślubu."));
	}
	@Test public void housePricesTaxesAndNumbersArePreserved() {
		String source="Nowy dom w Zakopanym kosztuje 1500000 money. Ponadto trzeba zapłacić podatek 7000 money, co miesiąc. Jeśli masz jakiś dom na oku powiedz jego numer, sprawdzę czy jest wolny. Domy w Zakopanym mają numery od 1 do 9.";
		String english=Translation.getText("en",source);
		assertTrue(english.contains("1500000 coins"));assertTrue(english.contains("7000 coins"));assertTrue(english.contains("1 to 9"));
	}
	@Test public void currentGoldenHornRecipeIsNotAnOldUpstreamRecipe() {
		String source="Przynieś mi wszystkie pióra naraz\n#'100 piórek gołębich'\n#'20 piór anioła'\n#'10 piór archanioła'\n#'8 piór mrocznego anioła'\n#'20 piór upadłego anioła'\n#'7 piór archanioła ciemności'\n#'2 pióra serafina'";
		String english=Translation.getText("en",source);
		assertTrue(english.contains("#'100 pigeon feathers'"));assertTrue(english.contains("#'8 dark angel feathers'"));assertTrue(english.contains("#'2 seraph feathers'"));
		assertFalse(english.contains("piór"));
	}
	@Test public void substitutedItemNameIsTranslatedAfterTheQuestReplacesIt() {
		String source="Genialnie! Powoli wezmę się do pracy i twoja #'złota ciupaga' będzie gotowa za około 6 godzin. Wróć gdy skończę!";
		assertEquals("Brilliant! I will start working slowly, and your #'golden highland axe' will be ready in about 6 hours. Return when I finish!",Translation.getText("en",source));
	}
	@Test public void skillTestOrdinalsAndCooldownsRemainReadable() {
		assertEquals("That was your third and final move. Let me check your work.",Translation.getText("en","To był twój trzeci i ostatni ruch. Pozwól mi sprawdzić twoją pracę."));
		assertEquals("I am still working on your ring. Come back in 5 minutes.",Translation.getText("en","Wciąż pracuje nad twoim pierścieniem. Wróć za 5 minut."));
	}

	private Object riddles() throws Exception {
		Class<?> type = Class.forName("games.stendhal.server.maps.quests.SolveRiddles$Riddles");
		Constructor<?> constructor = type.getDeclaredConstructor();
		constructor.setAccessible(true);
		return constructor.newInstance();
	}
	private boolean matches(Object riddles, String question, String answer) throws Exception {
		Method method = riddles.getClass().getDeclaredMethod("matches", String.class, Sentence.class);
		method.setAccessible(true);
		return (Boolean) method.invoke(riddles, question, ConversationParser.parse(answer));
	}

	@Test public void reaperAcceptsEnglishAnswersWithoutRemovingPolishAnswers() throws Exception {
		Object riddles = riddles();
		String[][] cases = {
			{"Jaki rodzaj zwierząt jest różowy i wyrabia się z niego świeże kotlety i boczek?", "świnia", "pig"},
			{"Od razu rozpozna, czy śmierdzi, czy pachnie.", "nos", "nose"},
			{"O szyby dzwoni, gdy chmura łzy roni.", "deszcz", "rain"},
			{"Aby odpowiedzieć na tą zagadkę powtórz: trzy ślepe myszki, trzy ślepe myszki", "trzy ślepe myszki, trzy ślepe myszki", "three blind mice, three blind mice"}
		};
		for (String[] row : cases) {
			assertTrue("Polish: " + row[1], matches(riddles, row[0], row[1]));
			assertTrue("English: " + row[2], matches(riddles, row[0], row[2]));
			assertFalse(matches(riddles, row[0], "completely wrong answer"));
		}
	}

	@Test public void numericAnswersAndUnknownLegacyRiddlesKeepExistingRules() throws Exception {
		Object riddles = riddles();
		assertTrue(matches(riddles, "Ile to jest 2+2*2?", "6"));
		assertFalse(matches(riddles, "Ile to jest 2+2*2?", "8"));
		assertTrue(matches(riddles, "removed legacy question", "anything"));
	}

	@Test public void actualXmlQuestionsTranslateWhileAnswerLettersStayCanonical() throws Exception {
		Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File("data/conf/woodcutter_test.xml"));
		NodeList entries = doc.getElementsByTagName("entry");
		assertEquals(10, entries.getLength());
		for (int i = 0; i < entries.getLength(); i++) {
			Element entry = (Element) entries.item(i);
			String question = entry.getAttribute("key");
			String english = Translation.getText("en", question);
			assertFalse("Missing question: " + question, question.equals(english));
			assertTrue(english, english.contains("a)") && english.contains("b)") && english.contains("c)"));
			assertTrue(english, english.endsWith("Choose the correct answer"));
			assertEquals(question, Translation.getText("pl", question));
			assertTrue(Arrays.asList("a", "b", "c").contains(entry.getTextContent()));
		}
	}

	@Test public void canonicalRiddleKeysAndAnswersAreNotReplacedByEnglish() throws Exception {
		Object riddles = riddles();
		Field mapField = riddles.getClass().getDeclaredField("riddleMap");
		mapField.setAccessible(true);
		Map<?, ?> map = (Map<?, ?>) mapField.get(riddles);
		String key = "O szyby dzwoni, gdy chmura łzy roni.";
		assertEquals(Collections.singletonList("deszcz"), map.get(key));
		assertEquals("It taps on the window when clouds shed tears. What is it?", Translation.getText("en", key));
	}

	@Test public void everyXmlRiddleHasAnEnglishQuestionAndAcceptsItsDisplayedAnswer() throws Exception {
		Object riddles = riddles();
		Field mapField = riddles.getClass().getDeclaredField("riddleMap");
		mapField.setAccessible(true);
		@SuppressWarnings("unchecked")
		Map<String, Collection<String>> map = (Map<String, Collection<String>>) mapField.get(riddles);
		for (Map.Entry<String, Collection<String>> entry : map.entrySet()) {
			String question = entry.getKey();
			assertFalse("Missing riddle: " + question, question.equals(Translation.getText("en", question)));
			for (String answer : entry.getValue()) {
				assertTrue(answer, matches(riddles, question, answer));
				assertTrue(answer, matches(riddles, question, Translation.getText("en", answer)));
			}
		}
	}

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
