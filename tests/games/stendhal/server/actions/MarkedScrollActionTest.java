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
package games.stendhal.server.actions;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.MarkedScrollLabel;
import games.stendhal.common.constants.Actions;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.engine.transformer.ItemTransformer;
import games.stendhal.server.entity.item.Container;
import games.stendhal.server.entity.item.FoodMill;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.item.scroll.MarkedScroll;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.game.Definition.DefinitionClass;
import marauroa.common.game.DetailLevel;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPClass;
import marauroa.common.game.RPObject;
import marauroa.common.net.InputSerializer;
import marauroa.common.net.OutputSerializer;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class MarkedScrollActionTest {
	@BeforeClass
	public static void setup() {
		MockStendlRPWorld.get();
		MockStendhalRPRuleProcessor.get();
		ItemTestHelper.generateRPClasses();
	}

	@Test
	public void keepsExistingItemFieldCodesWhenAddingTheScrollLabel() {
		final RPClass schema = RPClass.getRPClass("item");
		assertEquals(88, schema.getCode(DefinitionClass.ATTRIBUTE, "state"));
		assertEquals(89, schema.getCode(DefinitionClass.ATTRIBUTE, "glyph_level"));
		assertEquals(90, schema.getCode(DefinitionClass.ATTRIBUTE, "out_of_combat_regen_cap"));
		assertEquals(91, schema.getCode(DefinitionClass.ATTRIBUTE, "glyph_attack_rate_reduction"));
		assertTrue(schema.getCode(DefinitionClass.ATTRIBUTE, MarkedScrollLabel.ATTRIBUTE) > 91);
	}

	private MarkedScroll scroll() {
		final MarkedScroll scroll = (MarkedScroll) SingletonRepository.getEntityManager().getItem("zwój zapisany");
		scroll.setItemData("0_semos_city 30 40");
		scroll.setQuantity(5);
		return scroll;
	}

	private Player player(String name) {
		final Player player = PlayerTestHelper.createPlayer(name);
		new StendhalRPZone("scroll_test_" + name).add(player);
		return player;
	}

	private RPAction action(Player player, Item item, String slot, String label) {
		final RPAction action = new RPAction();
		action.put("type", "renamescroll");
		action.put(Actions.TARGET_PATH, Arrays.asList("" + player.getID().getObjectID(), slot, "" + item.getID().getObjectID()));
		action.put("label", label);
		return action;
	}

	@Test
	public void renameThenClearPreservesDestinationAndStack() throws IOException {
		final Player player = player("scroll_owner");
		final MarkedScroll scroll = scroll();
		assertTrue(player.equipToInventoryOnly(scroll));
		final RenameScrollAction handler = new RenameScrollAction();
		handler.onAction(player, action(player, scroll, "bag", "  Olbrzymy  "));
		assertEquals("Olbrzymy", MarkedScrollLabel.getLabel(scroll));
		assertEquals("zwój zapisany", scroll.getName());
		assertEquals("0_semos_city 30 40", scroll.getItemData());
		assertEquals(5, scroll.getQuantity());
		handler.onAction(player, action(player, scroll, "bag", "   "));
		assertEquals("", MarkedScrollLabel.getLabel(scroll));
		assertEquals("0_semos_city,30,40", scroll.get("dest"));
		assertEquals("", scroll.get(MarkedScrollLabel.ATTRIBUTE));
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		scroll.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		final RPObject saved = new RPObject();
		saved.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
		final MarkedScroll restored = (MarkedScroll) new ItemTransformer().transform(saved);
		assertEquals("", MarkedScrollLabel.getLabel(restored));
		assertEquals("0_semos_city 30 40", restored.getItemData());
		assertTrue(restored.isStackable(scroll()));
	}

	@Test
	public void inventoryMergingPreservesDifferentLabelsAndAcceptsClearedStacks() {
		final Player player = player("scroll_stacking");
		final MarkedScroll first = scroll();
		first.setScrollLabel("Olbrzymy");
		assertTrue(player.equipToInventoryOnly(first));
		final MarkedScroll different = scroll();
		different.setScrollLabel("Kopalnia");
		assertTrue(player.equipToInventoryOnly(different));
		assertEquals(5, first.getQuantity());
		assertEquals(5, different.getQuantity());
		final MarkedScroll same = scroll();
		same.setScrollLabel("Olbrzymy");
		assertTrue(player.equipToInventoryOnly(same));
		assertEquals(10, first.getQuantity());
		first.setScrollLabel("");
		assertTrue(player.equipToInventoryOnly(scroll()));
		assertEquals(15, first.getQuantity());
		assertEquals("Kopalnia", MarkedScrollLabel.getLabel(different));
	}

	@Test
	public void legacyLabelCanBeReplacedAndClearedWithoutResurrection() {
		final MarkedScroll scroll = scroll();
		scroll.setDescription("Oto zwój zapisany przez Test. Jest na nim napisane: \"Stara nazwa\". ");
		scroll.applyDestInfo();
		assertEquals("Stara nazwa", MarkedScrollLabel.getLabel(scroll));
		scroll.setScrollLabel("Nowa nazwa");
		assertEquals("Nowa nazwa", MarkedScrollLabel.getLabel(scroll));
		scroll.setScrollLabel("");
		scroll.applyDestInfo();
		assertEquals("", MarkedScrollLabel.getLabel(scroll));
		assertFalse(scroll.getDescription().contains("Stara nazwa"));
		assertTrue(scroll.getDescription().contains("Test"));
	}

	@Test
	public void labelsSurviveCopySplitAndRestoreAndControlMerging() throws IOException {
		final MarkedScroll original = scroll();
		original.setScrollLabel("Olbrzymy, północ (wejście)");
		assertEquals(MarkedScrollLabel.getLabel(original), MarkedScrollLabel.getLabel(new MarkedScroll(original)));
		original.put("id", 0);
		final StackableItem split = original.splitOff(2);
		assertEquals(MarkedScrollLabel.getLabel(original), MarkedScrollLabel.getLabel(split));
		assertTrue(original.isStackable(split));
		final MarkedScroll other = scroll();
		assertFalse(original.isStackable(other));
		other.setScrollLabel(MarkedScrollLabel.getLabel(original));
		assertTrue(original.isStackable(other));
		other.setItemData("0_semos_city 31 40");
		assertFalse(original.isStackable(other));
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		original.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		final RPObject saved = new RPObject();
		saved.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
		assertEquals(MarkedScrollLabel.getLabel(original), saved.get(MarkedScrollLabel.ATTRIBUTE));
		saved.remove("dest");
		final MarkedScroll restored = (MarkedScroll) new ItemTransformer().transform(saved);
		assertEquals(MarkedScrollLabel.getLabel(original), MarkedScrollLabel.getLabel(restored));
		assertEquals(original.getItemData(), restored.getItemData());
		assertEquals(original.getQuantity(), restored.getQuantity());
	}

	@Test
	public void clearingDoesNotSendAnInventoryRemovalToTheWebclient() {
		final Player player = player("scroll_clear_delta");
		final MarkedScroll scroll = scroll();
		player.equipToInventoryOnly(scroll);
		scroll.setScrollLabel("Olbrzymy");
		player.resetAddedAndDeleted();
		new RenameScrollAction().onAction(player, action(player, scroll, "bag", ""));
		final RPObject added = new RPObject();
		final RPObject removed = new RPObject();
		player.getDifferences(added, removed);
		assertFalse("Renaming must not remove the carried object: " + removed, removed.hasSlot("bag"));
		assertTrue(added.hasSlot("bag"));
	}

	@Test
	public void legacyQuotedLabelsAreReadAndClearedCompletely() {
		final MarkedScroll scroll = scroll();
		scroll.setDescription("Oto zwój zapisany przez Test. Jest na nim napisane: \"Kopalnia \"Północ\"\". ");
		scroll.applyDestInfo();
		assertEquals("Kopalnia \"Północ\"", MarkedScrollLabel.getLabel(scroll));
		scroll.setScrollLabel("");
		assertEquals("Oto zwój zapisany przez Test.", scroll.getDescription());
		assertEquals("", MarkedScrollLabel.getLabel(scroll));
	}

	@Test
	public void rejectsUnsafeLabelsAndDoesNotInterpretThemAsNamesOrMarkup() {
		assertTrue(MarkedScrollLabel.isValid("Zażółć gęślą jaźń"));
		assertTrue(MarkedScrollLabel.isValid(String.join("", Collections.nCopies(32, "😀"))));
		assertFalse(MarkedScrollLabel.isValid(String.join("", Collections.nCopies(33, "a"))));
		for (String label : Arrays.asList("a\nb", "#link", "<b>", "x§y", "a\u202eb", "a\u0000b", "a\u2028b", "a\u2029b")) {
			assertFalse(label, MarkedScrollLabel.isValid(label));
		}
		final Player player = player("scroll_validation");
		final MarkedScroll scroll = scroll();
		player.equipToInventoryOnly(scroll);
		scroll.setScrollLabel("Zamknij");
		new RenameScrollAction().onAction(player, action(player, scroll, "bag", "#link"));
		assertEquals("Zamknij", MarkedScrollLabel.getLabel(scroll));
	}

	@Test
	public void rejectsOtherPlayersGroundBankStaleAndMalformedTargets() {
		final Player player = player("scroll_attacker");
		final Player victim = PlayerTestHelper.createPlayer("scroll_victim");
		player.getZone().add(victim);
		final MarkedScroll scroll = scroll();
		victim.equipToInventoryOnly(scroll);
		final RenameScrollAction handler = new RenameScrollAction();
		handler.onAction(player, action(victim, scroll, "bag", "Stolen"));
		assertEquals("", MarkedScrollLabel.getLabel(scroll));
		final MarkedScroll bank = scroll();
		player.getSlot("bank").add(bank);
		handler.onAction(player, action(player, bank, "bank", "Bank"));
		assertEquals("", MarkedScrollLabel.getLabel(bank));
		for (List<String> path : Arrays.asList(Collections.<String>emptyList(), Arrays.asList("bad"), Arrays.asList("0", "bag"), Arrays.asList("0", "bag", "99999"), Arrays.asList("" + player.getID().getObjectID(), "bag", "99999"), Arrays.asList("" + player.getID().getObjectID(), "bag", "bad"))) {
			final RPAction invalid = new RPAction();
			invalid.put(Actions.TARGET_PATH, path);
			invalid.put("label", "No");
			handler.onAction(player, invalid);
		}
		final RPAction ground = new RPAction();
		ground.put(Actions.TARGET_PATH, Arrays.asList("" + scroll.getID().getObjectID()));
		ground.put("label", "No");
		handler.onAction(player, ground);
		assertEquals("", MarkedScrollLabel.getLabel(scroll));
	}

	@Test
	public void acceptsNestedCarriedScrollButRejectsBoundOrNonMarkedItem() {
		final Player player = player("scroll_nested");
		final Item container = new Container("container", "box", "box", null);
		container.setEquipableSlots(Arrays.asList("bag"));
		assertTrue(player.equipToInventoryOnly(container));
		final MarkedScroll scroll = scroll();
		container.getSlot("content").add(scroll);
		final RPAction action = action(player, container, "bag", "W środku");
		action.put(Actions.TARGET_PATH, Arrays.asList("" + player.getID().getObjectID(), "bag", "" + container.getID().getObjectID(), "content", "" + scroll.getID().getObjectID()));
		new RenameScrollAction().onAction(player, action);
		assertEquals("W środku", MarkedScrollLabel.getLabel(scroll));
		scroll.put("bound", "Someone else");
		action.put("label", "No");
		new RenameScrollAction().onAction(player, action);
		assertEquals("W środku", MarkedScrollLabel.getLabel(scroll));
		final Item other = SingletonRepository.getEntityManager().getItem("niezapisany zwój");
		player.equipToInventoryOnly(other);
		new RenameScrollAction().onAction(player, action(player, other, "bag", "No"));
		assertFalse(other.has(MarkedScrollLabel.ATTRIBUTE));
		final Item city = SingletonRepository.getEntityManager().getItem("zwój ados");
		assertTrue(player.equipToInventoryOnly(city));
		new RenameScrollAction().onAction(player, action(player, city, "bag", "No"));
		assertFalse(city.has(MarkedScrollLabel.ATTRIBUTE));
	}

	private Player cleaningPlayer(String name) {
		final Player player = PlayerTestHelper.createPlayer(name);
		new StendhalRPZone("clean_scrolls_" + name, 20, 20).add(player);
		return player;
	}

	private Item item(String name) {
		return SingletonRepository.getEntityManager().getItem(name);
	}

	private MarkedScroll scroll(int count) {
		final MarkedScroll scroll = (MarkedScroll) item("zwój zapisany");
		scroll.setItemData("0_semos_city 30 40");
		scroll.setScrollLabel("Olbrzymy");
		scroll.setQuantity(count);
		return scroll;
	}

	private RPAction action(Player player, Item tool, String hand) {
		final RPAction action = new RPAction();
		action.put("type", "clearscrolls");
		action.put(Actions.TARGET_PATH, Arrays.asList("" + player.getID().getObjectID(), hand, "" + tool.getID().getObjectID()));
		return action;
	}

	@Test
	public void clearsOnlyTheOtherHandStackAndCanBeUsedFromEitherHand() {
		for (String hand : Arrays.asList("lhand", "rhand")) {
			final Player player = cleaningPlayer(hand);
			final Item tool = item("zwój czyszczący");
			assertTrue(player.equip(hand, tool));
			final String otherHand = hand.equals("lhand") ? "rhand" : "lhand";
			assertTrue(player.equip(otherHand, scroll(37)));
			final MarkedScroll untouched = scroll(4);
			untouched.setItemData("0_ados_city 10 20");
			assertTrue(player.equip("bag", untouched));
			final RPAction action = action(player, tool, hand);
			new CleanScrollsAction().onAction(player, action);
			final Item cleaned = (Item) player.getSlot(otherHand).getFirst();
			assertEquals("niezapisany zwój", cleaned.getName());
			assertEquals(37, cleaned.getQuantity());
			assertFalse(cleaned.has("itemdata"));
			assertEquals("", MarkedScrollLabel.getLabel(cleaned));
			assertSame(tool, player.getSlot(hand).getFirst());
			assertSame(untouched, player.getSlot("bag").get(untouched.getID()));
			new CleanScrollsAction().onAction(player, action);
			assertEquals(37, cleaned.getQuantity());
		}
	}

	@Test
	public void ordinaryUseStillClearsOnlyOneScroll() {
		final Player player = cleaningPlayer("single");
		final FoodMill tool = (FoodMill) item("zwój czyszczący");
		player.equip("lhand", tool);
		final MarkedScroll marked = scroll(5);
		player.equip("rhand", marked);
		assertTrue(tool.onUsed(player));
		assertEquals(4, marked.getQuantity());
		assertTrue(player.isEquipped("niezapisany zwój", 1));
		assertEquals("Olbrzymy", MarkedScrollLabel.getLabel(marked));
	}

	@Test
	public void fullBackpackStillLeavesTheCleanedStackInTheFreeHand() {
		final Player player = cleaningPlayer("full");
		final Item tool = item("zwój czyszczący");
		player.equip("lhand", tool);
		player.equip("rhand", scroll(12));
		player.getSlot("bag").setCapacity(0);
		new CleanScrollsAction().onAction(player, action(player, tool, "lhand"));
		assertEquals("niezapisany zwój", player.getSlot("rhand").getFirst().get("name"));
		assertEquals(12, ((StackableItem) player.getSlot("rhand").getFirst()).getQuantity());
	}

	@Test
	public void rejectsWrongOwnerBagToolsAndBoundScrollsWithoutRemovingAnything() {
		final Player owner = cleaningPlayer("owner");
		final Player stranger = cleaningPlayer("stranger");
		final Item tool = item("zwój czyszczący");
		owner.equip("lhand", tool);
		final MarkedScroll marked = scroll(8);
		owner.equip("rhand", marked);
		new CleanScrollsAction().onAction(stranger, action(owner, tool, "lhand"));
		assertEquals(8, marked.getQuantity());
		marked.setBoundTo(stranger.getName());
		new CleanScrollsAction().onAction(owner, action(owner, tool, "lhand"));
		assertEquals(8, marked.getQuantity());
		assertFalse(owner.isEquipped("niezapisany zwój"));
		owner.getSlot("lhand").remove(tool.getID());
		owner.equip("bag", tool);
		new CleanScrollsAction().onAction(owner, action(owner, tool, "bag"));
		assertEquals(8, marked.getQuantity());
	}
}
