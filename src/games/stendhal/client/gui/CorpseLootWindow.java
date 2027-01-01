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
package games.stendhal.client.gui;

/** Original compact slot window with single-line corpse names. */
public final class CorpseLootWindow extends SlotWindow {

	private static final long serialVersionUID = 1L;

	public CorpseLootWindow(final int columns, final int rows) {
		super("corpse", columns, rows);
		setMinimizable(false);
	}

	/** Plain labels abbreviate overflowing names with "..."; hover shows all. */
	public void setLootTitle(final String title) {
		titleLabel.putClientProperty(UiTranslation.PRESERVE_TEXT, true);
		titleLabel.putClientProperty("html.disable", true);
		titleLabel.setText(title);
		titleLabel.setToolTipText(title);
		getTitlebar().setToolTipText(title);
		// Let the native slot grid determine the fixed window width.
		setSize(getPreferredSize());
		revalidate();
		repaint();
	}
}
