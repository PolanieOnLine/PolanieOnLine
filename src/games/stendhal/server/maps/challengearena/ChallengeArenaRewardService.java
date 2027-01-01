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
package games.stendhal.server.maps.challengearena;

import games.stendhal.common.MathHelper;
import games.stendhal.server.core.rp.achievement.AchievementNotifier;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.weekly.WeeklyChallenge;
import games.stendhal.server.maps.challengearena.weekly.WeeklyChallengeRewards;

/** Handles non-money completion rewards and persistent Challenge Arena stats. */
public final class ChallengeArenaRewardService {
	public static final String STATS_SLOT = "challenge_arena_stats";
	public static final String REWARD_CHEST_NAME = "skrzynia Areny Wyzwań";
	private static final int WINS = 0;
	private static final int BEST_TIER = 1;
	private static final int BEST_TIME = 2;
	private static final int SPENT = 3;
	private static final int FAST_VICTORY = 4;
	private static final int SHIELDLESS_VICTORY = 5;
	private static final long FAST_VICTORY_LIMIT = 7 * 60_000L;

	private ChallengeArenaRewardService() {
	}

	static void recordEntry(final Player player, final int entryFee) {
		final long totalSpent = getTotalSpent(player) + entryFee;
		player.setQuest(STATS_SLOT, SPENT, Long.toString(totalSpent));
	}

	public static int getWins(final Player player) {
		return player == null ? 0 : MathHelper.parseInt(player.getQuest(STATS_SLOT, WINS));
	}

	public static ChallengeArenaTier getBestTier(final Player player) {
		return player == null ? null : ChallengeArenaTier.fromRecord(player.getQuest(STATS_SLOT, BEST_TIER));
	}

	public static long getBestTimeMillis(final Player player) {
		return player == null ? 0L : getLong(player, BEST_TIME);
	}

	public static boolean hasShieldlessVictory(final Player player) {
		return "done".equals(player.getQuest(STATS_SLOT, SHIELDLESS_VICTORY));
	}

	public static boolean hasFastVictory(final Player player) {
		return getWins(player) > 0 && ("done".equals(player.getQuest(STATS_SLOT, FAST_VICTORY))
				|| isFastVictory(getBestTier(player), getBestTimeMillis(player)));
	}

	private static boolean isFastVictory(final ChallengeArenaTier tier, final long durationMillis) {
		return tier != null && tier.compareTo(ChallengeArenaTier.HUNTER) >= 0
				&& durationMillis > 0 && durationMillis < FAST_VICTORY_LIMIT;
	}

	public static long getTotalSpent(final Player player) {
		return player == null ? 0L : getLong(player, SPENT);
	}

	public static void rewardVictory(final Player player,
			final ChallengeArenaTier tier, final long durationMillis) {
		rewardVictory(player, tier, durationMillis, null, false);
	}

	static void rewardVictory(final Player player, final ChallengeArenaTier tier,
			final long durationMillis, final WeeklyChallenge edition, final boolean shieldless) {
		if (player == null || tier == null) {
			return;
		}

		final WeeklyChallengeRewards bonus = edition == null ? null : edition.bonusFor(player, tier);
		final int bonusXp = bonus == null ? 0 : bonus.getXp();
		final int bonusFragments = bonus == null ? 0 : bonus.getFragments();
		final int completionXp = tier.getCompletionXp();
		player.addXP(completionXp + bonusXp);

		final int fragments = getFragmentReward(tier);
		final ChallengeArenaPendingRewards rewards = new ChallengeArenaPendingRewards(player);
		rewards.grantItem(ChallengeArenaPendingRewards.FRAGMENT, fragments + bonusFragments);
		if (tier.awardsEquipmentChest()) {
			rewards.grantChest(tier, Math.max(1, player.getLevel()));
		}
		final WeeklyChallengeRewards.Loot weeklyLoot = bonus == null ? null : bonus.drawLoot();
		if (weeklyLoot != null) {
			rewards.grantItem(weeklyLoot.getItemName(), weeklyLoot.getQuantity());
		}
		final boolean waitingAtMaster = rewards.save();

		if (edition == null) {
			if (shieldless && tier.compareTo(ChallengeArenaTier.VETERAN) >= 0) {
				player.setQuest(STATS_SLOT, SHIELDLESS_VICTORY, "done");
			}
			recordRankedVictory(player, tier, durationMillis);
		} else if (bonus != null) {
			edition.recordBonus(player);
		}

		String message = "Ukończyłeś Arenę Wyzwań. Otrzymujesz "
				+ completionXp + " punktów doświadczenia oraz "
				+ formatFragmentReward(fragments) + ".";
		if (tier.awardsEquipmentChest()) {
			message += " Otrzymujesz również skrzynię z losowym wyposażeniem.";
		}
		player.sendPrivateText(message);
		if (weeklyLoot != null) {
			player.sendPrivateText("Premia tygodniowa: " + bonusXp + " PD. Fragmenty glifu: "
					+ bonusFragments + ".");
			player.sendPrivateText("Wylosowana nagroda tygodniowa: " + weeklyLoot.getQuantity()
					+ " × " + weeklyLoot.getItemName() + ".");
		}
		if (waitingAtMaster) {
			player.sendPrivateText("Nagrody, które nie zmieściły się w plecaku, czekają u Mistrza Wyzwań. Powiedz mu #'odbierz nagrody'.");
		}
	}

	private static void recordRankedVictory(final Player player,
			final ChallengeArenaTier tier, final long durationMillis) {
		player.setQuest(STATS_SLOT, WINS, Integer.toString(getWins(player) + 1));

		final String savedTier = player.getQuest(STATS_SLOT, BEST_TIER);
		final ChallengeArenaTier previous = ChallengeArenaTier.fromRecord(savedTier);
		// A faster win at a lower tier does not replace the ranked record.
		if (isFastVictory(tier, durationMillis) || isFastVictory(previous, getBestTimeMillis(player))) {
			player.setQuest(STATS_SLOT, FAST_VICTORY, "done");
		}
		final boolean higherTier = previous == null || tier.compareTo(previous) > 0;
		final ChallengeArenaTier best = higherTier ? tier : previous;
		if (!best.name().equals(savedTier)) {
			player.setQuest(STATS_SLOT, BEST_TIER, best.name());
		}
		final long bestTime = getBestTimeMillis(player);
		if (higherTier || (tier == best && (bestTime <= 0L || durationMillis < bestTime))) {
			player.setQuest(STATS_SLOT, BEST_TIME, Long.toString(durationMillis));
		}

		ChallengeArenaRankingService.updateRanking(player);
		AchievementNotifier.get().onChallengeArenaVictory(player);
	}

	private static String formatFragmentReward(final int fragments) {
		return fragments == 1 ? "1 fragment glifu"
				: fragments + " fragmentów glifu";
	}

	static int getFragmentReward(final ChallengeArenaTier tier) {
		switch (tier) {
			case TRIAL:
			case SKIRMISH:
				return 1;
			case HUNTER:
				return 2;
			case VETERAN:
				return 3;
			case CHAMPION:
				return 4;
			case LEGEND:
				return 6;
			default:
				return 1;
		}
	}

	private static long getLong(final Player player, final int index) {
		final String value = player.getQuest(STATS_SLOT, index);
		if (value == null || value.length() == 0) {
			return 0L;
		}
		try {
			return Long.parseLong(value);
		} catch (final NumberFormatException e) {
			return 0L;
		}
	}
}
