/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.server.actions;

import static org.junit.Assert.*;

import java.util.Arrays;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.MarkedScrollLabel;
import games.stendhal.common.constants.Actions;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.item.FoodMill;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.item.scroll.MarkedScroll;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import marauroa.common.game.RPAction;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class CleanScrollsActionTest {
	@BeforeClass
	public static void setup() {
		MockStendlRPWorld.get();
		MockStendhalRPRuleProcessor.get();
		ItemTestHelper.generateRPClasses();
	}

	private Player player(String name) {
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
			final Player player = player(hand);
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
		final Player player = player("single");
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
		final Player player = player("full");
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
		final Player owner = player("owner");
		final Player stranger = player("stranger");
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
