/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
package games.stendhal.client.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.util.Properties;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import games.stendhal.client.ClientLanguage;
import games.stendhal.client.entity.factory.EntityFactory;
import games.stendhal.client.gui.wt.core.WtWindowManager;
import games.stendhal.common.constants.ItemTooltip;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.events.AffixRerollEvent;
import marauroa.common.game.RPObject;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class LegendaryAffixPresentationTest {
	@Test public void changedAffixHasOneSmallIconBeforeItsName() {
		final RPObject object = ItemTestHelper.createItem("rerolled");
		put(object, ItemTooltip.LEGENDARY_TENACITY, "1");
		put(object, ItemTooltip.LEGENDARY_CLEAVE, "1");
		put(object, "rerolled_affix", "legendary_tenacity");
		final String html = LegendaryAffixPresentation.build(object);
		assertTrue(html, html.indexOf("affix_rerolled") < html.indexOf("Zaciętość:"));
		assertEquals(1, html.split("affix_rerolled", -1).length - 1);
	}

	@Test public void changedOrdinaryDescriptionUsesArrowsInsteadOfADiamond() {
		final RPObject object = ItemTestHelper.createItem("rerolled");
		put(object, ItemTooltip.STEADY_HAND, "0.1");
		put(object, "rerolled_affix", "steady_hand");
		final String html = LegendaryAffixPresentation.build(object);
		assertFalse(html, html.contains("&#9670;"));
		assertTrue(html, html.indexOf("affix_rerolled") >= 0 && html.indexOf("affix_rerolled") < html.indexOf("Pewna ręka:"));
	}

	@Test
	public void everyNewLegendaryFollowsAllOrdinaryAffixes() {
		final String[][] legendaries = {
				{ItemTooltip.LEGENDARY_DEFENSE_CIRCLE, "Krąg obrony"},
				{ItemTooltip.LEGENDARY_HUNTERS_RESOLVE, "Hart łowcy"},
				{ItemTooltip.LEGENDARY_LAST_STAND, "Ostatni zryw"},
				{ItemTooltip.LEGENDARY_LIFE_TIDE, "Przypływ życia"},
				{ItemTooltip.LEGENDARY_CLEAVE, "Rozmach"},
				{ItemTooltip.LEGENDARY_TENACITY, "Zaciętość"},
				{ItemTooltip.LEGENDARY_BREACH, "Przełamanie"},
				{ItemTooltip.LEGENDARY_QUICK_RECOVERY, "Szybkie otrząśnięcie"}
		};
		for (final String[] legendary : legendaries) {
			final RPObject object = ItemTestHelper.createItem("affix display order");
			put(object, ItemTooltip.STEADY_HAND, "0.1");
			put(object, ItemTooltip.POISON_POTENCY, "0.25");
			put(object, ItemTooltip.SPIKED_PLATING, "0.25");
			put(object, ItemTooltip.ARMOR_CRUSHING, "0.15");
			put(object, ItemTooltip.CRITICAL_HARDENING, "0.08");
			put(object, ItemTooltip.HUNTER_MARK, "1");
			put(object, ItemTooltip.GIANT_SLAYER, "1");
			put(object, legendary[0], "1");
			final String html = LegendaryAffixPresentation.build(object);
			final int legendaryPosition = html.indexOf(legendary[1] + ":");
			assertTrue(legendary[1], legendaryPosition >= 0);
			for (final String ordinary : new String[] {"Pewna ręka", "Zjadliwość", "Kolczaste okucie",
					"Kruszenie", "Hartowanie", "Znak łowcy", "Łowca olbrzymów"}) {
				final int ordinaryPosition = html.indexOf(ordinary + ":");
				assertTrue(ordinary + " must precede " + legendary[1],
						ordinaryPosition >= 0 && ordinaryPosition < legendaryPosition);
			}
		}
	}

	@Test
	public void allFiveNewAffixesUseTheEstablishedDescriptionSection() {
		final RPObject object = ItemTestHelper.createItem("new affixes");
		put(object, ItemTooltip.STEADY_HAND, "0.1");
		put(object, ItemTooltip.POISON_POTENCY, "0.25");
		put(object, ItemTooltip.LEGENDARY_DEFENSE_CIRCLE, "1");
		put(object, ItemTooltip.LEGENDARY_HUNTERS_RESOLVE, "1");
		put(object, ItemTooltip.LEGENDARY_LAST_STAND, "1");
		final String text = LegendaryAffixPresentation.build(object);
		for (final String name : new String[] {"Pewna ręka", "Zjadliwość", "Krąg obrony", "Hart łowcy", "Ostatni zryw"}) {
			assertTrue(text, text.contains(name));
		}
		assertTrue(text.contains("10%"));
		assertTrue(text.contains("25%"));
		assertTrue(text.contains("12%"));
	}

	@Test
	public void completeLegendaryDescriptionsKeepNumbersCream() {
		final String[][] affixes = {
				{ItemTooltip.LEGENDARY_DEFENSE_CIRCLE, "3%", "12%"},
				{ItemTooltip.LEGENDARY_HUNTERS_RESOLVE, "10%", "4 s"},
				{ItemTooltip.LEGENDARY_LAST_STAND, "30%", "20%"},
				{ItemTooltip.LEGENDARY_LIFE_TIDE, "20%", "10 s", "20 PZ", "2 s"},
				{ItemTooltip.LEGENDARY_CLEAVE, "4", "30%", "2"},
				{ItemTooltip.LEGENDARY_TENACITY, "3%", "15%", "5 s"},
				{ItemTooltip.LEGENDARY_BREACH, "15%", "6 s"},
				{ItemTooltip.LEGENDARY_QUICK_RECOVERY, "30%"}
		};
		for (final String[] affix : affixes) {
			final RPObject object = ItemTestHelper.createItem("legendary formatting");
			put(object, affix[0], "1");
			final String html = LegendaryAffixPresentation.build(object);
			for (int index = 1; index < affix.length; index++) {
				assertTrue(html, html.contains("color='#f3e2b8'>" + affix[index] + "</font>"));
			}
			assertFalse(html, html.contains("&#9670;"));
		}
	}

	private Field preferences;
	private Object previousPreferences;
	@Before public void isolatePolishLanguage() throws Exception {
		preferences = WtWindowManager.class.getDeclaredField("properties");
		preferences.setAccessible(true);
		previousPreferences = preferences.get(WtWindowManager.getInstance());
		Properties values = new Properties();
		values.setProperty("config." + ClientLanguage.PROPERTY, "pl");
		preferences.set(WtWindowManager.getInstance(), values);
	}
	@After public void restoreLanguage() throws Exception {
		preferences.set(WtWindowManager.getInstance(), previousPreferences);
	}
	@Test
	public void deepWoundsUsesPolishOrangeTextCreamNumbersAndNoDiamond() {
		final RPObject object = ItemTestHelper.createItem("legendary sword");
		put(object, ItemTooltip.LEGENDARY_DEEP_WOUNDS, "1.0");

		final String html = LegendaryAffixPresentation.build(object);

		assertTrue(html.contains("Głębokie Rany:"));
		assertTrue(html.contains("15%"));
		assertTrue(html.contains("35%"));
		assertTrue(html.contains("#f28c28"));
		assertTrue(html.contains("#f3e2b8"));
		assertFalse(html.contains("&#9670;"));
		assertFalse(html.contains("◆"));
	}

	@Test
	public void allLegendaryTitlesArePolish() {
		final RPObject object = ItemTestHelper.createItem("legendary set");
		put(object, ItemTooltip.LEGENDARY_DEEP_WOUNDS, "1.0");
		put(object, ItemTooltip.LEGENDARY_ARMOR_BREAKER, "1.0");
		put(object, ItemTooltip.LEGENDARY_LONGSHOT, "1.0");
		put(object, ItemTooltip.LEGENDARY_EXECUTIONER, "1.0");
		put(object, ItemTooltip.LEGENDARY_DUEL_MASTER, "1.0");
		put(object, ItemTooltip.LEGENDARY_CRUSHING_BLOW, "1.0");
		put(object, ItemTooltip.LEGENDARY_STUNNING_FORCE, "1.0");
		put(object, ItemTooltip.LEGENDARY_BINDING_STRIKE, "1.0");
		put(object, ItemTooltip.LEGENDARY_MERCILESS_REACH, "1.0");
		put(object, ItemTooltip.LEGENDARY_FALCON_EYE, "1.0");
		put(object, ItemTooltip.LEGENDARY_FIRST_SALVO, "1.0");
		put(object, ItemTooltip.LEGENDARY_POWER_OVERLOAD, "1.0");
		put(object, ItemTooltip.LEGENDARY_ARCANE_FOCUS, "1.0");
		put(object, ItemTooltip.LEGENDARY_BASTION_BONUS, "24");
		put(object, ItemTooltip.LEGENDARY_IRON_WILL, "1.0");
		put(object, ItemTooltip.LEGENDARY_UNYIELDING_PROTECTION, "1.0");
		put(object, ItemTooltip.LEGENDARY_RELIC_POWER, "6");
		put(object, ItemTooltip.LEGENDARY_HERO_EYE, "1.0");
		put(object, ItemTooltip.LEGENDARY_GUARDIAN_SEAL, "1.0");

		final String html = LegendaryAffixPresentation.build(object);

		assertTrue(html.contains("Głębokie Rany:"));
		assertTrue(html.contains("Łamacz Pancerzy:"));
		assertTrue(html.contains("Dalekosiężność:"));
		assertTrue(html.contains("Egzekutor:"));
		assertTrue(html.contains("Mistrz Pojedynku:"));
		assertTrue(html.contains("Miażdżący Cios:"));
		assertTrue(html.contains("Ogłuszająca Siła:"));
		assertFalse(html.contains("Pętający Cios:"));
		assertTrue(html.contains("Bezlitosny Zasięg:"));
		assertTrue(html.contains("Sokole Oko:"));
		assertTrue(html.contains("Pierwsza Salwa:"));
		assertTrue(html.contains("Przeciążenie Mocy:"));
		assertTrue(html.contains("Skupienie Arkanów:"));
		assertTrue(html.contains("Niezłomny Bastion:"));
		assertTrue(html.contains("Żelazna Wola:"));
		assertTrue(html.contains("Nieugięta Ochrona:"));
		assertTrue(html.contains("Relikt Mocy:"));
		assertTrue(html.contains("Oko Bohatera:"));
		assertTrue(html.contains("Pieczęć Strażnika:"));
		assertTrue(html.contains("+24"));
		assertTrue(html.contains("+6"));
	}

	@Test
	public void newLegendaryDescriptionsExposeTheirActualThresholdsAndBonuses() {
		final RPObject object = ItemTestHelper.createItem("legendary details");
		put(object, ItemTooltip.LEGENDARY_DUEL_MASTER, "1.0");
		put(object, ItemTooltip.LEGENDARY_STUNNING_FORCE, "1.0");
		put(object, ItemTooltip.LEGENDARY_BINDING_STRIKE, "1.0");
		put(object, ItemTooltip.LEGENDARY_MERCILESS_REACH, "1.0");
		put(object, ItemTooltip.LEGENDARY_FALCON_EYE, "1.0");
		put(object, ItemTooltip.LEGENDARY_FIRST_SALVO, "1.0");
		put(object, ItemTooltip.LEGENDARY_POWER_OVERLOAD, "1.0");
		put(object, ItemTooltip.LEGENDARY_UNYIELDING_PROTECTION, "1.0");
		put(object, ItemTooltip.LEGENDARY_HERO_EYE, "1.0");

		final String html = LegendaryAffixPresentation.build(object);

		assertTrue(html.contains("+5 pkt proc."));
		assertTrue(html.contains("+30%"));
		assertTrue(html.contains("ogłuszenie"));
		assertTrue(html.contains("3 s"));
		assertTrue(html.contains("4 s"));
		assertTrue(html.contains("przeciw graczom"));
		assertFalse(html.contains("ociężałości"));
		assertTrue(html.contains("+1 pole"));
		assertTrue(html.contains("4 pól"));
		assertTrue(html.contains("+10 pkt proc."));
		assertTrue(html.contains("80%"));
		assertTrue(html.contains("+50%"));
		assertTrue(html.contains("30%"));
		assertTrue(html.contains("15%"));
		assertTrue(html.contains("+8 pkt proc."));
	}

	@Test
	public void retiredBindingStrikeAloneHasNoDescription() {
		final RPObject object = ItemTestHelper.createItem("legacy slowing sword");
		put(object, ItemTooltip.LEGENDARY_BINDING_STRIKE, "1");
		assertEquals("", LegendaryAffixPresentation.build(object));
	}

	@Test
	public void retainedStatusAffixesExcludeSlowAndKeepTheirOtherStatuses() {
		for (final String key : new String[] {ItemTooltip.LEGENDARY_IRON_WILL, ItemTooltip.LEGENDARY_GUARDIAN_SEAL}) {
			final RPObject object = ItemTestHelper.createItem("status protection");
			put(object, key, "1");
			final String html = LegendaryAffixPresentation.build(object);
			assertTrue(html, html.contains("zatrucie, krwawienie, porażenie, dezorientację i ogłuszenie"));
			assertFalse(html, html.contains("ociężało"));
		}
		final RPObject object = ItemTestHelper.createItem("quick recovery");
		put(object, ItemTooltip.LEGENDARY_QUICK_RECOVERY, "1");
		final String html = LegendaryAffixPresentation.build(object);
		assertTrue(html, html.contains("ogłuszenia i dezorientacji o"));
		assertTrue(html, html.contains("30%"));
		assertFalse(html, html.contains("ociężało"));
	}

	private void put(final RPObject object, final String key, final String value) {
		object.put(ItemTooltip.ATTRIBUTE, key, value);
	}

	private static final String[][] AFFIXES = {
		{"kill_recovery", "75", "Zawziętość: Po zabiciu potwora odzyskujesz 75 PZ; łącznie maksymalnie 200 PZ."},
		{"potion_conservation", "0.07", "Przezorność: 7% szansy, że użycie eliksiru leczącego go nie zużyje; łącznie maksymalnie 20%."},
		{"single_combat_bonus", "0.04", "Przewaga: Podczas walki z dokładnie jednym potworem zadajesz o 4% więcej obrażeń; łącznie maksymalnie 10%."},
		{"coin_bonus", "0.06", "Łupieżca: Zyskujesz o 6% więcej pieniędzy z pokonanych potworów; łącznie maksymalnie 15%."},
		{"durability_conservation", "0.15", "Dbałość: 15% szansy na uniknięcie zużycia wytrzymałości broni."}
	};

	@Test public void ordinaryUtilityRowsPrecedeLegendaryAndRetainTheirOwnMarker() {
		for (final String[] selected : AFFIXES) {
			final RPObject item = item();
			item.put(ItemTooltip.ATTRIBUTE, ItemTooltip.REROLLED_AFFIX, selected[0]);
			item.put(ItemTooltip.ATTRIBUTE, ItemTooltip.LEGENDARY_TENACITY, "1");
			final String html = LegendaryAffixPresentation.build(item);
			final String text = html.replaceAll("<[^>]*>", "");
			for (final String[] affix : AFFIXES) {
				assertTrue(text, text.contains(affix[2]));
				assertTrue(html, html.indexOf(affix[2].substring(0, affix[2].indexOf(':')))
						< html.indexOf("color='#f28c28'"));
			}
			assertEquals(1, html.split("affix_rerolled", -1).length - 1);
			assertTrue(html, html.substring(html.lastIndexOf("<tr>", html.indexOf("affix_rerolled")))
					.startsWith("<tr><td valign='top'><font size='-1'><img"));
			final String markedRow = html.substring(html.indexOf("affix_rerolled"),
					html.indexOf("</tr>", html.indexOf("affix_rerolled")));
			assertTrue(markedRow, markedRow.contains(selected[2].substring(0, selected[2].indexOf(':'))));
			assertFalse(markedRow, markedRow.contains("&#9670;"));
		}
	}

	@Test public void polishRerollLabelsMatchTooltipDescriptionsAndUnits() {
		final Player player = PlayerTestHelper.createPlayer("utility labels");
		final String html = LegendaryAffixPresentation.build(item());
		final String text = html.replaceAll("<[^>]*>", "");
		for (final String[] affix : AFFIXES) {
			final String label = AffixRerollEvent.label(player, affix[0], affix[1]);
			assertEquals(affix[2], label);
			assertTrue(text, text.contains(label));
			assertTrue(AffixRerollPresentation.listLabelHtml(label, false, 280, false),
					AffixRerollPresentation.listLabelHtml(label, false, 280, false)
						.replaceAll("<[^>]*>", "").contains(label));
			assertTrue(AffixRerollPresentation.offerLabelHtml(label, 268, false)
					.replaceAll("<[^>]*>", "").contains(label));
		}
	}

	@Test public void translatedRerollLabelsMatchTranslatedTooltips() {
		final Player player = PlayerTestHelper.createPlayer("translated utility labels");
		for (final String language : new String[] {"en", "es"}) {
			player.put("language", language);
			WtWindowManager.getInstance().setProperty(ClientLanguage.PROPERTY, language);
			final String text = LegendaryAffixPresentation.build(item()).replaceAll("<[^>]*>", "");
			for (final String[] affix : AFFIXES) {
				final String label = AffixRerollEvent.label(player, affix[0], affix[1]);
				assertTrue(text, text.contains(label));
				assertFalse(label, label.contains(affix[2].substring(0, affix[2].indexOf(':'))));
			}
			assertTrue(text, text.contains("75 " + ("en".equals(language) ? "HP" : "PV")));
			assertTrue(text, text.contains("7%") && text.contains("4%") && text.contains("6%") && text.contains("15%"));
		}
	}

	@Test public void invalidAndNonpositiveUtilityValuesRemainHidden() {
		final RPObject item = item();
		final String[] invalid = {"0", "NaN", "-0.04", "bad", "Infinity"};
		for (int index = 0; index < AFFIXES.length; index++) {
			item.put(ItemTooltip.ATTRIBUTE, AFFIXES[index][0], invalid[index]);
		}
		assertEquals("", LegendaryAffixPresentation.build(item));
	}

	private static RPObject item() {
		final RPObject item = ItemTestHelper.createItem("utility tooltip");
		for (final String[] affix : AFFIXES) item.put(ItemTooltip.ATTRIBUTE, affix[0], affix[1]);
		return item;
	}

	@Test
	public void tacticalArmorAffixesHaveReadablePolishDescriptions() {
		final RPObject object = ItemTestHelper.createItem("tactical tooltip armour");
		object.put("class", "armor");
		put(object, ItemTooltip.CATEGORY, ItemTooltip.CATEGORY_ARMOUR);
		put(object, ItemTooltip.DEFENSE, "45");
		put(object, ItemTooltip.SPIKED_PLATING, "0.25");
		put(object, ItemTooltip.HUNTER_MARK, "1.0");
		put(object, ItemTooltip.GIANT_SLAYER, "1.0");
		put(object, ItemTooltip.ARMOR_CRUSHING, "0.15");
		put(object, ItemTooltip.CRITICAL_HARDENING, "0.08");
		put(object, ItemTooltip.LEGENDARY_CLEAVE, "1.0");
		put(object, ItemTooltip.LEGENDARY_TENACITY, "1.0");
		put(object, ItemTooltip.LEGENDARY_BREACH, "1.0");
		put(object, ItemTooltip.LEGENDARY_QUICK_RECOVERY, "1.0");
		put(object, "legendary_life_tide", "1.0");

		final String tooltip = ItemRarityPresentation.buildItemToolTip(
				EntityFactory.createEntity(object));
		final String text = tooltip.replaceAll("<[^>]+>", "");

		assertTrue(tooltip.contains("Kolczaste okucie"));
		assertTrue(tooltip.contains("25,0%"));
		assertTrue(tooltip.contains("ciosów wręcz; łącznie maksymalnie 50%"));
		assertTrue(tooltip.contains("Przypływ życia"));
		assertTrue(text.contains("20 PZ co 2 s"));
		assertTrue(tooltip.contains("Znak łowcy"));
		assertTrue(tooltip.contains("6 s"));
		assertTrue(tooltip.contains("Łowca olbrzymów"));
		assertTrue(tooltip.contains("50 poziomów"));
		assertTrue(tooltip.contains("10%"));
		for (String title : new String[] {"Kruszenie", "Hartowanie", "Rozmach", "Zaciętość",
				"Przełamanie", "Szybkie otrząśnięcie"}) {
			assertTrue(title, tooltip.contains(title));
		}
	}

	@Test
	public void wallOfGordShowsExactTriggerCooldownAndReduction() {
		final RPObject object = ItemTestHelper.createItem("wall of the gord tooltip");
		object.put(ItemTooltip.ATTRIBUTE, ItemTooltip.LEGENDARY_WALL_OF_GORD, "1.0");

		final String html = LegendaryAffixPresentation.build(object);

		assertTrue(html.contains("Wał grodu:"));
		assertTrue(html.contains("8 s"));
		assertTrue(html.contains("10%"));
		assertTrue(html.contains("35%"));
		assertTrue(html.contains("bezpośrednie trafienie stworzenia"));
	}
}
