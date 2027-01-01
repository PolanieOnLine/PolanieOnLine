/***************************************************************************
 *                (C) Copyright 2003-2014 - Faiumoni e.V.                  *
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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNotEquals;

import java.awt.Color;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import javax.swing.SwingUtilities;
import javax.swing.JTextPane;
import javax.swing.MenuSelectionManager;
import javax.swing.text.AttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import games.stendhal.common.NotificationType;
import games.stendhal.client.MockStendhalClient;
import games.stendhal.client.StendhalClient;
import games.stendhal.common.constants.Actions;
import marauroa.common.game.RPAction;
import utilities.RPClass.ItemTestHelper;
import games.stendhal.client.gui.chatlog.StandardHeaderedEventLine;

import org.junit.Test;

/** Tests for KTextEdit. */
public class KTextEditTest {
	@Test
	public void previewRequestsDataOnlyOnFirstClick() throws Exception {
		ItemTestHelper.generateRPClasses();
		final List<RPAction> requests = new ArrayList<>();
		new MockStendhalClient() {
			@Override
			public void send(final RPAction action) {
				requests.add(action);
			}
		};
		try {
			final JTextPane pane = new JTextPane() {
				@Override public Point getLocationOnScreen() { return new Point(50, 50); }
			};
			final ChatItemPreview link = new ChatItemPreview("shared");
			SwingUtilities.invokeAndWait(() -> {
				assertTrue(requests.isEmpty());
				link.open(pane, new Point(5, 5));
				link.open(pane, new Point(5, 5));
				assertEquals(1, requests.size());
				assertEquals(Actions.CHAT_ITEM_PREVIEW, requests.get(0).get(Actions.TYPE));
				assertEquals("shared", requests.get(0).get("token"));
				new ChatItemPreview("other").open(pane, new Point(15, 15));
				link.open(pane, new Point(5, 5));
				assertEquals(2, requests.size());
				ChatItemPreview.receive("other", null);
				ChatItemPreview.receive("shared", "{\"name\":\"miecz\",\"class\":\"sword\",\"tooltip_stats\":{\"atk\":\"18\"}}");
			});
			SwingUtilities.invokeAndWait(() -> {
				MenuSelectionManager.defaultManager().clearSelectedPath();
				link.open(pane, new Point(5, 5));
				assertEquals(2, requests.size());
			});
		} finally {
			SwingUtilities.invokeAndWait(() -> MenuSelectionManager.defaultManager().clearSelectedPath());
			StendhalClient.resetClient();
		}
	}

	@Test
	public void onlySharedItemsHaveYellowClickableLabels() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final KTextEdit editor = new KTextEdit();
			final String label = "[Złota ciupaga]";
			editor.addLine(new StandardHeaderedEventLine("Gracz", label));
			final StyledDocument doc = editor.textPane.getStyledDocument();
			assertFalse(doc.getCharacterElement(doc.getLength() - 1).getAttributes().isDefined("chatItemLink"));
			editor.addLine(new StandardHeaderedEventLine("Gracz", label, "token"));
			for (int pos = doc.getLength() - label.length(); pos < doc.getLength(); pos++) {
				final AttributeSet style = doc.getCharacterElement(pos).getAttributes();
				assertEquals(new Color(0xFFD54A), StyleConstants.getForeground(style));
				assertTrue(StyleConstants.isBold(style));
				assertTrue(style.getAttribute("chatItemLink") instanceof ChatItemPreview);
			}
		});
	}

	@Test
	public void questInvitationsDifferFromExperienceAndHighlightedKeywords()
			throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			KTextEdit editor = new KTextEdit();
			editor.insertText("PD", NotificationType.SIGNIFICANT_POSITIVE);
			editor.insertText("NPC", NotificationType.QUEST_INVITATION);
			editor.insertText("#hasło", NotificationType.NORMAL);
			StyledDocument document = editor.textPane.getStyledDocument();
			Color experience = StyleConstants.getForeground(
					document.getCharacterElement(0).getAttributes());
			Color invitation = StyleConstants.getForeground(
					document.getCharacterElement(2).getAttributes());
			Color keyword = StyleConstants.getForeground(
					document.getCharacterElement(5).getAttributes());
			assertNotEquals(experience, invitation);
			assertNotEquals(keyword, invitation);
		});
	}

	/**
	 * Test that the chatlog click listener limits URLs as desired.
	 */
	@Test
	public void testURLPattern() {
		KTextEdit ed = new KTextEdit();
		Pattern p = (ed.new LinkListener()).whitelist;
		assertFalse(p.matcher("justsomething").matches());
		assertTrue(p.matcher("http://stendhalgame.org").matches());
		assertTrue(p.matcher("http://stendhalgame.org/").matches());
		assertTrue(p.matcher("https://stendhalgame.org").matches());
		assertTrue(p.matcher("https://stendhalgame.org/").matches());
		assertFalse(p.matcher("stendhalgame.org").matches());
		assertTrue(p.matcher(
				"https://stendhalgame.org/player-guide/ask-for-help.html").matches());
		assertFalse(p.matcher("https://stendhalgame.org.com").matches());
		assertFalse(p.matcher("https://stendhalgame.org.com/").matches());
		assertFalse(p.matcher(
				"https://stendhalgame.org.com/trojan.html").matches());
		assertFalse("Line break within URL", p.matcher(
				"https://stendhalgame.org/player-guide\n/ask-for-help.html").matches());
	}
}
