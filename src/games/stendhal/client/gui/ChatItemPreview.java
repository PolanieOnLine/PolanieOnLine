/***************************************************************************
 *                    (C) Copyright 2027 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.client.gui;

import java.awt.Point;
import java.lang.ref.SoftReference;

import javax.swing.JComponent;
import javax.swing.JPopupMenu;
import javax.swing.JToolTip;
import javax.swing.SwingUtilities;

import games.stendhal.client.ClientLanguage;
import games.stendhal.client.StendhalClient;
import games.stendhal.client.entity.Item;
import games.stendhal.common.constants.Actions;
import marauroa.common.game.RPAction;

/** A chat entry holds only a token until the reader opens it. */
public final class ChatItemPreview {
	private static ChatItemPreview active;
	private final String token;
	private SoftReference<String> cached;
	private static JPopupMenu popup;
	private static JToolTip tooltip;

	ChatItemPreview(final String token) {
		this.token = token;
	}

	void open(final JComponent source, final Point point) {
		if (active != null && popup.isVisible()) {
			if (active == this) {
				return;
			}
			popup.setVisible(false);
		}
		active = this;
		popup = new JPopupMenu();
		tooltip = source.createToolTip();
		popup.add(tooltip);
		final String html = cached == null ? null : cached.get();
		tooltip.setTipText(html == null ? ClientLanguage.getText("Wczytywanie przedmiotu…") : html);
		popup.show(source, point.x + 12, point.y + 12);
		if (html == null) {
			final RPAction action = new RPAction();
			action.put(Actions.TYPE, Actions.CHAT_ITEM_PREVIEW);
			action.put("token", token);
			StendhalClient.get().send(action);
		}
	}

	public static void receive(final String token, final String snapshot) {
		SwingUtilities.invokeLater(() -> {
			if (active == null || !active.token.equals(token)) {
				return;
			}
			final Item item = snapshot == null ? null : ItemRarityPresentation.parseSnapshot(snapshot);
			final String html = item == null ? null : ItemRarityPresentation.buildItemToolTip(item, null, false);
			final String result = html == null ? ClientLanguage.getText("Podgląd przedmiotu jest już niedostępny.") : html;
			active.cached = new SoftReference<>(result);
			if (popup.isVisible()) {
				tooltip.setTipText(result);
				popup.pack();
			}
		});
	}
}
