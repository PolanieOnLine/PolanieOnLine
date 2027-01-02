/***************************************************************************
 *                    (C) Copyright 2027 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.maps.krakow.sukiennice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static utilities.SpeakerNPCTestHelper.getReply;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Translation;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rp.achievement.factory.FishingAchievementFactory;
import games.stendhal.server.entity.item.money.MoneyUtils;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.shop.ShopType;
import games.stendhal.server.entity.npc.shop.ShopsList;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.krakow.planty.ThomasNPC;
import utilities.AchievementTestHelper;
import utilities.QuestHelper;

public class MiloradFishOrdersTest extends AchievementTestHelper {
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		QuestHelper.setUpBeforeClass();
		final ShopsList shops = SingletonRepository.getShopsList();
		if (shops.get("buyrybak", ShopType.ITEM_BUY) == null) {
			shops.add("buyrybak", ShopType.ITEM_BUY, "okoń", 8);
			shops.add("buyrybak", ShopType.ITEM_BUY, "leszcz", 12);
			shops.add("buyrybak", ShopType.ITEM_BUY, "płotka", 7);
			shops.add("buyrybak", ShopType.ITEM_BUY, "pstrąg", 16);
			shops.add("buyrybak", ShopType.ITEM_BUY, "karp", 22);
			shops.add("buyrybak", ShopType.ITEM_BUY, "szczupak", 36);
			shops.add("buyrybak", ShopType.ITEM_BUY, "karp lustrzeń", 44);
		}
	}

	@After
	public void teardown() {
		SingletonRepository.getNPCList().clear();
	}

	@Test
	public void testJournalAtTomasz() {
		final StendhalRPZone zone = new StendhalRPZone("vistula-journal", 100, 100);
		new ThomasNPC().configureZone(zone, null);
		final SpeakerNPC npc = SingletonRepository.getNPCList().get("Tomasz");
		final Player player = createPlayer("VistulaReader");
		zone.add(player);
		player.incHarvestedForItem("płotka", 3);
		npc.getEngine().step(player, "cześć");
		npc.getEngine().step(player, "połowy");
		final String journal = getReply(npc);
		assertTrue(journal, journal.startsWith("Złowione gatunki: 1/7"));
		assertTrue(journal.contains("płotka: 3"));
		assertTrue(journal.contains("karp lustrzeń: 0"));
		assertTrue(Translation.getText("en", journal).contains("mirror carp: 0"));
		assertTrue(Translation.getText("es", journal).contains("carpa espejo: 0"));
	}

	@Test
	public void testOrdersThroughMilorad() {
		final StendhalRPZone zone = new StendhalRPZone("fish-market", 60, 60);
		new RybakMiloradNPC().configureZone(zone, null);
		final SpeakerNPC npc = SingletonRepository.getNPCList().get("Rybak Miłorad");
		final Player player = createPlayer("FishMarketVisitor");
		zone.add(player);
		npc.getEngine().step(player, "cześć");
		assertFalse(player.hasQuest("milorad_fish_orders"));
		npc.getEngine().step(player, "zamówienie");
		assertTrue(getReply(npc).contains("#'oddaj ryby'"));
		npc.getEngine().step(player, "oddaj ryby");
		assertTrue(getReply(npc).contains("Brakuje"));
	}

	@Test
	public void testDeliveryAndWarsawMidnight() {
		final ZoneId warsaw = ZoneId.of("Europe/Warsaw");
		final Instant midnight = Instant.parse("2026-12-28T23:00:00Z");
		final MiloradFishOrders yesterday = new MiloradFishOrders(Clock.fixed(midnight.minusSeconds(1), warsaw));
		final MiloradFishOrders today = new MiloradFishOrders(Clock.fixed(midnight, warsaw));
		final Player player = createPlayer("MiloradSupplier");
		init(player);
		final String merchant = "Rybak Miłorad";
		final String offer = yesterday.offer(player);
		assertTrue(offer, offer.contains("3 okonie i 2 leszcze"));
		assertTrue(Translation.getText("en", offer).contains("3 perch and 2 bream"));
		assertTrue(equipWithStackableItem(player, "okoń", 6));
		assertTrue(equipWithStackableItem(player, "leszcz", 1));
		final String missing = yesterday.deliver(player, merchant);
		assertEquals("Brakuje ci jeszcze ryb. Przynieś leszcza.", missing);
		assertTrue(Translation.getText("en", missing).contains("bream"));
		assertTrue(Translation.getText("es", missing).contains("brema"));
		assertEquals(6, player.getNumberOfSubmittableEquipped("okoń"));
		assertEquals(0, MoneyUtils.getTotalMoneyInCopper(player));
		assertTrue(equipWithStackableItem(player, "leszcz", 3));
		assertTrue(today.deliver(player, merchant).contains("Najpierw"));
		assertEquals(6, player.getNumberOfSubmittableEquipped("okoń"));
		player.setQuest("milorad_fish_orders", 2, "6");
		assertFalse(achievementReached(player, FishingAchievementFactory.ID_FISH_ORDERS));
		yesterday.deliver(player, merchant);
		assertEquals(96, MoneyUtils.getTotalMoneyInCopper(player));
		assertEquals(7, MiloradFishOrders.completedOrders(player));
		assertTrue(achievementReached(player, FishingAchievementFactory.ID_FISH_ORDERS));
		assertEquals(3, player.getQuantityOfSoldItems("okoń"));
		yesterday.deliver(player, merchant);
		assertEquals(96, MoneyUtils.getTotalMoneyInCopper(player));
		assertEquals(3, player.getNumberOfSubmittableEquipped("okoń"));
		assertEquals(2, player.getNumberOfSubmittableEquipped("leszcz"));
		assertTrue(today.offer(player).contains("4 płotki i pstrąga"));
	}
}
