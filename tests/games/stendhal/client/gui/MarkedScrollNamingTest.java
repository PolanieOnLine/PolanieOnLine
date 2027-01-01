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

import static org.junit.Assert.*;

import java.awt.Component;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import games.stendhal.client.ClientLanguage;
import games.stendhal.client.ClientSingletonRepository;
import games.stendhal.client.MockStendhalClient;
import games.stendhal.client.StendhalClient;
import games.stendhal.client.entity.ActionType;
import games.stendhal.client.entity.Item;
import games.stendhal.client.entity.User;
import games.stendhal.client.gui.j2d.entity.Item2DView;
import games.stendhal.client.gui.wt.core.WtWindowManager;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;

public class MarkedScrollNamingTest {
	@Test public void eraserMenuOffersBatchCleaningOnlyForTheOtherHandStack() {
		final User user = new User();
		final RPObject player = object(1);
		player.addSlot(new RPSlot("lhand"));
		player.addSlot(new RPSlot("rhand"));
		player.addSlot(new RPSlot("bag"));
		user.initialize(player);
		final RPObject eraser = object(2);
		eraser.put("type", "item");
		eraser.put("class", "tool");
		eraser.put("name", "zwój czyszczący");
		eraser.put("subclass", "scrolleraser");
		player.getSlot("lhand").add(eraser);
		final Item tool = new Item();
		tool.initialize(eraser);
		final Item2DView<Item> view = new Item2DView<>();
		view.initialize(tool);
		assertFalse(Arrays.asList(view.getActions()).contains("Wyczyść wszystkie"));
		final RPObject marked = scroll("Olbrzymy").getRPObject();
		marked.put("quantity", 20);
		player.getSlot("rhand").add(marked);
		assertTrue(Arrays.asList(view.getActions()).contains("Wyczyść wszystkie"));
		final RPAction action = ActionType.CLEAN_ALL.fillTargetInfo(tool);
		assertEquals("clearscrolls", action.get("type"));
		assertEquals("[1\tlhand\t0]", action.get("target_path"));
		marked.put("quantity", 1);
		assertFalse(Arrays.asList(view.getActions()).contains("Wyczyść wszystkie"));
	}

	private Field preferences;
	private Object previousPreferences;
	private UserInterface previousInterface;
	private Field userProxy;
	private Object previousUserProxy;

	@Before public void isolatePreferences() throws Exception {
		preferences = WtWindowManager.class.getDeclaredField("properties");
		preferences.setAccessible(true);
		previousPreferences = preferences.get(WtWindowManager.getInstance());
		preferences.set(WtWindowManager.getInstance(), new Properties());
		previousInterface = ClientSingletonRepository.getUserInterface();
		ClientSingletonRepository.setUserInterface(new MockUserInterface());
		userProxy = User.class.getDeclaredField("userProxy");
		userProxy.setAccessible(true);
		previousUserProxy = userProxy.get(null);
	}

	@After public void restoreLanguage() throws Exception {
		preferences.set(WtWindowManager.getInstance(), previousPreferences);
		ClientSingletonRepository.setUserInterface(previousInterface);
		userProxy.set(null, previousUserProxy);
	}

	private void language(final String value) {
		try {
			((Properties) preferences.get(WtWindowManager.getInstance())).setProperty("config." + ClientLanguage.PROPERTY, value);
		} catch (IllegalAccessException error) {
			throw new AssertionError(error);
		}
	}

	@Test public void titleTranslatesOnlyTypeAndKeepsCanonicalIdentity() {
		language("en");
		final Item scroll = scroll("Zapisz");
		assertEquals(ClientLanguage.getText("zwój zapisany") + ": Zapisz", scroll.getTitle());
		assertEquals("zwój zapisany", scroll.getName());
		scroll.getRPObject().put("scroll_label", "");
		assertEquals(ClientLanguage.getText("zwój zapisany"), scroll.getTitle());
	}

	@Test public void tooltipShowsLiteralLabelOnceAndRetainsDestination() {
		language("en");
		final Item scroll = scroll("Zapisz");
		scroll.getRPObject().put("dest", "int_semos_bank,12,34 (Zapisz)");
		final String tooltip = ItemRarityPresentation.buildItemToolTip(scroll, null, false);
		assertTrue(tooltip, tooltip.contains(": Zapisz"));
		assertEquals(tooltip.indexOf("Zapisz"), tooltip.lastIndexOf("Zapisz"));
		assertTrue(tooltip, tooltip.contains("int_semos_bank 12,34"));
	}

	@Test public void tooltipRemovesLegacyAliasEvenWhenItContainsParentheses() {
		final Item scroll = scroll("Olbrzymy (góra)");
		scroll.getRPObject().put("dest", "int_semos_bank,12,34 (Olbrzymy (góra))");
		final String tooltip = ItemRarityPresentation.buildItemToolTip(scroll, null, false);
		assertEquals(tooltip.indexOf("Olbrzymy"), tooltip.lastIndexOf("Olbrzymy"));
		assertTrue(tooltip, tooltip.contains("int_semos_bank 12,34"));
	}

	@Test public void editorRejectsInvalidInputAndCountsUnicodeCharacters() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final List<String> saved = new ArrayList<>();
			final MarkedScrollLabelEditor editor = new MarkedScrollLabelEditor("", saved::add, () -> { });
			for (final String invalid : new String[] {"<b>Olbrzymy</b>", String.join("", Collections.nCopies(33, "a"))}) {
				editor.labelField.setText(invalid);
				editor.save.doClick();
				assertTrue(saved.isEmpty());
			}
			final String unicode = String.join("", Collections.nCopies(32, "\uD83C\uDF32"));
			editor.labelField.setText(unicode);
			editor.save.doClick();
			assertEquals(Arrays.asList(unicode), saved);
		});
	}

	@Test public void menuFollowsOwnershipAndAllowsNestedCarriedScroll() {
		final User user = new User() {
			@Override protected void onPosition(final double x, final double y) { }
		};
		final RPObject player = object(1);
		player.put("name", "scroll_owner");
		player.addSlot(new RPSlot("bag"));
		user.initialize(player);
		final Item scroll = scroll("Olbrzymy");
		final Item2DView<Item> view = new Item2DView<>();
		view.initialize(scroll);
		assertFalse(Arrays.asList(view.getActions()).contains(ActionType.RENAME_SCROLL.getRepresentation()));
		final RPObject bag = object(30);
		bag.addSlot(new RPSlot("content"));
		player.getSlot("bag").add(bag);
		bag.getSlot("content").add(scroll.getRPObject());
		assertTrue(Arrays.asList(view.getActions()).contains(ActionType.RENAME_SCROLL.getRepresentation()));
		assertTrue(MarkedScrollRenameWindow.canRename(scroll, player));
		scroll.getRPObject().put("subclass", "empty");
		final Item blank = new Item();
		blank.initialize(scroll.getRPObject());
		assertFalse(MarkedScrollRenameWindow.canRename(blank, player));
	}

	@Test public void savingRejectsMovedTargetAndChangedPlayer() {
		final User user = new User() {
			@Override protected void onPosition(final double x, final double y) { }
		};
		final RPObject player = object(1);
		player.addSlot(new RPSlot("bag"));
		player.addSlot(new RPSlot("rhand"));
		user.initialize(player);
		final Item scroll = scroll("Olbrzymy");
		player.getSlot("bag").add(scroll.getRPObject());
		final List<String> originalPath = scroll.getPath();
		assertTrue(MarkedScrollRenameWindow.canSubmit(scroll, player, originalPath));
		player.getSlot("bag").remove(scroll.getRPObject().getID());
		player.getSlot("rhand").add(scroll.getRPObject());
		assertFalse(MarkedScrollRenameWindow.canSubmit(scroll, player, originalPath));
		final List<String> currentPath = scroll.getPath();
		assertTrue(MarkedScrollRenameWindow.canSubmit(scroll, player, currentPath));
		new User();
		assertFalse(MarkedScrollRenameWindow.canSubmit(scroll, player, currentPath));
	}

	@Test public void windowSendsRenameAndClearButDoesNotSendCancelOrMovedTarget() throws Exception {
		final Field clientField = StendhalClient.class.getDeclaredField("client");
		clientField.setAccessible(true);
		final Object previousClient = clientField.get(null);
		try {
			final RecordingClient client = new RecordingClient();
			final User user = new User();
			final RPObject player = object(1);
			player.addSlot(new RPSlot("bag"));
			player.addSlot(new RPSlot("rhand"));
			user.initialize(player);
			final Item scroll = scroll("Olbrzymy");
			player.getSlot("bag").add(scroll.getRPObject());
			SwingUtilities.invokeAndWait(() -> {
				final MarkedScrollLabelEditor rename = windowEditor(scroll);
				rename.labelField.setText("  Zapisz  ");
				rename.save.doClick();
				assertEquals(1, client.actions.size());
				assertEquals("renamescroll", client.actions.get(0).get("type"));
				assertEquals("[1\tbag\t0]", client.actions.get(0).get("target_path"));
				assertEquals("  Zapisz  ", client.actions.get(0).get("label"));
				final MarkedScrollLabelEditor clear = windowEditor(scroll);
				clear.labelField.setText("");
				clear.save.doClick();
				assertEquals(2, client.actions.size());
				assertEquals("", client.actions.get(1).get("label"));
				windowEditor(scroll).cancel.doClick();
				assertEquals(2, client.actions.size());
				final MarkedScrollLabelEditor moved = windowEditor(scroll);
				player.getSlot("bag").remove(scroll.getRPObject().getID());
				player.getSlot("rhand").add(scroll.getRPObject());
				moved.save.doClick();
				assertEquals(2, client.actions.size());
			});
		} finally {
			clientField.set(null, previousClient);
		}
	}

	private static MarkedScrollLabelEditor windowEditor(final Item item) {
		try {
			final Constructor<MarkedScrollRenameWindow> constructor = MarkedScrollRenameWindow.class.getDeclaredConstructor(Item.class);
			constructor.setAccessible(true);
			final MarkedScrollRenameWindow window = constructor.newInstance(item);
			for (final Component content : window.getComponents()) {
				if (content instanceof MarkedScrollLabelEditor) {
					return (MarkedScrollLabelEditor) content;
				}
			}
			throw new AssertionError("Missing editor");
		} catch (ReflectiveOperationException error) {
			throw new AssertionError(error);
		}
	}

	private static class RecordingClient extends MockStendhalClient {
		final List<RPAction> actions = new ArrayList<>();
		@Override public void send(final RPAction action) { actions.add(action); }
	}

	@Test public void editorSavesRawFieldClearsAndCancelsWithoutSending() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final List<String> saved = new ArrayList<>();
			final int[] closed = {0};
			final MarkedScrollLabelEditor editor = new MarkedScrollLabelEditor("Olbrzymy", saved::add, () -> closed[0]++);
			assertEquals("Olbrzymy", editor.labelField.getText());
			UiTranslation.apply(editor);
			assertEquals("Olbrzymy", editor.labelField.getText());
			editor.labelField.setText("  Zapisz  ");
			editor.save.doClick();
			assertEquals(Arrays.asList("  Zapisz  "), saved);
			assertEquals(1, closed[0]);
			final MarkedScrollLabelEditor clear = new MarkedScrollLabelEditor("Olbrzymy", saved::add, () -> closed[0]++);
			clear.labelField.setText("");
			clear.save.doClick();
			assertEquals("", saved.get(1));
			final MarkedScrollLabelEditor cancel = new MarkedScrollLabelEditor("Olbrzymy", saved::add, () -> closed[0]++);
			cancel.labelField.setText("Szkielety");
			cancel.cancel.doClick();
			assertEquals(2, saved.size());
			assertEquals(3, closed[0]);
		});
	}

	@Test public void ownershipRequiresCarriedReachableScrollAndActionUsesFullPath() {
		final RPObject player = object(1);
		player.addSlot(new RPSlot("bag"));
		player.addSlot(new RPSlot("bank"));
		final Item scroll = scroll("Olbrzymy");
		assertFalse(MarkedScrollRenameWindow.canRename(scroll, player));
		player.getSlot("bag").add(scroll.getRPObject());
		assertTrue(MarkedScrollRenameWindow.canRename(scroll, player));
		assertFalse(MarkedScrollRenameWindow.canRename(scroll, object(2)));
		final RPAction action = ActionType.RENAME_SCROLL.fillTargetInfo(scroll);
		assertEquals("renamescroll", action.get("type"));
		assertEquals("[1\tbag\t0]", action.get("target_path"));
		player.getSlot("bag").remove(scroll.getRPObject().getID());
		player.getSlot("bank").add(scroll.getRPObject());
		assertFalse(MarkedScrollRenameWindow.canRename(scroll, player));
	}

	private static RPObject object(final int id) {
		final RPObject object = new RPObject();
		object.put("id", id);
		object.put("zoneid", "test");
		return object;
	}

	private static Item scroll(final String label) {
		final RPObject object = object(17);
		object.put("name", "zwój zapisany");
		object.put("type", "item");
		object.put("class", "scroll");
		object.put("subclass", "marked");
		object.put("scroll_label", label);
		object.put("dest", "int_semos_bank,12,34");
		final Item scroll = new Item();
		scroll.initialize(object);
		return scroll;
	}
}
