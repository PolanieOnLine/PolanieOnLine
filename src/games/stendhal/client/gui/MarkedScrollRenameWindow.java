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

import java.util.Arrays;
import java.util.List;

import javax.swing.SwingUtilities;

import games.stendhal.client.ClientLanguage;
import games.stendhal.client.entity.ActionType;
import games.stendhal.client.entity.Item;
import games.stendhal.client.entity.User;
import games.stendhal.common.Constants;
import games.stendhal.common.EquipActionConsts;
import games.stendhal.common.MarkedScrollLabel;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;

/** A styled in-game editor. The server remains authoritative over its target. */
public final class MarkedScrollRenameWindow extends InternalManagedWindow {
	private static final long serialVersionUID = 1L;

	private MarkedScrollRenameWindow(final Item item) {
		super("marked-scroll-name", ClientLanguage.getText("Zmień nazwę"));
		setCloseable(true);
		setMinimizable(false);
		// Capture the original target. Moving the item cannot redirect this editor.
		final RPAction action = ActionType.RENAME_SCROLL.fillTargetInfo(item);
		final RPObject owner = User.get().getRPObject();
		final List<String> originalPath = item.getPath();
		final MarkedScrollLabelEditor editor = new MarkedScrollLabelEditor(
				MarkedScrollLabel.getLabel(item.getRPObject()), raw -> {
					if (canSubmit(item, owner, originalPath)) {
						action.put("label", raw);
						ActionType.RENAME_SCROLL.send(action);
					}
				}, this::close);
		setContent(editor);
		SwingUtilities.invokeLater(() -> {
			editor.labelField.requestFocusInWindow();
			editor.labelField.selectAll();
		});
	}

	/** Show the editor only while the scroll is still in our carried inventory. */
	public static void open(final Item item) {
		SwingUtilities.invokeLater(() -> {
			if (canRename(item)) {
				final MarkedScrollRenameWindow window = new MarkedScrollRenameWindow(item);
				j2DClient.get().addWindow(window);
				window.center();
			}
		});
	}

	public static boolean canRename(final Item item) {
		return !User.isNull() && canRename(item, User.get().getRPObject());
	}

	static boolean canSubmit(final Item item, final RPObject owner, final List<String> originalPath) {
		return !User.isNull() && User.get().getRPObject() == owner
				&& canRename(item, owner) && originalPath.equals(item.getPath());
	}

	static boolean canRename(final Item item, final RPObject owner) {
		if (item == null || !item.isMarkedScroll() || owner == null) {
			return false;
		}
		RPObject object = item.getRPObject();
		for (int depth = 0; object != null && depth < EquipActionConsts.MAX_CONTAINED_DEPTH; depth++) {
			final RPSlot slot = object.getContainerSlot();
			final RPObject parent = object.getContainer();
			if (slot == null || parent == null || !parent.hasSlot(slot.getName())
					|| parent.getSlot(slot.getName()).get(object.getID()) != object) {
				return false;
			}
			if (parent == owner) {
				return Arrays.asList(Constants.CARRYING_SLOTS).contains(slot.getName());
			}
			if (!"content".equals(slot.getName())) {
				return false;
			}
			object = parent;
		}
		return false;
	}
}
