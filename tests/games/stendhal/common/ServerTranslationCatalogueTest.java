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

import java.util.Arrays;
import java.util.Collections;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.grammar.Grammar;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.mapstuff.chest.Chest;
import games.stendhal.server.entity.mapstuff.game.NineSwitchesGameBoard;
import games.stendhal.server.entity.mapstuff.sign.Clock;
import games.stendhal.server.entity.mapstuff.useable.GoldenCauldronEntity;
import games.stendhal.server.entity.mapstuff.useable.sources.SourceIron;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.behaviour.impl.ProducerBehaviour;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import utilities.PlayerTestHelper;
import utilities.SpeakerNPCTestHelper;

public class ServerTranslationCatalogueTest {
	@Test public void blackjackTranslatesAllLinesWithoutChangingCardsTotalsOrPayout() {
		assertEquals("You have A♣.\nThe dealer drew K♦.\nYou have 21.\nThe dealer has 20.\nYou won. Congratulations! Here is your stake plus 50 gold.",
				Translation.getText("en","Masz A♣.\nBank dostał K♦.\nMasz 21.\nBank ma 20.\nWygrałeś. Gratulacje! Oto twoja stawka plus 50 złota."));
	}
	@Test public void beerUsesTheSameNameInDescriptionsQuantitiesAndNpcKeywords() {
		assertEquals("beer",Translation.getText("en","sok z chmielu"));
		assertEquals("beer",Translation.getText("en","soku z chmielu"));
		assertEquals("You see beer. Perfect for hot days.",Translation.getText("en","Oto sok z chmielu. Najlepszy na upalne dni."));
		assertEquals("3 bottles of beer",Translation.getText("en",games.stendhal.common.grammar.Grammar.quantityplnoun(3,"sok z chmielu")));
		assertEquals("sok z chmielu",Translation.getOriginalKeyword("en","beer"));
	}
	@Test public void singularCreatureGrammarDoesNotUsePluralDisplayNames() {
		assertEquals("Baba Dżaga",Translation.getText("en",games.stendhal.common.grammar.Grammar.quantityplnounCreature(1,"Baba Dżaga")));
		assertEquals("Baba Jaga",Translation.getText("en",games.stendhal.common.grammar.Grammar.quantityplnounCreature(1,"Baba Jaga")));
		assertEquals("Baba Laga",Translation.getText("en",games.stendhal.common.grammar.Grammar.quantityplnounCreature(1,"Baba Laga")));
		assertEquals("Chief Falatheen of the Risecia",Translation.getText("en",games.stendhal.common.grammar.Grammar.quantityplnounCreature(1,"Falatheen szef Risecia")));
		assertEquals("2 Baba Dżagas",Translation.getText("en",games.stendhal.common.grammar.Grammar.quantityplnounCreature(2,"Baba Dżaga")));
	}
	@Test public void statusEffectsLeaveAttackerNameUnchanged() {
		assertEquals("You were stunned by Zamknij.",Translation.getText("en","Zostałeś ogłuszony przez Zamknij."));
		assertEquals("You are no longer stunned.",Translation.getText("en","Nie jesteś już ogłuszony."));
	}
	@Test public void tradeMessagePreservesBothPlayerNames() {
		assertEquals("Zamknij wants to trade with you. Right-click polano and choose \"Trade\" to begin.",
				Translation.getText("en","Zamknij chcę pohandlować z tobą. Naciśnij prawy przycisk na polano i wybierz \"Handluj\", aby rozpocząć handlowanie."));
	}
	@Test public void punishmentPreservesReasonEnteredByAdministrator() {
		assertEquals("You were muted by Zamknij for 5 minutes. Reason: Nie możesz tego zrobić..",
				Translation.getText("en","Zostałeś uciszony przez Zamknij na 5 minutę. Powód: Nie możesz tego zrobić.."));
	}
	@Test public void explicitlyTranslatedTimeListsKeepAmounts() {
		assertEquals("The ring has not fully recovered its power yet. You think it will be ready in 2 hours, 12 minutes.",
				Translation.getText("en","Pierścień jeszcze nie odzyskał w pełni swojej mocy. Myślisz, że będzie gotowy w ciągu 2 godziny, 12 minut."));
	}
	@Test public void escapedHashSourcesAreNotTreatedAsComments() {
		assertEquals("#'Open quests': ",Translation.getText("en","#'Otwarte zadania': "));
	}
	@Test public void quantityFormsKeepExactAmountsInTradeOffers() {
		assertEquals("I will pay you 4000 coins for 8 amethysts. Will you sell it?",
				Translation.getText("en","Dam ci 4000 monet za 8 sztuk ametystu. Sprzedajesz?"));
		assertEquals("I will pay you 1 coin for amethyst. Will you sell it?",
				Translation.getText("en","Dam ci 1 monetę za ametyst. Sprzedajesz?"));
	}
	@Test public void markedIngredientsAndConjunctionsTranslateWithoutChangingAmounts() {
		assertEquals("I can make 3 #'leather cuirasses' if you bring me 8 #'black iron bars' and 5 #'pieces of wood'.",
				Translation.getText("en","Mogę zrobić 3 #'skórzany kirys' jeżeli przyniesiesz mi 8 #'sztabka czarnego żelaza' oraz 5 #polana."));
	}
	@Test public void unrecognisedPolishHtmlDoesNotTranslateConjunctions() {
		assertEquals("<html>jedna nazwa i druga nazwa</html>",Translation.getText("pl","<html>jedna nazwa i druga nazwa</html>"));
	}
	@Test public void fullWaitMessagesTranslateBothPrefixAndRemainingTime() {
		assertEquals("I haven't finished fixing your ring of life. Please check back in 2 hours, 12 minutes.",
				Translation.getText("en","Nie skończyłem jeszcze naprawy twego pierścienia życia. Powróć proszę za 2 godziny, 12 minut."));
		assertEquals("The museum can ask you to bring an item only once a week. Return in 3 days.",
				Translation.getText("en","Muzeum może Cię prosić o przyniesienie przedmiotu tylko raz w tygodniu. Wróć za 3 dni."));
	}
	@Test public void achievementNamesAndRequirementsKeepThresholdsAndRegionNames() {
		assertEquals("Ados Helper",Translation.getText("en","Pomocnik Ados"));
		assertEquals("Highland Shepherd",Translation.getText("en","Juhas"));
		assertEquals("Completed the daily creature quest 1,000 times",Translation.getText("en","Ukończono codzienne zadanie na potwory 1,000 razy"));
		assertEquals("Collected 10,000,000 coins from creatures",Translation.getText("en","Zdobyto 10,000,000 monet na potworach"));
		assertEquals("Visited every underground area in the Warszawa region",Translation.getText("en","Odwiedzono wszystkie podziemne obszary w regionie Warszawa"));
	}
	@Test public void invasionCountersTranslateGeneratedVerbsAndKeepTheCorrectNumber() {
		assertEquals("There are still about 2 rats alive.",Translation.getText("en","Wciąż jest są około 2 żywych szczurów."));
		assertEquals("There is still about 1 rat alive.",Translation.getText("en","Wciąż jest jest około 1 żywych szczurów."));
	}
	@Test public void questRepliesTranslateTheWholeGeneratedRewardSentence() {
		assertEquals("Ah, it's ready at last! That is very good news indeed! Here, let me give you a little something for your help... Take these new leather legs! Let me know if you need anything.",
				Translation.getText("en","W końcu gotowe! To dobra wiadomość! Pozwól mi się odwdzięczyć za twoją pomoc... Weź te nowe skórzane spodnie! Daj mi znać jeżeli będziesz czegoś potrzebował."));
	}
	@Test public void sokobanTranslatesTheGeneratedOrdinalAndDurationButNotTheNickname() {
		assertEquals("Congratulations Zamknij, you completed the first level in 2 hours",Translation.getText("en","Gratulacje Zamknij ukończyłeś pierwszy level in 2 godziny"));
		assertEquals("Congratulations polano, you completed the 21st level in 3 days",Translation.getText("en","Gratulacje polano ukończyłeś 21st level in 3 dni"));
	}

	@Test public void arenaRewardsTranslatePluralFragmentsWithoutChangingRewardCounts() {
		for(int count:new int[]{1,2,3,4,6}) {
			String fragments=count==1?"1 fragment glifu":count+" fragmentów glifu";
			String source="Ukończyłeś Arenę Wyzwań. Otrzymujesz 500 punktów doświadczenia oraz "+fragments+".";
			String expected="You completed the Challenge Arena. You receive 500 experience points and "+count
				+(count==1?" glyph fragment.":" glyph fragments.");
			assertEquals(expected,Translation.getText("en",source));
			assertEquals(expected+" You also receive a chest containing random equipment.",Translation.getText("en",
				source+" Otrzymujesz również skrzynię z losowym wyposażeniem."));
			assertEquals(source,Translation.getText("pl",source));
		}
	}
	@Test public void fishingExamTranslatesTheActualPolishQuantityForms() {
		for(int count:new int[]{1,2,5,10}) {
			String source="Brakuje wciąż "+Grammar.quantityplnoun(count,"ryba")+Grammar.isare(count)
				+" to: pstrąg. Czy masz przy sobie którąś z tych ryb?";
			String expected=count==1?"One fish is still missing: trout. Do you have it with you?":
				count+" fish are still missing: trout. Do you have any of them with you?";
			assertEquals(expected,Translation.getText("en",source));
		}
	}
	@Test public void unreachableChestDeliversEnglishWithoutOpeningIt() {
		StendhalRPZone zone=new StendhalRPZone("english_final_chest",30,30);
		Chest chest=new Chest(); Player player=englishPlayer("Zamknij");
		zone.add(chest);zone.add(player);chest.setPosition(20,20);player.setPosition(1,1);
		assertFalse(chest.onUsed(player));
		assertFalse(chest.isOpen());
		assertEquals("You cannot reach the chest from here.",player.events().get(0).get("text"));
	}
	@Test public void genderedGroupMessagesPreserveTheInvitedPlayersName() {
		for(String gender:new String[]{"M","F"}) {
			Player player=englishPlayer("Zamknij");
			player.sendPrivateText("Zaprosiłeś wojownika Zamknij, aby "+Grammar.genderVerb(gender,"dołączył")+" do grupy.");
			assertEquals("You invited Zamknij to join the group.",player.events().get(0).get("text"));
		}
	}
	@Test public void eatingWarningTranslatesBothGendersAndKeepsDamageExact() {
		for(String gender:new String[]{"M","F"}) {
			String source=Grammar.genderVerb(gender,"Zjadłeś")+" tak dużo, że "+Grammar.genderVerb(gender,"zwymiotowałeś")
				+" na ziemię i "+Grammar.genderVerb(gender,"straciłeś")+" 17 punkt życia.";
			assertEquals("You ate so much that you threw up and lost 17 HP.",Translation.getText("en",source));
			assertEquals(source,Translation.getText("pl",source));
		}
	}
	@Test public void glyphSearchKeepsCoordinatesAndWeddingRingKeepsSpouseName() {
		assertEquals("Unfortunately, you did not find what you were looking for here. You sense that a glyph fragment may be nearby: (123, 87).",
			Translation.getText("en","Niestety, w tym miejscu nie znalazłaś tego czego szukasz. Czujesz, że fragment glifu może znajdować się w pobliżu: (123, 87)."));
		assertEquals("Sorry, but Zamknij has divorced you and is now engaged to someone else.",
			Translation.getText("en","Przepraszam, ale Zamknij rozwiodła się z tobą i jest teraz zaręczony z kimś innym."));
		assertEquals("Your item wooden bow broke!",Translation.getText("en","Twój przedmiot drewniany łuk się zepsuł!"));
	}
	@Test public void clockTranslatesItsLiveOutputAndEveryMinuteIncludingSourceTypos() throws Exception {
		Clock clock=new Clock();
		String live=clock.describe();
		assertTrue(Translation.getText("en",live).startsWith("It is "));
		assertEquals(live,Translation.getText("pl",live));
		java.lang.reflect.Method minute=Clock.class.getDeclaredMethod("describeMinute",int.class);
		minute.setAccessible(true);
		for(int hour=1;hour<=12;hour++)for(int min=0;min<60;min++) {
			String source="Jest godzina "+minute.invoke(clock,min)+Grammar.clockNumberString(hour)+".";
			String translated=Translation.getText("en",source);
			assertTrue(source,translated.startsWith("It is "));
			assertFalse(source,translated.matches(".*[ąćęłńóśźż].*"));
		}
		assertEquals("It is sixteen past four.",Translation.getText("en","Jest godzina szestanście po czwarta."));
		assertEquals("It is quarter to twelve.",Translation.getText("en","Jest godzina za kwadrans dwunasta."));
	}

	@BeforeClass public static void setup() {
		MockStendlRPWorld.get();
		GoldenCauldronEntity.generateRPClass();
	}

	@After public void cleanupNpcs() {
		SingletonRepository.getNPCList().remove("ReleaseProducer");
		SingletonRepository.getNPCList().remove("ReleaseSwitches");
	}

	private Player englishPlayer(final String name) {
		final Player player = PlayerTestHelper.createPlayer(name);
		player.setLanguage("en");
		player.setClientVersion("1.0");
		return player;
	}

	@Test public void cauldronMissingIngredientsUseTranslatedNamesAndLeaveTheRecipeCanonical() {
		final StendhalRPZone zone = new StendhalRPZone("release_cauldron_translation", 20, 20);
		final GoldenCauldronEntity cauldron = new GoldenCauldronEntity();
		final Player player = englishPlayer("Witaj.");
		zone.add(cauldron);
		zone.add(player);
		cauldron.onUsed(player);
		cauldron.mix(player);
		final String text = player.events().get(0).get("text");
		assertTrue(text, text.startsWith("Missing ingredients: "));
		assertTrue(text, text.contains("Azazel"));
		assertTrue(text, text.contains("magical blood"));
		assertFalse(text, text.contains("krwi"));
		assertEquals("Witaj.", cauldron.get("brewer"));
		assertTrue(cauldron.getSlot("content").isEmpty());
	}

	@Test public void outstandingProductionOrderTranslatesTheInsertedProductAndDuration() {
		final Player player = englishPlayer("CraftCustomer");
		final SpeakerNPC npc = SpeakerNPCTestHelper.createSpeakerNPC("ReleaseProducer");
		final ProducerBehaviour behaviour = new ProducerBehaviour("release_order", Arrays.asList("make"),
				"polano", Collections.<String, Integer>emptyMap(), 3600);
		player.setQuest("release_order", "2;polano;" + System.currentTimeMillis());
		final String savedOrder = player.getQuest("release_order");
		behaviour.giveProduct(new EventRaiser(npc), player);
		final String text = Translation.getText("en", SpeakerNPCTestHelper.getReply(npc));
		assertTrue(text, text.startsWith("Welcome back! I am still working on your order for 2 pieces of wood. Come back in "));
		assertFalse(text, text.contains("godzin"));
		assertEquals(savedOrder, player.getQuest("release_order"));
	}

	@Test public void nineSwitchesTimeoutPreservesDictionaryLikePlayerNames() {
		final StendhalRPZone zone = new StendhalRPZone("release_switch_translation", 30, 30);
		final NineSwitchesGameBoard board = new NineSwitchesGameBoard(zone, 5, 5);
		final SpeakerNPC npc = SpeakerNPCTestHelper.createSpeakerNPC("ReleaseSwitches");
		board.setNPC(npc);
		board.setPlayerName("Witaj.");
		board.onTurnReached(0);
		assertEquals("Sorry Witaj., your time has run out.",
				Translation.getText("en", SpeakerNPCTestHelper.getReply(npc)));
		SingletonRepository.getTurnNotifier().dontNotify(board);
		board.remove();
	}

	@Test public void authoredFieldsTranslateWhilePlayerNamesAndUserMessagesStayVerbatim() {
		assertEquals("Witaj. knocks at the door!", Translation.getText("en", "Witaj. puka do drzwi!"));
		assertEquals("You asked the administrators: Witaj.\nIt may take a while for someone to answer your question.",
				Translation.getText("en", "Zapytałeś administratorów: Witaj.\nMoże zająć to trochę czasu nim ktoś odpowie na twoje pytanie."));
		assertEquals("The cauldron is currently reserved by Witaj..",
				Translation.getText("en", "Kocioł jest teraz zarezerwowany przez Witaj.."));
	}

	@Test public void minedRewardUsesThePlayersGenderAndLanguageWithoutRenamingTheItem() {
		final Player player = englishPlayer("Miner");
		player.setGender("F");
		new SourceIron().setMiningXP(player, true, "ruda żelaza", 10);
		final String text = player.events().get(0).get("text");
		assertEquals("You mined iron ore.", text);
		assertEquals("ruda żelaza", player.getFirstEquipped("ruda żelaza").getName());
	}
}
