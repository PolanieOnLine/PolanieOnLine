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
package games.stendhal.common.grammar;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import org.junit.Test;

import games.stendhal.common.Translation;
import games.stendhal.common.parser.ConversationParser;

public class PolishItemGrammarTest {
	@Test public void mountainStoryOpponentsHaveReadableKillQuantities() {
		assertEquals("wspólnik Radana", Grammar.quantityplnounCreature(1,"wspólnik Radana"));
		assertEquals("2 wspólników Radana", Grammar.quantityplnounCreature(2,"wspólnik Radana"));
		assertEquals("5 wysłanników duergarów", Grammar.quantityplnounCreature(5,"wysłannik duergarów"));
		assertEquals("12 dowódców duergarów", Grammar.quantityplnounCreature(12,"dowódca duergarów"));
		assertEquals("2 strażników warowni", Grammar.quantityplnounCreature(2,"strażnik warowni"));
	}
	@Test public void coalRequestsUsePiecesInsteadOfAnInventedPlural() {
		assertEquals("kawałek węgla", Grammar.quantityplnoun(1, "węgiel"));
		assertEquals("2 kawałki węgla", Grammar.quantityplnoun(2, "węgiel"));
		assertEquals("50 kawałków węgla", Grammar.quantityplnoun(50, "węgiel"));
		assertEquals("12 kawałków węgla drzewnego", Grammar.quantityplnoun(12, "węgiel drzewny"));
		assertEquals("22 kawałki węgla drzewnego", Grammar.quantityplnoun(22, "węgiel drzewny"));
	}
	@Test public void mineralsUsePiecesWithTheGenitiveSingular() {
		assertEquals("ametyst", Grammar.itemQuantityAccusative(1, "ametyst"));
		for (int n : new int[] {0, 2, 4, 5, 8, 11, 12, 13, 14, 21, 22, 24, 25, 112, 114, 122}) {
			boolean few = (n % 10 >= 2 && n % 10 <= 4) && (n % 100 < 12 || n % 100 > 14);
			assertEquals(n + (few ? " sztuki ametystu" : " sztuk ametystu"), Grammar.itemQuantityAccusative(n, "ametyst"));
		}
		assertEquals("8 sztuk rubinu", Grammar.itemQuantityAccusative(8, "rubin"));
	}
	@Test public void pairedEquipmentUsesPairsAndDeclinesEveryAdjective() {
		assertEquals("parę spodni kolczych", Grammar.itemQuantityAccusative(1, "spodnie kolcze"));
		assertEquals("2 pary skórzanych wzmocnionych rękawic", Grammar.itemQuantityAccusative(2, "skórzane wzmocnione rękawice"));
		assertEquals("12 par magicznych butów płytowych", Grammar.itemQuantityAccusative(12, "magiczne buty płytowe"));
		assertEquals("22 pary spodni z mithrilu", Grammar.itemQuantityAccusative(22, "spodnie z mithrilu"));
		assertEquals("parę zaczarowanych nożyczek", Grammar.itemQuantityAccusative(1, "zaczarowane nożyczki"));
		assertEquals("parę portek bukowych", Grammar.itemQuantityAccusative(1, "portki bukowe"));
	}
	@Test public void equipmentUsesAccusativeAndTheRightPluralCases() {
		assertEquals("polską tarczę ciężką", Grammar.itemQuantityAccusative(1, "polska tarcza ciężka"));
		assertEquals("złotą ciupagę z trzema wąsami", Grammar.itemQuantityAccusative(1, "złota ciupaga z trzema wąsami"));
		assertEquals("2 polskie tarcze ciężkie", Grammar.itemQuantityAccusative(2, "polska tarcza ciężka"));
		assertEquals("5 polskich tarcz ciężkich", Grammar.itemQuantityAccusative(5, "polska tarcza ciężka"));
		assertEquals("12 krótkich mieczy", Grammar.itemQuantityAccusative(12, "krótki miecz"));
		assertEquals("2 lodowe zwoje", Grammar.itemQuantityAccusative(2, "lodowy zwój"));
	}
	@Test public void prepositionsOwnersAndMaterialsAreNotDeclinedAgain() {
		assertEquals("5 sztabek złota", Grammar.itemQuantityAccusative(5, "sztabka złota"));
		assertEquals("złotą klingę orków", Grammar.itemQuantityAccusative(1, "złota klinga orków"));
		assertEquals("8 sztuk glifu daru Mokoszy", Grammar.itemQuantityAccusative(8, "glif daru Mokoszy"));
		assertEquals("2 pary butów z zielonego potwora", Grammar.itemQuantityAccusative(2, "buty z zielonego potwora"));
	}
	@Test public void suppliesCanUsePortionsAndSetsInsteadOfPairs() {
		assertEquals("porcję lodów", Grammar.itemQuantityAccusative(1, "lody"));
		assertEquals("3 porcje gotowanych ziemniaków", Grammar.itemQuantityAccusative(3, "gotowane ziemniaki"));
		assertEquals("zestaw kart do gry", Grammar.itemQuantityAccusative(1, "karty do gry"));
		assertEquals("polano", Grammar.itemQuantityAccusative(1, "polano"));
		assertEquals("22 polana", Grammar.itemQuantityAccusative(22, "polano"));
		assertEquals("8 polan", Grammar.itemQuantityAccusative(8, "polano"));
		assertEquals("3 sztuki przędzy jedwabnej", Grammar.itemQuantityAccusative(3, "przędza jedwabna"));
		assertEquals("8 porcji zupy grzybowej", Grammar.itemQuantityAccusative(8, "zupa grzybowa"));
	}
	@Test public void unknownNamesAndUpgradeSuffixesArePreserved() {
		assertEquals("TestowyArtefakt", Grammar.itemQuantityAccusative(1, "TestowyArtefakt"));
		assertEquals("parę spodni kolczych +3", Grammar.itemQuantityAccusative(1, "spodnie kolcze +3"));
		assertEquals("przedmiot", Grammar.itemQuantityAccusative(1, null));
	}
	@Test
	public void herbAmountsUseNaturalPolishForms() {
		assertEquals("miętę", Grammar.quantityplnoun(1, "mięta"));
		assertEquals("2 mięty", Grammar.quantityplnoun(2, "mięta"));
		assertEquals("5 mięt", Grammar.quantityplnoun(5, "mięta"));
		assertEquals("2 babki lekarskie", Grammar.quantityplnoun(2, "babka lekarska"));
		assertEquals("5 babek lekarskich", Grammar.quantityplnoun(5, "babka lekarska"));
		assertEquals("4 pokrzywy", Grammar.quantityplnoun(4, "pokrzywa"));
		assertEquals("6 arandul", Grammar.quantityplnoun(6, "arandula"));
	}

	@Test public void englishWaresResolveToCanonicalPolishName() {
		ItemParser parser=new ItemParser(new HashSet<String>(Arrays.asList("skórzany kirys","polano")));
		ItemParserResult result=parser.parse(ConversationParser.parse("buy leather cuirass"));
		assertTrue(result.wasFound());
		assertEquals("skórzany kirys",result.getChosenItemName());
		assertEquals(1,result.getAmount());
	}
	@Test public void englishAmountIsPreserved() {
		ItemParserResult result=new ItemParser("polano").parse(ConversationParser.parse("buy 8 wood"));
		assertTrue(result.wasFound());
		assertEquals("polano",result.getChosenItemName());
		assertEquals(8,result.getAmount());
	}
	@Test public void displayedPluralAndMassNounWaresResolveWithoutRewritingChat() {
		ItemParser parser=new ItemParser(new HashSet<String>(Arrays.asList("skórzany kirys","polano")));
		for(String message:new String[]{"buy 8 pieces of wood","buy 3 leather cuirasses"}) {
			games.stendhal.common.parser.Sentence sentence=ConversationParser.parse(message);
			ItemParserResult result=parser.parse(sentence);
			assertTrue(message,result.wasFound());
			assertEquals(message.startsWith("buy 8")?"polano":"skórzany kirys",result.getChosenItemName());
			assertEquals(message.startsWith("buy 8")?8:3,result.getAmount());
			assertEquals(message,sentence.getOriginalText());
		}
	}
	@Test public void unavailableEnglishItemCannotBecomeShopWare() {
		ItemParserResult result=new ItemParser("polano").parse(ConversationParser.parse("buy leather cuirass"));
		assertFalse(result.wasFound());
	}
	@Test public void polishWaresStillResolveWithoutChangingSentence() {
		games.stendhal.common.parser.Sentence sentence=ConversationParser.parse("buy 8 polano");
		ItemParserResult result=new ItemParser("polano").parse(sentence);
		assertTrue(result.wasFound());
		assertEquals("polano",result.getChosenItemName());
		assertEquals(8,result.getAmount());
		assertEquals("buy 8 polano",sentence.getOriginalText());
	}

	@Test
	public void unavailableWaresAreRefusedWithoutGuessingTheirDeclension() {
		ItemParser parser = new ItemParser(new HashSet<String>(Arrays.asList("polano", "ser")));
		for (String command : Arrays.asList("sell", "buy")) {
			for (String name : Arrays.asList("węgiel", "zbroja z mithrilu", "spodnie kolcze",
					"wengeil", "leather cuirass")) {
				ItemParserResult result = parser.parse(ConversationParser.parse(command + " " + name));
				assertFalse(command + " " + name, result.wasFound());
				String npcAction = command.equals("sell") ? "buy" : "sell";
				String expected = command.equals("sell")
						? "Nie skupuję takich przedmiotów." : "Nie sprzedaję takich przedmiotów.";
				assertEquals(command + " " + name, expected,
						parser.getErrormessage(result, Collections.singletonList(command), npcAction));
			}
		}
	}

	@Test
	public void tradeRefusalsRemainTranslated() {
		assertEquals("I do not buy items like that.",
				Translation.getText("en", "Nie skupuję takich przedmiotów."));
		assertEquals("I do not sell items like that.",
				Translation.getText("en", "Nie sprzedaję takich przedmiotów."));
		assertEquals("No compro ese tipo de objetos.",
				Translation.getText("es", "Nie skupuję takich przedmiotów."));
		assertEquals("No vendo ese tipo de objetos.",
				Translation.getText("es", "Nie sprzedaję takich przedmiotów."));
	}
}
