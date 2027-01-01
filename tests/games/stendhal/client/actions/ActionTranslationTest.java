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
package games.stendhal.client.actions;

import static org.junit.Assert.*;

import java.lang.reflect.*;
import java.lang.reflect.Field;
import java.util.*;

import org.junit.*;

import games.stendhal.client.*;
import games.stendhal.client.gui.*;
import games.stendhal.client.gui.chatlog.EventLine;
import games.stendhal.client.gui.wt.core.WtWindowManager;
import games.stendhal.client.sound.facade.SoundSystemFacade;
import games.stendhal.common.NotificationType;
import utilities.MemoryClientPersistence;

public class ActionTranslationTest {
	private Field preferences;
	private Object previousPreferences;
	private UserInterface previousUi;
	private MemoryClientPersistence persistence;
	private final List<EventLine> events=new ArrayList<>();
	@Before public void captureTranslatedActionMessages() throws Exception {
		persistence=new MemoryClientPersistence();
		preferences=WtWindowManager.class.getDeclaredField("properties");preferences.setAccessible(true);
		previousPreferences=preferences.get(WtWindowManager.getInstance());
		Properties selected=new Properties();selected.setProperty("config."+ClientLanguage.PROPERTY,"en");
		preferences.set(WtWindowManager.getInstance(),selected);
		previousUi=ClientSingletonRepository.getUserInterface();
		final SoundSystemFacade sound=(SoundSystemFacade)Proxy.newProxyInstance(SoundSystemFacade.class.getClassLoader(),
			new Class<?>[]{SoundSystemFacade.class},(proxy,method,args)->{
				if(method.getName().equals("getGroupNames"))return Collections.emptyList();
				if(method.getName().equals("getVolume"))return 0.5f;
				throw new AssertionError("Audio device must not be changed by an invalid command: "+method.getName());
			});
		ClientSingletonRepository.setUserInterface(new MockUserInterface(){
			@Override public SoundSystemFacade getSoundSystemFacade(){return sound;}
			@Override public void addEventLine(EventLine event){events.add(event);}
		});
	}
	@After public void restoreClient() throws Exception {
		ClientSingletonRepository.setUserInterface(previousUi);
		preferences.set(WtWindowManager.getInstance(),previousPreferences);persistence.close();
	}
	@Test public void missingValueShowsEnglishHelpWithErrorColour() {
		assertTrue(new VolumeAction().execute(new String[]{"master",null},""));
		assertEquals("Use /volume for help.",events.get(0).getText());
		assertEquals(NotificationType.ERROR,events.get(0).getType());
	}
	@Test public void invalidNumberRemainsVerbatimInsideEnglishError() {
		new VolumeAction().execute(new String[]{"master","Witaj.{0}"},"");
		assertEquals("Witaj.{0} is not a valid number.",events.get(0).getText());
		assertEquals(NotificationType.ERROR,events.get(0).getType());
	}
	@Test public void unknownGroupTranslatesBothNoticesWithoutTranslatingItsName() {
		new VolumeAction().execute(new String[]{"Zamknij","75"},"");
		assertEquals("There is no sound group named \"Zamknij\".",events.get(0).getText());
		assertEquals("Enter \"/volume show\" to see the list of groups.",events.get(1).getText());
		assertEquals(NotificationType.NORMAL,events.get(0).getType());
	}
	@Test public void polishErrorsRemainUnchanged() throws Exception {
		((Properties)preferences.get(WtWindowManager.getInstance())).setProperty("config."+ClientLanguage.PROPERTY,"pl");
		new VolumeAction().execute(new String[]{"master",null},"");
		assertEquals("Użyj /volume dla pomocy.",events.get(0).getText());
	}
	@Test public void volumeHelpUsesEnglishAndPreservesTheMasterValue() {
		new VolumeAction().execute(new String[]{null,null},"");
		assertEquals("Use /volume <name> <value> to adjust the volume.",events.get(0).getText());
		assertEquals("<name> is an entry from the list below. \"master\" controls the overall volume.",events.get(1).getText());
		assertEquals("<value> ranges from 0 to 100, but can be set higher.",events.get(2).getText());
		assertEquals("master -> 50",events.get(3).getText());
	}

	@Test public void javaHelpTranslatesEveryLineAndRetainsExecutableCommandTokens() throws Exception {
		assertTrue(new HelpAction().execute(new String[0], ""));
		List<String> english = new ArrayList<String>();
		for (EventLine event : events) {
			assertEquals(NotificationType.CLIENT, event.getType());
			english.add(event.getText());
		}
		assertEquals("For more information, visit #https://polanieonline.eu", english.get(0));
		assertEquals("These are the most commonly used commands:", english.get(1));
		assertTrue(english.contains("- /tell <player> <message> \tSend a private message to <player>"));
		((Properties) preferences.get(WtWindowManager.getInstance())).setProperty("config." + ClientLanguage.PROPERTY, "pl");
		for (int i = 0; i < events.size(); i++) {
			String polish = events.get(i).getText();
			if (!polish.equals("* SUPPORT:") && !polish.equals("* STATUS:")) {
				assertFalse("Untranslated help: " + polish, polish.equals(english.get(i)));
			}
			if (polish.startsWith("- /")) {
				assertEquals(polish.split(" ")[1], english.get(i).split(" ")[1]);
			}
		}
		assertEquals("Oto najczęściej używane komendy:", events.get(1).getText());
	}

	@Test public void helpTranslationDoesNotRewritePlayerChat() {
		EventLine chat = new EventLine("Zamknij", "Oto najczęściej używane komendy:", NotificationType.NORMAL);
		assertEquals("Oto najczęściej używane komendy:", chat.getText());
		assertEquals("Zamknij", chat.getHeader());
	}

	private List<String> translatedGmHelp(String section) throws Exception {
		assertTrue(new GMHelpAction().execute(new String[]{section}, ""));
		List<String> english = new ArrayList<String>();
		for (EventLine event : events) {
			english.add(event.getText());
			assertFalse("Polish text in help: " + event.getText(), event.getText().matches(".*[ąćęłńóśźż].*"));
		}
		((Properties) preferences.get(WtWindowManager.getInstance())).setProperty("config." + ClientLanguage.PROPERTY, "pl");
		for (int i = 0; i < events.size(); i++) {
			String polish = events.get(i).getText();
			if (polish.startsWith("- /")) assertEquals(polish.split(" ")[1], english.get(i).split(" ")[1]);
			java.util.regex.Matcher script = java.util.regex.Pattern.compile("#[A-Za-z]+\\.class").matcher(polish);
			while (script.find()) assertTrue(english.get(i), english.get(i).contains(script.group()));
		}
		return english;
	}

	@Test public void gmOverviewExplainsAdministrationInEnglishWithoutRenamingCommands() throws Exception {
		List<String> lines = translatedGmHelp(null);
		assertEquals("These are the most commonly used commands for administrators and GMs:", lines.get(1));
		assertTrue(lines.contains("- /jail <player> <minutes> <reason>"));
		assertTrue(lines.contains("\t\tSummon the specified item or creature. Eligible equipment receives a random rarity unless rarity is specified."));
	}

	@Test public void alterHelpTranslatesInstructionsButPreservesTheLiteralExample() throws Exception {
		List<String> lines = translatedGmHelp("alter");
		assertEquals("/alter <player> <attribute> <mode> <value>", lines.get(0));
		assertTrue(lines.contains("\t\t- For example: #'/alter testplayer outfit set 151010301'"));
	}

	@Test public void scriptHelpTranslatesLegacyJavaWordingAndPreservesScriptNames() throws Exception {
		List<String> lines = translatedGmHelp("script");
		assertEquals("Usage: /script [-list|-load|-unload|-execute] [parameters]", lines.get(0));
		assertTrue(lines.contains("#/script #LogoutPlayer.class #player : Log a player out of the game."));
	}
}
