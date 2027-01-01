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
package games.stendhal.client;

import static org.junit.Assert.*;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.Queue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import games.stendhal.client.gui.UserInterface;
import games.stendhal.client.gui.chatlog.EventLine;
import games.stendhal.client.gui.wt.core.WtWindowManager;
import games.stendhal.common.NotificationType;
import marauroa.client.ClientFramework;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPObject;
import marauroa.common.net.message.MessageS2CPerception;
import marauroa.common.net.message.TransferContent;
import utilities.MemoryClientPersistence;

public class ClientLanguageStartupChoiceTest {
	private Field preferences;
	private Object previousPreferences;
	private Field playerField;
	private Object previousPlayer;
	private ClientFramework previousFramework;
	private final List<RPAction> sent = new ArrayList<RPAction>();
	private MemoryClientPersistence persistence;
	private Object previousPendingLanguage;
	private Object previouslySubmitted;

	@Before public void isolateSession() throws Exception {
		persistence = new MemoryClientPersistence();
		preferences = WtWindowManager.class.getDeclaredField("properties");
		preferences.setAccessible(true);
		previousPreferences = preferences.get(WtWindowManager.getInstance());
		preferences.set(WtWindowManager.getInstance(), new Properties());
		playerField = UserContext.class.getDeclaredField("player");
		playerField.setAccessible(true);
		previousPlayer = playerField.get(UserContext.get());
		playerField.set(UserContext.get(), null);
		previousFramework = ClientSingletonRepository.getClientFramework();
		ClientSingletonRepository.setClientFramework(new RecordingFramework());
		previousPendingLanguage = pendingField().get(null);
		previouslySubmitted = submittedField().get(null);
		clearPendingChoice();
	}

	@After public void restoreSession() throws Exception {
		pendingField().set(null, previousPendingLanguage);
		submittedField().set(null, previouslySubmitted);
		ClientSingletonRepository.setClientFramework(previousFramework);
		playerField.set(UserContext.get(), previousPlayer);
		preferences.set(WtWindowManager.getInstance(), previousPreferences);
		persistence.close();
	}

	@Test public void persistsExplicitChoiceBeforeAnyLoginOrClientQuit() throws Exception {
		ClientLanguage.choose("en");
		assertEquals("en", persistence.savedPreferences().getProperty("config." + ClientLanguage.PROPERTY));
		assertTrue(sent.isEmpty());
	}

	@Test public void sendsExplicitStartupChoiceOnceAndKeepsItUntilAcknowledged() {
		ClientLanguage.choose("en");
		assertEquals("en", ClientLanguage.getLanguage());
		assertTrue(sent.isEmpty());
		RPObject profile = profile("pl");
		ClientLanguage.synchronize(profile);
		assertEquals("en", ClientLanguage.getLanguage());
		assertEquals(1, sent.size());
		assertEquals("language", sent.get(0).get("type"));
		assertEquals("en", sent.get(0).get("target"));
		ClientLanguage.synchronize(profile);
		assertEquals("en", ClientLanguage.getLanguage());
		assertEquals(1, sent.size());
		profile.put("language", "en");
		ClientLanguage.synchronize(profile);
		assertEquals(1, sent.size());
		profile.put("language", "pl");
		ClientLanguage.synchronize(profile);
		assertEquals("pl", ClientLanguage.getLanguage());
	}

	@Test public void followsServerProfileWithoutAnExplicitStartupChoice() throws Exception {
		((Properties) preferences.get(WtWindowManager.getInstance())).setProperty("config." + ClientLanguage.PROPERTY, "en");
		ClientLanguage.synchronize(profile("pl"));
		assertEquals("pl", ClientLanguage.getLanguage());
		assertTrue(sent.isEmpty());
		ClientLanguage.synchronize(profile("en"));
		assertEquals("en", ClientLanguage.getLanguage());
	}

	@Test public void mostRecentStartupChoiceWins() {
		ClientLanguage.choose("en");
		ClientLanguage.choose("pl");
		ClientLanguage.synchronize(profile("en"));
		assertEquals("pl", ClientLanguage.getLanguage());
		assertEquals(1, sent.size());
		assertEquals("pl", sent.get(0).get("target"));
	}

	@Test public void keepsExistingInGameActionAndServerAcknowledgmentFlow() throws Exception {
		playerField.set(UserContext.get(), profile("pl"));
		ClientLanguage.choose("en");
		assertEquals(1, sent.size());
		assertEquals("en", sent.get(0).get("target"));
		assertEquals("pl", ClientLanguage.getLanguage());
		ClientLanguage.synchronize(profile("en"));
		assertEquals("en", ClientLanguage.getLanguage());
		assertEquals(1, sent.size());
	}

	@Test public void retriesOnceForANewPlayerSessionWhenThePriorLoginNeverAcknowledged() {
		ClientLanguage.choose("en");
		ClientLanguage.synchronize(profile("pl"));
		assertEquals(1, sent.size());
		RPObject nextSession = profile("pl");
		ClientLanguage.synchronize(nextSession);
		assertEquals(2, sent.size());
		assertEquals("en", sent.get(1).get("target"));
		ClientLanguage.synchronize(nextSession);
		assertEquals(2, sent.size());
		assertEquals("en", ClientLanguage.getLanguage());
	}

	private RPObject profile(String language) {
		RPObject player = new RPObject();
		player.put("language", language);
		return player;
	}

	private void clearPendingChoice() throws Exception {
		// Keep session state isolated when this class runs with other client tests.
		pendingField().set(null, null);
		submittedField().set(null, null);
	}

	private Field pendingField() throws Exception {
		Field field = ClientLanguage.class.getDeclaredField("pendingStartupLanguage");
		field.setAccessible(true);
		return field;
	}

	private Field submittedField() throws Exception {
		Field field = ClientLanguage.class.getDeclaredField("startupLanguageSubmittedTo");
		field.setAccessible(true);
		return field;
	}

	private class RecordingFramework extends ClientFramework {
		@Override public void send(RPAction action) { sent.add(action); }
		@Override protected void onPerception(MessageS2CPerception message) { }
		@Override protected List<TransferContent> onTransferREQ(List<TransferContent> content) { return content; }
		@Override protected void onTransfer(List<TransferContent> content) { }
		@Override protected void onAvailableCharacters(String[] characters) { }
		@Override protected void onServerInfo(String[] info) { }
		@Override protected void onPreviousLogins(List<String> logins) { }
		@Override protected String getGameName() { return "test"; }
		@Override protected String getVersionNumber() { return "test"; }
	}

	private final List<EventLine> received = new ArrayList<EventLine>();
	private UserInterface previousInterface;
	private Queue<Runnable> tasks;
	private StendhalClient client;

	@SuppressWarnings("unchecked")
	private void isolateClientDisplay() throws Exception {
		((Properties) preferences.get(WtWindowManager.getInstance())).setProperty("config." + ClientLanguage.PROPERTY, "en");
		previousInterface = ClientSingletonRepository.getUserInterface();
		ClientSingletonRepository.setUserInterface((UserInterface) Proxy.newProxyInstance(
				UserInterface.class.getClassLoader(), new Class<?>[] { UserInterface.class },
				(proxy, method, arguments) -> {
					if ("addEventLine".equals(method.getName())) received.add((EventLine) arguments[0]);
					return null;
				}));
		Field queue = GameLoop.class.getDeclaredField("temporaryTasks");
		queue.setAccessible(true);
		tasks = (Queue<Runnable>) queue.get(GameLoop.get());
		assertTrue("The game loop must be idle during the callback test", tasks.isEmpty());
		// The callback uses no instance fields. Avoid starting network/cache services.
		Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
		Field singleton = unsafeClass.getDeclaredField("theUnsafe");
		singleton.setAccessible(true);
		client = (StendhalClient) unsafeClass.getMethod("allocateInstance", Class.class)
				.invoke(singleton.get(null), StendhalClient.class);
	}

	@After public void restoreClientDisplay() throws Exception {
		if (client == null) {
			return;
		}
		ClientSingletonRepository.setUserInterface(previousInterface);
	}

	@Test public void displaysTranslatedSuccessAfterTheGameLoopRuns() throws Exception {
		isolateClientDisplay();
		client.onPreviousLogins(Arrays.asList("logowanie zakończyło się sukcesem dnia 2026-10-14 14:57 czasu serwera z 127.0.0.1"));
		assertTrue("The callback must stay queued", received.isEmpty());
		runCallback();
		assertEquals(1, received.size());
		assertEquals("Previous login succeeded on 2026-10-14 14:57 server time from 127.0.0.1", received.get(0).getText());
		assertEquals(NotificationType.SERVER, received.get(0).getType());
	}

	@Test public void warnsForPolishAndLegacyEnglishFailureMarkers() throws Exception {
		isolateClientDisplay();
		client.onPreviousLogins(Arrays.asList(
				"logowanie zakończyło się NIEPOWODZENIEM dnia 2026-10-14 14:57 czasu serwera z 127.0.0.1",
				"login FAILED on 2026-10-13 09:30 from 192.0.2.5"));
		runCallback();
		assertEquals(2, received.size());
		assertEquals(NotificationType.WARNING, received.get(0).getType());
		assertEquals("Previous login FAILED on 2026-10-14 14:57 server time from 127.0.0.1", received.get(0).getText());
		assertEquals(NotificationType.WARNING, received.get(1).getType());
	}

	@Test public void keepsPolishOutputAndOtherServerMessagesUnchanged() throws Exception {
		isolateClientDisplay();
		((Properties) getPreferences()).setProperty("config." + ClientLanguage.PROPERTY, "pl");
		String login = "logowanie zakończyło się sukcesem dnia 2026-10-14 14:57 czasu serwera z 127.0.0.1";
		client.onPreviousLogins(Arrays.asList(login));
		runCallback();
		assertEquals("Poprzednie " + login, received.get(0).getText());
		((Properties) getPreferences()).setProperty("config." + ClientLanguage.PROPERTY, "en");
		assertEquals("Wybierz postać", new EventLine("Someone", "Wybierz postać", NotificationType.SERVER).getText());
		assertEquals("Wybierz postać", new EventLine("Someone", "Wybierz postać", NotificationType.NORMAL).getText());
	}

	private Object getPreferences() {
		try { return preferences.get(WtWindowManager.getInstance()); }
		catch (IllegalAccessException error) { throw new AssertionError(error); }
	}

	private void runCallback() {
		Runnable callback = tasks.poll();
		assertNotNull("Previous login callback should enqueue one task", callback);
		callback.run();
		assertTrue(tasks.isEmpty());
	}
}
