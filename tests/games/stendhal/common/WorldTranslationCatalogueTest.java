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
import java.lang.reflect.Method;
import java.util.*;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;
import org.w3c.dom.*;

import games.stendhal.common.grammar.Grammar;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.events.TurnListener;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.status.StunnedStatus;
import games.stendhal.server.entity.status.StunnedStatusHandler;
import games.stendhal.server.entity.trade.Offer;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.nalwor.hell.HellTimer;
import games.stendhal.server.maps.semos.tavern.market.ShowOfferItemsChatAction;
import games.stendhal.server.maps.semos.tavern.market.ShowOffersChatAction;
import games.stendhal.server.util.TimeUtil;
import utilities.PlayerTestHelper;

/** Regressions for complete runtime messages, after server substitutions. */
public class WorldTranslationCatalogueTest {
	@Test public void requiredItemsTranslateAfterBracketSubstitution() {
		String item = Grammar.quantityplnoun(10, "ser");
		String[][] messages = {
			{"Jeszcze nie przyniosłeś " + item + ". Idź i zdobądź, a wtedy wróć i powiedz #załatwione jak skończysz.", "You have not brought 10 pieces of cheese yet. Go and get it, then return and say #done when you finish."},
			{"Jeszcze nie masz " + item + ". Idź i zdobądź, a wtedy wróć i powiedz #załatwione jak skończysz.", "You do not have 10 pieces of cheese yet. Go and get it, then return and say #done when you finish."},
			{"Nie posiadasz " + item + " Co za szkoda.", "You do not have 10 pieces of cheese. What a pity."},
			{"Hm, nie masz " + item + ", nie próbuj mnie oszukać!", "Hmm, you do not have 10 pieces of cheese. Do not try to trick me!"},
			{"Bardzo dobrze, wróć kiedy będziesz mieć the " + Grammar.plnoun(10, "ser") + " z sobą.", "Very well, return when you have the pieces of cheese with you."},
			{"Jesteś na misji, aby znaleźć " + item + ". Nie możesz jeszcze poprosić o nowy przedmiot.", "You are on a quest to find 10 pieces of cheese. You cannot ask for a new item yet."},
			{"Jesteś na misji, aby znaleźć " + item + ". Czy chcesz poszukać innego przedmiotu?", "You are on a quest to find 10 pieces of cheese. Would you like to look for another item?"},
			{"Zatem przynieś mi " + item + ".", "Then bring me 10 pieces of cheese."},
			{"Już masz zadanie przyniesienia do muzeum " + item + ". Powiedz #zakończone jeżeli będziesz miał ze sobą.", "You already have a quest to bring 10 pieces of cheese to the museum. Say #done when you have it with you."},
			{"Już masz zadanie przyniesienia do muzeum " + item + ". Powiedz #zakończone jeżeli będziesz miał ze sobą. Być może teraz ten przedmiot występuje rzadko. Mogę dać Tobie #inne zadanie lub możesz wrócić z tym, o które prosiłem Cię wcześniej.", "You already have a quest to bring 10 pieces of cheese to the museum. Say #done when you have it with you. This item may be rare at the moment. I can give you #another quest, or you can return with the item I requested earlier."},
			{"Już masz zadanie, aby przynieść " + item + ". Powiedz #zakończone jeśli zdobędziesz już ten przedmiot.", "You already have a quest to bring 10 pieces of cheese. Say #done when you obtain the item."},
			{"Już masz zadanie, aby przynieść " + item + ". Powiedz #zakończone jeśli zdobędziesz " + item + ". Być może teraz ten przedmiot występuje rzadko. Mogę dać Tobie #inne zadanie lub możesz wrócić z tym, o które prosiłem Cię wcześniej.", "You already have a quest to bring 10 pieces of cheese. Say #done when you obtain 10 pieces of cheese. This item may be rare at the moment. I can give you #another quest, or you can return with the item I requested earlier."},
			{"Bardzo dobrze, wróć kiedy będziesz mieć the " + Grammar.plnoun(10, "ser") + " ze sobą.", "Very well, return when you have the pieces of cheese with you."},
			{"Już jesteś w trakcie zbierania " + item + ".", "You are already collecting 10 pieces of cheese."},
			{"*westchnienie* SPECCJALNIE powiedziałam, że potrzebujemy " + item + "!", "*sigh* I SPECIFICALLY said we need 10 pieces of cheese!"}
		};
		for (String[] message : messages) check(message[0], message[1]);
	}

	@Test public void countdownTranslatesTheAssembledTime() {
		check("Hau! Dziękuję mój magazyn z zapasami do zrobienia dobrej #nalewki wystarczy na " + TimeUtil.approxTimeUntil(300) + ".",
			"Woof! Thank you. My supplies for making good #liqueur will last for 5 minutes.");
	}

	@Test public void itemAmountsAndOpaqueNamesSurviveRuntimeMatching() {
		for (int count : new int[] {1, 2, 5, 25}) {
			String amount = Grammar.quantityplnoun(count, "ser");
			String english = count == 1 ? "cheese" : count + " pieces of cheese";
			check("Już jesteś w trakcie zbierania " + amount + ".", "You are already collecting " + english + ".");
		}
		check("Oto Zamknij {0}. Zamknij {0}, która wpatruje się w Otwórz {1}.",
			"You see Zamknij {0}. Zamknij {0} is gazing at Otwórz {1}.");
	}

	@Test public void luaShopRepliesAndSignsTranslate() {
		String[][] messages = {
			{"Proszę spójrz na tablicę, by sprawdzić przedmioty jakie mam na sprzedaż oraz ich cenę.", "Please check the board for the items I sell and their prices."},
			{"Wybacz, ale nie potrzebuję niczego w czym mógłbyś mi pomóc na tę chwilę.", "Sorry, there is nothing you can help me with at the moment."},
			{"Możesz zakupić te przedmioty.", "You can buy these items."},
			{"Sprawdź na tablicy listę przedmiotów, które skupuję.", "Check the board for the list of items I buy."},
			{"Nie, dziękuję. Nie potrzebuję pomocy.", "No, thank you. I do not need help."},
			{"Barter Materiałów Pochodzenia Zwierzęcego", "Animal Materials Exchange"},
			{"Cóż... Nie mam teraz nic, w czym mógłbyś mi pomóc.", "Well... There is nothing you can help me with right now."},
			{"W drzewie zostało coś jest wyryte.", "Something has been carved into the tree."},
			{"W niczym nie potrzebuję pomocy poza zbieraniem materiałów, aby zarabiać na sklepach w Faimouni.", "I only need help collecting materials to make money from the shops in Faimouni."},
			{"Zamknij {0} skupuje następujące przedmioty", "Zamknij {0} buys the following items"},
			{"Oto Emma. Emma, która wpatruje się w Ari.", "You see Emma. Emma is gazing at Ari."},
			{"Oto Ari. Ari, który wpatruje się w Emma.", "You see Ari. Ari is gazing at Emma."},
			{"Oto Zamknij {0}. Wygląda na właściciela lombardu, który aktualnie prowadzi.", "You see Zamknij {0}. He appears to own the pawn shop he is currently running."},
			{"Oto twój nowy wzmocniony pierścień cesarski.", "Here is your new enhanced imperial ring."},
			{"Dobrze, że przypominasz. Oto twój nowy wzmocniony pierścień zdrowia!", "Thank you for reminding me. Here is your new reinforced health ring!"}
		};
		for (String[] message : messages) check(message[0], message[1]);
	}

	private static void check(String source, String expected) {
		assertEquals(source, expected, Translation.getText("en", source));
		assertEquals(source, Translation.getText("pl", source));
	}

	private String find(String file, String source) throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
		factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
		factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
		Document doc = factory.newDocumentBuilder().parse(new File("data/conf/zones/" + file));
		NodeList nodes = doc.getElementsByTagName("attribute");
		for (int i = 0; i < nodes.getLength(); i++) {
			Element node = (Element) nodes.item(i);
			if (source.equals(node.getTextContent().trim())) return node.getTextContent().trim();
		}
		fail("Missing zone fixture: " + source);
		return null;
	}

	@Test public void actualMultilineSemosSignHasEnglishDirections() throws Exception {
		String source = find("stendhal/semos.xml", "Północ: Stara kopalnia\nWschód: Młyn\nPołudnie: Miasto Semos");
		assertEquals("North: Old mine\nEast: Mill\nSouth: Semos City", Translation.getText("en", source));
		assertEquals(source, Translation.getText("pl", source));
	}

	@Test public void publicChestAndSceneryDescriptionsTranslate() throws Exception {
		assertEquals("Semos Public Chest", Translation.getText("en", find("stendhal/semos.xml", "Ogólnodostępna Skrzynia Semos")));
		assertEquals("The blacksmith heats iron in this forge until it glows.", Translation.getText("en",
			find("stendhal/semos.xml", "W tym palenisku kowal podgrzewa żelazo dopóki nie zacznie żarzyć.")));
	}

	@Test public void zakopaneWelcomeSignKeepsDirectionsAndLandmarkNames() throws Exception {
		String source = find("pol/zakopane.xml", "#'WITOJCIE W ZAKOPANEM!'\nNa północ ↑ gród Kraka\nNa wschód → dzielnica willowa\nNa zachód ← polany kościeliskie\nNa południe ↓ Tatry");
		assertEquals("#'WELCOME TO ZAKOPANE!'\nNorth ↑ Kraków\nEast → villa district\nWest ← Kościelisko glades\nSouth ↓ Tatry", Translation.getText("en", source));
		assertEquals(source, Translation.getText("pl", source));
	}

	@Test public void marketNoticesAndBookTextKeepAuthorAndNumbers() {
		assertEquals("Hungry? I can cook you a delicious fish soup. Visit me on the east side of the market!\n- Florence Boullabaisse -",
			Translation.getText("en", "Jesteś głodny? Mogę ugotować dla Ciebie pyszną zupę rybną. Odwiedź mnie we wschodniej części targowiska!\n- Florence Boullabaisse -"));
		assertEquals("NISHIYA'S SHEEP FARM\n\nBuy a sheep from Nishiya for the best price!",
			Translation.getText("en", "OWCZA FARMA NISHIYA\n\nKup owcę od Nishiya, aby dostać najlepszą cenę!"));
	}

	@Test public void actualOfferRowsTranslateWhilePriceSellerAndCanonicalItemStayUnchanged() throws Exception {
		Player seller=PlayerTestHelper.createPlayer("Zamknij");
		StackableItem wood=(StackableItem)SingletonRepository.getEntityManager().getItem("polano");wood.setQuantity(7);
		Offer offer=new Offer(wood,987654321,seller);
		StringBuilder text=new StringBuilder();Map<String,Offer> rows=new HashMap<String,Offer>();
		Method build=ShowOffersChatAction.class.getDeclaredMethod("buildMessage",StringBuilder.class,List.class,Map.class,boolean.class);build.setAccessible(true);
		assertEquals(1,build.invoke(new ShowOffersChatAction(),text,Collections.singletonList(offer),rows,false));
		assertEquals("1: 7 pieces of wood for 987654321 coins\n",Translation.getText("en",text.toString()));
		assertEquals(text.toString(),Translation.getText("pl",text.toString()));
		assertSame(offer,rows.get("1"));assertEquals(987654321,offer.getPrice().intValue());
		assertEquals("Zamknij",offer.getOfferer());assertEquals("polano",wood.getName());assertEquals(7,wood.getQuantity());
	}
	@Test public void itemListTranslatesNamesWithoutChangingItsCanonicalSet() throws Exception {
		Set<String> names=new TreeSet<String>(Arrays.asList("polano","skórzany kirys"));
		Method build=ShowOfferItemsChatAction.class.getDeclaredMethod("buildItemListText",Set.class);build.setAccessible(true);
		String text=(String)build.invoke(new ShowOfferItemsChatAction(),names);
		assertEquals("I offer the following items: #wood, #'leather cuirass'. Say #'show <item name>' to see the price and quantity.",Translation.getText("en",text));
		assertTrue(names.contains("skórzany kirys"));assertFalse(names.contains("leather cuirass"));
	}
	@Test public void confirmationPreservesFeeAndBothGenderedSoldNotificationsTranslate() {
		assertEquals("Would you like to sell 7 pieces of wood for a total of 12345 coins? The commission is 123 coins.",
			Translation.getText("en","Czy chcesz sprzedać "+Grammar.quantityplnoun(7,"polano")+" za łącznie 12345 money? Będzie cię to kosztowało 123 money prowizji."));
		for(String name:new String[]{"skórzany kirys","tarcza drewniana"}) {
			String source=Grammar.genderNouns(name,"Twój")+" "+name+" "+Grammar.genderNouns(name,"został")+" "+Grammar.genderNouns(name,"sprzedany")+". Możesz przyjść do mnie po należne ci pieniądze.";
			assertTrue(source,Translation.getText("en",source).endsWith("has been sold. You can come and collect your money."));
		}
	}
	@Test public void expirationAndProlongationTranslateDurationsAndKeepLargePrices() {
		assertEquals("Your offer for leather cuirass has expired. You have 2 days to collect the item or extend the offer.",
			Translation.getText("en","Twoja oferta skórzany kirys wygasła. Masz 2 dni czasu aby odebrać przedmiot lub przedłużyć ofertę."));
		assertEquals("Would you like to extend your offer for leather cuirass at a price of 987654321 coins and a fee of 12345 coins?",
			Translation.getText("en","Czy chcesz przedłużyć swoją ofertę na skórzany kirys w cenie 987654321 i podatek 12345 money?"));
	}
	@Test public void boundItemNamesTranslateButTheirOwnersDoNot() {
		assertEquals("This leather cuirass can be used only by Zamknij. You cannot sell it.",
			Translation.getText("en","Ten skórzany kirys może być używany tylko przez Zamknij. Nie możesz go sprzedać."));
		assertEquals("This leather cuirass can be used only by you. You cannot sell it.",
			Translation.getText("en","Ten skórzany kirys może być używany tylko przez Ciebie. Nie możesz go sprzedać."));
	}
	@Test public void existingOfferTemplatesTranslateTheirInsertedItemDescriptions() {
		assertEquals("Would you like to remove your listing for 7 pieces of wood?",Translation.getText("en","Czy chcesz usunąć swoją ofertę na "+Grammar.quantityplnoun(7,"polano")+"?"));
		assertEquals("I prolonged your offer leather cuirass at a price of 123 coins and charged a fee of 7.",
			Translation.getText("en","Przedłużyłam twoją ofertę skórzany kirys w cenie 123 i pobrałam opłatę 7."));
	}

	@Test public void statusTemplatesTranslateBothPlayerGendersWithoutChangingNames() {
		check("Zostałeś zraniony przez Zamknij.", "You have been wounded by Zamknij.");
		check("Zostałaś zraniona przez Zamknij.", "You have been wounded by Zamknij.");
		check("Zostałeś otruty przez Jożin z bażin.", "You have been poisoned by Jożin z bażin.");
		check("Zostałaś otruta przez Jożin z bażin.", "You have been poisoned by Jożin z bażin.");
		check("Zostałeś ogłuszony przez Zamknij.", "You were stunned by Zamknij.");
	}

	@Test public void statusHandlersLocalizeCreaturesButPreservePlayerNames() {
		MockStendlRPWorld.get();
		final Creature giant = SingletonRepository.getEntityManager().getCreature("lodowy starszy olbrzym");
		final Entity[] sources = {giant, PlayerTestHelper.createPlayer("Zamknij")};
		final String[] names = {"elder ice giant", "Zamknij"};
		for (int i = 0; i < sources.length; i++) {
			final Player target = PlayerTestHelper.createPlayer("Reader" + i);
			target.setLanguage("en");
			final StunnedStatusHandler handler = new StunnedStatusHandler();
			final StunnedStatus status = new StunnedStatus();
			handler.inflict(status, target.getStatusList(), sources[i]);
			assertEquals("You were stunned by " + names[i] + ".", target.events().get(0).get("text"));
			handler.remove(status, target.getStatusList());
		}
	}

	@Test public void chestAndTeddyDescriptionsAndGeneratedShopOffersTranslate() {
		check("Przytul", "Hug");
		check("!me przytulił pluszowego misia.", "!me hugged their teddy bear.");
		check("Pluszowy miś jest miękki i kojący.", "The teddy bear is soft and comforting.");
		check("chest jest zbyt daleko.", "The chest is too far away.");
		check("corpse jest zbyt daleko.", "The corpse is too far away.");
		check("Oto skrzynia. Jest otwarta. Możesz nacisnąć prawy przycisk myszy, aby zobaczyć zawartość.",
			"You see a chest. It is open. Right-click to view its contents.");
		check("Oto skrzynia. Jest zamknięta.", "You see a chest. It is closed.");
		check("Sprzedaję bilet na mecz oraz piłka.", "I sell match tickets and balls.");
		check("Sprzedaję miecz oraz topór.", "For sale: sword and axe.");
	}
	@Test public void tutorialAndSceneNotificationsReachTheEnglishPlayerInEnglish() {
		games.stendhal.server.maps.MockStendlRPWorld.get();
		games.stendhal.server.entity.player.Player player = utilities.PlayerTestHelper.createPlayer("LearningEnglish");
		player.setLanguage("en");
		player.setClientVersion("1.0");
		player.sendPrivateText(NotificationType.TUTORIAL, "Przewodnik: Naciśnij przycisk F1, aby przeczytać przewodnik ze zdjęciami.");
		player.sendPrivateText(NotificationType.SCENE_SETTING, "Zwiedzając dalej przechodzą Cię ciarki. Zdecydowanie znajduje się tutaj magia.");
		assertEquals("Guide: Press F1 to read the illustrated guide.", player.events().get(0).get("text"));
		assertEquals("A shiver runs through you as you explore farther. There is definitely magic here.", player.events().get(1).get("text"));
	}

	@Test public void humanConversationIsNotTranslatedByTheTutorialFix() {
		games.stendhal.server.maps.MockStendlRPWorld.get();
		games.stendhal.server.entity.player.Player player = utilities.PlayerTestHelper.createPlayer("LearningEnglish");
		player.setLanguage("en");
		String message = "Przewodnik: Naciśnij przycisk F1, aby przeczytać przewodnik ze zdjęciami.";
		player.sendPrivateText(NotificationType.NORMAL, message);
		assertEquals(message, player.events().get(0).get("text"));
	}
	@Test public void tutorialWrapperTranslatesTheAuthoredMessage() {
		check("Przewodnik: Możesz porozmawiać z Pietrkiem mówiąc \"cześć\".",
				"Guide: You can talk to Pietrek by saying \"hi\".");
		check("Przewodnik: Otrzymałeś prywatną wiadomość, aby odpisać użyj #/msg #imię #wiadomość.",
				"Guide: You have received a private message. To reply, use #/msg #name #message.");
		check("Przewodnik: Naciśnij przycisk F1, aby przeczytać przewodnik ze zdjęciami.",
				"Guide: Press F1 to read the illustrated guide.");
	}

	@Test public void zoneAndRaidAnnouncementsTranslate() {
		check("Zwiedzając dalej przechodzą Cię ciarki. Zdecydowanie znajduje się tutaj magia.",
				"A shiver runs through you as you explore farther. There is definitely magic here.");
		check("Marcus krzyczy: Potrzebujemy posiłków w ciągu 10 minut.",
				"Marcus shouts: We need reinforcements within 10 minutes.");
		check("Katinka krzyczy: Argh! Jedzą nasze dziki. Pomóżcie nam!",
				"Katinka shouts: Argh! They are eating our boars. Help us!");
	}

	@Test public void scriptedBetsPreserveNamesAndTargets() {
		check("Przepraszam miecz, ale akceptuje zakłady tylko na jabłko",
				"Sorry miecz, but I only accept bets on jabłko");
		check("miecz ona lub on mógł wygrać, ale odszedł.", "miecz could have won, but left.");
		check("Zwycięzcą został ... jabłko.", "The winner is... jabłko.");
	}

	@Test public void luaQuestDialogueAndHistoryTranslate() {
		check("Straciłem mój pierścionek zaręczynowy i wstydzę się powiedzieć Emmie. Czy pomógłbyś mi?",
				"I lost my engagement ring, and I am ashamed to tell Emma. Would you help me?");
		check("Znalazłem pierścionek Ariego, ale chyba go zgubiłem. Powinienem zgłosić Ariemu, że <em>zgubiłem</em> go.",
				"I found Ari's ring, but I seem to have lost it. I should tell Ari that I <em>lost</em> it.");
		check("Nie masz nawet wykrywacza metalu.", "You do not even have a metal detector.");
		check("Mogę #wzmocnić użyteczny #pierścień jeśli przyniesiesz parę materiałów.",
				"I can #forge a useful #ring if you bring me some materials.");
		check("jabłko, proszę zostaw miecz w spokoju.", "jabłko, please leave miecz alone.");
	}

	@Test public void multilineLuaInstructionsTranslateWithoutLosingBulletMarkers() {
		check("Uwagi dotyczące korzystania z wykrywacza metali:\n"
				+ "- Naciśnij przycisk \"Skanuj\", aby go włączyć.\n"
				+ "- Urządzenie wyda sygnał dźwiękowy, jeśli znajdziesz się w pobliżu.\n"
				+ "- Im bliżej jesteś, tym szybciej emituje sygnał dźwiękowy.",
				"Notes on using the metal detector:\n"
				+ "- Press the \"Scan\" button to turn it on.\n"
				+ "- The device will beep when you are nearby.\n"
				+ "- The closer you are, the faster it beeps.");
	}

	@BeforeClass public static void setUpClasses() {
		MockStendlRPWorld.get();
		PlayerTestHelper.generatePlayerRPClasses();
	}
	@After public void clearPlayers() { MockStendhalRPRuleProcessor.get().clearPlayers(); }
	@Test public void npcAnnouncementsUseEachViewersLanguageAndKeepTheirNotificationType() {
		MockStendhalRPRuleProcessor processor=MockStendhalRPRuleProcessor.get();
		Player english=PlayerTestHelper.createPlayer("Zamknij"),polish=PlayerTestHelper.createPlayer("polano");
		english.setLanguage("en");
		processor.addPlayer(english);
		processor.addPlayer(polish);
		processor.tellAllPlayersTranslated(NotificationType.PRIVMSG,"Witaj.");
		assertEquals("Hello.",english.events().get(0).get("text"));
		assertEquals("Witaj.",polish.events().get(0).get("text"));
		assertEquals(english.events().get(0).get("texttype"),polish.events().get(0).get("texttype"));
		english.clearEvents();polish.clearEvents();
		processor.tellAllPlayers(NotificationType.PRIVMSG,"Zamknij");
		assertEquals("Zamknij",english.events().get(0).get("text"));
		assertEquals("Zamknij",polish.events().get(0).get("text"));
	}

	@Test public void authoredSceneSettingUsesThePlayersLanguage() throws Exception {
		runStage("TimerStage3",new Class<?>[]{String.class},new Object[]{"Wskakujesz do dołu, aby uciec od sprzedawcy."},
			"You jump into the pit to escape the salesperson.");
	}
	@Test public void recaughtGuardUsesThePlayersLanguage() throws Exception {
		runStage("TimerStage2",new Class<?>[]{boolean.class},new Object[]{true},
			"The guardian of Hell shouts: Ha, caught you. The reapers warned me that you might try to return.");
	}
	@Test public void sceneTemplateSubstitutionPreservesDictionaryLikeNamesAndFee() throws Exception {
		Player player=PlayerTestHelper.createPlayer("Jan$FEE");player.setLanguage("en");
		Field messages=HellTimer.class.getDeclaredField("MESSAGES");messages.setAccessible(true);
		String[][] templates=(String[][])messages.get(null);
		Method format=HellTimer.class.getDeclaredMethod("formatMessage",Player.class,String.class,int.class);format.setAccessible(true);
		String greeting=(String)format.invoke(null,player,templates[9][0],123);
		assertTrue(greeting,greeting.startsWith("The saleswoman of Hell shouts: Hello, friend!"));
		assertEquals(2,greeting.split(java.util.regex.Pattern.quote("Jan$FEE"),-1).length-1);
		String lawyer=(String)format.invoke(null,player,templates[6][0],123);
		assertTrue(lawyer,lawyer.contains("123 coins"));assertFalse(lawyer,lawyer.contains("$FEE"));
	}
	private void runStage(String name,Class<?>[] types,Object[] args,String expected) throws Exception {
		Player player=PlayerTestHelper.createPlayer("Witaj.$2");player.setLanguage("en");player.setClientVersion("1.0");
		HellTimer owner=new HellTimer();
		Class<?> inner=Class.forName(HellTimer.class.getName()+"$"+name);
		Class<?>[] signature=new Class<?>[types.length+2];signature[0]=HellTimer.class;signature[1]=Player.class;System.arraycopy(types,0,signature,2,types.length);
		Object[] parameters=new Object[args.length+2];parameters[0]=owner;parameters[1]=player;System.arraycopy(args,0,parameters,2,args.length);
		Constructor<?> constructor=inner.getDeclaredConstructor(signature);constructor.setAccessible(true);
		try {
			((TurnListener)constructor.newInstance(parameters)).onTurnReached(0);
			assertEquals(expected,player.events().get(0).get("text"));
		} finally {
			Field timers=HellTimer.class.getDeclaredField("runningTimers");timers.setAccessible(true);
			for(Object timer:((Map<?,?>)timers.get(owner)).values())SingletonRepository.getTurnNotifier().dontNotify((TurnListener)timer);
		}
	}
}
