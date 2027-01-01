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
package games.stendhal.client.gui.login;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Window;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import games.stendhal.client.ClientLanguage;
import games.stendhal.client.gui.wt.core.WtWindowManager;
import games.stendhal.client.update.ClientGameConfiguration;
import utilities.MemoryClientPersistence;

public class LoginPresentationTest {
	private Field preferences;
	private Object previousPreferences;
	private MemoryClientPersistence persistence;
	private LookAndFeel previousLook;
	private JDialog source;

	@Before public void isolatePreferencesAndUseSystemStyle() throws Exception {
		persistence = new MemoryClientPersistence();
		preferences = WtWindowManager.class.getDeclaredField("properties");
		preferences.setAccessible(true);
		previousPreferences = preferences.get(WtWindowManager.getInstance());
		Properties properties = new Properties();
		properties.setProperty("config." + ClientLanguage.PROPERTY, "en");
		preferences.set(WtWindowManager.getInstance(), properties);
		previousLook = UIManager.getLookAndFeel();
		UIManager.setLookAndFeel(new javax.swing.plaf.metal.MetalLookAndFeel());
	}

	@After public void cleanup() throws Exception {
		SwingUtilities.invokeAndWait(() -> { if (source != null) source.dispose(); });
		preferences.set(WtWindowManager.getInstance(), previousPreferences);
		persistence.close();
		UIManager.setLookAndFeel(previousLook);
	}

	@Test public void loginPortErrorTranslatesItsStandaloneTitleAndBody() throws Exception {
		AtomicReference<String[]> captured = new AtomicReference<String[]>();
		SwingUtilities.invokeAndWait(() -> {
			source = new LoginDialog(null, null, false);
			field(source, "usernameField", JTextField.class).setText("Zamknij");
			field(source, "passwordField", JPasswordField.class).setText("Hasło123!");
			JTextField port = field(source, "serverPortField", JTextField.class);
			try { port.getDocument().remove(0, port.getDocument().getLength()); }
			catch (Exception error) { throw new AssertionError(error); }
			captureNextOption(captured);
			invoke(source, "loginButtonActionPerformed");
			assertEquals("Zamknij", field(source, "usernameField", JTextField.class).getText());
			assertArrayEquals("Hasło123!".toCharArray(), field(source, "passwordField", JPasswordField.class).getPassword());
		});
		assertNotNull(captured.get());
		assertEquals("Invalid port", captured.get()[0]);
		assertEquals("Invalid port number. Please try again.", captured.get()[1]);
	}
	@Test public void externalLoginStatusTranslatesEachUpdateAndPreservesTheVerificationCode() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			source = new LoginDialog(null, null, false);
			JLabel status = field(source,"externalStatusLabel",JLabel.class);
			String[][] messages = {{"Łączę się ze stroną...","Connecting to the website..."},
				{"Kod Google do wpisania na stronie: ABC0123456","Enter this Google code on the website: ABC0123456"},
				{"Logowanie do gry...","Logging in to the game..."},
				{"Nie udało się zalogować przez Steam.","Could not log in with Steam."}};
			for(String[] message:messages) {status.setText(message[0]);assertEquals(message[1],status.getText());}
		});
	}

	@Test public void createAccountPasswordMismatchTranslatesWithoutChangingInputs() throws Exception {
		AtomicReference<String[]> captured = new AtomicReference<String[]>();
		SwingUtilities.invokeAndWait(() -> {
			source = new CreateAccountDialog();
			field(source, "passwordField", JPasswordField.class).setText("Zamknij123!");
			field(source, "passwordretypeField", JPasswordField.class).setText("Different123!");
			captureNextOption(captured);
			invoke(source, "checkFields");
			assertArrayEquals("Zamknij123!".toCharArray(), field(source, "passwordField", JPasswordField.class).getPassword());
		});
		assertNotNull(captured.get());
		assertEquals("Passwords do not match", captured.get()[0]);
		assertEquals("The passwords do not match. Enter both passwords again.", captured.get()[1]);
	}

	@Test public void passwordWarningTranslatesItsChoiceButtonsUnderSystemStyle() throws Exception {
		AtomicReference<String[]> captured = new AtomicReference<String[]>();
		SwingUtilities.invokeAndWait(() -> {
			source = new CreateAccountDialog();
			field(source, "usernameField", JTextField.class).setText("Zamknij");
			field(source, "passwordField", JPasswordField.class).setText("Zamknij123!");
			field(source, "passwordretypeField", JPasswordField.class).setText("Zamknij123!");
			captureNextOption(captured);
			invoke(source, "checkFields");
		});
		assertNotNull(captured.get());
		assertEquals("Incorrect password", captured.get()[0]);
		assertEquals("Yes", captured.get()[2]);
		assertEquals("No", captured.get()[3]);
	}

	private void captureNextOption(AtomicReference<String[]> captured) {
		Timer timer = new Timer(20, null);
		timer.addActionListener(event -> {
			for (Window window : Window.getWindows()) if (window instanceof JDialog && window != source && window.isShowing()) {
				JOptionPane pane = optionPane((Container) window);
				if (pane != null) {
					Object[] options = pane.getOptions();
					captured.set(new String[] { ((JDialog) window).getTitle(), String.valueOf(pane.getMessage()),
							options == null ? "" : String.valueOf(options[0]), options == null ? "" : String.valueOf(options[1]) });
					timer.stop();
					if (options != null) pane.setValue(options[1]);
					window.dispose();
					return;
				}
			}
		});
		timer.start();
	}

	private JOptionPane optionPane(Container root) {
		for (Component child : root.getComponents()) {
			if (child instanceof JOptionPane) return (JOptionPane) child;
			if (child instanceof Container) { JOptionPane pane = optionPane((Container) child); if (pane != null) return pane; }
		}
		return null;
	}

	private static <T> T field(Object object, String name, Class<T> type) {
		try { Field field = object.getClass().getDeclaredField(name); field.setAccessible(true); return type.cast(field.get(object)); }
		catch (Exception error) { throw new AssertionError(error); }
	}

	private static void invoke(Object object, String method) {
		try { Method call = object.getClass().getDeclaredMethod(method); call.setAccessible(true); call.invoke(object); }
		catch (Exception error) { throw new AssertionError(error); }
	}

	@Test
	public void providersHaveIconsEqualWidthsAndIndependentActions() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final AtomicInteger google = new AtomicInteger();
			final AtomicInteger steam = new AtomicInteger();
			final ExternalLoginButtons panel = new ExternalLoginButtons(event -> google.incrementAndGet(), event -> steam.incrementAndGet());
			panel.setSize(214, 26);
			panel.doLayout();
			assertEquals("Google", panel.google.getText());
			assertEquals("Steam", panel.steam.getText());
			assertNotNull(panel.google.getIcon());
			assertNotNull(panel.steam.getIcon());
			assertEquals(14, panel.google.getIcon().getIconWidth());
			assertEquals(14, panel.steam.getIcon().getIconHeight());
			assertNull(panel.getBorder());
			assertEquals(panel.google.getWidth(), panel.steam.getWidth());
			assertTrue(panel.google.getX() + panel.google.getWidth() < panel.steam.getX());
			panel.google.doClick();
			assertEquals(1, google.get()); assertEquals(0, steam.get());
			panel.steam.doClick();
			assertEquals(1, steam.get());
		});
	}

	@Test
	public void loginDialogPlacesProvidersAbovePasswordLoginWithoutOverlaps() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			final LoginDialog dialog = new LoginDialog(null, null, false);
			try {
				final Container pane = dialog.getContentPane();
				final JButton google = findButton(pane, "Google");
				final JButton steam = findButton(pane, "Steam");
				final JButton login = findButton(pane, "Zaloguj do serwera");
				final Rectangle g = SwingUtilities.convertRectangle(google.getParent(), google.getBounds(), pane);
				final Rectangle s = SwingUtilities.convertRectangle(steam.getParent(), steam.getBounds(), pane);
				final Rectangle l = SwingUtilities.convertRectangle(login.getParent(), login.getBounds(), pane);
				assertEquals(g.y, s.y);
				assertEquals(g.width, s.width);
				assertFalse(g.intersects(s));
				assertTrue(g.y + g.height <= l.y);
				assertTrue(g.x > pane.getWidth() / 3);
				assertTrue(google.isEnabled());
				assertTrue(steam.isEnabled());
				dialog.setEnabled(false);
				assertFalse(google.isEnabled()); assertFalse(steam.isEnabled());
				dialog.setEnabled(true);
				assertTrue(google.isEnabled()); assertTrue(steam.isEnabled());
			} finally { dialog.dispose(); }
		});
	}

	private JButton findButton(final Container parent, final String text) {
		for (final Component component : parent.getComponents()) {
			if (component instanceof JButton && text.equals(((JButton) component).getText())) return (JButton) component;
			if (component instanceof Container) {
				final JButton found = findButton((Container) component, text);
				if (found != null) return found;
			}
		}
		return null;
	}

	@Test public void locallyGeneratedLoginFailuresUseEnglishForBothProviders() throws Exception {
		for (ExternalLoginProvider provider : ExternalLoginProvider.values()) {
			int[] statuses = {410,403,500,200};
			String[] expected = {"The " + provider.label + " login timed out. Please try again.",
				"Logging in with " + provider.label + " was rejected.",
				"Could not confirm the " + provider.label + " login (HTTP 500).",
				"The login website returned an incomplete response."};
			for (int i=0;i<statuses.length;i++) {
				FakeConnections factory = new FakeConnections(); factory.add(statuses[i],"{}");
				try {
					new ExternalGameLoginClient("https://login.example",provider,factory)
						.poll(new ExternalGameLoginClient.StartResult(ID,SECRET,"0123456789","",600));
					fail("Expected a login error");
				} catch (IOException error) { assertEquals(expected[i],error.getMessage()); }
			}
			FakeConnections factory = new FakeConnections(); factory.add(503,"{}");
			try { new ExternalGameLoginClient("https://login.example",provider,factory).start(); fail(); }
			catch (IOException error) {
				assertEquals("The " + provider.label + " login service is unavailable (HTTP 503).",error.getMessage());
			}
		}
	}
	@Test public void invalidLoginAddressTranslatesButPolishModeRetainsOriginalMessage() throws Exception {
		try { new ExternalGameLoginClient("http://login.example",ExternalLoginProvider.GOOGLE); fail(); }
		catch (IOException error) { assertEquals("Invalid Google login website address.",error.getMessage()); }
		((Properties)preferences.get(WtWindowManager.getInstance())).setProperty("config."+ClientLanguage.PROPERTY,"pl");
		try { new ExternalGameLoginClient("http://login.example",ExternalLoginProvider.GOOGLE); fail(); }
		catch (IOException error) { assertEquals("Nieprawidłowy adres strony logowania Google.",error.getMessage()); }
	}
	private static final String ID = "11111111-2222-3333-4444-555555555555";
	private static final String SECRET = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

	private String startResponse(final String verificationUrl) {
		return "{\"id\":\"" + ID + "\",\"secret\":\"" + SECRET
				+ "\",\"code\":\"0123456789\",\"expires_in\":600,\"verification_url\":\"" + verificationUrl + "\"}";
	}

	@Test
	public void desktopLoginUsesTheCanonicalWebsiteWithoutRedirects() {
		assertEquals("https://polanieonline.eu", ClientGameConfiguration.get("STEAM_LOGIN_SITE"));
	}

	@Test
	public void bothProvidersStartPollAndReceiveCredentialsThroughTheirOwnRoutes() throws Exception {
		for (final ExternalLoginProvider provider : ExternalLoginProvider.values()) {
			final FakeConnections factory = new FakeConnections();
			factory.add(201, startResponse("https://login.example/auth/external/" + provider.id + "/redirect?intent=game"));
			factory.add(202, "{\"status\":\"pending\"}");
			factory.add(200, "{\"username\":\"wojownik\",\"seed\":\"S_12345678901234\"}");
			final ExternalGameLoginClient client = new ExternalGameLoginClient("https://login.example", provider, factory);
			final ExternalGameLoginClient.StartResult request = client.start();
			assertEquals("0123456789", request.code);
			assertNull(client.poll(request));
			final ExternalGameLoginClient.Credentials credentials = client.poll(request);
			assertEquals("wojownik", credentials.username);
			assertEquals("S_12345678901234", credentials.seed);
			assertEquals(provider.apiPath() + "/start", factory.opened.get(0).getURL().getPath());
			assertEquals(provider.apiPath() + "/" + ID + "/poll", factory.opened.get(1).getURL().getPath());
			assertEquals("{\"secret\":\"" + SECRET + "\"}", factory.opened.get(1).output.toString("UTF-8"));
			for (final FakeConnection connection : factory.opened) {
				assertEquals("POST", connection.getRequestMethod());
				assertFalse(connection.getInstanceFollowRedirects());
				assertTrue(connection.disconnected);
			}
		}
	}

	@Test
	public void unsafeSitesAreRejectedBeforeAnyRequest() throws Exception {
		for (final String site : new String[] { "http://login.example", "https://user@login.example", "https://login.example?x=1", "https://login.example#x" }) {
			try {
				new ExternalGameLoginClient(site, ExternalLoginProvider.GOOGLE);
				fail(site);
			} catch (final IOException expected) { }
		}
	}

	@Test
	public void verificationCannotSwitchOriginPortOrProvider() throws Exception {
		for (final String address : new String[] { "https://other.example/auth/external/google/redirect",
				"https://login.example:444/auth/external/google/redirect",
				"https://login.example/auth/external/steam/redirect", "http://login.example/auth/external/google/redirect" }) {
			final FakeConnections factory = new FakeConnections();
			factory.add(201, startResponse(address));
			try {
				new ExternalGameLoginClient("https://login.example", ExternalLoginProvider.GOOGLE, factory).start();
				fail(address);
			} catch (final IOException expected) { }
		}
	}

	@Test
	public void unavailableGoogleShowsTheWebsiteMessage() throws Exception {
		final FakeConnections factory = new FakeConnections();
		factory.add(503, "{\"message\":\"Logowanie przez Google jest niedostępne.\"}");
		try {
			new ExternalGameLoginClient("https://login.example", ExternalLoginProvider.GOOGLE, factory).start();
			fail();
		} catch (final IOException expected) {
			assertEquals("Logowanie przez Google jest niedostępne.", expected.getMessage());
		}
	}

	@Test
	public void expiryDenialAndInvalidSeedsDoNotReturnCredentials() throws Exception {
		for (final int status : new int[] { 410, 403, 200 }) {
			final FakeConnections factory = new FakeConnections();
			factory.add(status, status == 200 ? "{\"username\":\"player\",\"seed\":\"short\"}" : "{}");
			final ExternalGameLoginClient client = new ExternalGameLoginClient("https://login.example", ExternalLoginProvider.GOOGLE, factory);
			try {
				client.poll(new ExternalGameLoginClient.StartResult(ID, SECRET, "0123456789", "", 600));
				fail();
			} catch (final IOException expected) { }
		}
	}

	private static final class FakeConnections implements ExternalGameLoginClient.ConnectionFactory {
		final List<Integer> statuses = new ArrayList<Integer>();
		final List<String> bodies = new ArrayList<String>();
		final List<FakeConnection> opened = new ArrayList<FakeConnection>();
		void add(final int status, final String body) { statuses.add(status); bodies.add(body); }
		public HttpURLConnection open(final URL url) {
			final int index = opened.size();
			final FakeConnection connection = new FakeConnection(url, statuses.get(index), bodies.get(index));
			opened.add(connection);
			return connection;
		}
	}

	private static final class FakeConnection extends HttpURLConnection {
		final ByteArrayOutputStream output = new ByteArrayOutputStream();
		final int status;
		final String body;
		boolean disconnected;
		FakeConnection(final URL url, final int status, final String body) {
			super(url); this.status = status; this.body = body;
		}
		public void connect() { }
		public void disconnect() { disconnected = true; }
		public boolean usingProxy() { return false; }
		public int getResponseCode() { return status; }
		public OutputStream getOutputStream() { return output; }
		public InputStream getInputStream() { return new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)); }
		public InputStream getErrorStream() { return getInputStream(); }
	}
}
