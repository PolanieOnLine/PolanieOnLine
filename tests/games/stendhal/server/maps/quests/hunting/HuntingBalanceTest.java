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
package games.stendhal.server.maps.quests.hunting;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Level;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.entity.creature.Creature;
import utilities.QuestHelper;

public class HuntingBalanceTest {
	@BeforeClass public static void init() throws Exception { QuestHelper.setUpBeforeClass(); }
	private Creature creature(int level, int hp) {
		Creature creature = SingletonRepository.getEntityManager().getCreature("szczur");
		creature.setLevel(level);
		creature.setBaseHP(hp);
		creature.setAtk(10); creature.setDef(10);
		return creature;
	}
	@Test public void nominalRewardsHaveMeaningfulDifficultyDifference() {
		Creature target = creature(30, 100);
		double reference = HuntingRewards.strength(target);
		assertEquals(500, HuntingRewards.rewardBasisPoints(HuntingDifficulty.EASY, 25, target, reference));
		assertEquals(1500, HuntingRewards.rewardBasisPoints(HuntingDifficulty.MEDIUM, 25, target, reference));
		assertEquals(3000, HuntingRewards.rewardBasisPoints(HuntingDifficulty.HARD, 45, target, reference));
	}
	@Test public void rewardPerKillDoesNotFavourShorterRandomAssignments() {
		Creature target = creature(30, 100);
		double reference = HuntingRewards.strength(target) * 2;
		assertEquals(200, HuntingRewards.rewardBasisPoints(HuntingDifficulty.EASY, 20, target, reference));
		assertEquals(300, HuntingRewards.rewardBasisPoints(HuntingDifficulty.EASY, 30, target, reference));
		assertEquals(600, HuntingRewards.rewardBasisPoints(HuntingDifficulty.MEDIUM, 20, target, reference));
		assertEquals(900, HuntingRewards.rewardBasisPoints(HuntingDifficulty.MEDIUM, 30, target, reference));
		assertEquals(1333, HuntingRewards.rewardBasisPoints(HuntingDifficulty.HARD, 40, target, reference));
		assertEquals(1667, HuntingRewards.rewardBasisPoints(HuntingDifficulty.HARD, 50, target, reference));
	}
	@Test public void weakerMonsterPaysLessEvenAtSameDifficulty() {
		Creature weak = creature(25, 20), strong = creature(25, 100);
		double reference = HuntingRewards.strength(strong);
		assertEquals(100, HuntingRewards.rewardBasisPoints(HuntingDifficulty.EASY, 25, weak, reference));
		assertEquals(500, HuntingRewards.rewardBasisPoints(HuntingDifficulty.EASY, 25, strong, reference));
	}
	@Test public void attackAndDefenceArePartOfTargetStrength() {
		Creature target = creature(30, 100);
		double before = HuntingRewards.strength(target);
		target.setAtk(100); assertTrue(HuntingRewards.strength(target) > before);
		before = HuntingRewards.strength(target);
		target.setDef(100); assertTrue(HuntingRewards.strength(target) > before);
		before = HuntingRewards.strength(target);
		target.setRatk(200); assertTrue(HuntingRewards.strength(target) > before);
	}
	@Test public void exceptionallyToughHardTargetDoesNotLoseItsWorkPremiumToTheCap() {
		Creature easy = creature(25, 50), medium = creature(30, 100), hard = creature(35, 600);
		double reference = HuntingRewards.referenceStrength(30, Arrays.asList(easy, medium, hard));
		int easyReward = HuntingRewards.rewardBasisPoints(HuntingDifficulty.EASY, 25, easy, reference);
		int hardReward = HuntingRewards.rewardBasisPoints(HuntingDifficulty.HARD, 25, hard, reference);
		assertTrue(hardReward / HuntingRewards.strength(hard) > 3.1 * easyReward / HuntingRewards.strength(easy));
		assertEquals(2400, HuntingRewards.rewardBasisPoints(HuntingDifficulty.HARD, 40, hard, reference));
	}
	@Test public void savedRewardDoesNotChangeWhenCreatureDefinitionsOrCharacterLevelChange() {
		assertEquals(3375, HuntingRewards.questBasisPoints("szczur,0,30,0,0;0;2;HARD;3375"));
		assertEquals(3375, HuntingRewards.questBasisPoints("done;0;3;HARD;3375"));
		assertEquals("33,75%", HuntingRewards.percentageLabel(3375));
		assertEquals(1000, HuntingRewards.questBasisPoints("szczur,0,25,0,0;0;2;EASY;1000"));
		assertEquals(2500, HuntingRewards.questBasisPoints("szczur,0,25,0,0;0;2;MEDIUM;2500"));
		assertEquals(5000, HuntingRewards.questBasisPoints("szczur,0,25,0,0;0;2;HARD;5000"));
	}
	@Test public void shortLegacyTasksCannotGiveAFullTaskBonus() {
		assertEquals(60, HuntingRewards.questBasisPoints("szczur,0,1,0,0;0;2"));
		assertEquals(120, HuntingRewards.questBasisPoints("szczur,0,2,0,0;0;2;MEDIUM"));
		assertEquals(1500, HuntingRewards.questBasisPoints("szczur,0,25,0,0;0;2;MEDIUM"));
	}
	@Test public void actualCreatureDefinitionsFavourHardHuntsPerEstimatedWork() {
		List<Creature> creatures = new ArrayList<>();
		for (games.stendhal.server.core.rule.defaultruleset.DefaultCreature definition
				: SingletonRepository.getEntityManager().getDefaultCreatures()) {
			Creature creature = definition.getCreature();
			if (!creature.isBoss() && !creature.isAbnormal()) { creatures.add(creature); }
		}
		int checked = 0;
		for (int level : new int[] { 10, 20, 30, 50, 75, 100, 150, 200, 300, 400, 500 }) {
			double reference = HuntingRewards.referenceStrength(level, creatures);
			double easyMaximum = 0, hardMinimum = Double.POSITIVE_INFINITY;
			for (Creature creature : creatures) {
				if (HuntingDifficulty.EASY.accepts(level, creature.getLevel())) {
					easyMaximum = Math.max(easyMaximum,
							HuntingRewards.rewardBasisPoints(HuntingDifficulty.EASY, 25, creature, reference) / HuntingRewards.strength(creature));
				}
				if (HuntingDifficulty.HARD.accepts(level, creature.getLevel())) {
					hardMinimum = Math.min(hardMinimum,
							HuntingRewards.rewardBasisPoints(HuntingDifficulty.HARD, 25, creature, reference) / HuntingRewards.strength(creature));
				}
			}
			if (easyMaximum > 0 && Double.isFinite(hardMinimum)) {
				assertTrue("level " + level + ": easy " + easyMaximum + " hard " + hardMinimum,
						// Tiny rewards round to whole basis points. Compare the
						// actual work premium, not an approximate unrounded ratio.
						hardMinimum > easyMaximum);
				checked++;
			}
		}
		assertTrue("Cover several character levels", checked >= 5);
	}
	@Test public void giantGreyAtEndgameCannotAwardEightyPercent() {
		Creature giant = SingletonRepository.getEntityManager().getCreature("szarak gigant");
		double reference = HuntingRewards.referenceStrength(Level.maxLevel(), Arrays.asList(giant));
		// All three difficulties fall back to this sole available endgame target.
		// The shared reference is now 30/25 of its strength, not its raw strength.
		assertEquals(2222, HuntingRewards.rewardBasisPoints(HuntingDifficulty.HARD, 40, giant, reference));
		assertEquals(2778, HuntingRewards.rewardBasisPoints(HuntingDifficulty.HARD, 50, giant, reference));
		assertEquals(500, HuntingRewards.rewardBasisPoints(HuntingDifficulty.EASY, 30, giant, reference));
		assertEquals(1500, HuntingRewards.rewardBasisPoints(HuntingDifficulty.MEDIUM, 30, giant, reference));
	}
	@Test public void sharedScalingKeepsDifferentHardTargetsAndCountsDistinct() {
		Creature easy = creature(25, 50), medium = creature(30, 100);
		Creature weaker = creature(34, 400), strongest = creature(35, 600);
		double reference = HuntingRewards.referenceStrength(30, Arrays.asList(easy, medium, weaker, strongest));
		assertEquals(1600, HuntingRewards.rewardBasisPoints(HuntingDifficulty.HARD, 40, weaker, reference));
		assertEquals(2000, HuntingRewards.rewardBasisPoints(HuntingDifficulty.HARD, 50, weaker, reference));
		assertEquals(2400, HuntingRewards.rewardBasisPoints(HuntingDifficulty.HARD, 40, strongest, reference));
		assertEquals(3000, HuntingRewards.rewardBasisPoints(HuntingDifficulty.HARD, 50, strongest, reference));
	}
	@Test public void eachDifficultyEnforcesItsOwnLimitEvenWithAnUndersizedReference() {
		Creature target = creature(35, 600);
		assertEquals(500, HuntingRewards.rewardBasisPoints(HuntingDifficulty.EASY, 30, target, 1));
		assertEquals(1500, HuntingRewards.rewardBasisPoints(HuntingDifficulty.MEDIUM, 30, target, 1));
		assertEquals(3000, HuntingRewards.rewardBasisPoints(HuntingDifficulty.HARD, 50, target, 1));
	}

	@Test
	public void separateWiderBandsAtOrdinaryLevels() {
		List<Integer> levels = Arrays.asList(12, 18, 20, 25, 26, 29, 30, 31, 32, 35, 37, 45);
		assertEquals(Arrays.asList(18, 20, 25), select(30, HuntingDifficulty.EASY, levels));
		assertEquals(Arrays.asList(26, 29, 30, 31), select(30, HuntingDifficulty.MEDIUM, levels));
		assertEquals(Arrays.asList(32, 35, 37), select(30, HuntingDifficulty.HARD, levels));
	}

	@Test
	public void easyHasManyPossibleTargetsAtHigherLevelsWithoutOverlappingMedium() {
		List<Integer> levels = Arrays.asList(45, 60, 65, 70, 75, 80, 85, 86, 95, 100, 105, 106, 115, 125);
		assertEquals(Arrays.asList(60, 65, 70, 75, 80, 85),
				select(100, HuntingDifficulty.EASY, levels));
		assertEquals(Arrays.asList(86, 95, 100, 105),
				select(100, HuntingDifficulty.MEDIUM, levels));
		assertEquals(Arrays.asList(106, 115, 125),
				select(100, HuntingDifficulty.HARD, levels));
	}

	@Test
	public void veteranCanChooseDifferentPoolsWhenOutlevellingPublicMonsters() {
		List<Integer> levels = Arrays.asList(1, 100, 380, 420, 500, 530, 542, 552, 562, 570, 578);
		assertEquals(Arrays.asList(380, 420, 500),
				select(600, HuntingDifficulty.EASY, levels));
		assertEquals(Arrays.asList(530, 542, 552, 562, 570, 578),
				select(600, HuntingDifficulty.MEDIUM, levels));
		assertEquals(Arrays.asList(552, 562, 570, 578),
				select(600, HuntingDifficulty.HARD, levels));
	}

	@Test
	public void highLevelFallbackHasSeveralTargetsWhenExactBandIsEmpty() {
		List<Integer> levels = Arrays.asList(1, 40, 100, 542, 552, 562, 570, 578);
		assertEquals(Arrays.asList(542, 552, 562, 570),
				select(600, HuntingDifficulty.EASY, levels));
		assertEquals(Arrays.asList(542, 552, 562, 570, 578),
				select(600, HuntingDifficulty.MEDIUM, levels));
		assertEquals(Arrays.asList(552, 562, 570, 578),
				select(600, HuntingDifficulty.HARD, levels));
	}

	@Test
	public void lowLevelHuntsKeepTheirOriginalRanges() {
		assertTrue(HuntingDifficulty.MEDIUM.accepts(1, 1));
		assertTrue(HuntingDifficulty.EASY.accepts(0, 1));
		assertTrue(HuntingDifficulty.HARD.accepts(4, 7));
		assertFalse(HuntingDifficulty.HARD.accepts(4, 1));
	}

	@Test
	public void doesNotOfferTrivialOrUnreachableOpponents() {
		assertTrue(select(600, HuntingDifficulty.HARD, Arrays.asList(1, 30, 100)).isEmpty());
		assertTrue(select(600, HuntingDifficulty.HARD, Arrays.asList(610, 800)).isEmpty());
		assertTrue(select(2, HuntingDifficulty.HARD, Arrays.asList(1)).isEmpty());
		assertFalse(select(600, HuntingDifficulty.HARD, Arrays.asList(580)).isEmpty());
	}

	@Test
	public void hardHuntsRequireMoreKillsWithoutChangingAcceptedMediumHunts() {
		assertEquals(20, HuntingDifficulty.MEDIUM.getMinimumKillCount());
		assertEquals(30, HuntingDifficulty.MEDIUM.getMaximumKillCount());
		assertEquals(40, HuntingDifficulty.HARD.getMinimumKillCount());
		assertEquals(50, HuntingDifficulty.HARD.getMaximumKillCount());
	}

	private List<Integer> select(int level, HuntingDifficulty difficulty, List<Integer> available) {
		return HuntingTargetSelector.select(level, difficulty, available, Integer::intValue);
	}
}
