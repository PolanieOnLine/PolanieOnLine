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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JLayeredPane;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.border.CompoundBorder;
import javax.swing.border.TitledBorder;

import org.junit.After;
import org.junit.Assume;
import org.junit.Test;

import games.stendhal.client.MockStendhalClient;
import games.stendhal.client.StendhalClient;
import games.stendhal.client.gui.AffixRerollWindow.Candidate;
import games.stendhal.client.gui.AffixRerollWindow.Correlation;
import games.stendhal.client.gui.styled.StyleUtil;
import games.stendhal.client.gui.styled.StyledLookAndFeel;
import games.stendhal.client.gui.styled.styles.StyleFactory;
import games.stendhal.common.constants.ItemRarity;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPEvent;
import marauroa.common.game.RPObject;

/** The service must share the game window manager and its current theme. */
public class AffixRerollWindowTest {
	private Component window;
	private LookAndFeel previousLookAndFeel;
	private Object previousStyle;

	private void openLayoutWindow() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			try {
				previousLookAndFeel = UIManager.getLookAndFeel();
				previousStyle = UIManager.get("StendhalStyle");
				UIManager.setLookAndFeel(new StyledLookAndFeel(StyleFactory.createStyle("Drewno (default)")));
				final Constructor<?> constructor = AffixRerollWindow.class.getDeclaredConstructor(RPObject.class, RPEvent.class);
				constructor.setAccessible(true);
				final RPEvent event = new RPEvent("affix_reroll_event");
				event.put("window_id", "test-window");
				event.put("npc_id", "42");
				window = (Component) constructor.newInstance(new RPObject(), event);
			} catch (Exception exception) {
				throw new RuntimeException(exception);
			}
		});
	}

	@After
	public void tearDown() throws Exception {
		if (previousLookAndFeel == null) return;
		SwingUtilities.invokeAndWait(() -> {
			try {
				if (window instanceof InternalWindow) ((InternalWindow) window).close();
				UIManager.setLookAndFeel(previousLookAndFeel);
				UIManager.put("StendhalStyle", previousStyle);
			} catch (Exception exception) {
				throw new RuntimeException(exception);
			}
		});
	}

	@Test
	public void serviceEmbedsAndClosesThroughTheGameWindowLifecycle() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			assertTrue("Affix service must be an in-game window", window instanceof InternalManagedWindow);
			final InternalManagedWindow internal = (InternalManagedWindow) window;
			final JLayeredPane game = new JLayeredPane();
			game.add(internal);
			assertSame(game, internal.getParent());
			assertNull(SwingUtilities.getWindowAncestor(internal));
			assertTrue(internal.closeButton.isVisible());
			assertFalse(internal.minimizeButton.isVisible());
			((Timer) field("timer")).start();
			internal.close();
			assertNull(internal.getParent());
			assertFalse(((Timer) field("timer")).isRunning());
			assertTrue((Boolean) field("closed"));
			internal.close();
		});
	}

	@Test
	public void idleStateIsCompactAndOnlyShowsTheRollAction() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			assertTrue(window.getWidth() <= 700);
			assertTrue(window.getHeight() <= 560);
			assertFalse(((JButton) field("keep")).isVisible());
			assertFalse(((JButton) field("accept")).isVisible());
			assertTrue(((JButton) field("roll")).isVisible());
			layout((Container) window);
			assertTrue(((JList<?>) field("itemList")).getWidth()
					< ((JList<?>) field("affixList")).getWidth());
		});
	}

	@Test public void paymentDetailsAppearOnlyAfterChoosingAnAffix() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			assertFalse(((Component) field("cost")).isVisible());
			final RPEvent event = new RPEvent("affix_reroll_event");
			event.put("selected_path", "bag/7");
			event.put("stone_cost", 3);
			apply(event);
			assertFalse(((Component) field("cost")).isVisible());
			event.put("selected_affix", "legendary_tenacity");
			apply(event);
			assertTrue(((Component) field("cost")).isVisible());
			event.put("selected_affix", "");
			apply(event);
			assertFalse(((Component) field("cost")).isVisible());
		});
	}

	@Test public void repeatedRollsDisplayEachMaterialAndOwnedCountWithoutTheStonePrice() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			final RPEvent event = new RPEvent("affix_reroll_event");
			event.put("selected_path", "bag/7"); event.put("selected_affix", "accuracy_bonus");
			event.put("payment_mode", "materials");
			event.put("cost_names", Arrays.asList("sztabka srebra", "kieł tygrysi", "monety"));
			event.put("cost_amounts", Arrays.asList("5", "5", "20000"));
			event.put("cost_owned", Arrays.asList("4", "10", "30000"));
			apply(event);
			event.put("cost_classes", Arrays.asList("resource", "resource", "money"));
			event.put("cost_subclasses", Arrays.asList("silver_bar", "kiel_tygrysi", "money"));
			apply(event);
			final Container materials = (Container) field("costMaterials");
			assertEquals(2, materials.getComponentCount());
			assertTrue(allText(materials).contains("sztabka srebra"));
			assertTrue(allText(materials).contains("4 / 5"));
			assertTrue(allText(materials).contains("10 / 5"));
			assertFalse(allText(materials).contains("monety"));
			final javax.swing.JLabel money = (javax.swing.JLabel) field("moneyCost");
			assertTrue(money.getText().contains("30000 / 20000"));
			assertTrue(money.isVisible());
		});
	}

	@Test public void itemCatalogueExtendsBesideTheRightHandIngredients() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			final RPEvent event = new RPEvent("affix_reroll_event");
			event.put("selected_path", "bag/7");
			event.put("selected_affix", "accuracy_bonus");
			event.put("stone_cost", 1);
			event.put("stone_count", 197);
			apply(event);
			layout((Container) window);
			final JList<?> items = (JList<?>) field("itemList");
			final Container catalog = SwingUtilities.getAncestorOfClass(JScrollPane.class, items).getParent();
			final Component price = (Component) field("cost");
			final Point catalogEdge = SwingUtilities.convertPoint(catalog, catalog.getWidth(), catalog.getHeight(), window);
			final Point priceTop = SwingUtilities.convertPoint(price, 0, 0, window);
			final Point priceBottom = SwingUtilities.convertPoint(price, 0, price.getHeight(), window);
			final Container affixSection = SwingUtilities.getAncestorOfClass(JScrollPane.class, (Component) field("affixList")).getParent();
			final Point affixTop = SwingUtilities.convertPoint(affixSection, 0, 0, window);
			assertTrue("Ingredients belong beside the catalogue", priceTop.x >= catalogEdge.x);
			assertEquals(affixTop.x, priceTop.x);
			assertEquals(affixSection.getWidth(), price.getWidth());
			assertEquals("Catalogue continues down to the ingredients' bottom", priceBottom.y, catalogEdge.y);
			assertTrue("The catalogue should use the freed vertical space", catalog.getHeight() >= 450);
			assertTrue(window.getWidth() <= 664 && window.getHeight() <= 552);
		});
	}

	@Test public void footerOmitsInstructionsButStillExplainsErrors() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			final javax.swing.JLabel status = (javax.swing.JLabel) field("status");
			assertFalse(status.isVisible());
			final RPEvent event = new RPEvent("affix_reroll_event");
			event.put("status", "READY");
			event.put("message", "Od pierwszej próby tylko ta właściwość będzie mogła podlegać dalszym przemianom.");
			apply(event);
			assertFalse(status.isVisible());
			event.put("status", "MISSING_MATERIALS");
			event.put("message", "Brakuje surowców lub monet do kolejnej przemiany.");
			apply(event);
			assertTrue(status.isVisible());
			assertTrue(status.getText().contains("Brakuje surowców"));
			event.put("status", "OFFER");
			event.put("message", "Wybierz nową właściwość albo zachowaj poprzednią.");
			apply(event);
			assertFalse(status.isVisible());
		});
	}

	@Test public void sevenCostRowsKeepThePaidComparisonAndActionsInsideTheCompactWindow() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			final RPEvent event = new RPEvent("affix_reroll_event");
			event.put("selected_path", "bag/7"); event.put("selected_affix", "legendary_tenacity");
			event.put("candidate_paths", Arrays.asList("bag/7"));
			event.put("candidate_names", Arrays.asList("miecz chaosu"));
			event.put("candidate_classes", Arrays.asList("sword"));
			event.put("candidate_subclasses", Arrays.asList("chaos_sword"));
			event.put("candidate_rarities", Arrays.asList("legendary"));
			event.put("candidate_levels", Arrays.asList("3"));
			event.put("affix_ids", Arrays.asList("legendary_tenacity"));
			event.put("affix_labels", Arrays.asList("Zaciętość: Każde celne trafienie tego samego celu zwiększa obrażenia następnych o 3%, maksymalnie 15%. Zmiana celu lub 5 s bez trafienia zeruje bonus."));
			event.put("current_label", "Zaciętość: Każde celne trafienie wzmacnia następne o 3%.");
			event.put("new_label", "Przełamanie: zadajesz o 15% więcej obrażeń przez 6 s.");
			event.put("offer_token", "paid"); event.put("payment_mode", "materials");
			event.put("cost_names", Arrays.asList("sztabka mithrilu", "sztabka czarnego żelaza", "pióro serafina", "pióro cherubina", "pióro lilith", "kieł złotej kostuchy", "monety"));
			event.put("cost_amounts", Arrays.asList("96", "72", "29", "10", "10", "1", "1200000"));
			event.put("cost_owned", Arrays.asList("400", "300", "200", "100", "100", "100", "97689300"));
			event.put("cost_classes", Arrays.asList("resource", "resource", "resource", "resource", "resource", "resource", "money"));
			event.put("cost_subclasses", Arrays.asList("mithril_bar", "shadow_bar", "pioro_serafina", "pioro_cherubina", "pioro_lilith", "kiel_zlotej_kostuchy", "money"));
			apply(event);
			layout((Container) window);
			assertTrue(window.getWidth() <= 664 && window.getHeight() <= 552);
			final JList<?> list = (JList<?>) field("affixList");
			assertTrue("The selected affix must retain usable space: " + list.getVisibleRect(), list.getVisibleRect().height >= 32);
			final Container price = (Container) field("cost");
			assertTrue("All payment cards must fit", price.getHeight() >= price.getPreferredSize().height);
			assertTrue(((javax.swing.JLabel) field("moneyCost")).getText().contains("97689300 / 1200000"));
			for (final String name : Arrays.asList("keep", "accept", "refresh")) {
				final JButton button = (JButton) field(name);
				final Point bottom = SwingUtilities.convertPoint(button, 0, button.getHeight(), window);
				assertTrue(name + " extends below the game window", bottom.y <= window.getHeight());
			}
		});
	}

	@Test public void firstRollShowsAStoneSlotWithTheSameAvailabilityColorsAsGlyphIngredients() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			final RPEvent event = new RPEvent("affix_reroll_event");
			event.put("selected_path", "bag/7");
			event.put("selected_affix", "legendary_tenacity");
			event.put("stone_cost", 3);
			event.put("stone_count", 2);
			apply(event);
			final Container materials = (Container) field("costMaterials");
			assertEquals(1, materials.getComponentCount());
			assertTrue(materials.getComponent(0) instanceof ItemMaterialCard);
			assertEquals(ItemMaterialCard.UNAVAILABLE, findLabel(materials, "2 / 3").getForeground());
			assertFalse(((Component) field("moneyCost")).isVisible());
			event.put("stone_count", 5);
			apply(event);
			assertEquals(ItemMaterialCard.AVAILABLE, findLabel(materials, "5 / 3").getForeground());
		});
	}

	@Test public void aLaterItemClickIsQueuedInsteadOfRevertedByThePreviousReply() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			final List<RPAction> actions = new ArrayList<>();
			final RPObject owner = (RPObject) field("owner");
			new MockStendhalClient() {
				@Override public RPObject getPlayer() { return owner; }
				@Override public void send(final RPAction action) { actions.add(action); }
			};
			try {
				final RPEvent event = new RPEvent("affix_reroll_event");
				event.put("candidate_paths", Arrays.asList("bag/1", "bag/2", "bag/3"));
				event.put("candidate_names", Collections.nCopies(3, "miecz chaosu"));
				event.put("candidate_classes", Collections.nCopies(3, "sword"));
				event.put("candidate_subclasses", Collections.nCopies(3, "chaos_sword"));
				event.put("candidate_rarities", Collections.nCopies(3, "rare"));
				event.put("candidate_levels", Collections.nCopies(3, "0"));
				apply(event);
				final JList<?> list = (JList<?>) field("itemList");
				list.setSelectedIndex(1);
				assertEquals(1, actions.size());
				list.setSelectedIndex(2);
				assertEquals("Do not issue parallel selections", 1, actions.size());
				event.put("selected_path", "bag/2");
				apply(event);
				assertEquals("Old replies must not undo the latest click", 2, list.getSelectedIndex());
				assertTrue("A pending selection must not block the next click", list.isEnabled());
				assertEquals(2, actions.size());
				assertEquals(Arrays.asList("bag", "3"), actions.get(1).getList("target_path"));
				event.put("selected_path", "bag/3");
				event.put("affix_ids", Arrays.asList("accuracy_bonus", "critical_chance"));
				event.put("affix_labels", Arrays.asList("Celność: +7%", "Szansa na trafienie krytyczne: +3%"));
				apply(event);
				assertEquals(2, list.getSelectedIndex());
				final JList<?> properties = (JList<?>) field("affixList");
				properties.setSelectedIndex(0);
				properties.setSelectedIndex(1);
				event.put("selected_affix", "accuracy_bonus");
				apply(event);
				assertEquals("Old replies must not undo the latest affix click", 1, properties.getSelectedIndex());
				assertEquals("critical_chance", actions.get(actions.size() - 1).get("affix_id"));
				event.put("selected_affix", "critical_chance");
				apply(event);
				assertEquals(1, properties.getSelectedIndex());
				properties.setSelectedIndex(0);
				properties.setSelectedIndex(1);
				final int requests = actions.size();
				event.put("offer_token", "existing-paid-offer");
				event.put("selected_affix", "accuracy_bonus");
				apply(event);
				assertEquals("An existing paid choice takes precedence over queued selection", 0, properties.getSelectedIndex());
				assertEquals(requests, actions.size());
				assertFalse(properties.isEnabled());
			} finally { StendhalClient.resetClient(); }
		});
	}

	@Test public void aClickImmediatelyShowsTheServerProvidedItemAndAffixesWithoutWaitingForAQuote() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			final List<RPAction> actions = new ArrayList<>();
			final RPObject owner = (RPObject) field("owner");
			new MockStendhalClient() {
				@Override public RPObject getPlayer() { return owner; }
				@Override public void send(final RPAction action) { actions.add(action); }
			};
			try {
				final RPEvent event = new RPEvent("affix_reroll_event");
				event.put("candidate_paths", Arrays.asList("bag/1", "bag/2"));
				event.put("candidate_names", Arrays.asList("miecz chaosu", "ciupaga"));
				event.put("candidate_classes", Arrays.asList("sword", "axe"));
				event.put("candidate_subclasses", Arrays.asList("chaos_sword", "ciupaga"));
				event.put("candidate_rarities", Arrays.asList("rare", "legendary"));
				event.put("candidate_levels", Arrays.asList("0", "3"));
				event.put("candidate_locked_affixes", Arrays.asList("-", "legendary_tenacity"));
				event.put("preview_paths", Arrays.asList("bag/1", "bag/2"));
				event.put("preview_affix_ids", Arrays.asList("accuracy_bonus", "legendary_tenacity"));
				event.put("preview_affix_labels", Arrays.asList("Celność: +7%", "Zaciętość: pełny opis."));
				apply(event);
				final JList<?> list = (JList<?>) field("itemList");
				final JList<?> properties = (JList<?>) field("affixList");
				list.setSelectedIndex(1);
				assertTrue(((AffixRerollWindow.Candidate) list.getSelectedValue()).caption().contains("ciupaga +3"));
				assertEquals(1, properties.getModel().getSize());
				assertEquals("legendary_tenacity", field("rerolledAffix"));
				assertFalse(((JButton) field("roll")).isEnabled());
				list.setSelectedIndex(0);
				assertTrue(((AffixRerollWindow.Candidate) ((JList<?>) field("itemList")).getSelectedValue()).caption().contains("miecz chaosu"));
				assertEquals(1, properties.getModel().getSize());
				assertEquals("", field("rerolledAffix"));
				assertEquals("Only one request may be in flight", 1, actions.size());
			} finally { StendhalClient.resetClient(); }
		});
	}

	@Test
	public void affixRowsSeparateEntriesAndEmphasizeTheirNames() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			final RPEvent event = new RPEvent("affix_reroll_event");
			event.put("affix_ids", Arrays.asList("accuracy_bonus", "legendary_tenacity"));
			event.put("affix_labels", Arrays.asList("Celność: +7%", "Zaciętość: każde trafienie zwiększa obrażenia o 3% przez 5 s."));
			try {
				final Method apply = AffixRerollWindow.class.getDeclaredMethod("apply", RPEvent.class);
				apply.setAccessible(true);
				apply.invoke(window, event);
			} catch (Exception exception) {
				throw new RuntimeException(exception);
			}
			@SuppressWarnings("unchecked")
			final JList<Object> list = (JList<Object>) field("affixList");
			final Component row = list.getCellRenderer()
					.getListCellRendererComponent(list, list.getModel().getElementAt(0), 0, false, false);
			assertTrue("Separators must be outside the selected label", row instanceof javax.swing.JPanel);
			final javax.swing.JPanel panel = (javax.swing.JPanel) row;
			final BorderLayout rowLayout = (BorderLayout) panel.getLayout();
			final javax.swing.JLabel first = (javax.swing.JLabel) rowLayout.getLayoutComponent(BorderLayout.CENTER);
			final javax.swing.JLabel separator = (javax.swing.JLabel) rowLayout.getLayoutComponent(BorderLayout.SOUTH);
			assertTrue(separator.getText(), separator.getText().contains("&#9671;&#9671;"));
			assertTrue(separator.isVisible());
			assertFalse(separator.isOpaque());
			assertFalse(panel.isOpaque());
			assertTrue(first.getText(), first.getText().contains("<b>Celność:</b>"));
			assertFalse(first.getFont().isBold());
			assertTrue("Short affix rows should remain compact: " + row.getPreferredSize(),
					row.getPreferredSize().height <= 34);
			final java.awt.Insets normalInsets = first.getBorder().getBorderInsets(first);
			list.getCellRenderer().getListCellRendererComponent(list, list.getModel().getElementAt(1), 1, true, false);
			final javax.swing.JLabel last = first;
			assertFalse(separator.isVisible());
			assertTrue(last.isOpaque());
			assertFalse(separator.isOpaque());
			assertTrue(last.getText(), last.getText().contains("color='#f28c28'"));
			assertTrue(last.getText(), last.getText().contains("color='#f3e2b8'>3%</font>"));
			assertEquals(normalInsets, last.getBorder().getBorderInsets(last));
			assertFalse(((InternalWindow) window).titleLabel.getText().contains("\u2014"));
		});
	}

	@Test public void emptyWireAffixListsNeverCreateAnEmptySelectedRow() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			final RPEvent event = new RPEvent("affix_reroll_event");
			event.put("affix_ids", Collections.singletonList(""));
			event.put("affix_labels", Collections.singletonList(""));
			apply(event);
			assertEquals(0, ((JList<?>) field("affixList")).getModel().getSize());
		});
	}

	@Test public void unchangedRepliesPreserveWindowLocationAndBothScrollPositions() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			final RPEvent event = new RPEvent("affix_reroll_event");
			final List<String> paths = new ArrayList<>();
			final List<String> ids = new ArrayList<>();
			for (int i = 0; i < 24; i++) {
				paths.add("bag/" + i);
				ids.add("affix_" + i);
			}
			event.put("candidate_paths", paths);
			event.put("candidate_names", Collections.nCopies(24, "płaszcz z hartowanego mithrilu"));
			event.put("candidate_classes", Collections.nCopies(24, "cloak"));
			event.put("candidate_subclasses", Collections.nCopies(24, "hardened_mithril_cloak"));
			event.put("candidate_rarities", Collections.nCopies(24, "epic"));
			event.put("candidate_levels", Collections.nCopies(24, "3"));
			event.put("selected_path", paths.get(0));
			event.put("affix_ids", ids);
			event.put("affix_labels", Collections.nCopies(24, "Celność: +7%"));
			event.put("selected_affix", ids.get(0));
			apply(event);
			layout((Container) window);
			window.setLocation(100, 80);
			final JScrollPane items = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, (Component) field("itemList"));
			final JScrollPane affixes = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, (Component) field("affixList"));
			items.getViewport().setViewPosition(new Point(0, 100));
			affixes.getViewport().setViewPosition(new Point(0, 100));
			apply(event);
			layout((Container) window);
			assertEquals(new Point(100, 80), window.getLocation());
			assertEquals(new Point(0, 100), items.getViewport().getViewPosition());
			assertEquals(new Point(0, 100), affixes.getViewport().getViewPosition());
		});
	}

	private void apply(final RPEvent event) {
		try {
			final Method apply = AffixRerollWindow.class.getDeclaredMethod("apply", RPEvent.class);
			apply.setAccessible(true);
			apply.invoke(window, event);
		} catch (Exception exception) {
			throw new RuntimeException(exception);
		}
	}

	@Test
	public void catalogueRowsFitWhenInventoryRequiresAScrollbar() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			final RPEvent event = new RPEvent("affix_reroll_event");
			final List<String> paths = new ArrayList<>();
			for (int i = 0; i < 24; i++) paths.add("bag/" + i);
			event.put("candidate_paths", paths);
			event.put("candidate_names", Collections.nCopies(24, "płaszcz z hartowanego mithrilu"));
			event.put("candidate_classes", Collections.nCopies(24, "cloak"));
			event.put("candidate_subclasses", Collections.nCopies(24, "hardened_mithril_cloak"));
			event.put("candidate_rarities", Collections.nCopies(24, "epic"));
			event.put("candidate_levels", Collections.nCopies(24, "3"));
			try {
				final Method apply = AffixRerollWindow.class.getDeclaredMethod("apply", RPEvent.class);
				apply.setAccessible(true);
				apply.invoke(window, event);
			} catch (Exception exception) {
				throw new RuntimeException(exception);
			}
			layout((Container) window);
			@SuppressWarnings("unchecked")
			final JList<AffixRerollWindow.Candidate> list = (JList<AffixRerollWindow.Candidate>) field("itemList");
			final JScrollPane scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, list);
			assertTrue(scroll.getVerticalScrollBar().isVisible());
			final Component cell = list.getCellRenderer().getListCellRendererComponent(list,
					list.getModel().getElementAt(0), 0, true, false);
			assertTrue(cell.getPreferredSize() + " / " + scroll.getViewport().getExtentSize(),
					cell.getPreferredSize().width <= scroll.getViewport().getExtentSize().width);
		});
	}

	@Test
	public void paidOfferKeepsTheSelectedItemAndOnlyEnablesTheChoiceButtons() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			final Dimension initialSize = window.getSize();
			final RPEvent event = new RPEvent("affix_reroll_event");
			event.put("selected_path", "bag/7");
			event.put("selected_affix", "legendary_tenacity");
			event.put("rerolled_affix", "legendary_tenacity");
			event.put("candidate_paths", Arrays.asList("bag/7"));
			event.put("candidate_names", Arrays.asList("miecz chaosu"));
			event.put("candidate_classes", Arrays.asList("sword"));
			event.put("candidate_subclasses", Arrays.asList("chaos_sword"));
			event.put("candidate_rarities", Arrays.asList("legendary"));
			event.put("candidate_levels", Arrays.asList("3"));
			event.put("affix_ids", Arrays.asList("legendary_tenacity"));
			event.put("affix_labels", Arrays.asList("Zaciętość: każde celne trafienie wzmacnia kolejne."));
			event.put("offer_token", "paid-offer");
			event.put("current_label", "Zaciętość: każde trafienie zwiększa obrażenia o 3% przez 5 s.");
			event.put("new_label", "Przełamanie: zadajesz o 15% więcej obrażeń przez 6 s.");
			event.put("stone_cost", "3");
			event.put("stone_count", "12");
			try {
				final Method apply = AffixRerollWindow.class.getDeclaredMethod("apply", RPEvent.class);
				apply.setAccessible(true);
				apply.invoke(window, event);
			} catch (Exception exception) {
				throw new RuntimeException(exception);
			}
			assertEquals("bag/7", field("selectedPath"));
			assertEquals("legendary_tenacity", field("selectedAffix"));
			assertFalse(((JList<?>) field("itemList")).isEnabled());
			assertFalse(((JList<?>) field("affixList")).isEnabled());
			assertFalse(((JButton) field("roll")).isEnabled());
			assertTrue(((JButton) field("keep")).isEnabled());
			assertTrue(((JButton) field("accept")).isEnabled());
			assertEquals(initialSize, window.getSize());
			assertFalse(((JButton) field("roll")).isVisible());
			assertTrue(((JButton) field("keep")).isVisible());
			assertTrue(((JButton) field("accept")).isVisible());
			assertTrue(((Component) field("comparisonSection")).isVisible());
			assertTrue(((javax.swing.JLabel) field("replacement")).getText().contains("<b>NOWY</b>"));
			final javax.swing.JLabel currentLabel = (javax.swing.JLabel) field("current");
			assertFalse(currentLabel.getFont().isBold());
			assertTrue(currentLabel.getText(), currentLabel.getText().contains("color='#f28c28'"));
			assertTrue(currentLabel.getText(), currentLabel.getText().contains("color='#f3e2b8'>3%</font>"));
			final String offered = ((javax.swing.JLabel) field("replacement")).getText();
			assertTrue(offered, offered.contains("color='#f28c28'"));
			assertTrue(offered, offered.contains("color='#f3e2b8'>15%</font>"));
			assertTrue(((AffixRerollWindow.Candidate) ((JList<?>) field("itemList")).getSelectedValue()).caption().contains("miecz chaosu"));
			event.remove("offer_token");
			event.put("selected_affix", "");
			apply(event);
			assertEquals(1, ((JList<?>) field("affixList")).getModel().getSize());
			assertEquals("An unquoted affix must be clickable again after resolving an offer",
					-1, ((JList<?>) field("affixList")).getSelectedIndex());
			try {
				final Method apply = AffixRerollWindow.class.getDeclaredMethod("apply", RPEvent.class);
				apply.setAccessible(true);
				apply.invoke(window, new RPEvent("affix_reroll_event"));
			} catch (Exception exception) {
				throw new RuntimeException(exception);
			}
			assertEquals(initialSize, window.getSize());
			assertTrue(((JButton) field("roll")).isVisible());
			assertFalse(((JButton) field("keep")).isVisible());
			assertFalse(((Component) field("comparisonSection")).isVisible());
			assertFalse(((javax.swing.JLabel) field("replacement")).getText().contains("NOWY"));
		});
	}

	@Test
	public void sectionBordersAndButtonsMatchTheGameTheme() throws Exception {
		openLayoutWindow();
		SwingUtilities.invokeAndWait(() -> {
			assertTrue(window instanceof InternalManagedWindow);
			assertEquals(4, countSections((Container) window));
			for (String name : new String[] {"roll", "keep", "accept", "refresh"}) {
				assertFalse(((JButton) field(name)).isFocusable());
			}
			assertFalse(((JButton) field("roll")).isEnabled());
			assertFalse(((JButton) field("accept")).isEnabled());
		});
	}

	private static void layout(final Container container) {
		container.doLayout();
		for (Component child : container.getComponents()) {
			if (child instanceof Container) layout((Container) child);
		}
	}

	private int countSections(final Container parent) {
		int count = 0;
		for (Component component : parent.getComponents()) {
			if (component instanceof javax.swing.JComponent) {
				final javax.swing.border.Border border = ((javax.swing.JComponent) component).getBorder();
				if (border instanceof CompoundBorder && ((CompoundBorder) border).getOutsideBorder() instanceof TitledBorder) {
					final TitledBorder title = (TitledBorder) ((CompoundBorder) border).getOutsideBorder();
					assertSame(StyleUtil.getStyle().getBorderDown(), title.getBorder());
					assertEquals(StyleUtil.getStyle().getForeground(), title.getTitleColor());
					count++;
				}
			}
			if (component instanceof Container) count += countSections((Container) component);
		}
		return count;
	}

	private Object field(final String name) {
		try {
			final Field field = AffixRerollWindow.class.getDeclaredField(name);
			field.setAccessible(true);
			return field.get(window);
		} catch (Exception exception) {
			throw new RuntimeException(exception);
		}
	}
	private static String allText(final Container parent) {
		final StringBuilder result = new StringBuilder();
		for (final Component child : parent.getComponents()) {
			if (child instanceof javax.swing.JLabel) result.append(((javax.swing.JLabel) child).getText()).append(" ");
			if (child instanceof Container) result.append(allText((Container) child));
		}
		return result.toString();
	}

	private static javax.swing.JLabel findLabel(final Container parent, final String text) {
		for (final Component child : parent.getComponents()) {
			if (child instanceof javax.swing.JLabel && text.equals(((javax.swing.JLabel) child).getText())) {
				return (javax.swing.JLabel) child;
			}
			if (child instanceof Container) {
				final javax.swing.JLabel found = findLabel((Container) child, text);
				if (found != null) return found;
			}
		}
		return null;
	}

	@Test public void changedAffixMarkerPrecedesTheEscapedName() {
		final String html = AffixRerollPresentation.labelHtml("Zaciętość: pełny <opis> afiksu.", true, 250);
		assertTrue(html, html.indexOf("affix_rerolled") < html.indexOf("Zaciętość:"));
		assertEquals(1, html.split("affix_rerolled", -1).length - 1);
	}

	@Test public void listEntriesEscapeBothNamesAndDescriptions() {
		final String html = AffixRerollPresentation.listLabelHtml("<moc>: +5% & <opis>", true, 280, false);
		assertTrue(html, html.contains("<b>&lt;moc&gt;:</b> +5% &amp; &lt;opis&gt;"));
		assertTrue(html, html.indexOf("affix_rerolled") < html.indexOf("&lt;moc&gt;"));
		assertFalse(html, html.contains("<moc>") || html.contains("<opis>"));
	}

	@Test public void ordinaryComparisonsUseTheSameNameAndDescriptionAsTheList() {
		final String label = "Celność: +7%";
		final String name = "<b>Celność:</b> +7%";
		assertTrue(AffixRerollPresentation.labelHtml(label, false, 280, "Obecny afiks: ", false).contains(name));
		assertTrue(AffixRerollPresentation.offerLabelHtml(label, 268, false).contains(name));
		assertFalse(AffixRerollPresentation.labelHtml(label, false, 280, "", false).contains("#f28c28"));
	}

	@Test public void legendaryLabelsShareTheTooltipNumberHighlightingAcrossTheService() {
		final String label = "Zaciętość: trafienia zwiększają obrażenia o 3%, maksymalnie 15%, przez 5 s.";
		final String tooltipStyle = LegendaryAffixPresentation.labelHtml(label);
		assertTrue(tooltipStyle, tooltipStyle.lastIndexOf("</b>") < tooltipStyle.indexOf("trafienia"));
		assertTrue(AffixRerollPresentation.listLabelHtml(label, true, 280, true).contains(tooltipStyle));
		assertTrue(AffixRerollPresentation.labelHtml(label, true, 280, "Obecny afiks: ", true).contains(tooltipStyle));
		assertTrue(AffixRerollPresentation.offerLabelHtml(label, 268, true).contains(tooltipStyle));
		for (String value : Arrays.asList("3%", "15%", "5 s")) {
			assertTrue(tooltipStyle, tooltipStyle.contains("color='#f3e2b8'>" + value + "</font>"));
		}
	}

	@Test public void legendaryDescriptionsAreEscapedBeforeNumericHighlighting() {
		final String html = AffixRerollPresentation.offerLabelHtml("<moc>: +5% & <opis>", 268, true);
		assertTrue(html, html.contains("&lt;moc&gt;"));
		assertTrue(html, html.contains("&amp; &lt;opis&gt;"));
		assertTrue(html, html.contains("color='#f3e2b8'>+5%</font>"));
		assertFalse(html, html.contains("<moc>") || html.contains("<opis>"));
	}

	@Test
	public void repliesRequireTheCurrentRequestWindowAndNpc() {
		final Correlation state = new Correlation("window-a", "42");
		assertFalse(state.accepts(reply("window-a", "42", "window-a:1", "select")));
		final String request = state.nextRequest();
		assertTrue(state.accepts(reply("window-a", "42", request, "select")));
		assertTrue(state.accepts(reply("window-a", "42", request, "offer")));
		assertTrue(state.accepts(reply("window-a", "42", request, "result")));
		assertFalse(state.accepts(reply("window-b", "42", request, "select")));
		assertFalse(state.accepts(reply("window-a", "43", request, "select")));
		assertFalse(state.accepts(reply("window-a", "42", request, "open")));
		assertFalse(state.accepts(reply("window-a", "42", request, "unknown")));
	}

	@Test
	public void refreshInvalidatesLostRollRepliesAndCloseRejectsEveryReply() {
		final Correlation state = new Correlation("window-a", "42");
		final String roll = state.nextRequest();
		final String refresh = state.nextRequest();
		assertFalse(state.accepts(reply("window-a", "42", roll, "offer")));
		assertTrue(state.accepts(reply("window-a", "42", refresh, "offer")));
		state.close();
		assertFalse(state.accepts(reply("window-a", "42", refresh, "offer")));
		assertFalse(state.accepts(reply("window-a", "42", state.nextRequest(), "result")));
	}

	@Test
	public void candidatesKeepTheirDistinctServerPathsRarityAndUpgradeLevels() {
		final RPEvent event = catalog();
		final List<Candidate> candidates = AffixRerollWindow.candidates(event);
		assertEquals(2, candidates.size());
		assertEquals("bag/7", candidates.get(0).path);
		assertEquals("bag/9", candidates.get(1).path);
		assertEquals("miecz +3", candidates.get(0).caption());
		assertEquals("miecz", candidates.get(1).caption());
		assertEquals(ItemRarity.EPIC, candidates.get(0).rarity);
		assertEquals(ItemRarity.RARE, candidates.get(1).rarity);
	}

	@Test
	public void missingOrMismatchedServerListsNeverInventCandidates() {
		assertTrue(AffixRerollWindow.candidates(new RPEvent("affix_reroll_event")).isEmpty());
		final RPEvent event = catalog();
		event.put("candidate_names", Collections.singletonList("miecz"));
		assertTrue(AffixRerollWindow.candidates(event).isEmpty());
		for (String key : Arrays.asList("candidate_paths", "candidate_names", "candidate_classes",
				"candidate_subclasses", "candidate_rarities", "candidate_levels")) {
			event.put(key, Collections.singletonList(""));
		}
		assertTrue(AffixRerollWindow.candidates(event).isEmpty());
	}

	@Test
	public void serverLabelsAreEscapedForSwingHtml() {
		assertEquals("<html><div style='width:250px'>&lt;b&gt;Moc &amp; " +
				"&quot;ogień&quot;&lt;/b&gt;</div></html>",
				AffixRerollWindow.html("<b>Moc & \"ogień\"</b>", 250));
	}

	private static RPEvent reply(final String window, final String npc, final String request, final String phase) {
		final RPEvent event = new RPEvent("affix_reroll_event");
		event.put("window_id", window);
		event.put("npc_id", npc);
		event.put("request_id", request);
		event.put("phase", phase);
		return event;
	}

	private static RPEvent catalog() {
		final RPEvent event = new RPEvent("affix_reroll_event");
		event.put("candidate_paths", Arrays.asList("bag/7", "bag/9"));
		event.put("candidate_names", Arrays.asList("miecz", "miecz"));
		event.put("candidate_classes", Arrays.asList("sword", "sword"));
		event.put("candidate_subclasses", Arrays.asList("sword", "sword"));
		event.put("candidate_rarities", Arrays.asList("epic", "rare"));
		event.put("candidate_levels", Arrays.asList("3", "0"));
		return event;
	}
}
