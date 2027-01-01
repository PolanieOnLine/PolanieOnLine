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
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.*;

import org.junit.Test;

import games.stendhal.common.grammar.Grammar;

public class TranslationTest {
	@Test
	public void semosLibraryMapTitlesUseTheSelectedLanguage() {
		final String[][] maps = {
				{"Zamek Or'ril", "Or'ril Castle", "Castillo de Or'ril"},
				{"Droga do miasta Ados", "Road to Ados", "Camino a Ados"},
				{"Kopalnie Semos i miasto koboldów Wofol", "Semos Mines and the kobold city of Wofol",
						"Minas de Semos y ciudad kobold de Wofol"}
		};
		for (final String[] map : maps) {
			assertEquals(map[1], Translation.getText("en", map[0]));
			assertEquals(map[2], Translation.getText("es", map[0]));
			assertEquals(map[0], Translation.getText("pl", map[0]));
		}
	}

	@Test
	public void herbalistInstructionsAndRemainingIngredientsTranslateTheirLinks() {
		String greeting = "Witaj ponownie! Mogę cię #uleczyć. Jeśli masz dla mnie #składniki, podaj ich nazwy, a je przyjmę.";
		String en = Translation.getText("en", greeting);
		String es = Translation.getText("es", greeting);
		assertTrue(en, en.contains("#ingredients"));
		assertTrue(es, es.contains("#ingredientes"));
		assertEquals("składniki", Translation.getOriginalKeyword("en", "ingredients", en));
		assertEquals("składniki", Translation.getOriginalKeyword("es", "ingredientes", es));
		String remaining = "Dziękuję. Brakuje mi jeszcze 2 #polana. Jeśli masz coś z tej listy, podaj nazwę.";
		assertTrue(Translation.getText("en", remaining).startsWith("Thank you. I still need "));
		assertTrue(Translation.getText("es", remaining).startsWith("Gracias. Aún necesito "));
		assertEquals(remaining, Translation.getText("pl", remaining));
	}

	@Test
	public void dynamicCreatureTitlesAndCorpseMessagesAreTranslated() {
		assertEquals("Mist green dragon", Translation.getText("en", "mgielny zielony smok"));
		assertEquals("Elite Mist green dragon", Translation.getText("en", "Elitarny mgielny zielony smok"));
		assertEquals("You see a fresh djinn corpse. You can #search it to see what it contains.",
				Translation.getText("en", "Oto świeże zwłoki dżin. Możesz je #przeszukać, aby zobaczyć co zawierają."));
		assertEquals("mgielny zielony smok", Translation.getText("pl", "mgielny zielony smok"));
		assertEquals("Where", Translation.getText("en", "Gdzie"));
		assertEquals("You see Zamknij's fresh corpse, killed by Plecak. You can #search it to see what it contains.",
				Translation.getText("en", "Oto świeże zwłoki Zamknij, został zabity przez Plecak. Możesz je #przeszukać, aby zobaczyć co zawierają."));
		assertEquals("Carmen has your 5 greater potions ready. You can collect your order now.",
				Translation.getText("en", "Carmen ma już dla ciebie 5 sztuk dużego eliksiru. Możesz odebrać zamówienie."));
	}

	@Test public void repeatedQuestCountsTranslateNumbersAndMayorJournalEntries() {
		assertEquals("2 times", Translation.getText("en", "2 razy"));
		assertEquals("12 times", Translation.getText("en", "12 razy"));
		assertEquals("1 time", Translation.getText("en", "1 raz"));
		assertEquals("I have helped Semos 2 times so far.", Translation.getText("en", "Pomogłem Semos 2 razy do tej pory."));
		assertEquals("I have helped Kuźnice 12 times so far.", Translation.getText("en", "Pomogłam Kuźnicom 12 razy do tej pory."));
		assertEquals("2 razy", Translation.getText("pl", "2 razy"));
	}
	@Test public void translatedWindowTitlesKeepTheirNonBreakingSpaces() {
		assertEquals("<html>two-headed&nbsp;black&nbsp;dragon</html>",
				Translation.getText("en", "<html>dwugłowy&nbsp;czarny&nbsp;smok</html>"));
		assertEquals("<html>dwugłowy&nbsp;czarny&nbsp;smok</html>",
				Translation.getText("pl", "<html>dwugłowy&nbsp;czarny&nbsp;smok</html>"));
	}
	@Test public void cottageSausageNameIsConsistentAcrossFormsAndDescriptions() {
		assertEquals("cottage sausage", Translation.getText("en", "kiełbasa wiejska"));
		assertEquals("2 cottage sausages", Translation.getText("en", "2 sztuki kiełbasy wiejskiej"));
		assertEquals("You see a cottage sausage.", Translation.getText("en", "Oto kiełbasa wiejska."));
	}
	@Test public void defaultsToPolishAndNormalizesOnlySupportedLanguages() {
		assertEquals("pl", Translation.normalize(null));
		assertEquals("es", Translation.normalize(" ES "));
		assertEquals("pl", Translation.normalize("de"));
		assertEquals("en", Translation.normalize(" EN "));
		assertFalse(Translation.isSupported("../../en"));
		assertFalse(Translation.isSupported(""));
	}
	@Test public void usesExistingPolishAndNewEnglishDictionaries() {
		assertEquals("Rzadkość", Translation.getText(null, "Rarity"));
		assertEquals("Close", Translation.getText("en", "Zamknij"));
		assertEquals("Cerrar", Translation.getText("es", "Zamknij"));
		assertEquals("Brak tłumaczenia", Translation.getText("es", "Brak tłumaczenia"));
		assertEquals("strzała", Translation.getText("pl", "wooden arrow"));
	}
	@Test public void neverLosesMissingOrEmptyText() {
		assertEquals("Brak tłumaczenia", Translation.getText("en", "Brak tłumaczenia"));
		assertEquals("", Translation.getText("en", ""));
		assertNull(Translation.getText("en", null));
	}
	@Test public void templatesPreserveNamesNumbersAndTranslateOnlyExplicitItemArguments() {
		assertEquals("Hello, Zamknij!", Translation.getText("en", "Witaj, Zamknij!"));
		assertEquals("Money: 992550648", Translation.getText("en", "Pieniądze: 992550648"));
		assertEquals("I will pay you 4000 coins for leather cuirass. Will you sell it?",
				Translation.getText("en", "Dam ci 4000 monet za skórzany kirys. Sprzedajesz?"));
	}
	@Test public void htmlTranslationChangesDisplayTextButNeverAttributes() {
		assertEquals("<html><b title=\"Zamknij\">Close</b></html>",
				Translation.getText("en", "<html><b title=\"Zamknij\">Zamknij</b></html>"));
	}
	@Test public void escapedKeysAndJournalLinesRemainReadable() {
		assertEquals("a=b", Translation.unescape("a\\=b"));
		assertEquals("first\nsecond", Translation.unescape("first\\nsecond"));
		assertEquals(4, Translation.separator("a\\=b=value"));
		assertEquals("\t * Money: 15\r\n\t * Level: 2", Translation.getText("en", "\t * Pieniądze: 15\r\n\t * Poziom: 2"));
	}
	@Test public void polishTranslatedNpcLinksReturnTheirCanonicalKeyword() {
		assertEquals("pamięć", Translation.getKeywordLabel("pl", "memory"));
		assertEquals("memory", Translation.getOriginalKeyword("pl", "pamięć"));
		assertEquals("nieznane hasło", Translation.getOriginalKeyword("pl", "nieznane hasło"));
	}
	@Test public void explicitNpcAliasesHavePriorityOverWordsPairedFromDialogue() {
		assertEquals("sword", Translation.getKeywordLabel("en", "Miecz"));
		assertEquals("miecz", Translation.getOriginalKeyword("en", "Sword"));
		assertEquals("of Demons", Translation.getKeywordLabel("en", "Demonów"));
		assertEquals("magic", Translation.getKeywordLabel("en", "magiczne"));
		assertEquals("scrolls", Translation.getKeywordLabel("en", "zwoje"));
	}
	@Test public void sentenceContextPreservesCanonicalNpcTargetsDespiteUnrelatedCaptionCollisions() {
		String[][] cases = {
			{"Kontynuuj polowanie. Powiedz #załatwione, kiedy skończysz.", "done", "załatwione"},
			{"Najpierw zakończ obecne polowanie albo powiedz #rezygnuję. Przerwane zadanie nie daje nagrody.", "cancel", "rezygnuję"},
			{"Masz aktywne polowanie: wilk, 8 sztuk. Powiedz #załatwione lub #rezygnuję.", "cancel", "rezygnuję"},
			{"Słowo już padło. Teraz nie mnie masz przekonywać. Zakonnik czeka na murze w północnej części zamku od strony wschodniej, by przyjąć twoją #wartę. To on ma zobaczyć, czy wytrwasz przy obowiązku.", "watch", "wartę"},
			{"Mogę pokazać Tobie #mapę lub pokazać gdzie jest #bank, #biblioteka, #oberża, #świątynia, #kowal, #piekarnia, #publiczna #skrzynia lub gdzie jest stara #wioska.", "public chest", "publiczna skrzynia"}
		};
		for (String[] row : cases) {
			String rendered=Translation.getText("en",row[0]);
			assertEquals(row[0],row[2],Translation.getOriginalKeyword("en",row[1],rendered));
			assertEquals(row[2],Translation.getOriginalKeyword("en",row[1],"  "+rendered+"  "));
			assertEquals(row[2],Translation.getOriginalKeyword("en",row[1],"Journal\n"+rendered+"\n"));
		}
		assertEquals("Cancel", Translation.getOriginalKeyword("en", "Cancel", "A player said #Cancel."));
	}

	private static final Map<String,String> TEXTS=load();
	private static final int[] COUNTS={0,1,2,3,4,5,11,12,21,22,25,101,112};
	private static Map<String,String> load() {
		Map<String,String> result=new LinkedHashMap<>();
		List<String> catalogues=new ArrayList<>();catalogues.add("es.txt");
		try {catalogues.addAll(Files.readAllLines(Paths.get("data/languages/es-index.txt"),StandardCharsets.UTF_8));}
		catch(IOException error){throw new IllegalStateException(error);}
		for(String file:catalogues) {
			if(file.trim().isEmpty()||file.trim().startsWith("#"))continue;
			try(BufferedReader reader=new BufferedReader(new InputStreamReader(TranslationTest.class.getClassLoader().getResourceAsStream("data/languages/"+file),StandardCharsets.UTF_8))) {
				String line;while((line=reader.readLine())!=null){
					if(line.trim().isEmpty()||line.trim().startsWith("#"))continue;
					int split=-1;boolean escaped=false;
					for(int i=0;i<line.length();i++){if(line.charAt(i)=='='&&!escaped){split=i;break;}escaped=line.charAt(i)=='\\'&&!escaped;}
					if(split<1)throw new IllegalStateException(file+": malformed entry "+line);
					String key=decode(line.substring(0,split)),value=decode(line.substring(split+1));
					if(result.containsKey(key)&&!result.get(key).equals(value))throw new IllegalStateException("Conflicting form "+key);
					result.put(key,value);
				}
			}catch(IOException error){throw new IllegalStateException(error);}
		}
		return result;
	}
	private static String decode(String value){return value.replace("\\=","=").replace("\\#","#").replace("\\n","\n").replace("\\r","\r").replace("\\t","\t").replace("\\\\","\\");}
	private static String display(String source) {
		String exact=TEXTS.get(source);if(exact!=null)return exact;
		Matcher amount=Pattern.compile("^([0-9]+)( .+)$").matcher(source);
		if(amount.matches()) {
			String template=TEXTS.get("{number:0}"+amount.group(2));
			if(template!=null)return template.replace("{0}",amount.group(1));
		}
		return null;
	}
	private static Set<String> definitions(String kind,String tag)throws IOException {
		Set<String> names=new TreeSet<>();
		try(java.util.stream.Stream<Path> files=Files.walk(Paths.get("data/conf/"+kind))) {
			for(Path file:(Iterable<Path>)files.filter(p->p.toString().endsWith(".xml"))::iterator) {
				String xml=new String(Files.readAllBytes(file),StandardCharsets.UTF_8).replaceAll("(?s)<!--.*?-->","");
				Matcher matches=Pattern.compile("<"+tag+" name=\"([^\"]+)\"").matcher(xml);
				while(matches.find())names.add(matches.group(1).replace("&quot;","\"").replace("&amp;","&"));
			}
		}
		return names;
	}
	private static void quantityExists(String canonical,int count,String source) {
		String translated=display(source);
		assertNotNull("Missing form for "+canonical+", count "+count+": "+source,translated);
		if(source.startsWith(count+" "))assertTrue("Changed amount: "+source+" => "+translated,translated.startsWith(count+" "));
	}
	@Test public void everyCurrentItemHasAllActualQuantityAndTradeForms()throws Exception {
		Set<String> names = definitions("items", "item");
		assertFalse("No item definitions found", names.isEmpty());
		for(String name:names)for(int count:COUNTS){
			quantityExists(name,count,Grammar.quantityplnoun(count,name));
			quantityExists(name,count,Grammar.itemQuantityAccusative(count,name));
		}
	}
	@Test public void everyCurrentCreatureHasAllActualQuantityForms()throws Exception {
		Set<String> names=definitions("creatures","creature");assertEquals(641,names.size());
		for(String name:names)for(int count:COUNTS)quantityExists(name,count,Grammar.quantityplnounCreature(count,name));
	}
	@Test public void oneDoesNotAcquireAnIncorrectPlural() {
		assertEquals("cerveza",display("sok z chmielu"));
		assertEquals("3 botellas de cerveza",display(Grammar.quantityplnoun(3,"sok z chmielu")));
		assertEquals("1 manzana",display("1 jabłko"));
		assertEquals("1 moneda",display("1 money"));
		assertEquals("1 par de botas negras",display("1 czarne buty"));
		assertEquals("1 par de pantalones de vampiro",display("1 spodnie wampirze"));
		assertEquals("1 trozo de mineral de hierro",display("1 ruda żelaza"));
		assertEquals("serafín",display(Grammar.quantityplnounCreature(1,"serafin")));
		assertEquals("Baba Dżaga",display(Grammar.quantityplnounCreature(1,"Baba Dżaga")));
	}
	@Test public void quantitiesAgreeAcrossCompoundNamesAndAdjectives() {
		assertEquals("2 dragones negros de dos cabezas",display(Grammar.quantityplnounCreature(2,"dwugłowy czarny smok")));
		assertEquals("5 gigantes de hielo ancianos",display(Grammar.quantityplnounCreature(5,"lodowy starszy olbrzym")));
		assertEquals("22 grandes lobos feroces",display(Grammar.quantityplnounCreature(22,"wielki zły wilk")));
		assertEquals("3 capitanes elfos oscuros",display(Grammar.quantityplnounCreature(3,"elf ciemności kapitan")));
		assertEquals("12 armaduras de placas de acero mágicas",display(Grammar.quantityplnoun(12,"magiczna zbroja płytowa")));
		assertEquals("2 cascos de cota de malla mágicos",display(Grammar.quantityplnoun(2,"magiczny hełm kolczy")));
		assertEquals("5 huevos de pascua pequeños",display(Grammar.quantityplnoun(5,"małe jajo wielkanocne")));
	}
	@Test public void pairedAndMassNounsUseNaturalUnitsWithoutChangingTheirAmount() {
		assertEquals("2 pares de botas negras",display(Grammar.quantityplnoun(2,"czarne buty")));
		assertEquals("5 trozos de mineral de hierro negro",display(Grammar.quantityplnoun(5,"ruda czarnego żelaza")));
		assertEquals("3 madejas de hilo de mithril",display(Grammar.quantityplnoun(3,"przędza z mithrilu")));
		assertEquals("2 raciones de sopa de pescado",display(Grammar.quantityplnoun(2,"zupa rybna")));
		assertEquals("2 unidades de infantería blordrough",display(Grammar.quantityplnounCreature(2,"piechota blordrough")));
		assertEquals("5 serafines",display(Grammar.quantityplnounCreature(5,"serafin")));
	}

	@Test public void unsupportedJavaWarningPreservesVendorAndVmDetails() {
		String source="PolanieOnLine jest przeznaczona i testowana dla Oracle Java i OpenJDK. Używasz Zamknij TestVM {0}. Mogą wynikać problemy takie jak: czarny lub szary ekran.\n Jeżeli masz doświadczenie w programowaniu z JDK to zapraszamy do współpracy.";
		assertEquals("PolanieOnLine is designed and tested for Oracle Java and OpenJDK. You are using Zamknij TestVM {0}. You may encounter problems such as a black or gray screen.\n If you have JDK programming experience, you are welcome to contribute.",Translation.getText("en",source));
	}
	@Test public void englishProfileDeletionPreservesTheExactAccountAndHost() throws Exception {
		assertEquals("Your profile will be removed from the local account list.\nThis will not delete your account from any server.\nDo you want to remove the profile 'Zamknij@127.0.0.1'?",
				translate("en", "Zostanie usunięty twój profil z lokalnej listy kont.\nNie usunie to twojego konta z żadnego serwera.\nCzy chcesz usunąć profil 'Zamknij@127.0.0.1'?"));
	}

	@Test public void spanishTradeAndUpgradeTemplatesPreservePlayerNamesAndLevels() throws Exception {
		assertEquals("Oferta de Zamknij", translate("es", "Oferta Zamknij"));
		assertEquals("Nivel de mejora: +3 / +7", translate("es", "Poziom ulepszenia: +3 / +7"));
		assertEquals("ACEPTADO", translate("es", "ZAAKCEPTOWANE"));
	}

	@Test public void englishStatusAndProviderMessagesKeepNamesAndCounters() throws Exception {
		assertEquals("Steam login is only available on the official server.", translate("en", "Logowanie Steam jest dostępne tylko na oficjalnym serwerze."));
		assertEquals("Total: 1234567 coins", translate("en", "Łącznie: 1234567 coins"));
		assertEquals("Mining:\r\u00a017\r\u00a0(903)", translate("en", "Górnictwo:\r\u00a017\r\u00a0(903)"));
		assertEquals("Checking item...", translate("en", "Sprawdzanie przedmiotu..."));
	}

	@Test public void fullPrivacyNoticePreservesMarkupAndExplainsDataUseInBothLanguages() throws Exception {
		String source = privacyNotice();
		String english = translate("en", source);
		String spanish = translate("es", source);
		assertTrue(english, english.contains("We do NOT use"));
		assertTrue(spanish, spanish.contains("NO utilizamos"));
		assertTrue(english, english.contains("third parties"));
		assertTrue(spanish, spanish.contains("terceros"));
		assertEquals(tags(source), tags(english));
		assertEquals(tags(source), tags(spanish));
	}

	@Test public void settingsHintsTranslateTheirVisibleHtmlInBothLanguages() throws Exception {
		String source = "<html>Tłumaczenia są jeszcze uzupełniane.<br>Brakujący tekst pozostaje po polsku.</html>";
		assertEquals("<html>Translations are still being added.<br>Missing text stays in Polish.</html>", translate("en", source));
		assertEquals("<html>Las traducciones aún se están completando.<br>El texto que falta permanece en polaco.</html>", translate("es", source));
	}

	@Test public void generatedEmailWarningTranslatesItsInternalReasonWithoutAnEmailAddress() throws Exception {
		String source = "Nie podałeś adresu e-mail.\nAdres e-mail jest jedynym sposobem, w jaki administratorzy mogą kontaktować się z prawowitym właścicielem konta.\n"
				+ "Jeśli go nie dostarczysz, nie będziesz mógł uzyskać nowego hasła do tego konta, na przykład:\n"
				+ "- Zapomniałeś hasła.\n- Inny gracz w jakiś sposób dostaje hasło i zmienia je.\nCzy mimo to chcesz kontynuować?";
		String english = translate("en", source);
		assertTrue(english, english.startsWith("You did not enter an email address.\nEmail is the only way"));
		assertTrue(english, english.endsWith("Do you still want to continue?"));
		assertFalse(english, english.contains("Zapomniałeś"));
	}

	private static String tags(String html) { return html.replaceAll("(?s)>[^<]*<", "><"); }

	private String translate(String language, String source) throws Exception {
		Map<String, String> entries = new LinkedHashMap<String, String>();
		read(language + ".txt", entries, false);
		try (InputStream stream = resource(language + "-index.txt")) {
			if (stream != null) try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"))) {
				String file;
				while ((file = reader.readLine()) != null) if (!file.trim().isEmpty() && !file.startsWith("#")) read(file.trim(), entries, false);
			}
		}
		read(language + "-release-client.txt", entries, true);
		Class<?> catalogue = Class.forName("games.stendhal.common.Translation$Catalogue");
		Constructor<?> constructor = catalogue.getDeclaredConstructor(String.class, Map.class);
		constructor.setAccessible(true);
		Method translate = Translation.class.getDeclaredMethod("translate", catalogue, String.class, int.class);
		translate.setAccessible(true);
		return (String) translate.invoke(null, constructor.newInstance(language, entries), source, 0);
	}

	private InputStream resource(String file) { return getClass().getClassLoader().getResourceAsStream("data/languages/" + file); }

	private void read(String file, Map<String, String> entries, boolean required) throws Exception {
		try (InputStream stream = resource(file)) {
			if (required) assertNotNull("Missing release catalogue " + file, stream);
			if (stream == null) return;
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"))) {
				String line;
				while ((line = reader.readLine()) != null) {
					if (line.trim().isEmpty() || line.startsWith("#")) continue;
					int separator = Translation.separator(line);
					assertTrue(file + ": malformed catalogue entry", separator > 0);
					String key = Translation.unescape(line.substring(0, separator));
					String value = Translation.unescape(line.substring(separator + 1));
					assertFalse(file + ": blank translation", value.trim().isEmpty());
					if (!entries.containsKey(key)) entries.put(key, value);
				}
			}
		}
	}

	private static String privacyNotice() {
		return "<html><body><p><font size=\"-2\">Podczas logowania, informacje, które identyfikują twój komputer zostaną zapisane<br>"
				+ "w celu zapobiegnięcia nadużyciom (np. przy próbie odgadnięcia hasła w celu włamania się na konto<br>"
				+ "lub tworzeniu wielu kont w celu sprawiania problemów).</font></p>"
				+ "<p><font size=\"-2\">Ponadto wszystkie zdarzenia i akcje, które wydarzą się w grze-<br>"
				+ "(np. rozwiązywanie zadań, atakowanie potworów) będą zapisywane w logach.<br>"
				+ "Informacje te wykorzystywane będą w celu analizy luk oraz rzadko w sprawach nadużyć.</font></p><br>"
				+ "<p><font size=\"-2\">PolanieOnLine to niekomercyjny projekt spędzania czasu wolnego. NIE wykorzystujemy<br>"
				+ "Twoich danych do celów reklamowych oraz NIE udostępniamy ich osobom trzecim.</font></p></body></html>";
	}
}
