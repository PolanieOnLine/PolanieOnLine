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

import java.io.*;
import java.util.*;
import java.util.regex.*;

import org.junit.Test;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.rule.defaultruleset.DefaultCreature;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.semos.plains.CreatureInfo;
import games.stendhal.server.maps.zakopane.city.CreatureInfoZ;
import utilities.PlayerTestHelper;

/** Tests the final text emitted by NPCs, not just individual source fragments. */
public class NpcCatalogueTranslationTest {
	@Test
	public void sheepdogFoodUsesTheExistingEnglishItemNames() {
		String foods = "Your sheepdog eats drumsticks, meat, ham, cottage sausage, steak, smoked sheep's cheese, or sheep's whey drink. Enjoy!";
		assertEquals("Here you are, a little Tatra sheepdog! " + foods, Translation.getText("en", "Proszę bardzo, mały owczarek podhalański! Twój owczarek żywi się udkiem, mięsem, szynką, kiełbasą swojską, stekiem, oscypek lub żyntycą. Ciesz się!"));
		assertEquals("Here you are, a little sheepdog! " + foods, Translation.getText("en", "Proszę bardzo oto mały owczarek! Twój owczarek żywi się udkiem, mięsem, szynką, kiełbasą swojską, stekiem, oscypek lub żyntycą. Ciesz się!"));
	}

	@Test
	public void currentArenaAndShopPricesArePreserved() {
		assertEquals("The entry fee is 100000 gold. If you want to fight, say #enter.", Translation.getText("en", "Wpisowe wynosi 100000 sztuk złota. Jeśli chcesz walczyć, powiedz #wejście."));
		String sign = Translation.getText("en", " -- Skupuję -- \n buty żelazne\t 90\n złote buty\t 1500\n buty cieni\t 2000\n buty kamienne\t 2500\n buty chaosu\t 4000\n buty z zielonego potwora\t 6000\n buty xenocyjskie\t 8000");
		assertTrue(sign.contains("iron boots\t 90"));
		assertFalse(sign.contains("1000\n"));
	}

	@Test
	public void fullConcatenatedGreetingsAreTranslated() {
		String source = "Witaj, widzę, że już zdobyłeś wystarczającą ilość doświadczenia poprzez walki z potworami, a zatem jesteś godzien przyjąć me nauki!";
		assertEquals("Welcome, I see you have gained enough experience fighting monsters, so you are worthy of my teachings!", Translation.getText("en", source));
		assertEquals(source, Translation.getText("pl", source));
	}

	@Test
	public void actualPouchRecipeMessageContainsTranslatedIngredients() {
		String source = "Dobra. Będę potrzebował 1 igła do skór, 2 skórzana nić, oraz 1 futro. Ponadto moja opłata wynosi 50000 money. Proszę, wróć, kiedy to będziesz miał.";
		String english = Translation.getText("en", source);
		assertTrue(english.startsWith("All right. I will need "));
		assertTrue(english.contains("50000 coins"));
		assertFalse(english.contains("igła"));
		assertFalse(english.contains("skórzana"));
		assertFalse(english, english.contains("futro"));
	}

	@Test
	public void psychicRepliesPreserveNicknamesAndHandleBothGenders() {
		assertEquals("Information about rat will cost 500. Would you like to pay?", Translation.getText("en", "Informacja o szczur będzie kosztować 500. Czy chciałabyś zapłacić?"));
		assertEquals("Zamknij, you killed a total of 3 rat. You defeated none alone and 3 in a group.", Translation.getText("en", "Zamknij, zabiłaś w sumie 3 szczur. Nie pokonałaś ani jednego w pojedynkę oraz 3 w grupie."));
	}

	@Test
	public void reboundOffersKeepNumbersAndSpecialGifts() {
		String source = "Mogę cofnąć twoją drogę po raz 3. Po tym odrodzeniu premia do każdego z limitów ATK, RATK i DEF wyniesie +24. Wyższe limity pozwalają wykorzystać wytrenowane umiejętności. Doświadczenie z potworów pozostanie na poziomie 100 procent wartości bazowej. Zachowam też dla ciebie dwa szczególne sztylety jako pamiątkę trzeciej podróży. Czy chcesz narodzić się ponownie?";
		String english = Translation.getText("en", source);
		assertTrue(english.contains("will be +24"));
		assertTrue(english.contains("100 percent of the base value"));
		assertTrue(english.contains("two special daggers"));
		assertTrue(english.endsWith("Would you like to be reborn?"));
	}

	@Test
	public void escapedOpeningKeywordsAreRealTranslationsNotComments() {
		assertEquals("We have already received enough food #offers. Thank you for helping.", Translation.getText("en", "#Zaoferowano nam już dość jedzenia, dziękuję za pomoc."));
		assertTrue(Translation.getText("en", "#Handluję narzędziami, ale nie mam szpulek. Są dla mnie zbyt skomplikowane do zrobienia. Spróbuj u krasnali.").startsWith("I #trade"));
	}

	@Test
	public void amountDependentNpcGrammarDoesNotLeakPolishWords() {
		assertEquals("Woof! Here is your angelica tincture!", Translation.getText("en", "Hau! Oto jest twoje nalewka litworowa!"));
		assertEquals("Woof! Here are your angelica tincture!", Translation.getText("en", "Hau! Oto są twoje nalewka litworowa!"));
	}

	@Test
	public void formattedNicknamesRemainOpaque() {
		assertEquals("Hey, Zamknij! You cannot run around my archery range for free.", Translation.getText("en", "Hej Zamknij! Nie możesz sobie biegać po mojej strzelnicy za darmo."));
	}

	@Test
	public void translatedHintsFollowCurrentGameRecipesNotOldUpstreamDialogue() {
		String polish = "Jeśli potrzebujesz #olejku, przynieś mi dwa dorsze na każdą buteleczkę. Powiedz na przykład #'zrób olejek' albo #'przygotuj olejek'. Gotowe zlecenie odbierzesz słowem #przypomnij.";
		String english = Translation.getText("en", polish);
		assertTrue(english.contains("two cod"));
		assertTrue(english.contains("#'make oil'"));
		assertTrue(english.contains("#remind"));
		assertFalse(english.contains("signposts"));
		assertEquals(polish, Translation.getText("pl", polish));
	}

	@Test
	public void directionsAndLocationsReflectPolanieOnLineChanges() {
		assertTrue(Translation.getText("en", "Olbrzymy mieszkają w jaskiniach na wschód stąd. Powodzenia w zabijaniu tych bestii ...").contains("east"));
		assertTrue(Translation.getText("en", "W dzisiejszych czasach samorodki można znaleźć tylko w górach Ados oraz kopalni w Zakopanem. Nie mam pojęcia czy ten obszar jest ucywilizowany...").contains("mine in Zakopane"));
		assertEquals("Tatra scrolls take you to Zakopane instantly. A clever way out of a dangerous situation!", Translation.getText("en", "Tatrzańskie zwoje zabierają natychmiast do Zakopanego. Pomysłowe wyjście z niebezpiecznej sytuacji!"));
	}

	@Test
	public void dialogueTemplatesPreserveNamesPricesAndCanonicalDescriptions() {
		assertEquals("You see Zamknij, a dedicated zoologist.", Translation.getText("en", "Oto Zamknij, oddany zoolog"));
		assertEquals("In order to board the ferry, you have to pay 5000 gold. Do you want to pay?", Translation.getText("en", "Aby wejść na prom musisz zapłacić 5000 złota. Czy chcesz zapłacić?"));
		assertEquals("make oil", Translation.getText("en", "zrób olejek"));
	}

	@Test
	public void potionShopTranslatesItsComposedPriceListAndPreservesAmounts() {
		assertEquals("I buy mandrake for 300, and deadly poison for 1000\n\nI also sell small potion for 150, and mega potion for 1650",
			Translation.getText("en", "Skupuję mandragora za 300, oraz śmiertelna trucizna za 1000\n\nSprzedaję również mały eliksir za 150, oraz wielki eliksir za 1650"));
		assertEquals("greater potion for 250", Translation.getText("en", "duży eliksir za 250"));
	}

	@Test
	public void followupTranslatesItsAuthoredPrefixButNotThePlayersNameInAWarning() {
		assertEquals("Who, me? I do not have much to say about myself. Who else would you like to know about?",
			Translation.getText("en", "Kto ja? Nie mam wiele do powiedzenia o sobie. Kto jeszcze chciałbyś wiedzieć?"));
		assertEquals("Hey Zamknij {0}! Do not push others!", Translation.getText("en", "Hej Zamknij {0}! Nie pchaj innych!"));
	}

	@Test
	public void anchoredFerryCountdownsKeepTheSecondsExact() {
		String[][] cases = {
			{"na wyspie", "at the island"}, {"na pirackiej wyspie", "at the pirate island"},
			{"w Krakowie", "in Krakow"}, {"w Warszawie", "in Warsaw"}
		};
		for (String[] row : cases) {
			assertEquals("The ferry is anchored " + row[1] + ". This will take 120 seconds.",
				Translation.getText("en", "Prom jest zakotwiczony " + row[0] + ". Zajmie to 120."));
		}
	}

	private Map<String,String> read(String file) throws IOException {
		Map<String,String> result=new LinkedHashMap<>();
		InputStream stream=getClass().getClassLoader().getResourceAsStream("data/languages/"+file);
		assertNotNull(file,stream);
		try(BufferedReader reader=new BufferedReader(new InputStreamReader(stream,"UTF-8"))) {
			String line;
			while((line=reader.readLine())!=null) {
				if(line.isEmpty()||line.startsWith("#"))continue;
				int split=-1;boolean escape=false;
				for(int i=0;i<line.length();i++) {
					char value=line.charAt(i);
					if(value=='='&&!escape){split=i;break;}
					escape=value=='\\'&&!escape;
				}
				assertTrue(file+": missing separator",split>0);
				result.put(decode(line.substring(0,split)),decode(line.substring(split+1)));
			}
		}
		return result;
	}
	private String decode(String source) {
		StringBuilder result=new StringBuilder();
		for(int i=0;i<source.length();i++) {
			char c=source.charAt(i);
			if(c=='\\'&&i+1<source.length()) {
				c=source.charAt(++i);
				if(c=='n')c='\n';else if(c=='r')c='\r';else if(c=='t')c='\t';
			}
			result.append(c);
		}
		return result.toString();
	}
	private Map<String,String> allSpanish() throws IOException {
		Map<String,String> result=read("es.txt");
		try(BufferedReader reader=new BufferedReader(new InputStreamReader(getClass().getClassLoader().getResourceAsStream("data/languages/es-index.txt"),"UTF-8"))) {
			String line;
			while((line=reader.readLine())!=null)if(!line.trim().isEmpty()&&!line.startsWith("#"))result.putAll(read(line.trim()));
		}
		return result;
	}
	private Set<String> parameters(String text) {
		Set<String> result=new HashSet<>();Matcher matcher=Pattern.compile("\\{(?:(?:item|number):)?(\\d+)\\}").matcher(text);
		while(matcher.find())result.add(matcher.group(1));return result;
	}
	@Test public void allCompletedRegionalNpcSourcesHaveSpanishTranslations() throws Exception {
		Map<String,String> spanish=allSpanish();
		for(String file:Arrays.asList("en-npcs-ados.txt","en-npcs-regions.txt","en-npcs-composed.txt"))for(String source:read(file).keySet())assertTrue(source,spanish.containsKey(source));
	}
	@Test public void savedNpcSourcesRemainExactAndParametersRemainIntact() throws Exception {
		Set<String> verified=new HashSet<>();
		for(String file:Arrays.asList("en-npcs-ados.txt","en-npcs-regions.txt","en-npcs-composed.txt","en-keywords.txt"))verified.addAll(read(file).keySet());
		for(String file:Arrays.asList("es-npcs-ados.txt","es-npcs-regions.txt","es-npcs-composed.txt"))for(Map.Entry<String,String> entry:read(file).entrySet()) {
			assertTrue(entry.getKey(),verified.contains(entry.getKey()));
			assertFalse(entry.getValue().isEmpty());
			assertFalse(entry.getKey().contains("tokens truncated"));
			assertFalse(entry.getValue().contains("tokens truncated"));
			assertEquals(entry.getKey(),parameters(entry.getKey()),parameters(entry.getValue()));
		}
	}
	@Test public void rawNicknamesAreNotTranslatedAsItems() throws Exception {
		Map<String,String> composed=read("es-npcs-composed.txt");
		assertEquals("¡Eh, {0}! No puedes corretear gratis por mi campo de tiro.",composed.get("Hej {0}! Nie możesz sobie biegać po mojej strzelnicy za darmo."));
		String source="{0}, zabiłaś w sumie {1} {2}. Nie pokonałaś ani jednego w pojedynkę oraz {4} w grupie.";
		String text=composed.get(source);
		assertNotNull(text);assertTrue(text.startsWith("{0},"));assertTrue(text.contains("{item:2}"));assertFalse(text.contains("{item:0}"));
	}
	@Test public void executableObservationCommandIsNotLocalized() throws Exception {
		Map<String,String> regional=read("es-npcs-regions.txt");
		String source="Na arenie walczą: {0}. Wybierz gracza w oknie obserwacji albo wpisz: obserwuj {1}.";
		assertTrue(regional.get(source).endsWith("obserwuj {1}."));
	}
	@Test public void explicitKeywordAliasesMatchSpanishWordOrder() throws Exception {
		Map<String,String> ados=read("es-npcs-ados.txt");
		assertEquals("pergaminos",ados.get("zwoje"));
		assertEquals("mágicos",ados.get("magiczne"));
		assertEquals("personas amables",ados.get("fajnych ludzi"));
		assertEquals("comida deliciosa",ados.get("przepyszne jedzenie"));
	}

	@Test public void equipmentAndInteractionErrorsTranslate() {
		check("Nie posiadasz zbyt wiele zwoi do zapisania.", "You do not have enough scrolls to mark.");
		check("Przedmiot jest zbyt daleko.", "The item is too far away.");
		check("Jedzenie jest zbyt daleko.", "The food is too far away.");
		check("Eliksir jest zbyt daleko.", "The potion is too far away.");
		check("Nie możesz zabrać wyposażenia z cudzej skrzyni zadania.",
				"You cannot take equipment from another player's quest chest.");
		check("Twoja oferta została zablokowana. Możesz anulować wymianę jeżeli chcesz coś zmienić.",
				"Your offer is locked. You can cancel the trade if you want to change something.");
		check("Twoja grupa jest w komplecie.", "Your group is full.");
		check("Nie ma tam miejsca.", "There is no room there.");
	}

	@Test public void capturedPlayerAndPetNamesRemainLiteral() {
		check("Ten przedmiot jest chroniony przez miecz", "This item is protected by miecz");
		check("Nie znaleziono jabłko.", "jabłko was not found.");
		check("Nie masz miecz", "You do not have miecz");
		check("jabłko nie jest ignorowany przez Ciebie.", "You are not ignoring jabłko.");
		check("Nie możesz wziąć przedmiotów ze skrzyni w banku miecz.",
				"You cannot take items from miecz's bank chest.");
	}

	@Test public void questRequirementsAndServicesTranslate() {
		check("Ukończ zadanie: ZZQuest (tak)", "Complete the quest: ZZQuest (yes)");
		check("Ukończ zadanie: ZZQuest (nie)", "Complete the quest: ZZQuest (no)");
		check("Pokonaj samodzielnie: ZZCreature (0/1)", "Defeat alone: ZZCreature (0/1)");
		check("Wybierz konkretny przedmiot w otwartym oknie ulepszania.",
				"Choose a specific item in the upgrade window.");
		check("Wróć z przedmiotem potrzebnym do ukończenia zlecenia.",
				"Come back with the item needed to complete the order.");
		check("Najpierw musisz ukończyć wcześniejsze zadania.",
				"You must complete the earlier quests first.");
	}

	@Test public void itemConditionIsTranslatedInsideTheFullDescription() {
		check("ZZDescription Jest nieużywany.", "ZZDescription It is unused.");
		check("ZZDescription Jest bardzo zużyty.", "ZZDescription It is very worn.");
		check("Zapisane miejsce w pierścieniu jest uszkodzone. Kamień stracił ten zapis i trzeba wskazać mu nowe miejsce.",
				"The location saved in the ring is corrupted. The stone has lost this record and needs a new location.");
		check("Portal utworzony przez kamień słabnie, odczuwasz wrażenie potrzeby powrotu do swojego świata!",
				"The portal created by the stone is weakening. You feel the need to return to your own world!");
	}

	private static void check(String source, String expected) {
		assertEquals(source, expected, Translation.getText("en", source));
		assertEquals(source, source, Translation.getText("pl", source));
	}

	@Test public void healerRepairerAndSellerRepliesTranslate() {
		check(new String[][] {
			{"Mogę #wyleczyć poniesione rany w walce.", "I can #heal the wounds you suffered in battle."},
			{"Mogę Ci #naprawić ten przedmiot.", "I can #repair this item for you."},
			{"Dobrze w czym jeszcze mogę pomóc?", "All right, what else can I help you with?"},
			{"Dobrze. W czym jeszcze mogę tobie pomóc?", "All right. What else can I help you with?"}
		});
		assertEquals("ulecz", Translation.getOriginalKeyword("en", "heal"));
	}

	@Test public void outfitWarningsAndCancellationRepliesTranslate() {
		check(new String[][] {
			{"Jesteś pewien? Stracisz swój specjalny strój.", "Are you sure? You will lose your special outfit."},
			{"Ok, jak jeszcze mogę Ci pomóc?", "OK, how else can I help you?"},
			{"Dobrze w czym mogę jeszcze pomóc?", "All right, how else can I help you?"}
		});
	}

	@Test public void sharedConstructionRepliesTranslateAndKeepTopicLinks() {
		check(new String[][] {
			{"Jeszcze raz dziękuję za pomoc. Robimy #progres. Miejmy nadzieję, że skończymy na czas.", "Thank you again for your help. We are making #progress. Let us hope we finish on time."},
			{"Przepraszam, jestem w tej chwili bardzo zajęty, próbując zakończyć ten #projekt na czas. Prosiłbym cię o pomoc, ale wydajesz się być bardzo #niedoświadczony.", "Sorry, I am very busy trying to finish this #project on time. I would ask for your help, but you seem very #inexperienced."},
			{"Dziękuję za pomoc! W tej chwili już nie będę ci przeszkadzać. Sprawdź ponownie jutro.", "Thank you for your help! I will not trouble you any further for now. Check again tomorrow."},
			{"Dzięki twojej pomocy otrzymaliśmy cały potrzebny materiał. W krótkim czasie zakończymy budowę. Sprawdź ponownie wkrótce.", "Thanks to your help, we have received all the materials we need. We will finish construction soon. Check again shortly."},
			{"Och dziękuje. Jakie przedmioty możesz mi dostarczyć?", "Oh, thank you. Which items can you bring me?"},
			{"Dziękuję za pomoc. Ale nie potrzebujemy tego przedmiotu. Czy jest jeszcze coś z listy potrzebnych pozycji, które chciałbyś przynieść?", "Thank you for your help, but we do not need that item. Is there anything else on the list of required items that you would like to bring?"}
		});
		assertEquals("progres", Translation.getOriginalKeyword("en", "progress"));
	}

	private void check(String[][] rows) {
		for (String[] row : rows) {
			check(row[0], row[1]);
		}
	}

	@Test public void semosInformationTranslatesPiecesBeforeJoiningTheParagraph() throws Exception { check(CreatureInfo.class); }
	@Test public void zakopaneInformationTranslatesPiecesBeforeJoiningTheParagraph() throws Exception { check(CreatureInfoZ.class); }
	private void check(Class<?> type) throws Exception {
		Map<Double,String> probabilities=Collections.singletonMap(0.0,"zawsze %s");
		Map<Integer,String> amounts=Collections.singletonMap(1,"%a");
		Map<Double,String> danger=Collections.singletonMap(0.0,"%s nie stanowi dla Ciebie wyzwania.");
		Object info=type.getConstructor(Map.class,Map.class,Map.class,String[].class,String[].class,String[].class,String[].class,String[].class,String[].class)
			.newInstance(probabilities,amounts,danger,new String[]{"O, tak. Znam stwory zwane %s!"},new String[]{"Odradzają się %1 po swojej śmierci"},
				new String[]{"Mają przy sobie %1."},new String[]{"Nie wiem czy coś noszą."},new String[]{"Widziałem ich %1."},
				new String[]{"Nie mam pojęcia, gdzie możesz znaleźć potwora zwanego %1."});
		DefaultCreature rat=null;
		for(DefaultCreature creature:SingletonRepository.getEntityManager().getDefaultCreatures())if("szczur".equals(creature.getCreatureName()))rat=creature;
		assertNotNull(rat);
		Player player=PlayerTestHelper.createPlayer("Zamknij");player.setLanguage("en");
		String method=type==CreatureInfo.class?"getCreatureInfo":"getCreatureInfoZ";
		String english=(String)type.getMethod(method,Player.class,DefaultCreature.class,int.class,int.class,boolean.class).invoke(info,player,rat,1,1,true);
		assertTrue(english,english.startsWith("Oh, yes. I know creatures called rat! Rat is no challenge for you. "));
		assertFalse(english,english.matches(".*[ąćęłńóśźż].*"));
		assertFalse(english,english.contains("%1"));assertFalse(english,english.contains("%s"));
		assertEquals("szczur",rat.getCreatureName());
		player.setLanguage("pl");
		String polish=(String)type.getMethod(method,Player.class,DefaultCreature.class,int.class,int.class,boolean.class).invoke(info,player,rat,0,0,false);
		assertEquals("O, tak. Znam stwory zwane szczur! Szczur nie stanowi dla Ciebie wyzwania. ",polish);
		Object nameFirstInfo = type.getConstructor(Map.class, Map.class, Map.class,
						String[].class, String[].class, String[].class, String[].class, String[].class, String[].class)
						.newInstance(probabilities, amounts, danger, new String[]{"%s"},
										new String[0], new String[0], new String[0], new String[0], new String[0]);
		player.setLanguage("en");
		String startsWithName=(String)type.getMethod("getCreatureBasicInfo",Player.class,DefaultCreature.class).invoke(nameFirstInfo,player,rat);
		assertTrue(startsWithName, startsWithName.startsWith("Rat "));
	}
}
