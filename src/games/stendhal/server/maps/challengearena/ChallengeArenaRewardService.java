/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena;

import games.stendhal.common.MathHelper;
import games.stendhal.server.entity.item.ChallengeArenaRewardChest;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.weekly.WeeklyChallenge;
import games.stendhal.server.maps.challengearena.weekly.WeeklyChallengeRewards;

/** Handles non-money completion rewards and persistent Challenge Arena stats. */
public final class ChallengeArenaRewardService {
	public static final String STATS_SLOT = "challenge_arena_stats";
	public static final String REWARD_CHEST_NAME = "skrzynia Areny Wyzwań";

	private ChallengeArenaRewardService() {
	}

	static void recordEntry(final Player player, final int entryFee) {
		final long totalSpent = getLong(player, 3) + entryFee;
		player.setQuest(STATS_SLOT, 3, Long.toString(totalSpent));
	}

	public static int getWins(final Player player) {
		return player == null ? 0 : getInt(player, 0);
	}

	public static int getBestStake(final Player player) {
		return player == null ? 0 : getInt(player, 1);
	}

	public static long getBestTimeMillis(final Player player) {
		return player == null ? 0L : getLong(player, 2);
	}

	public static long getTotalSpent(final Player player) {
		return player == null ? 0L : getLong(player, 3);
	}

	public static void rewardVictory(final Player player,
			final ChallengeArenaTier tier, final long durationMillis) {
		rewardVictory(player, tier, durationMillis, null);
	}

	static void rewardVictory(final Player player, final ChallengeArenaTier tier,
			final long durationMillis, final WeeklyChallenge edition) {
		if (player == null || tier == null) {
			return;
		}

		final WeeklyChallengeRewards bonus = edition == null ? null : edition.bonusFor(player, tier);
		final int bonusXp = bonus == null ? 0 : bonus.getXp();
		final int bonusFragments = bonus == null ? 0 : bonus.getFragments();
		final int completionXp = Math.max(1, tier.getStake() / 20);
		player.addXP(completionXp + bonusXp);

		final int fragments = getFragmentReward(tier);
		final ChallengeArenaPendingRewards rewards = new ChallengeArenaPendingRewards(player);
		rewards.grant(ChallengeArenaPendingRewards.FRAGMENT, fragments + bonusFragments);
		if (tier.awardsEquipmentChest()) {
			rewards.grant(ChallengeArenaRewardChest.createRewardData(tier, Math.max(1, player.getLevel())), 1);
		}
		final WeeklyChallengeRewards.Loot weeklyLoot = bonus == null ? null : bonus.drawLoot();
		if (weeklyLoot != null) {
			rewards.grant(weeklyLoot.getItemName(), weeklyLoot.getQuantity());
		}
		final boolean waitingAtMaster = rewards.save();

		if (edition == null) {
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
		final int wins = getInt(player, 0) + 1;
		player.setQuest(STATS_SLOT, 0, Integer.toString(wins));

		final int bestStake = getInt(player, 1);
		if (tier.getStake() > bestStake) {
			player.setQuest(STATS_SLOT, 1, Integer.toString(tier.getStake()));
			player.setQuest(STATS_SLOT, 2, Long.toString(durationMillis));
		} else if (tier.getStake() == bestStake) {
			final long bestTime = getLong(player, 2);
			if (bestTime <= 0L || durationMillis < bestTime) {
				player.setQuest(STATS_SLOT, 2, Long.toString(durationMillis));
			}
		}

		ChallengeArenaRankingService.updateRanking(player);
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

	private static int getInt(final Player player, final int index) {
		return MathHelper.parseInt(player.getQuest(STATS_SLOT, index));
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
