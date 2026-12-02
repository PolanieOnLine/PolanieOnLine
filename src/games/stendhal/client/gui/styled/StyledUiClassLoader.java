/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.client.gui.styled;

import java.net.URL;
import java.net.URLClassLoader;

/** Keeps Swing delegates and their package-private helpers in one runtime package. */
final class StyledUiClassLoader extends URLClassLoader {
	private static final String STYLE_PACKAGE = "games.stendhal.client.gui.styled.";

	StyledUiClassLoader(URL location, ClassLoader parent) {
		// The look and feel may come from a small update JAR. Unchanged delegates
		// and helpers remain in older updates or the base client. Preserve their
		// complete search path and its newest-first order, excluding the starter.
		super(parent instanceof URLClassLoader
				? ((URLClassLoader) parent).getURLs() : new URL[] {location}, parent);
	}

	@Override
	protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
		// The launcher may already own the public Style interface. Keep its identity
		// shared with the rest of the client, while isolating the UI implementation.
		if (!name.startsWith(STYLE_PACKAGE) || name.equals(Style.class.getName())) {
			return super.loadClass(name, resolve);
		}
		synchronized (getClassLoadingLock(name)) {
			Class<?> type = findLoadedClass(name);
			if (type == null) {
				try {
					type = findClass(name);
				} catch (ClassNotFoundException missing) {
					return super.loadClass(name, resolve);
				}
			}
			if (resolve) resolveClass(type);
			return type;
		}
	}
}
