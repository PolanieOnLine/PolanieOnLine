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
package games.stendhal.client.gui.stats;

import static org.junit.Assert.*;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.event.ComponentEvent;
import java.beans.PropertyChangeSupport;
import java.lang.reflect.Field;
import java.util.*;
import java.util.Properties;

import javax.swing.*;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.*;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import games.stendhal.client.gui.InternalManagedWindow;
import games.stendhal.client.gui.UiTranslation;
import games.stendhal.client.gui.styled.StyledButtonUI;
import games.stendhal.client.gui.styled.StyledLookAndFeel;
import games.stendhal.client.gui.styled.styles.StyleFactory;
import games.stendhal.client.gui.wt.core.WtWindowManager;
import games.stendhal.common.constants.CombatStat;
import games.stendhal.common.constants.CurrencyReform;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;

public class StatsPanelTest {
	@Test
	public void temporaryHpTakesPrecedenceAndDoesNotLeakIntoTheNextCharacter() throws Exception {
		final StatsPanelController controller = StatsPanelController.get();
		final PropertyChangeSupport changes = new PropertyChangeSupport(this);
		controller.registerListeners(changes);
		changes.firePropertyChange("base_hp", null, "32767");
		changes.firePropertyChange("hp", null, "32767");
		changes.firePropertyChange("modified_hp", null, "39320");
		assertHealth(controller, "39320/32767");
		changes.firePropertyChange("hp", "32767", "32700");
		assertHealth(controller, "39320/32767");
		changes.firePropertyChange("modified_hp", "39320", "32700");
		assertHealth(controller, "32700/32767");
		changes.firePropertyChange("modified_hp", "32700", null);
		assertHealth(controller, "32700/32767");
		controller.registerListeners(new PropertyChangeSupport(new Object()));
		changes.firePropertyChange("base_hp", "32767", "100");
		changes.firePropertyChange("hp", "32700", "100");
		assertHealth(controller, "100/100");
	}

	private void assertHealth(final StatsPanelController controller, final String expected) throws Exception {
		SwingUtilities.invokeAndWait(() -> { });
		final Field labelField = StatsPanel.class.getDeclaredField("hpLabel");
		labelField.setAccessible(true);
		final JTextArea label = (JTextArea) labelField.get(controller.getComponent());
		assertTrue(label.getText(), label.getText().endsWith(expected));
	}

	private StatsPanelController controller;
	private RPObject player;

	@Before
	public void setUp() throws Exception {
		controller = StatsPanelController.get();
		resetPlayer();
	}

	private void resetPlayer() {
		player = new RPObject();
		controller.updateCarriedMoney(player);
	}

	private RPObject item(int id, String name, int quantity, int value) {
		RPObject item = delta(id);
		item.put("name", name);
		item.put("quantity", quantity);
		item.put("value", value);
		return item;
	}

	private RPObject delta(int id) {
		RPObject object = new RPObject();
		object.put("id", id);
		return object;
	}

	private void change(String slotName, boolean added, RPObject... items) {
		RPSlot slot = new RPSlot(slotName);
		RPObject changes = new RPObject();
		changes.addSlot(slot);
		for (RPObject item : items) {
			slot.addPreservingId(item);
		}
		RPObject delta = (RPObject) changes.clone();
		player.applyDifferences(added ? delta : null, added ? null : delta);
		controller.updateCarriedMoney(player);
	}

	private void assertMoney(long copper) throws Exception {
		SwingUtilities.invokeAndWait(() -> { });
		Field moneyField = StatsPanel.class.getDeclaredField("moneyPanel");
		moneyField.setAccessible(true);
		Object moneyPanel = moneyField.get(controller.getComponent());
		Field labelField = moneyPanel.getClass().getDeclaredField(
			CurrencyReform.useReformedCurrency() ? "copperLabel" : "legacyLabel");
		labelField.setAccessible(true);
		assertEquals(Long.toString(copper), ((JLabel) labelField.get(moneyPanel)).getText());
	}

	@Test
	public void panelAndCoinLabelKeepTheCommonMoneyDescription() throws Exception {
		Assume.assumeFalse(CurrencyReform.useReformedCurrency());
		change("bag", true, item(1, "money", 50, 1));
		change("pouch", true, item(1, "money", 30, 1));
		assertMoney(80);
		Field moneyField = StatsPanel.class.getDeclaredField("moneyPanel");
		moneyField.setAccessible(true);
		JComponent panel = (JComponent) moneyField.get(controller.getComponent());
		Field labelField = panel.getClass().getDeclaredField("legacyLabel");
		labelField.setAccessible(true);
		assertEquals("Łącznie: 80 monet", panel.getToolTipText());
		assertEquals("Łącznie: 80 monet", ((JLabel) labelField.get(panel)).getToolTipText());
	}

	@Test
	public void itemPricesMustNotBecome1071PhantomCoins() throws Exception {
		change("bag", true, item(1, "eliksir", 20, 30), item(2, "polano", 71, 1),
			item(3, "szmaragd", 2, 200));
		assertMoney(0);
		for (RPObject update : new RPObject[] {
			item(1, "eliksir", 20, 30), item(2, "polano", 71, 1), item(3, "szmaragd", 2, 200) }) {
			update.remove("name");
			change("bag", true, update);
		}
		assertMoney(0);
	}

	@Test
	public void sellingLogAndEmeraldShowsTheActual201Coins() throws Exception {
		change("bag", true, item(1, "polano", 71, 1), item(2, "szmaragd", 3, 200));
		RPObject log = delta(1);
		log.put("quantity", 70);
		change("bag", true, log, item(3, "money", 1, 1));
		assertMoney(1);
		RPObject emerald = delta(2);
		emerald.put("quantity", 2);
		emerald.put("value", 200);
		RPObject coins = delta(3);
		coins.put("quantity", 201);
		change("bag", true, emerald, coins);
		assertMoney(201);
	}

	@Test
	public void changingCoinSaleValueDoesNotChangeItsDenomination() throws Exception {
		change("bag", true, item(1, "money", 201, 1));
		RPObject update = delta(1);
		update.put("value", 100);
		change("bag", true, update);
		assertMoney(201);
	}

	@Test
	public void removingAnUnrelatedCoinAttributeDoesNotRemoveTheStack() throws Exception {
		change("bag", true, item(1, "money", 201, 1));
		RPObject update = delta(1);
		update.put("value", 1);
		change("bag", false, update);
		assertMoney(201);
	}

	@Test
	public void droppingTheLastCoinsClearsTheCounter() throws Exception {
		change("bag", true, item(1, "money", 201, 1));
		change("bag", false, delta(1));
		assertMoney(0);
	}

	@Test
	public void splittingAndMovingMoneyBetweenSlotsDoesNotDuplicateIt() throws Exception {
		change("bag", true, item(1, "money", 201, 1));
		RPObject update = delta(1);
		update.put("quantity", 101);
		change("bag", true, update);
		change("pouch", true, item(1, "money", 100, 1));
		assertMoney(201);
		change("bag", false, delta(1));
		update = delta(1);
		update.put("quantity", 201);
		change("pouch", true, update);
		assertMoney(201);
	}

	@Test
	public void reusedObjectIdDoesNotTurnEquipmentIntoMoney() throws Exception {
		change("bag", true, item(1, "money", 201, 1));
		change("bag", false, delta(1));
		change("bag", true, item(1, "tarcza", 1, 10000));
		RPObject update = delta(1);
		update.put("quantity", 1);
		update.put("value", 10000);
		change("bag", true, update);
		assertMoney(0);
	}

	@Test
	public void onlyCarriedMoneyCounts() throws Exception {
		for (String slot : new String[] { "ground", "bank", "reserve", "trade" }) {
			change(slot, true, item(1, "money", 2000, 1));
		}
		for (String slot : new String[] { "bag", "pouch", "lhand", "rhand" }) {
			change(slot, true, item(1, "money", 10, 1));
		}
		assertMoney(40);
	}

	@Test
	public void playerRemovalResetsAllSlots() throws Exception {
		change("bag", true, item(1, "money", 201, 1));
		resetPlayer();
		assertMoney(0);
		change("bag", true, item(1, "polano", 1, 1));
		assertMoney(0);
	}

	@Test
	public void zeroAndNegativeQuantitiesDoNotCount() throws Exception {
		change("bag", true, item(1, "money", 0, 1), item(2, "money", -5, 1));
		assertMoney(0);
	}

	@Test
	public void multipleLargeStacksDoNotOverflow() throws Exception {
		change("bag", true, item(1, "money", Integer.MAX_VALUE, 1));
		change("pouch", true, item(1, "money", Integer.MAX_VALUE, 1));
		assertMoney(2L * Integer.MAX_VALUE);
		if (!CurrencyReform.useReformedCurrency()) {
			Field moneyField = StatsPanel.class.getDeclaredField("moneyPanel");
			moneyField.setAccessible(true);
			JComponent panel = (JComponent) moneyField.get(controller.getComponent());
			assertEquals("Łącznie: 4294967294 monety", panel.getToolTipText());
		}
	}

	@Test
	public void denominationConversionDoesNotOverflow() throws Exception {
		change("bag", true, item(1, "dukat", Integer.MAX_VALUE, 10000));
		long total = 10000L * Integer.MAX_VALUE;
		assertMoney(CurrencyReform.useReformedCurrency() ? 0 : total);
		Field moneyField = StatsPanel.class.getDeclaredField("moneyPanel");
		moneyField.setAccessible(true);
		JComponent panel = (JComponent) moneyField.get(controller.getComponent());
		assertTrue(panel.getToolTipText().contains(Long.toString(total)));
	}

	@Test
	public void inventoryEventsAreNotMutatedByTheCounter() throws Exception {
		RPObject carried = item(1, "money", 201, 1);
		change("bag", true, carried);
		RPSlot originalSlot = carried.getContainerSlot();
		RPObject update = delta(1);
		update.put("quantity", 20);
		change("bag", true, update);
		assertMoney(20);
		assertEquals(201, carried.getInt("quantity"));
		assertSame(originalSlot, carried.getContainerSlot());
		assertFalse(update.has("name"));
	}

	@Test
	public void coinsOfDifferentDenominationsUseTheirIdentityNotItemPrices() throws Exception {
		change("bag", true, item(1, "dukat", 3, 1), item(2, "talar", 4, 1),
			item(3, "miedziak", 5, 10000), item(4, "money", 6, 100));
		assertMoney(CurrencyReform.useReformedCurrency() ? 11 : 30411);
		Field moneyField = StatsPanel.class.getDeclaredField("moneyPanel");
		moneyField.setAccessible(true);
		JComponent panel = (JComponent) moneyField.get(controller.getComponent());
		assertTrue(panel.getToolTipText().contains("30411"));
	}

	@Test
	public void unknownPriceOnlyUpdatesCannotCreateCoins() throws Exception {
		RPObject update = delta(1);
		update.put("value", 10000);
		update.put("quantity", 2);
		change("bag", true, update);
		assertMoney(0);
	}

	@Test
	public void removingQuantityOnlyKeepsTheRemainingIdentity() throws Exception {
		change("bag", true, item(1, "money", 201, 1));
		RPObject update = delta(1);
		update.put("quantity", 201);
		change("bag", false, update);
		assertMoney(0);
		update = delta(1);
		update.put("quantity", 20);
		change("bag", true, update);
		assertMoney(20);
	}

	@Test
	public void fullInventoryAfterMapChangeDoesNotKeepOldMoney() throws Exception {
		change("bag", true, item(1, "money", 201, 1));
		resetPlayer();
		change("bag", true, item(1, "polano", 70, 1), item(2, "szmaragd", 2, 200));
		assertMoney(0);
		change("pouch", true, item(1, "money", 50, 1));
		assertMoney(50);
	}

	@Test
	public void replacementInventoryCannotKeepAnOld992MillionCoinStack() throws Exception {
		change("bag", true, item(1, "money", 992550648, 1));
		assertMoney(992550648);
		player = new RPObject();
		change("bag", true, item(12, "money", 992550648, 1));
		assertMoney(992550648);
		change("bag", true, item(12, "money", 992550348, 1));
		assertMoney(992550348);
		player.getSlot("bag").clear();
		controller.updateCarriedMoney(player);
		assertMoney(0);
	}

	@Test
	public void repeatedRefreshesAndMissingPlayerCannotPreserveAPhantomBalance() throws Exception {
		change("pouch", true, item(1, "money", 201, 1));
		for (int i = 0; i < 10; i++) controller.updateCarriedMoney(player);
		assertMoney(201);
		controller.updateCarriedMoney(null);
		assertMoney(0);
	}

	@Test public void moodMessagesAreNeverTranslatedEvenWhenTheyMatchInterfaceText() throws Exception {
		WtWindowManager manager = WtWindowManager.getInstance();
		Field field = WtWindowManager.class.getDeclaredField("properties"); field.setAccessible(true);
		Object previous = field.get(manager); field.set(manager, new Properties());
		StatusIconPanel panel = new StatusIconPanel();
		try {
			panel.setAway("Zamknij"); panel.setGrumpy("Plecak"); UiTranslation.register(panel);
			SwingUtilities.invokeAndWait(() -> manager.setProperty("ui.language", "en"));
			SwingUtilities.invokeAndWait(() -> { });
			assertEquals("<html>You are away with the message:<br><b>Zamknij</b></html>", panel.away.getToolTipText());
			assertEquals("<html>You are unavailable with the message:<br><b>Plecak</b></html>", panel.grumpy.getToolTipText());
			assertTrue(panel.getToolTipText().contains("Active statuses:"));
			assertTrue(panel.getToolTipText().contains("Zamknij"));
			assertTrue(panel.getToolTipText().contains("Plecak"));
			assertFalse(panel.getToolTipText().contains("Close"));
			panel.setAway("<b>Plecak</b>");
			assertTrue(panel.away.getToolTipText().contains("&lt;b&gt;Plecak&lt;/b&gt;"));
		} finally {
			panel.setAway(null); panel.setGrumpy(null); field.set(manager, previous);
		}
	}

	private Field preferences;
	private Object previous;
	private CombatStatsPanel panel;
	private LookAndFeel previousLook;
	private Object previousStyle;
	private void openCombatPanel() throws Exception {
		preferences = WtWindowManager.class.getDeclaredField("properties"); preferences.setAccessible(true);
		previous = preferences.get(WtWindowManager.getInstance());
		preferences.set(WtWindowManager.getInstance(), new Properties());
		previousLook = UIManager.getLookAndFeel(); previousStyle = UIManager.get("StendhalStyle");
		SwingUtilities.invokeAndWait(() -> {
			try { UIManager.setLookAndFeel(new StyledLookAndFeel(StyleFactory.createStyle("Drewno (default)"))); }
			catch (Exception e) { throw new AssertionError(e); }
			panel = new CombatStatsPanel();
		});
	}
	@After
	public void restoreCombatPanel() throws Exception {
		if (panel == null) {
			return;
		}
		SwingUtilities.invokeAndWait(() -> panel.setSnapshot(Collections.emptyMap()));
		preferences.set(WtWindowManager.getInstance(), previous);
		UIManager.setLookAndFeel(previousLook); UIManager.put("StendhalStyle", previousStyle);
	}
	@Test public void accessIsOffByDefaultAndButtonUsesClientSkin() throws Exception {
		openCombatPanel();
		SwingUtilities.invokeAndWait(() -> {
			panel.setSnapshot(snapshot("35")); assertFalse("Stats access must be opt-in", panel.isVisible());
			enable(); assertTrue(panel.isVisible());
			JButton button = find(panel, JButton.class); assertNotNull("Use a regular client button", button);
			// The updater can load the same delegate in an isolated class loader.
			assertEquals(StyledButtonUI.class.getName(), button.getUI().getClass().getName());
			assertEquals("Statystyki", button.getText());
			assertEquals("Do not stack a panel frame around the button", 0, panel.getInsets().top);
			assertEquals(1, panel.getComponentCount());
		});
	}
	@Test public void buttonOpensOverlayWithoutGrowingSidebarAndDisablingClosesIt() throws Exception {
		openCombatPanel();
		SwingUtilities.invokeAndWait(() -> {
			enable(); panel.setSnapshot(snapshot("35"));
			InternalManagedWindow window = window();
			JLayeredPane game = new JLayeredPane(); game.setSize(800, 600);
			game.add(panel); panel.setBounds(0, 30, 180, 30);
			game.add(window, JLayeredPane.PALETTE_LAYER); window.setVisible(false);
			Dimension before = panel.getPreferredSize();
			JButton button = find(panel, JButton.class); button.doClick();
			assertTrue(window.isVisible()); assertSame(game, window.getParent());
			assertTrue(window.getX() >= panel.getX() + panel.getWidth());
			assertTrue(window.getX() + window.getWidth() <= game.getWidth());
			assertTrue(window.getY() + window.getHeight() <= game.getHeight());
			assertEquals(before, panel.getPreferredSize());
			assertArrayEquals(new String[] {"Odporność na krwawienie:", "35%"}, cells());
			button.doClick(); assertFalse(window.isVisible()); button.doClick(); assertTrue(window.isVisible());
			WtWindowManager.getInstance().setProperty("ui.show_combat_stats", "false");
			assertFalse(panel.isVisible()); assertFalse(window.isVisible());
		});
	}
	@Test public void limitsRefreshOverlayAndNeverChangeSourceValues() throws Exception {
		openCombatPanel();
		SwingUtilities.invokeAndWait(() -> {
			enable(); Map<String,String> source = snapshot("35"); panel.setSnapshot(source);
			WtWindowManager.getInstance().setProperty("ui.show_stat_limits", "true");
			assertArrayEquals(new String[] {"Odporność na krwawienie:", "35%", "/ 60%"}, cells());
			WtWindowManager.getInstance().setProperty("ui.show_stat_limits", "false");
			assertArrayEquals(new String[] {"Odporność na krwawienie:", "35%"}, cells()); assertEquals("35", source.get("resist_bleeding"));
		});
	}
	@Test public void logoutOrInvalidDataClearsAndClosesOverlay() throws Exception {
		openCombatPanel();
		SwingUtilities.invokeAndWait(() -> {
			enable();
			JLayeredPane game = new JLayeredPane(); game.setSize(800, 600);
			game.add(panel); panel.setBounds(0, 30, 180, 30);
			game.add(window(), JLayeredPane.PALETTE_LAYER); window().setVisible(false);
			for (Map<String,String> source : Arrays.asList(Collections.<String,String>emptyMap(), snapshot("NaN"), snapshot("wrong"))) {
				panel.setSnapshot(snapshot("35")); assertTrue(panel.isVisible());
				find(panel, JButton.class).doClick(); assertTrue(window().isVisible()); panel.setSnapshot(source);
				assertFalse(panel.isVisible()); assertFalse(window().isVisible());
				assertEquals(0, cells().length);
			}
		});
	}
	@Test public void languageChangesUpdateDetachedOverlay() throws Exception {
		openCombatPanel();
		SwingUtilities.invokeAndWait(() -> {
			enable(); panel.setSnapshot(snapshot("35.5"));
			WtWindowManager.getInstance().setProperty("ui.language", "en"); UiTranslation.apply(panel);
			assertArrayEquals(new String[] {"Bleeding resistance:", "35.5%"}, cells());
			WtWindowManager.getInstance().setProperty("ui.language", "pl"); UiTranslation.apply(panel);
			assertArrayEquals(new String[] {"Odporność na krwawienie:", "35,5%"}, cells());
		});
	}
	private void enable() { WtWindowManager.getInstance().setProperty("ui.show_combat_stats", "true"); }
	private JPanel rows() {
		try { Field field = CombatStatsPanel.class.getDeclaredField("rows"); field.setAccessible(true); return (JPanel)field.get(panel); }
		catch (Exception e) { throw new AssertionError(e); }
	}
	private String[] cells() {
		return Arrays.stream(rows().getComponents()).map(c -> ((JLabel)c).getText()).toArray(String[]::new);
	}
	@Test public void valuesAndLimitsAlignAndWindowFitsContentBeforeFirstLayout() throws Exception {
		openCombatPanel();
		SwingUtilities.invokeAndWait(() -> {
			enable(); WtWindowManager.getInstance().setProperty("ui.show_stat_limits", "true");
			Map<String,String> source = snapshot("35");
			source.put("critical_chance", "9.5"); source.put("critical_chance.limit", "50");
			panel.setSnapshot(source);
			InternalManagedWindow overlay = window(); JLayeredPane host = new JLayeredPane(); host.setSize(800, 600);
			host.add(panel); panel.setBounds(0, 20, 180, 30); host.add(overlay, JLayeredPane.PALETTE_LAYER); overlay.setVisible(false);
			find(panel, JButton.class).doClick(); layout(overlay);
			assertTrue("Width should follow the longest row, not a fixed 330px", overlay.getWidth() < 330);
			assertTrue("Two rows must not leave a large empty window", overlay.getHeight() < 100);
			Component[] row = rows().getComponents();
			assertEquals(row[1].getX() + row[1].getWidth(), row[4].getX() + row[4].getWidth());
			assertEquals(row[2].getX() + row[2].getWidth(), row[5].getX() + row[5].getWidth());
			Dimension full = overlay.getSize(); panel.setSnapshot(snapshot("35")); layout(overlay);
			assertTrue("Removing rows should shrink the open window", overlay.getHeight() < full.height);
		});
	}
	private static void layout(Container root) {
		root.doLayout(); for (Component child : root.getComponents()) if (child instanceof Container) layout((Container)child);
	}
	@Test public void fullSnapshotFitsWithoutBlankSpaceAndNarrowHostRemainsScrollable() throws Exception {
		openCombatPanel();
		SwingUtilities.invokeAndWait(() -> {
			enable(); WtWindowManager.getInstance().setProperty("ui.show_stat_limits", "true");
			Map<String,String> source = new LinkedHashMap<>();
			for (CombatStat stat : CombatStat.values()) { source.put(stat.getKey(), "13"); source.put(stat.getLimitKey(), "60"); }
			panel.setSnapshot(source);
			source.put("critical_chance", "14"); panel.setSnapshot(source);
			InternalManagedWindow overlay = window(); JLayeredPane host = new JLayeredPane(); host.setSize(800, 600);
			host.add(panel); panel.setBounds(0, 20, 180, 30); host.add(overlay, JLayeredPane.PALETTE_LAYER); overlay.setVisible(false);
			find(panel, JButton.class).doClick(); layout(overlay);
			assertTrue("First opening must fit the actual nine-row grid", overlay.getHeight() <= rows().getPreferredSize().height + 30);
			JScrollPane viewport = find(overlay, JScrollPane.class);
			assertFalse(viewport.getVerticalScrollBar().isVisible()); assertFalse(viewport.getHorizontalScrollBar().isVisible());
			int withLimits = overlay.getWidth(); WtWindowManager.getInstance().setProperty("ui.show_stat_limits", "false"); layout(overlay);
			assertTrue("Turning limits off should release their column width", overlay.getWidth() < withLimits);
			host.setSize(180, 100); host.dispatchEvent(new ComponentEvent(host, ComponentEvent.COMPONENT_RESIZED));
			layout(overlay);
			assertTrue(overlay.getWidth() <= host.getWidth()); assertTrue(overlay.getHeight() <= host.getHeight());
			assertTrue(viewport.getVerticalScrollBar().isVisible()); assertTrue(viewport.getHorizontalScrollBar().isVisible());
		});
	}
	@Test public void retiredSlowResistanceFromOlderServerIsNotRendered() throws Exception {
		openCombatPanel();
		SwingUtilities.invokeAndWait(() -> {
			enable();
			Map<String, String> values = snapshot("35");
			values.put("resist_heavy", "0"); values.put("resist_heavy.limit", "60");
			panel.setSnapshot(values);
			assertArrayEquals(new String[] {"Odporność na krwawienie:", "35%"}, cells());
		});
	}
	private InternalManagedWindow window() {
		try {
			for (Field field : CombatStatsPanel.class.getDeclaredFields()) {
				if (InternalManagedWindow.class.isAssignableFrom(field.getType())) {
					field.setAccessible(true); return (InternalManagedWindow) field.get(panel);
				}
			}
		} catch (Exception e) { throw new AssertionError(e); }
		throw new AssertionError("Stats require a standard internal client window");
	}
	private Map<String,String> snapshot(String value) {
		Map<String,String> result = new LinkedHashMap<>(); result.put("resist_bleeding", value);
		result.put("resist_bleeding.limit", "60"); return result;
	}
	private static <T extends Component> T find(Container root, Class<T> type) {
		for (Component child : root.getComponents()) {
			if (type.isInstance(child)) return type.cast(child);
			if (child instanceof Container) { T found = find((Container)child, type); if (found != null) return found; }
		}
		return null;
	}
}
