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
package games.stendhal.server.maps.river;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static utilities.SpeakerNPCTestHelper.getReply;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Direction;
import games.stendhal.server.core.config.zone.TMXLoader;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.mapstuff.useable.FishSource;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.player.Player;
import utilities.AchievementTestHelper;
import utilities.QuestHelper;
import marauroa.server.db.DBTransaction;
import marauroa.server.db.TransactionPool;

public class WarsawPierTest extends AchievementTestHelper {
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		QuestHelper.setUpBeforeClass();
	}

	@After
	public void clearTestDeliveries() throws Exception {
		SingletonRepository.getNPCList().remove("Rybak Witosz");
		final TransactionPool pool = TransactionPool.get();
		final DBTransaction transaction = pool.beginWork();
		transaction.execute("DELETE FROM group_quest WHERE questname='warsaw_pier' AND charname IN ('PierCarpenter', 'PierSmith')", null);
		pool.commit(transaction);
	}

	@Test
	public void deeperWaterFavoursRareFish() {
		int pike = 0;
		int mirrorCarp = 0;
		for (int roll = 1; roll <= 100; roll++) {
			final String fish = VistulaFishing.choosePierFish(roll);
			if ("szczupak".equals(fish)) {
				pike++;
			} else if ("karp lustrzeń".equals(fish)) {
				mirrorCarp++;
			}
		}
		assertEquals(12, pike);
		assertEquals(8, mirrorCarp);
	}

	@Test
	public void sharedDeliveriesAndDecay() throws Exception {
		final ZoneId warsaw = ZoneId.of("Europe/Warsaw");
		final Instant sunday = Instant.parse("2030-01-06T22:59:59Z");
		final StendhalRPZone zone = new StendhalRPZone("pier-test");
		zone.addCollisionLayer("pier-test.collision",
				TMXLoader.load("data/maps/Level 0/warszawa/se.tmx").getLayer("collision"));
		final WarsawPier pier = new WarsawPier(Clock.fixed(sunday, warsaw));
		pier.configureZone(zone, null);
		final SpeakerNPC npc = SingletonRepository.getNPCList().get("Rybak Witosz");
		final Player carpenter = createPlayer("PierCarpenter");
		carpenter.setPosition(36, 87);
		zone.add(carpenter);
		final Player smith = createPlayer("PierSmith");
		smith.setPosition(37, 86);
		zone.add(smith);
		assertTrue(zone.collides(carpenter, 38, 88));
		assertTrue(equipWithStackableItem(carpenter, "deski", 305));
		assertTrue(equipWithStackableItem(smith, "sztabka żelaza", 20));
		npc.getEngine().step(carpenter, "cześć");
		npc.getEngine().step(carpenter, "deski");
		assertEquals(30000, carpenter.getXP());
		final String thanks = getReply(npc);
		assertTrue(thanks, thanks.contains("30000 PD"));
		assertEquals(5, carpenter.getNumberOfSubmittableEquipped("deski"));
		npc.getEngine().step(carpenter, "bye");
		npc.getEngine().step(smith, "cześć");
		npc.getEngine().step(smith, "żelazo");
		final String progress = getReply(npc);
		assertTrue(progress, progress.contains("Etap 2/3"));
		assertFalse(zone.collides(carpenter, 38, 89));
		assertTrue(zone.collides(carpenter, 38, 90));
		assertTrue(equipWithStackableItem(smith, "sztabka żelaza", 12));
		npc.getEngine().step(smith, "żelazo");
		final int xp = smith.getXP();
		npc.getEngine().step(smith, "żelazo");
		assertEquals(xp, smith.getXP());
		assertEquals(2, smith.getNumberOfSubmittableEquipped("sztabka żelaza"));
		assertFalse(zone.collides(carpenter, 38, 91));
		assertEquals(1, zone.getEntitiesOfClass(FishSource.class).size());

		carpenter.setPosition(38, 87);
		carpenter.setDirection(Direction.DOWN);
		carpenter.setSpeed(1.0);
		for (int y = 88; y <= 91; y++) {
			carpenter.applyMovement();
			assertEquals(y, carpenter.getY());
		}
		carpenter.applyMovement();
		assertEquals(91, carpenter.getY());
		final FishSource water = (FishSource) zone.getEntitiesOfClass(FishSource.class).iterator().next();
		assertTrue(equipWithItem(carpenter, "wędka"));
		carpenter.setSkill("fishing", "1.0");
		assertTrue(water.onUsed(carpenter));
		finishFishing();
		assertEquals(1, fishCaught(carpenter));

		assertTrue(water.onUsed(carpenter));
		final Player second = createPlayer("PierSecondAngler");
		carpenter.setPosition(38, 90);
		second.setPosition(38, 91);
		zone.add(second);
		assertTrue(equipWithItem(second, "wędka"));
		second.setSkill("fishing", "1.0");
		assertTrue(water.onUsed(second));
		second.setPosition(38, 87);
		carpenter.setPosition(38, 91);
		second.clearEvents();
		carpenter.clearEvents();
		pier.refresh(LocalDate.of(2030, 1, 14));
		assertEquals(87, carpenter.getY());
		assertFalse(carpenter.getX() == second.getX());
		assertEquals(1, carpenter.events().size());
		assertEquals("Woda podmyła pomost. Wracasz na brzeg.", carpenter.events().get(0).get("text"));
		assertFalse(water.onUsed(carpenter));
		final int bankX = carpenter.getX();
		carpenter.setPosition(38, 91);
		assertFalse(water.onUsed(carpenter));
		carpenter.setPosition(bankX, 87);
		carpenter.clearEvents();
		finishFishing();
		assertTrue(carpenter.events().isEmpty());
		assertTrue(second.events().isEmpty());
		assertEquals(0, fishCaught(second));
		assertEquals(1, fishCaught(carpenter));
		assertTrue(carpenter.isEquipped("wędka"));
		assertEquals(87, carpenter.getY());
		assertTrue(zone.collides(carpenter, 38, 91));
		assertTrue(zone.getEntitiesOfClass(FishSource.class).isEmpty());
		pier.refresh(LocalDate.of(2030, 1, 28));
		assertTrue(zone.collides(carpenter, 38, 88));

		final StendhalRPZone restored = new StendhalRPZone("pier-restored", 128, 128);
		final WarsawPier nextWeek = new WarsawPier(Clock.fixed(sunday.plusSeconds(1), warsaw));
		SingletonRepository.getNPCList().remove(npc.getName());
		nextWeek.configureZone(restored, null);
		assertFalse(restored.collides(carpenter, 38, 91));
		final Player helper = createPlayer("PierCarpenter");
		restored.add(helper);
		assertTrue(equipWithStackableItem(helper, "deski", 5));
		nextWeek.deliver(helper, "deski");
		assertEquals(0, helper.getNumberOfSubmittableEquipped("deski"));
		final StendhalRPZone worn = new StendhalRPZone("pier-worn");
		worn.addCollisionLayer("pier-worn.collision",
				TMXLoader.load("data/maps/Level 0/warszawa/se.tmx").getLayer("collision"));
		final WarsawPier later = new WarsawPier(Clock.fixed(sunday.plusSeconds(1 + 14 * 86400), warsaw));
		SingletonRepository.getNPCList().remove(npc.getName());
		later.configureZone(worn, null);
		assertTrue(later.status(), later.status().contains("Etap 2/3"));
		assertTrue(worn.getEntitiesOfClass(FishSource.class).isEmpty());
		for (int x = 34; x <= 42; x++) {
			final Player onBank = createPlayer("PierBank" + x);
			onBank.setPosition(x, 87);
			worn.add(onBank);
		}
		final Player returning = createPlayer("PierVisitor");
		returning.setPosition(38, 91);
		worn.add(returning);
		assertTrue(returning.getY() <= 87);
		assertFalse(worn.collides(returning, returning.getX(), returning.getY()));
	}

	private void finishFishing() {
		final TurnNotifier timer = SingletonRepository.getTurnNotifier();
		final int end = timer.getCurrentTurnForDebugging() + SingletonRepository.getRPWorld().getTurnsInSeconds(10);
		while (timer.getCurrentTurnForDebugging() < end) {
			timer.logic(timer.getCurrentTurnForDebugging() + 1);
		}
	}

	private int fishCaught(final Player player) {
		int total = 0;
		for (final String fish : new String[] {"płotka", "okoń", "leszcz", "pstrąg", "karp", "szczupak", "karp lustrzeń"}) {
			total += player.getQuantityOfHarvestedItems(fish);
		}
		return total;
	}
}
