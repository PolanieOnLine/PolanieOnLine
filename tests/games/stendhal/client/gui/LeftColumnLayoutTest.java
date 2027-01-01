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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentEvent;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.LookAndFeel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.Test;

import games.stendhal.client.gui.buddies.BuddyPanelController;
import games.stendhal.client.gui.layout.SBoxLayout;
import games.stendhal.client.gui.layout.SLayout;
import games.stendhal.client.gui.stats.StatsPanelController;
import games.stendhal.client.gui.styled.StyledLookAndFeel;
import games.stendhal.client.gui.styled.styles.StyleFactory;
import games.stendhal.client.gui.wt.core.WtWindowManager;
import games.stendhal.common.constants.CombatStat;

public class LeftColumnLayoutTest {

	@Test
	public void narrowingTheDockDoesNotWrapOrHideTheMoneyAmount() throws Exception {
		onEventThread(() -> {
			final JComponent money = create("games.stendhal.client.gui.stats.StatsPanel$MoneyPanel");
			final Method setMoney = money.getClass().getDeclaredMethod("setMoney", int.class, int.class, int.class, int.class);
			setMoney.setAccessible(true);
			final JComponent dock = SwingClientGUI.createLeftColumn();
			dock.add(money, SLayout.EXPAND_X);
			final int minimum = dock.getMinimumSize().width;
			assertTrue(minimum >= 180);

			for (int quantity : new int[] { 0, 1, 92000000, Integer.MAX_VALUE, 10 }) {
				setMoney.invoke(money, 0, 0, quantity, quantity);
				assertEquals(minimum, dock.getMinimumSize().width);
				dock.setSize(minimum, 200);
				layout(dock);

				boolean amountFound = false;
				for (Component child : money.getComponents()) {
					assertTrue(child.getX() + child.getWidth() <= money.getWidth());
					assertTrue(child.getY() + child.getHeight() <= money.getHeight());
					if (child instanceof JLabel && Integer.toString(quantity).equals(((JLabel) child).getText())) {
						assertTrue(child.getWidth() >= child.getPreferredSize().width);
						amountFound = true;
					}
				}
				assertTrue(amountFound);
			}
		});
	}

	@Test
	public void combatStatsFitOverTheGameWithoutMovingBuddyTabs() throws Exception {
		onEventThread(() -> {
			final WtWindowManager manager = WtWindowManager.getInstance();
			final Field properties = WtWindowManager.class.getDeclaredField("properties");
			properties.setAccessible(true);
			final Object previous = properties.get(manager);
			final Properties preferences = new Properties();
			preferences.setProperty("config.ui.show_combat_stats", "true");
			properties.set(manager, preferences);
			try {
				final JComponent stats = StatsPanelController.get().getComponent();
				final Field combatStats = stats.getClass().getDeclaredField("combatStatsPanel");
				combatStats.setAccessible(true);
				final JComponent launcher = (JComponent) combatStats.get(stats);
				final Method update = launcher.getClass().getDeclaredMethod("setSnapshot", Map.class);
				update.setAccessible(true);
				final Map<String, String> values = new LinkedHashMap<>();
				for (CombatStat stat : CombatStat.values()) {
					values.put(stat.getKey(), "35");
					values.put(stat.getLimitKey(), "60");
				}
				update.invoke(launcher, values);

				final Field window = launcher.getClass().getDeclaredField("window");
				window.setAccessible(true);
				final InternalManagedWindow overlay = (InternalManagedWindow) window.get(launcher);
				final JComponent column = SwingClientGUI.createLeftColumn();
				column.add(stats, SLayout.EXPAND_X);
				final JTabbedPane tabs = new JTabbedPane();
				tabs.add("Przyjaciele", new JLabel("Przyjaciel"));
				tabs.add("Grupa", new JLabel("Gracz"));
				column.add(tabs, SBoxLayout.constraint(SLayout.EXPAND_X, SLayout.EXPAND_Y));
				final JScrollPane dock = SwingClientGUI.createLeftColumnScrollPane(column);
				dock.setPreferredSize(new Dimension(180, 320));

				final JLayeredPane game = new JLayeredPane();
				game.add(overlay, JLayeredPane.PALETTE_LAYER);
				overlay.setVisible(false);
				final JPanel root = new JPanel(new BorderLayout());
				root.add(dock, BorderLayout.WEST);
				root.add(game, BorderLayout.CENTER);
				root.setSize(800, 320);
				layout(root);

				final Rectangle buddyBounds = tabs.getBounds();
				final Dimension sidebarSize = column.getPreferredSize();
				final JButton button = (JButton) launcher.getComponent(0);
				button.doClick();
				layout(root);
				assertTrue(overlay.isVisible());
				assertSame(game, overlay.getParent());
				assertEquals(sidebarSize, column.getPreferredSize());
				assertEquals(buddyBounds, tabs.getBounds());
				assertTrue(tabs.getVisibleRect().height > 0);
				assertEquals(0, overlay.getX());

				for (int width : new int[] { 200, 600, 200 }) {
					game.setSize(width, 180);
					game.dispatchEvent(new ComponentEvent(game, ComponentEvent.COMPONENT_RESIZED));
					layout(game);
					assertTrue(overlay.getX() >= 0);
					assertTrue(overlay.getY() >= 0);
					assertTrue(overlay.getX() + overlay.getWidth() <= game.getWidth());
					assertTrue(overlay.getY() + overlay.getHeight() <= game.getHeight());
				}

				overlay.close();
				assertFalse(overlay.isVisible());
				button.doClick();
				assertTrue(overlay.isVisible());
				update.invoke(launcher, Collections.emptyMap());
				assertFalse(overlay.isVisible());
			} finally {
				properties.set(manager, previous);
			}
		});
	}

	@Test
	public void openingBuddySearchFitsTheDockWithoutHorizontalScrolling() throws Exception {
		onEventThread(() -> withWoodStyle(() -> {
			final Constructor<BuddyPanelController> constructor = BuddyPanelController.class.getDeclaredConstructor();
			constructor.setAccessible(true);
			final JComponent buddies = (JComponent) constructor.newInstance().getComponent();
			final JComponent filter = (JComponent) buddies.getComponent(0);
			final JToggleButton toggle = (JToggleButton) filter.getComponent(0);
			final JTextField field = (JTextField) filter.getComponent(1);
			final JList<?> list = (JList<?>) buddies.getComponent(1);
			final Method add = list.getModel().getClass().getDeclaredMethod("setOnline", String.class, boolean.class);
			add.setAccessible(true);
			for (int i = 0; i < 60; i++) {
				add.invoke(list.getModel(), "Przyjaciel" + i, i < 2);
			}

			final JScrollPane scroll = (JScrollPane) new ScrolledViewport(buddies).getComponent();
			scroll.setBorder(null);
			final JTabbedPane tabs = new JTabbedPane(SwingConstants.BOTTOM);
			tabs.add("Przyjaciele", scroll);
			tabs.add("Grupa", new JPanel());
			for (int width : new int[] { 180, 240, 320, 180 }) {
				tabs.setSize(width, 500);
				layout(tabs);
				toggle.doClick();
				layout(tabs);

				assertTrue(field.isVisible());
				assertTrue(scroll.getVerticalScrollBar().isVisible());
				assertFalse("Horizontal scrollbar at dock width " + width, scroll.getHorizontalScrollBar().isVisible());
				assertTrue(field.getWidth() > 0);
				assertTrue(field.getX() + field.getWidth() <= filter.getWidth());
				assertTrue(buddies.getWidth() <= scroll.getViewport().getExtentSize().width);

				field.setText("Przyjaciel59");
				assertEquals(1, list.getModel().getSize());
				field.getActionMap().get("buddyFilterHide").actionPerformed(new ActionEvent(field, 0, "escape"));
				assertFalse(field.isVisible());
				assertFalse(toggle.isSelected());
				assertEquals(60, list.getModel().getSize());
			}
		}));
	}

	@Test
	public void expandedDockCanReturnToItsOriginalMinimumWidth() throws Exception {
		onEventThread(() -> withWoodStyle(() -> {
			final JComponent dock = SwingClientGUI.createLeftColumn();
			final JComponent info = create("games.stendhal.client.gui.map.InformationPanel");
			final Method setZone = info.getClass().getDeclaredMethod("setZoneName", String.class);
			setZone.setAccessible(true);
			setZone.invoke(info, "Semos tavern 1, budynek");
			dock.add(info, SLayout.EXPAND_X);
			final JTextArea stats = (JTextArea) create("games.stendhal.client.gui.stats.StatsPanel$StatLabel");
			stats.setText("ATK: 90 × 38 (151072)");
			dock.add(stats, SLayout.EXPAND_X);
			final int minimum = dock.getMinimumSize().width;

			final JPanel game = new JPanel();
			game.setMinimumSize(new Dimension(0, 0));
			final JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, dock, game);
			split.setBorder(null);
			split.setSize(1300, 700);
			moveDivider(split, minimum);
			moveDivider(split, 600);
			assertEquals("Widening the dock must not raise its minimum width", minimum, dock.getMinimumSize().width);

			moveDivider(split, minimum);
			assertEquals(minimum, split.getDividerLocation());
			assertNarrowDock(dock, game, minimum);

			for (int expandedWidth : new int[] { 2000, 1600, 2100 }) {
				split.setSize(expandedWidth, 950);
				layout(split);
				moveDivider(split, 700);
				split.setSize(1300, 700);
				layout(split);
				moveDivider(split, minimum);
				assertNarrowDock(dock, game, minimum);
			}
		}));
	}

	private static void assertNarrowDock(final JComponent dock, final JComponent game, final int minimum) {
		assertEquals(minimum, dock.getMinimumSize().width);
		assertEquals(minimum, dock.getWidth());
		assertTrue("The game must regain space when the dock is narrowed", game.getWidth() > 1000);
	}

	private static void moveDivider(final JSplitPane split, final int width) {
		split.setDividerLocation(width);
		layout(split);
	}

	private static JComponent create(final String type) throws ReflectiveOperationException {
		final Constructor<?> constructor = Class.forName(type).getDeclaredConstructor();
		constructor.setAccessible(true);
		return (JComponent) constructor.newInstance();
	}

	private static void layout(final Container root) {
		for (int pass = 0; pass < 3; pass++) {
			layoutChildren(root);
		}
	}

	private static void layoutChildren(final Container parent) {
		parent.invalidate();
		parent.doLayout();
		for (Component child : parent.getComponents()) {
			if (child instanceof Container) {
				layoutChildren((Container) child);
			}
		}
	}

	private static void withWoodStyle(final SwingCheck check) throws Exception {
		final LookAndFeel previousLook = UIManager.getLookAndFeel();
		final Object previousStyle = UIManager.get("StendhalStyle");
		try {
			UIManager.setLookAndFeel(new StyledLookAndFeel(StyleFactory.createStyle("Drewno (default)")));
			check.run();
		} finally {
			UIManager.setLookAndFeel(previousLook);
			UIManager.put("StendhalStyle", previousStyle);
		}
	}

	private static void onEventThread(final SwingCheck check) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			try {
				check.run();
			} catch (Exception error) {
				throw new AssertionError(error);
			}
		});
	}

	private interface SwingCheck {
		void run() throws Exception;
	}
}
