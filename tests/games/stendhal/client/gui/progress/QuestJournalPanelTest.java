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
package games.stendhal.client.gui.progress;

import static org.junit.Assert.*;

import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

import org.junit.Test;

import games.stendhal.client.entity.User;
import games.stendhal.client.util.UserInterfaceTestHelper;
import games.stendhal.common.QuestRewardPreview;
import games.stendhal.server.events.ProgressStatusEvent;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;
import utilities.RPClass.ItemTestHelper;

public class QuestJournalPanelTest {
	@Test public void variableCompletedRewardsDoNotClaimToBeTheExactReceivedPrize() throws Exception {
		QuestRewardPreview preview = new QuestRewardPreview(200, 0, true,
				Collections.emptyList(), Collections.singletonList("Losowo od 1 do 4 grillowanych steków."), true);
		SwingUtilities.invokeAndWait(() -> {
			QuestRewardsPanel panel = new QuestRewardsPanel(preview);
			assertEquals(games.stendhal.client.ClientLanguage.getText("Nagrody za zadanie"),
					((javax.swing.JLabel) panel.getComponent(0)).getText());
		});
	}

	@Test
	public void rewardSlotUsesEquipmentTooltipWithStatisticsInsteadOfDescription()
			throws Exception {
		ItemTestHelper.generateRPClasses();
		QuestRewardPreview rewards = new QuestRewardPreview(0, 0, false,
				Collections.singletonList(new QuestRewardPreview.Item(
						"płaszcz chaosu", "cloak", "chaos_cloak", 1, "rare",
						"Separate description", false)),
				Collections.emptyList());
		ProgressStatusEvent event = new ProgressStatusEvent("Zadania główne",
				Collections.emptyList());
		rewards.write(event, false);
		event.put("reward_stats", Collections.singletonList(
				"{\"category\":\"armour\",\"def\":\"42\",\"min_level\":\"100\"}"));
		SwingUtilities.invokeAndWait(() -> {
			QuestRewardsPanel panel = new QuestRewardsPanel(
					QuestRewardPreview.read(event));
			int found = 0;
			for (Component row : panel.getComponents()) {
				if (!(row instanceof Container)) {
					continue;
				}
				for (Component component : ((Container) row).getComponents()) {
					if (component instanceof JComponent) {
						String tooltip = ((JComponent) component).getToolTipText();
						if (tooltip != null) {
							assertTrue("Reward must handle actual mouse hover",
									Arrays.asList(component.getMouseListeners()).contains(
											ToolTipManager.sharedInstance()));
							assertTrue(tooltip, tooltip.contains("42 pkt."));
							assertTrue(tooltip, tooltip.contains("100"));
							assertFalse(
									tooltip.contains("Separate description"));
							found++;
						}
					}
				}
			}
			assertEquals("Icon and caption share the statistics tooltip", 2,
					found);
		});
	}

	@Test
	public void comparisonUsesCurrentEquipmentWithoutReopeningTheJournal()
			throws Exception {
		ItemTestHelper.generateRPClasses();
		Field proxy = User.class.getDeclaredField("userProxy");
		proxy.setAccessible(true);
		Object previous = proxy.get(null);
		try {
			SwingUtilities.invokeAndWait(() -> {
				Map<String, String> stats = new HashMap<>();
				stats.put("category", "armour");
				stats.put("equipment_slots", "cloak");
				stats.put("def", "22");
				QuestRewardPreview.Item item = new QuestRewardPreview.Item(
						"płaszcz chaosu", "cloak", "chaos_cloak", 1, "rare", "",
						false, stats);
				QuestRewardsPanel panel = new QuestRewardsPanel(
						new QuestRewardPreview(0, 0, false,
								Collections.singletonList(item),
								Collections.emptyList()));
				JComponent slot = (JComponent) ((Container) panel.getComponent(
						1)).getComponent(0);
				slot.getToolTipText();
				RPObject player = new RPObject();
				RPSlot cloak = new RPSlot("cloak");
				player.addSlot(cloak);
				RPObject equipped = ItemTestHelper.createItem("old cloak");
				equipped.put("class", "cloak");
				equipped.put("tooltip_stats", "category", "armour");
				equipped.put("tooltip_stats", "def", "30");
				cloak.add(equipped);
				new User() {
					@Override
					public RPObject getRPObject() {
						return player;
					}
				};
				assertTrue(slot.getToolTipText(),
						slot.getToolTipText().contains("old cloak"));
				equipped.put("name", "new cloak");
				assertTrue(slot.getToolTipText(),
						slot.getToolTipText().contains("new cloak"));
				assertFalse(slot.getToolTipText().contains("old cloak"));
			});
		} finally {
			proxy.set(null, previous);
		}
	}

	private Object field(Object target, String name) throws Exception {
		Field f = target.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(target);
	}
	@Test public void bookControlsFollowPossessionSelectionAndStaleDetailResponses() throws Exception {
		UserInterfaceTestHelper.initUserInterface();
		Field proxy = User.class.getDeclaredField("userProxy"); proxy.setAccessible(true);
		Object previous = proxy.get(null);
		RPObject state = new RPObject();
		state.put("compass_available", 1);
		new User() { @Override public RPObject getRPObject() { return state; } };
		try {
			SwingUtilities.invokeAndWait(() -> {
				ProgressLog book = new ProgressLog("Dziennik zadań", null);
				try {
					book.setPages(Arrays.asList("Zadania poboczne"), ignored -> { });
					book.setPageIndex("Zadania poboczne", Arrays.asList("Węgiel do Grilla", "Dostawca Pizzy"), ignored -> { });
					Object page = ((List<?>) field(book, "pages")).get(0);
					Field selected = page.getClass().getDeclaredField("contentQueryData"); selected.setAccessible(true);
					selected.set(page, "Węgiel do Grilla");
					book.setPageContent("Zadania poboczne", "Węgiel do Grilla", "Haunchy potrzebuje węgla do grilla.", "",
							Arrays.asList("Zbierz 25 kawałków węgla, a następnie wróć do Haunchy'ego."), null, "coal_for_haunchy");
					JButton button = (JButton) field(page, "trackButton");
					assertTrue(button.isVisible()); assertEquals("Śledź kompasem", button.getText());
					state.put("compass_tracked", "coal_for_haunchy");
					state.put("compass_tracked_title", "Węgiel do Grilla");
					book.refreshTracking(false);
					assertEquals("Przestań śledzić", button.getText());
					String index = ((JEditorPane) field(page, "indexArea")).getText();
					assertTrue(index.contains("⌖") || index.contains("8982"));
					String preview = System.getProperty("quest.tracking.preview");
					if (preview != null) {
						JDialog window = (JDialog) book.getWindow(); window.pack(); window.validate();
						BufferedImage image = new BufferedImage(window.getContentPane().getWidth(),
								window.getContentPane().getHeight(), BufferedImage.TYPE_INT_ARGB);
						java.awt.Graphics2D g = image.createGraphics(); window.getContentPane().printAll(g); g.dispose();
						ImageIO.write(image, "png", new File(preview));
					}
					state.put("compass_available", 0); book.refreshTracking(false); assertFalse(button.isVisible());
					state.put("compass_available", 1); book.refreshTracking(false); assertTrue(button.isVisible());
					book.setPageContent("Zadania poboczne", "Nieaktualna odpowiedź", "", "", Collections.emptyList(), null, "wrong");
					assertEquals("coal_for_haunchy", field(page, "trackingSlot"));
					((javax.swing.event.HyperlinkListener) page).hyperlinkUpdate(new javax.swing.event.HyperlinkEvent(
							page, javax.swing.event.HyperlinkEvent.EventType.ACTIVATED, null, "Dostawca Pizzy"));
					assertFalse("Previous quest cannot be tracked while new details are loading", button.isVisible());
					book.setPageContent("Zadania poboczne", "Węgiel do Grilla", "", "", Collections.emptyList(), null, "coal_for_haunchy");
					assertFalse("Late reply cannot restore the previous tracking control", button.isVisible());
					book.setPageIndex("Zadania poboczne", Collections.emptyList(), ignored -> { });
					assertFalse(button.isVisible());
				} catch (Exception e) { throw new RuntimeException(e); }
				finally { book.getWindow().dispose(); }
			});
		} finally { proxy.set(null, previous); }
	}
}
