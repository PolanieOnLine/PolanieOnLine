/***************************************************************************
 *                     Copyright © 2023 - Arianne                          *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.core.rp.achievement.factory;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.entity.item.scroll.MarkedScroll;
import games.stendhal.server.entity.player.Player;
import utilities.AchievementTestHelper;

public class ItemAchievementFactoryTest extends AchievementTestHelper {
	private final Player player;

	public ItemAchievementFactoryTest() {
		player = createPlayer("player");
	}

	@Before
	public void setUp() {
		assertNotNull(player);
		init(player);
	}

	@Test
	public void namedScrollsMustFormFiveDistinctPairs() {
		final String[] names = {"A", "B", "C", "D", "E", "E", "E", "E"};
		final int[] destinations = {30, 30, 30, 30, 31, 32, 33, 34};
		for (int i = 0; i < names.length; i++) {
			final MarkedScroll scroll = (MarkedScroll) SingletonRepository.getEntityManager().getItem("zwój zapisany");
			scroll.setItemData("0_semos_city " + destinations[i] + " 40");
			scroll.setScrollLabel(names[i]);
			player.getSlot("bag").add(scroll);
		}
		an.onScrollNamed(player);
		assertFalse(achievementReached(player, "item.scrolls.named"));
		for (int i = 0; i < 3; i++) {
			player.getAllEquipped("zwój zapisany").get(i).setItemData("0_semos_city " + (31 + i) + " 40");
		}
		an.onScrollNamed(player);
		assertTrue(achievementReached(player, "item.scrolls.named"));
	}

	@Test
	public void testNamedScrollsNeedFiveDistinctNamesAndDestinations() {
		final String id = "item.scrolls.named";
		for (int i = 0; i < 5; i++) {
			final MarkedScroll scroll = (MarkedScroll) SingletonRepository.getEntityManager().getItem("zwój zapisany");
			scroll.setItemData("0_semos_city " + (30 + i) + " 40");
			scroll.setScrollLabel("Miejsce " + i);
			scroll.setQuantity(5);
			player.getSlot("bag").add(scroll);
		}
		final MarkedScroll last = (MarkedScroll) player.getAllEquipped("zwój zapisany").get(4);
		last.setScrollLabel("Miejsce 0");
		an.onScrollNamed(player);
		assertFalse(achievementReached(player, id));
		last.setScrollLabel("Miejsce 4");
		last.setItemData("0_semos_city 30 40");
		an.onScrollNamed(player);
		assertFalse(achievementReached(player, id));
		last.setItemData("0_semos_city 34 40");
		an.onScrollNamed(player);
		assertTrue(achievementReached(player, id));
	}

	private void checkSingleItemLoot(final String id, final String item,
			final int amount, final int inc) {
		assertTrue(achievementEnabled(id));
		while (player.getNumberOfLootsForItem(item) < amount) {
			assertFalse(achievementReached(player, id));
			player.incLootForItem(item, inc);
		}
		assertTrue(achievementReached(player, id));
	}

	private void checkSingleItemLoot(final String id, final String item,
			final int amount) {
		checkSingleItemLoot(id, item, amount, 1);
	}

	private void checkItemSetLoot(final String id, final String[] items) {
		assertTrue(achievementEnabled(id));
		for (final String item: items) {
			assertFalse(achievementReached(player, id));
			player.incLootForItem(item, 1);
		}
		assertTrue(achievementReached(player, id));
	}

	@Test
	public void testFirstPocketMoney() {
		checkSingleItemLoot("item.money.00000100", ItemAchievementFactory.MONEY, 100, 10);
	}

	@Test
	public void testGoldshower() {
		checkSingleItemLoot("item.money.00010000", ItemAchievementFactory.MONEY, 10000, 100);
	}

	@Test
	public void testMovingUpInTheWorld() {
		checkSingleItemLoot("item.money.00100000", ItemAchievementFactory.MONEY, 100000, 1000);
	}

	@Test
	public void testYouDontNeedItAnymore() {
		checkSingleItemLoot("item.money.01000000", ItemAchievementFactory.MONEY, 1000000, 10000);
	}

	@Test
	public void testCheeseWiz() {
		checkSingleItemLoot("item.cheese.2000", "ser", 2000, 100);
	}

	@Test
	public void testHamHocks() {
		checkSingleItemLoot("item.ham.2500", "szynka", 2500, 100);
	}

	@Test
	public void testAmazonsMenace() {
		checkItemSetLoot(ItemSetsAchievementFactory.ID_RED, ItemSetsAchievementFactory.RED);
	}

	@Test
	public void testFeelingBlue() {
		checkItemSetLoot(ItemSetsAchievementFactory.ID_BLUE, ItemSetsAchievementFactory.BLUE);
	}

	@Test
	public void testNalworsBane() {
		checkItemSetLoot(ItemSetsAchievementFactory.ID_ELVISH, ItemSetsAchievementFactory.ELVISH);
	}

	@Test
	public void testShadowDweller() {
		checkItemSetLoot(ItemSetsAchievementFactory.ID_SHADOW, ItemSetsAchievementFactory.SHADOW);
	}

	@Test
	public void testChaoticLooter() {
		checkItemSetLoot(ItemSetsAchievementFactory.ID_CHAOS, ItemSetsAchievementFactory.CHAOS);
	}

	@Test
	public void testGoldenBoy() {
		checkItemSetLoot(ItemSetsAchievementFactory.ID_GOLDEN, ItemSetsAchievementFactory.GOLDEN);
	}

	@Test
	public void testComeToTheDarkSide() {
		checkItemSetLoot(ItemSetsAchievementFactory.ID_BLACK, ItemSetsAchievementFactory.BLACK);
	}

	@Test
	public void testExcellentStuff() {
		checkItemSetLoot(ItemSetsAchievementFactory.ID_MAINIO, ItemSetsAchievementFactory.MAINIO);
	}

	@Test
	public void testABitXeno() {
		checkItemSetLoot(ItemSetsAchievementFactory.ID_XENO, ItemSetsAchievementFactory.XENO);
	}

	@Test
	public void testDragonSlayer() {
		checkItemSetLoot(ItemSetsAchievementFactory.ID_DRAGON_CLOAKS, ItemSetsAchievementFactory.DRAGON_CLOAKS);
	}

	@Test
	public void testRoyallyEndowed() {
		checkItemSetLoot(ItemSetsAchievementFactory.ID_ROYAL, ItemSetsAchievementFactory.ROYAL);
	}

	@Test
	public void testMagicSupplies() {
		checkItemSetLoot(ItemSetsAchievementFactory.ID_MAGIC, ItemSetsAchievementFactory.MAGIC);
	}
}
