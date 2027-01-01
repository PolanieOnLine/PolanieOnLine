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

/** Providers supported by the website's confirmed desktop login flow. */
enum ExternalLoginProvider {
	GOOGLE("google", "Google"), STEAM("steam", "Steam");

	final String id;
	final String label;

	ExternalLoginProvider(final String id, final String label) {
		this.id = id;
		this.label = label;
	}

	String apiPath() {
		// Keep the existing Steam endpoints compatible with deployed websites.
		return this == STEAM ? "/api/v1/auth/game-steam" : "/api/v1/auth/game/google";
	}
}
