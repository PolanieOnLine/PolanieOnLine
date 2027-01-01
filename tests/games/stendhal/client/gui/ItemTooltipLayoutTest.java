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
/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.client.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JLabel;
import javax.swing.JToolTip;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.BadLocationException;
import javax.swing.text.LabelView;
import javax.swing.text.Position;
import javax.swing.text.View;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import games.stendhal.client.ClientLanguage;
import games.stendhal.client.entity.factory.EntityFactory;
import games.stendhal.client.gui.styled.StyledToolTipUI;
import games.stendhal.client.gui.wt.core.WtWindowManager;
import games.stendhal.common.constants.ItemTooltip;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.ItemTooltipService;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;
import utilities.RPClass.ItemTestHelper;

public class ItemTooltipLayoutTest {
	private Field preferences;
	private Object previousPreferences;

	@Before
	public void isolatePolishLanguage() throws Exception {
		preferences = WtWindowManager.class.getDeclaredField("properties");
		preferences.setAccessible(true);
		previousPreferences = preferences.get(WtWindowManager.getInstance());
		final Properties values = new Properties();
		values.setProperty("config." + ClientLanguage.PROPERTY, "pl");
		preferences.set(WtWindowManager.getInstance(), values);
	}

	@After
	public void restoreLanguage() throws Exception {
		preferences.set(WtWindowManager.getInstance(), previousPreferences);
	}

	@Test
	public void flatAttackAndDefenseAffixesAppearOnceAfterResistancesNotAmongCoreStats() {
		final RPObject object = ItemTestHelper.createItem("amulet z mithrilu");
		object.put("class", "necklace");
		object.put("rarity_id", "epic");
		put(object, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_ACCESSORY);
		put(object, ItemTooltip.ATTACK, "3");
		put(object, ItemTooltip.DEFENSE, "16");
		put(object, ItemTooltip.AFFIX_FLAT_ATTACK_BONUS, "2");
		put(object, ItemTooltip.AFFIX_FLAT_DEFENSE_BONUS, "4");
		put(object, ItemTooltip.RESISTANCE_PREFIX + "light", "120");
		put(object, ItemTooltip.RESIST_BLEEDING, "0.12");
		final RPObject equipped = ItemTestHelper.createItem("amulet");
		put(equipped, ItemTooltip.AFFIX_FLAT_ATTACK_BONUS, "1");
		put(equipped, ItemTooltip.AFFIX_FLAT_DEFENSE_BONUS, "2");
		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(object), equipped);
		assertTrue(tooltip.contains("+3 ataku"));
		assertTrue(tooltip.contains("+16 pancerza"));
		for (final String line : new String[] {"+2 dodatkowego ataku", "+4 dodatkowego pancerza"}) {
			final int index = tooltip.indexOf(line);
			assertTrue(tooltip, index >= 0);
			assertEquals("An affix must only be shown once", index, tooltip.lastIndexOf(line));
			assertTrue("Flat affixes must stay below resistance affixes", index > tooltip.indexOf("odporności na krwawienie"));
			final String row = tooltip.substring(index, tooltip.indexOf("</tr>", index));
			assertTrue("The affix must retain its right-hand comparison", row.contains("align='right'"));
			assertTrue(row.contains("color='#62d26f'"));
		}
	}

	@Test
	public void comparisonTableRowsRetainTheTooltipTextColor() throws Exception {
		final RPObject object = ItemTestHelper.createItem("pierścień");
		object.put("class", "ring");
		put(object, ItemTooltip.ATTACK, "3");
		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(object), ItemTestHelper.createItem("założony pierścień"));
		SwingUtilities.invokeAndWait(() -> {
			try {
				final JLabel label = new JLabel(tooltip);
				label.setForeground(Color.BLACK);
				final View view = (View) label.getClientProperty(BasicHTML.propertyKey);
				final String text = documentText(view);
				final int titleOffset = text.indexOf("Pierścień");
				final int attackOffset = text.indexOf("+3 ataku");
				assertTrue("The item title must be present", titleOffset >= 0);
				assertTrue("The compared stat must be present", attackOffset >= 0);
				final Color titleColor = textColor(view, titleOffset);
				assertNotNull("The item title must have a readable color", titleColor);
				assertEquals("Table cells must inherit the tooltip's readable color",
						titleColor, textColor(view, attackOffset));
			} catch (final BadLocationException e) {
				throw new AssertionError(e);
			}
		});
	}

	private static Color textColor(final View view, final int offset) {
		if (view instanceof LabelView && view.getStartOffset() <= offset && view.getEndOffset() > offset) {
			return ((LabelView) view).getForeground();
		}
		for (int i = 0; i < view.getViewCount(); i++) {
			final Color color = textColor(view.getView(i), offset);
			if (color != null) {
				return color;
			}
		}
		return null;
	}

	@Test
	public void comparisonValuesRenderInARightHandColumnOnTheStatLine() throws Exception {
		final RPObject object = ItemTestHelper.createItem("pierścień");
		object.put("class", "ring");
		put(object, ItemTooltip.ATTACK, "3");
		put(object, ItemTooltip.DEFENSE, "7");
		final RPObject equipped = ItemTestHelper.createItem("pierścień");
		equipped.put("class", "ring");
		put(equipped, ItemTooltip.DEFENSE, "2");
		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(object), equipped);
		SwingUtilities.invokeAndWait(() -> {
			try {
				final JLabel label = new JLabel(tooltip);
				final View view = (View) label.getClientProperty(BasicHTML.propertyKey);
				final Rectangle allocation = preferredBounds(view);
				assertTrue("Comparisons must not force a wide tooltip", allocation.width <= 245);
				final String text = documentText(view);
				final Rectangle attack = view.modelToView(text.indexOf("+3 ataku"), allocation, Position.Bias.Forward).getBounds();
				final Rectangle attackDelta = view.modelToView(text.lastIndexOf("+3"), allocation, Position.Bias.Forward).getBounds();
				final Rectangle defense = view.modelToView(text.indexOf("+7 pancerza"), allocation, Position.Bias.Forward).getBounds();
				final Rectangle defenseDelta = view.modelToView(text.lastIndexOf("+5"), allocation, Position.Bias.Forward).getBounds();
				assertTrue("Attack comparison must stay on the stat line", Math.abs(attack.y - attackDelta.y) <= 1);
				assertTrue("Defense comparison must stay on the stat line", Math.abs(defense.y - defenseDelta.y) <= 1);
				assertTrue("Comparisons must align at the right edge", Math.abs(attackDelta.x - defenseDelta.x) <= 1);
				assertTrue("Comparisons must not remain inline after the label", attackDelta.x > allocation.width * 0.7);
			} catch (final BadLocationException e) {
				throw new AssertionError(e);
			}
		});
	}

	@Test
	public void weaponSpeedDescriptionStartsBelowTheComparedAttackRate() throws Exception {
		final RPObject object = ItemTestHelper.createItem("ciupaga");
		put(object, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_WEAPON);
		put(object, ItemTooltip.DAMAGE_MIN, "26");
		put(object, ItemTooltip.DAMAGE_MAX, "37");
		put(object, ItemTooltip.ATTACKS_PER_SECOND, "1.67");
		final RPObject equipped = ItemTestHelper.createItem("ciupaga");
		put(equipped, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_WEAPON);
		put(equipped, ItemTooltip.DAMAGE_MIN, "25");
		put(equipped, ItemTooltip.DAMAGE_MAX, "39");
		put(equipped, ItemTooltip.ATTACKS_PER_SECOND, "1.5");
		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(object), equipped);
		SwingUtilities.invokeAndWait(() -> {
			try {
				final JLabel label = new JLabel(tooltip);
				final View view = (View) label.getClientProperty(BasicHTML.propertyKey);
				final Rectangle allocation = preferredBounds(view);
				final String text = documentText(view);
				final Rectangle rate = view.modelToView(text.indexOf("1,67 ataku"), allocation, Position.Bias.Forward).getBounds();
				final Rectangle description = view.modelToView(text.indexOf("(Szybka broń)"), allocation, Position.Bias.Forward).getBounds();
				final Rectangle delta = view.modelToView(text.indexOf("+0,17"), allocation, Position.Bias.Forward).getBounds();
				assertTrue("The speed description must start on the next line", description.y >= rate.y + rate.height);
				assertTrue("The speed description must align with the rate", Math.abs(description.x - rate.x) <= 1);
				assertTrue("The comparison must stay beside the rate, not its description", Math.abs(delta.y - rate.y) <= 1);
			} catch (final BadLocationException e) {
				throw new AssertionError(e);
			}
		});
	}
	@Test
	public void accessoryShowsCoreAttackSeparatelyFromRegularAndLegendaryAffixes() {
		final RPObject object = ItemTestHelper.createItem("pierścień z mithrilu");
		object.put("class", "ring");
		object.put("rarity_id", "legendary");
		put(object, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_ACCESSORY);
		put(object, ItemTooltip.ATTACK, "3");
		put(object, ItemTooltip.AFFIX_FLAT_ATTACK_BONUS, "1");
		put(object, ItemTooltip.LEGENDARY_RELIC_POWER, "5");

		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(object));

		assertTrue(tooltip.contains("+3 ataku"));
		assertTrue(tooltip.contains("+1 dodatkowego ataku"));
		assertTrue(tooltip.contains("Relikt Mocy:"));
		assertTrue(tooltip.contains("pkt. dodatkowego ataku."));
		assertFalse(tooltip.contains("ataku z affixu"));
		assertFalse(tooltip.contains("+9 ataku"));
		assertTrue(tooltip.indexOf("+3 ataku")
				< tooltip.indexOf("+1 dodatkowego ataku"));
		assertTrue(tooltip.indexOf("+1 dodatkowego ataku")
				< tooltip.indexOf("Relikt Mocy:"));
	}

	@Test
	public void flatDefenseAndBastionUseAdditionalDefenseWording() {
		final RPObject object = ItemTestHelper.createItem("pancerz legendarny");
		object.put("class", "armor");
		object.put("rarity_id", "legendary");
		put(object, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_ARMOUR);
		put(object, ItemTooltip.DEFENSE, "28");
		put(object, ItemTooltip.AFFIX_FLAT_DEFENSE_BONUS, "4");
		put(object, ItemTooltip.LEGENDARY_BASTION_BONUS, "10");

		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(object));

		assertTrue(tooltip.contains("28 pkt. pancerza"));
		assertTrue(tooltip.contains("+4 dodatkowego pancerza"));
		assertTrue(tooltip.contains("Niezłomny Bastion:"));
		assertTrue(tooltip.contains("pkt. dodatkowego pancerza."));
		assertFalse(tooltip.contains("pancerza z affixu"));
	}

	@Test
	public void bonusSignsAlignAcrossCoreLifeStealResistanceAndAffixSections() throws Exception {
		assertBonusAlignment(false);
	}

	@Test
	public void bonusSignsStayAlignedWithComparisonValuesOnTheRight() throws Exception {
		assertBonusAlignment(true);
	}

	@Test
	public void descriptiveAffixesAlignWithStandardBonusRows() throws Exception {
		final RPObject item = ItemTestHelper.createItem("descriptive alignment ring");
		put(item, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_ACCESSORY);
		put(item, ItemTooltip.DEFENSE, "10");
		put(item, ItemTooltip.ATTACK, "5");
		put(item, ItemTooltip.RATE_INCREASE, "1");
		put(item, ItemTooltip.STEADY_HAND, "0.1");
		put(item, ItemTooltip.POISON_POTENCY, "0.2");
		put(item, ItemTooltip.ARMOR_CRUSHING, "0.15");
		put(item, ItemTooltip.CRITICAL_HARDENING, "0.08");
		put(item, ItemTooltip.LEGENDARY_IRON_WILL, "1");
		put(item, ItemTooltip.LEGENDARY_LIFE_TIDE, "1");
		final String html = ItemRarityPresentation.buildItemToolTip(EntityFactory.createEntity(item), null);
		checkStyledTooltip(html, (view, text, bounds) -> {
			final int expectedX = view.modelToView(text.indexOf("◆"), bounds, Position.Bias.Forward).getBounds().x;
			final int attackY = view.modelToView(text.indexOf("+5 ataku"), bounds, Position.Bias.Forward).getBounds().y;
			final int defenseY = view.modelToView(text.indexOf("+10 pancerza"), bounds, Position.Bias.Forward).getBounds().y;
			final int rateY = view.modelToView(text.indexOf("-1 do wagi"), bounds, Position.Bias.Forward).getBounds().y;
			final int steadyY = view.modelToView(text.indexOf("Pewna ręka"), bounds, Position.Bias.Forward).getBounds().y;
			assertEquals("Regular descriptions must keep standard bonus line spacing", defenseY - attackY, steadyY - rateY);

			for (final String title : new String[] {"Pewna ręka", "Zjadliwość", "Kruszenie", "Hartowanie"}) {
				final int diamond = text.lastIndexOf("◆", text.indexOf(title));
				assertEquals(title, expectedX, view.modelToView(diamond, bounds, Position.Bias.Forward).getBounds().x);
			}
			for (final String title : new String[] {"Żelazna Wola", "Przypływ życia"}) {
				assertEquals(title, expectedX, view.modelToView(text.indexOf(title), bounds, Position.Bias.Forward).getBounds().x);
			}
		});
	}

	private void assertBonusAlignment(final boolean comparing) throws Exception {
		final RPObject item = ItemTestHelper.createItem("alignment ring");
		item.put("rarity_id", "epic");
		put(item, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_WEAPON);
		put(item, ItemTooltip.SKILL_ATTACK, "7");
		put(item, ItemTooltip.DEFENSE, "10");
		put(item, ItemTooltip.BASE_LIFESTEAL, "0.1");
		put(item, ItemTooltip.EFFECTIVE_LIFESTEAL, "0.1");
		put(item, ItemTooltip.RESISTANCE_PREFIX + "light", "120");
		put(item, ItemTooltip.PARRY_CHANCE, "0.5");
		final RPObject equipped = ItemTestHelper.createItem("equipped alignment ring");
		put(equipped, ItemTooltip.DEFENSE, "5");
		put(equipped, ItemTooltip.SKILL_ATTACK, "3");
		put(equipped, ItemTooltip.BASE_LIFESTEAL, "0.05");
		put(equipped, ItemTooltip.EFFECTIVE_LIFESTEAL, "0.05");
		final String html = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(item), comparing ? equipped : null);
		checkStyledTooltip(html, (view, text, bounds) -> {
			Integer expectedX = null;
			int count = 0;
			final Matcher signs = Pattern.compile("◆[ \\u00a0]+([+-])").matcher(text);
			while (signs.find()) {
				final int index = signs.start(1);
				final Rectangle position = view.modelToView(index, bounds, Position.Bias.Forward).getBounds();
				final int x = position.x;
				if (expectedX == null) {
					expectedX = x;
				}
				assertEquals("Bonus sign in " + text.substring(index), expectedX.intValue(), x);
				count++;
			}
			assertEquals("All five bonus rows must be rendered", 5, count);
		});
	}

	private static void checkStyledTooltip(final String html, final TooltipCheck check) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JToolTip tooltip = new JToolTip();
			final StyledToolTipUI ui = new StyledToolTipUI(null);
			try {
				tooltip.setTipText(html);
				ui.installUI(tooltip);
				tooltip.setSize(tooltip.getPreferredSize());
				final View view = (View) tooltip.getClientProperty(BasicHTML.propertyKey);
				final Rectangle bounds = new Rectangle(0, 0, tooltip.getWidth(), tooltip.getHeight());
				check.run(view, documentText(view), bounds);
			} catch (BadLocationException exception) {
				throw new AssertionError(exception);
			} finally {
				ui.uninstallUI(tooltip);
			}
		});
	}

	private static String documentText(final View view) throws BadLocationException {
		return view.getDocument().getText(0, view.getDocument().getLength());
	}

	private static Rectangle preferredBounds(final View view) {
		final Rectangle bounds = new Rectangle(0, 0,
				(int) Math.ceil(view.getPreferredSpan(View.X_AXIS)),
				(int) Math.ceil(view.getPreferredSpan(View.Y_AXIS)));
		view.setSize(bounds.width, bounds.height);
		return bounds;
	}

	private interface TooltipCheck {
		void run(View view, String text, Rectangle bounds) throws BadLocationException;
	}

	private static void put(final RPObject object, final String key, final String value) {
		object.put(ItemTooltip.ATTRIBUTE, key, value);
	}

	@Test
	public void weaponAndAccessoryArmorUseTheSameSignedDiamondRow() {
		for (final String category : new String[] {ItemTooltip.CATEGORY_WEAPON, ItemTooltip.CATEGORY_ACCESSORY}) {
			final RPObject object = new RPObject(ItemTestHelper.createItem("armor formatting " + category));
			put(object, ItemTooltip.CATEGORY, category);
			put(object, ItemTooltip.DEFENSE, "10");
			assertEquals(category, ItemRarityPresentation.resolveCategory(object));
			final String tooltip = ItemRarityPresentation.buildItemToolTip(EntityFactory.createEntity(object));
			assertTrue(tooltip, tooltip.contains("&#9670; +10 pancerza"));
			assertFalse(tooltip, tooltip.contains("Pancerz: 10"));
		}
	}

	@Test
	public void lifeStealUsesTheSameDiamondAndSignedBonusStyleAsOtherStats() {
		final RPObject object = ItemTestHelper.createItem("life steal armour");
		put(object, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_ACCESSORY);
		put(object, ItemTooltip.DEFENSE, "10");
		put(object, ItemTooltip.LIFESTEAL, "0.10");
		put(object, ItemTooltip.BASE_LIFESTEAL, "0.10");
		put(object, ItemTooltip.EFFECTIVE_LIFESTEAL, "0.10");
		final String tooltip = ItemRarityPresentation.buildItemToolTip(EntityFactory.createEntity(object));
		assertTrue(tooltip, tooltip.contains("&#9670; +10 pancerza"));
		assertTrue(tooltip, tooltip.contains("&#9670; +10% kradzieży życia"));
		assertFalse(tooltip, tooltip.contains("Kradzież życia:"));
	}

	@Test
	public void lifeStealIsAStatAndEffectivenessIsASeparateAffix() {
		final RPObject object = ItemTestHelper.createItem("life steal sword");
		put(object, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_WEAPON);
		put(object, "lifesteal", "0.075");
		put(object, "base_lifesteal", "0.075");
		put(object, "affix_lifesteal", "0.0");
		put(object, "effective_lifesteal", "0.09");
		put(object, "lifesteal_effectiveness", "20");

		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(object), null);

		assertTrue(tooltip, tooltip.contains("&#9670; +9% kradzieży życia (+1,5%)"));
		assertFalse(tooltip, tooltip.contains("Łączna kradzież życia"));
		assertTrue(tooltip, tooltip.contains("+20% skuteczności kradzieży życia"));
		assertFalse(tooltip, tooltip.contains("+7,5% kradzieży życia"));
		assertFalse(tooltip.toLowerCase().contains("bazow"));
	}

	@Test
	public void itemWithoutLifeStealComparesAgainstEquippedCoreStatNotAnInventedAffix() {
		final RPObject current = ItemTestHelper.createItem("plain ring");
		put(current, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_ACCESSORY);
		final RPObject equipped = ItemTestHelper.createItem("life steal ring");
		put(equipped, "lifesteal", "0.075");
		put(equipped, "base_lifesteal", "0.075");
		put(equipped, "affix_lifesteal", "0");
		put(equipped, "effective_lifesteal", "0.09");
		put(equipped, "lifesteal_effectiveness", "20");
		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(current), equipped);
		assertTrue(tooltip, tooltip.contains("&#9670; +0% kradzieży życia"));
		assertFalse(tooltip, tooltip.contains("Łączna kradzież życia"));
		assertTrue(tooltip, tooltip.contains("color='#ef6a62'>-9,0</font>"));
		assertEquals(tooltip, tooltip.indexOf("+0% kradzieży życia"),
				tooltip.lastIndexOf("+0% kradzieży życia"));
	}

	@Test
	public void equipmentAttackPenaltiesAreNotMaskedByZeroOrMissingOtherAttack() {
		final String[][] attacks = {
				{"-5", null, "-5"}, {"-5", "0", "-5"},
				{null, "-4", "-4"}, {"0", "-4", "-4"},
				{"-5", "-3", "-3"}, {"4", "7", "+7"}
		};
		for (final String[] values : attacks) {
			final RPObject object = ItemTestHelper.createItem("attack tooltip armour");
			object.put("class", "armor");
			put(object, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_ARMOUR);
			put(object, ItemTooltip.DEFENSE, "40");
			if (values[0] != null) put(object, ItemTooltip.ATTACK, values[0]);
			if (values[1] != null) put(object, ItemTooltip.RANGED_ATTACK, values[1]);

			final String tooltip = ItemRarityPresentation.buildItemToolTip(
					EntityFactory.createEntity(object), null);

			assertTrue(tooltip, tooltip.contains(values[2] + " ataku"));
			assertTrue(tooltip.contains("40 pkt. pancerza"));
		}
	}

	@Test
	public void attackComparisonUsesNegativeEquippedValue() {
		final RPObject current = ItemTestHelper.createItem("current ring");
		put(current, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_ACCESSORY);
		put(current, ItemTooltip.ATTACK, "-2");
		final RPObject equipped = ItemTestHelper.createItem("equipped ring");
		put(equipped, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_ACCESSORY);
		put(equipped, ItemTooltip.ATTACK, "-5");

		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(current), equipped);

		assertTrue(tooltip, tooltip.contains("-2 ataku"));
		assertTrue(tooltip, tooltip.contains("color='#62d26f'>+3</font>"));
	}

	@Test
	public void upgradedEquipmentDoesNotFallBackToCancelledRawAttackPenalty() {
		final Item item =
				ItemTestHelper.createItem("upgraded gloves");
		item.put("class", "glove");
		item.put("atk", -1);
		item.put(Item.MAX_UPGRADE_LEVEL_ATTRIBUTE, 1);
		item.put(Item.UPGRADE_LEVEL_ATTRIBUTE, 1);
		ItemTooltipService.update(item);

		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(item), null);

		assertFalse(tooltip, tooltip.contains(" ataku"));
	}

	@Test
	public void zeroAttackWithoutComparisonRemainsHidden() {
		final RPObject object = ItemTestHelper.createItem("neutral ring");
		put(object, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_ACCESSORY);
		put(object, ItemTooltip.ATTACK, "0");

		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(object), null);

		assertFalse(tooltip, tooltip.contains(" ataku"));
	}

	@Test
	public void expandedWeaponAffixesUseReadablePercentLabels() {
		final RPObject object = ItemTestHelper.createItem("affix tooltip sword");
		object.put("class", "sword");
		put(object, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_WEAPON);
		put(object, ItemTooltip.ATTACK, "30");
		put(object, ItemTooltip.DAMAGE_MIN, "27");
		put(object, ItemTooltip.DAMAGE_MAX, "33");
		put(object, ItemTooltip.ATTACKS_PER_SECOND, "1.0");
		put(object, ItemTooltip.CRITICAL_DAMAGE_BONUS, "0.20");
		put(object, ItemTooltip.BLEED_ON_HIT, "0.10");
		put(object, ItemTooltip.EXECUTE_DAMAGE, "0.25");
		put(object, ItemTooltip.POISON_ON_HIT, "0.08");
		put(object, ItemTooltip.DISTANCE_DAMAGE, "0.15");

		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(object));

		assertTrue(tooltip.contains("+20% obrażeń trafienia krytycznego"));
		assertTrue(tooltip.contains("+10% szansy na krwawienie"));
		assertTrue(tooltip.contains("+25% obrażeń poniżej 25% PW celu"));
		assertTrue(tooltip.contains("+8% szansy na zatrucie"));
		assertTrue(tooltip.contains("+15% obrażeń z dystansu"));
	}

	@Test
	public void equipmentAffixesUseReadableFlatAndResistanceLabels() {
		final RPObject object = ItemTestHelper.createItem("affix tooltip armour");
		object.put("class", "armor");
		put(object, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_ARMOUR);
		put(object, ItemTooltip.DEFENSE, "45");
		put(object, ItemTooltip.FLAT_DEFENSE_BONUS, "5");
		put(object, ItemTooltip.RESIST_POISONED, "0.20");
		put(object, ItemTooltip.RESIST_BLEEDING, "0.15");
		put(object, ItemTooltip.RESIST_SHOCKED, "0.12");
		put(object, ItemTooltip.RESIST_CONFUSED, "0.18");
		put(object, ItemTooltip.RESIST_HEAVY, "0.25");
		put(object, ItemTooltip.RESIST_STUNNED, "0.30");

		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(object));

		assertTrue(tooltip.contains("45 pkt. pancerza"));
		assertTrue(tooltip.contains("+5 pancerza z affixu"));
		assertTrue(tooltip.contains("+20% odporności na zatrucie"));
		assertTrue(tooltip.contains("+15% odporności na krwawienie"));
		assertTrue(tooltip.contains("+12% odporności na szok"));
		assertTrue(tooltip.contains("+18% odporności na dezorientację"));
		assertFalse(tooltip.contains("odporności na spowolnienie"));
		assertTrue(tooltip.contains("+30% odporności na ogłuszenie"));
	}

	@Test
	public void accessoryFlatAttackAffixIsDistinguishedFromFinalAttack() {
		final RPObject object = ItemTestHelper.createItem("affix tooltip ring");
		object.put("class", "ring");
		put(object, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_ACCESSORY);
		put(object, ItemTooltip.ATTACK, "4");
		put(object, ItemTooltip.FLAT_ATTACK_BONUS, "2");

		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(object));

		assertTrue(tooltip.contains("+4 ataku"));
		assertTrue(tooltip.contains("+2 ataku z affixu"));
	}

	@Test
	public void testWeaponUsesEquippedWeaponInsteadOfShield() {
		final RPObject player = new RPObject();
		final RPObject sword = item("equipped sword", ItemTooltip.CATEGORY_WEAPON,
				"rhand;lhand");
		final RPObject shield = item("equipped shield", ItemTooltip.CATEGORY_ARMOUR,
				"lhand;rhand");
		add(player, "lhand", shield);
		add(player, "rhand", sword);
		final RPObject candidate = item("candidate sword",
				ItemTooltip.CATEGORY_WEAPON, "lhand;rhand");

		assertSame(sword, EquipmentComparisonResolver.resolve(candidate, player));
	}

	@Test
	public void testShieldUsesLeftHandAndSameCategory() {
		final RPObject player = new RPObject();
		final RPObject shield = item("equipped shield", ItemTooltip.CATEGORY_ARMOUR,
				"lhand;rhand");
		shield.put("class", "shield");
		add(player, "lhand", shield);
		final RPObject candidate = item("candidate shield",
				ItemTooltip.CATEGORY_ARMOUR, "rhand;lhand");
		candidate.put("class", "shield");

		assertSame(shield, EquipmentComparisonResolver.resolve(candidate, player));
	}

	@Test
	public void testEquippedItemIsNotComparedWithItself() {
		final RPObject player = new RPObject();
		final RPObject equipped = item("equipped ring",
				ItemTooltip.CATEGORY_ACCESSORY, "finger;fingerb");
		add(player, "finger", equipped);

		assertNull(EquipmentComparisonResolver.resolve(equipped, player));
	}

	@Test
	public void testNonEquipmentItemHasNoComparison() {
		final RPObject player = new RPObject();
		add(player, "rhand", item("sword", ItemTooltip.CATEGORY_WEAPON,
				"rhand"));
		final RPObject potion = item("potion", ItemTooltip.CATEGORY_OTHER, null);

		assertNull(EquipmentComparisonResolver.resolve(potion, player));
	}

	@Test
	public void testItemInPlayerBagIsComparedWithEquipment() {
		final RPObject player = new RPObject();
		final RPObject equipped = item("equipped sword",
				ItemTooltip.CATEGORY_WEAPON, "rhand;lhand");
		add(player, "rhand", equipped);
		final RPObject candidate = item("candidate sword",
				ItemTooltip.CATEGORY_WEAPON, "rhand;lhand");
		add(player, "bag", candidate);

		assertSame(equipped, EquipmentComparisonResolver.resolve(candidate, player));
	}

	private RPObject item(final String name, final String category,
			final String slots) {
		final RPObject item = ItemTestHelper.createItem(name);
		item.put(ItemTooltip.ATTRIBUTE, ItemTooltip.CATEGORY, category);
		if (slots != null) {
			item.put(ItemTooltip.ATTRIBUTE, ItemTooltip.EQUIPMENT_SLOTS, slots);
		}
		return item;
	}

	private void add(final RPObject player, final String slotName,
			final RPObject item) {
		if (!player.hasSlot(slotName)) {
			player.addSlot(new RPSlot(slotName));
		}
		player.getSlot(slotName).add(item);
	}
}
