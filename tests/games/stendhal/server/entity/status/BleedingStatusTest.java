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
package games.stendhal.server.entity.status;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Stream;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import utilities.PlayerTestHelper;

public class BleedingStatusTest {
	@Test
	public void ticksAlwaysAddUpToExactWoundDamage() {
		final BleedingStatus wound = new BleedingStatus(21, 4, 3, null);

		assertEquals(6, wound.consumeNextTick());
		assertEquals(5, wound.consumeNextTick());
		assertEquals(5, wound.consumeNextTick());
		assertEquals(5, wound.consumeNextTick());
		assertTrue(wound.isConsumed());
		assertEquals(0, wound.getRemainingDamage());
		assertEquals(0, wound.consumeNextTick());
	}

	@Test
	public void handlerCapsBleedingAtThreeWounds() {
		final StatusList statuses = new StatusList(null);
		final BleedingStatus first = wound(10);
		final BleedingStatus second = wound(20);
		final BleedingStatus third = wound(30);
		final BleedingStatus fourth = wound(40);

		assertTrue(BleedingStatusHandler.addOrReplaceWound(first, statuses));
		assertTrue(BleedingStatusHandler.addOrReplaceWound(second, statuses));
		assertTrue(BleedingStatusHandler.addOrReplaceWound(third, statuses));
		assertTrue(BleedingStatusHandler.addOrReplaceWound(fourth, statuses));
		assertEquals(BleedingStatusHandler.MAX_STACKS,
				statuses.countStatusByType(StatusType.BLEEDING));
		assertFalse(statuses.getStatuses().contains(first));
		assertTrue(statuses.getStatuses().contains(fourth));
	}

	@Test
	public void weakerWoundDoesNotReplaceExistingStackAtCap() {
		final StatusList statuses = new StatusList(null);
		final BleedingStatus first = wound(20);
		final BleedingStatus second = wound(25);
		final BleedingStatus third = wound(30);
		final BleedingStatus weaker = wound(10);

		BleedingStatusHandler.addOrReplaceWound(first, statuses);
		BleedingStatusHandler.addOrReplaceWound(second, statuses);
		BleedingStatusHandler.addOrReplaceWound(third, statuses);

		assertFalse(BleedingStatusHandler.addOrReplaceWound(weaker, statuses));
		assertEquals(3, statuses.getStatuses().size());
		assertTrue(statuses.getStatuses().contains(first));
	}

	@Test
	@SuppressWarnings("deprecation")
	public void compatibilityConstructorConvertsOldSignedValues() {
		final BleedingStatus wound = new BleedingStatus(-20, 3, -5);

		assertEquals(20, wound.getTotalDamage());
		assertEquals(4, wound.getTicksRemaining());
		assertEquals(3, wound.getTickIntervalTurns());
		assertNull(wound.getSource());
	}

	private BleedingStatus wound(final int damage) {
		return new BleedingStatus(damage, 4, 3, null);
	}

	private static final String LEGACY_PROFILE = "profile name=\"perilous\"";

	@Test
	public void allCreatureXmlUsesBleedingTwoPointZeroProfile() throws IOException {
		final Path creatureDirectory = Paths.get("data", "conf", "creatures");
		assertTrue("Creature configuration directory is missing", Files.isDirectory(creatureDirectory));

		final List<Path> legacyFiles = new ArrayList<Path>();
		try (Stream<Path> paths = Files.walk(creatureDirectory)) {
			final Iterator<Path> iterator = paths.iterator();
			while (iterator.hasNext()) {
				final Path path = iterator.next();
				if (!Files.isRegularFile(path) || !path.toString().endsWith(".xml")) {
					continue;
				}
				final String content = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
				if (content.contains(LEGACY_PROFILE)) {
					legacyFiles.add(path);
				}
			}
		}

		assertTrue("Legacy perilous bleeding profiles found: " + legacyFiles,
				legacyFiles.isEmpty());
	}

	@BeforeClass
	public static void setUpBeforeClass() {
		MockStendlRPWorld.get();
	}

	@Test
	public void zeroDamageHitCannotApplyBleeding() {
		final Player attacker = PlayerTestHelper.createPlayer("bleed attacker");
		final Player target = PlayerTestHelper.createPlayer("bleed target");
		final BleedingAttacker bleeding = new BleedingAttacker(100.0, 0.20);

		bleeding.onHit(target, attacker, 0);

		assertFalse(target.hasStatus(StatusType.BLEEDING));
	}

	@Test
	public void successfulHitCreatesWoundFromActualDamage() {
		final Player attacker = PlayerTestHelper.createPlayer("bleed attacker");
		final Player target = PlayerTestHelper.createPlayer("bleed target");
		final BleedingAttacker bleeding = new BleedingAttacker(100.0, 0.25);

		bleeding.onHit(target, attacker, 100);

		final List<BleedingStatus> wounds = target.getStatusList()
				.getAllStatusByClass(BleedingStatus.class);
		assertEquals(1, wounds.size());
		assertEquals(25, wounds.get(0).getTotalDamage());
		assertEquals(BleedingAttacker.DEFAULT_TICKS,
				wounds.get(0).getTicksRemaining());
		assertSame(attacker, wounds.get(0).getSource());
	}

	@Test
	public void fullBleedingResistanceBlocksEvenCertainProc() {
		final Player attacker = PlayerTestHelper.createPlayer("bleed attacker");
		final Player target = PlayerTestHelper.createPlayer("bleed target");
		target.put("resist_bleeding", 1.0);
		final BleedingAttacker bleeding = new BleedingAttacker(100.0, 0.25);

		bleeding.onHit(target, attacker, 100);

		assertFalse(target.hasStatus(StatusType.BLEEDING));
	}

	@Test
	public void deterministicRollUsesPercentScale() {
		assertTrue(BleedingAttacker.rollChance(15.0, 1500));
		assertFalse(BleedingAttacker.rollChance(15.0, 1501));
	}

	@Test
	public void totalDamageUsesActualHitAndRoundsPredictably() {
		assertEquals(25, BleedingAttacker.calculateTotalDamage(100, 0.25));
		assertEquals(1, BleedingAttacker.calculateTotalDamage(1, 0.25));
		assertEquals(0, BleedingAttacker.calculateTotalDamage(0, 0.25));
	}

	@Test
	public void creatureBleedingUsesTargetHpMinimumForSmallHits() {
		assertEquals(100, BleedingAttacker.calculateTotalDamage(60, 1.0,
				5000, 0.02, 0.05));
	}

	@Test
	public void creatureBleedingKeepsHitScaledDamageInsideGuardRails() {
		assertEquals(180, BleedingAttacker.calculateTotalDamage(180, 1.0,
				5000, 0.02, 0.05));
	}

	@Test
	public void creatureBleedingCapsVeryLargeHitsByTargetHp() {
		assertEquals(250, BleedingAttacker.calculateTotalDamage(400, 1.0,
				5000, 0.02, 0.05));
	}

	@Test
	public void ordinaryBleedingConstructorDoesNotGainCreatureGuardRails() {
		final BleedingAttacker bleeding = new BleedingAttacker(10.0, 0.25);

		assertEquals(0.0, bleeding.getMinimumTargetHpFactor(), 0.0);
		assertEquals(0.0, bleeding.getMaximumTargetHpFactor(), 0.0);
		assertEquals(25, BleedingAttacker.calculateTotalDamage(100,
				bleeding.getDamageFactor()));
	}
}
