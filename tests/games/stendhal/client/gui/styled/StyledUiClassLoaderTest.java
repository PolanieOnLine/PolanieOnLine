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
package games.stendhal.client.gui.styled;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import javax.swing.JPanel;
import javax.swing.UIDefaults;
import javax.swing.plaf.PanelUI;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Exercises the separate starter, incremental updates and original client JAR. */
public class StyledUiClassLoaderTest {
	private static final String STYLED = "games.stendhal.client.gui.styled.";
	private static final String SPRITE = "games.stendhal.client.sprite.Sprite";

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	@Test
	public void incrementalUpdateCanPaintUsingUnchangedClassesFromTheBaseJar() throws Exception {
		File starter = jar("starter.jar", STYLED + "Style", STYLED + "StyleUtil", SPRITE);
		File update = jar("update.jar", STYLED + "StyledLookAndFeel", STYLED + "StyledUiClassLoader");
		File base = jar("base.jar", STYLED + "Style", STYLED + "StyleUtil", STYLED + "StyledPanelUI", SPRITE);
		verifyPainting(starter, new URL[] {update.toURI().toURL(), base.toURI().toURL()}, base.toURI().toURL());
	}

	@Test
	public void newerDelegatesTakePrecedenceWhenLookAndFeelComesFromAnOlderJar() throws Exception {
		File starter = jar("starter.jar", STYLED + "Style", STYLED + "StyleUtil", SPRITE);
		File update = jar("update.jar", STYLED + "StyledPanelUI");
		File base = jar("base.jar", STYLED + "Style", STYLED + "StyleUtil", STYLED + "StyledPanelUI",
				STYLED + "StyledLookAndFeel", STYLED + "StyledUiClassLoader", SPRITE);
		verifyPainting(starter, new URL[] {update.toURI().toURL(), base.toURI().toURL()}, update.toURI().toURL());
	}

	@Test
	public void completeClientStillPaintsWithTheLegacyStarter() throws Exception {
		File starter = jar("starter.jar", STYLED + "Style", STYLED + "StyleUtil", SPRITE);
		File client = jar("client.jar", STYLED + "Style", STYLED + "StyleUtil", STYLED + "StyledPanelUI",
				STYLED + "StyledLookAndFeel", STYLED + "StyledUiClassLoader", SPRITE);
		verifyPainting(starter, new URL[] {client.toURI().toURL()}, client.toURI().toURL());
	}

	private void verifyPainting(File starterJar, URL[] clientUrls, URL expectedDelegateSource) throws Exception {
		try (URLClassLoader starter = new LegacyStarterLoader(starterJar.toURI().toURL());
				URLClassLoader client = new URLClassLoader(clientUrls, starter)) {
			Class<?> styleType = client.loadClass(STYLED + "Style");
			Class<?> spriteType = client.loadClass(SPRITE);
			Object sprite = Proxy.newProxyInstance(client, new Class<?>[] {spriteType}, (proxy, method, args) -> {
				if ("getWidth".equals(method.getName()) || "getHeight".equals(method.getName())) {
					return 8;
				}
				if ("draw".equals(method.getName())) {
					Graphics graphics = (Graphics) args[0];
					graphics.setColor(Color.ORANGE);
					graphics.fillRect((Integer) args[1], (Integer) args[2], 8, 8);
				}
				return null;
			});
			Object style = Proxy.newProxyInstance(client, new Class<?>[] {styleType}, (proxy, method, args) ->
					"getBackground".equals(method.getName()) ? sprite : null);
			Class<?> lookAndFeelType = client.loadClass(STYLED + "StyledLookAndFeel");
			Object lookAndFeel = lookAndFeelType.getConstructor(styleType).newInstance(style);
			UIDefaults defaults = new UIDefaults();
			Method init = lookAndFeelType.getDeclaredMethod("initClassDefaults", UIDefaults.class);
			init.setAccessible(true);
			init.invoke(lookAndFeel, defaults);
			try (URLClassLoader uiLoader = (URLClassLoader) defaults.get("ClassLoader")) {
				Class<?> panelType = uiLoader.loadClass(STYLED + "StyledPanelUI");
				PanelUI ui = (PanelUI) panelType.getConstructor(styleType).newInstance(style);
				BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
				JPanel panel = new JPanel();
				panel.setSize(16, 16);
				Graphics graphics = image.getGraphics();
				try {
					ui.paint(graphics, panel);
				} finally {
					graphics.dispose();
				}
				assertEquals(Color.ORANGE.getRGB(), image.getRGB(8, 8));
				assertEquals(expectedDelegateSource, panelType.getProtectionDomain().getCodeSource().getLocation());
				assertSame(uiLoader, panelType.getClassLoader());
				assertSame(uiLoader, uiLoader.loadClass(STYLED + "StyleUtil").getClassLoader());
				assertSame(styleType, uiLoader.loadClass(STYLED + "Style"));
				assertSame(spriteType, uiLoader.loadClass(SPRITE));
			}
		}
	}

	private File jar(String name, String... classes) throws Exception {
		File jar = temporary.newFile(name);
		try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar.toPath()))) {
			for (String type : classes) {
				String resource = type.replace('.', '/') + ".class";
				try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
					if (input == null) {
						throw new IllegalStateException("Missing compiled fixture " + resource);
					}
					output.putNextEntry(new JarEntry(resource));
					byte[] buffer = new byte[4096];
					int count;
					while ((count = input.read(buffer)) != -1) {
						output.write(buffer, 0, count);
					}
					output.closeEntry();
				}
			}
		}
		return jar;
	}

	private static final class LegacyStarterLoader extends URLClassLoader {
		LegacyStarterLoader(URL jar) {
			super(new URL[] {jar}, StyledUiClassLoaderTest.class.getClassLoader());
		}

		@Override
		protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
			if (!name.startsWith(STYLED) && !name.equals(SPRITE)) {
				return super.loadClass(name, resolve);
			}
			synchronized (getClassLoadingLock(name)) {
				Class<?> type = findLoadedClass(name);
				if (type == null) {
					type = findClass(name);
				}
				if (resolve) {
					resolveClass(type);
				}
				return type;
			}
		}
	}
}
