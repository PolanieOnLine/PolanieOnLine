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

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;

import org.apache.log4j.Logger;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.rule.rarity.ItemAffixRerollService;
import games.stendhal.server.core.rule.rarity.ItemCreationContext;
import games.stendhal.server.entity.item.ChallengeArenaRewardChest;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.item.money.MoneyUtils;
import games.stendhal.server.entity.player.Player;

/** Keeps arena payouts on the character when there is no room to deliver them. */
final class ChallengeArenaPendingRewards {
	private static final Logger logger = Logger.getLogger(ChallengeArenaPendingRewards.class);
	private static final String QUEST_SLOT = "challenge_arena_pending_rewards";
	private static final String FORMAT = "v2|";
	static final String FRAGMENT = "fragment glifu";

	private final Player player;
	private final Map<Reward, Long> pending = new LinkedHashMap<>();
	// Leave malformed rows available for repair even if the player claims the other rewards.
	private final List<String> unreadable = new ArrayList<>();
	private boolean changed;

	ChallengeArenaPendingRewards(final Player player) {
		this.player = player;
		final String saved = player.getQuest(QUEST_SLOT);
		if (saved == null || saved.isEmpty()) {
			return;
		}
		final boolean typed = saved.startsWith(FORMAT);
		final String payload = typed ? saved.substring(FORMAT.length()) : saved;
		for (final String row : payload.split("\\|")) {
			readRow(row, typed);
		}
	}

	private void readRow(final String row, final boolean typed) {
		final int separator = row.lastIndexOf(':');
		if (separator > 0) {
			try {
				final Reward reward = Reward.read(row.substring(0, separator), typed);
				final long quantity = Long.parseLong(row.substring(separator + 1));
				if (reward != null && quantity > 0) {
					pending.merge(reward, quantity, Math::addExact);
					return;
				}
			} catch (final IllegalArgumentException | ArithmeticException invalid) {
				// This row cannot be delivered; continue loading the rest of the queue.
			}
		}
		unreadable.add(row);
	}

	void grantItem(final String itemName, final int quantity) {
		grant(Reward.item(itemName), quantity);
	}

	void grantChest(final ChallengeArenaTier tier, final int playerLevel) {
		grant(new Reward(Kind.CHEST, ChallengeArenaRewardChest.createRewardData(tier, playerLevel)), 1);
	}

	private void grant(final Reward reward, final int quantity) {
		if (deliver(reward, quantity) != Delivery.DELIVERED) {
			pending.merge(reward, (long) quantity, Long::sum);
			changed = true;
		}
	}

	private Delivery deliver(final Reward reward, final int quantity) {
		final boolean chest = reward.kind == Kind.CHEST;
		final Item item = SingletonRepository.getEntityManager().getItem(
				chest ? ChallengeArenaRewardService.REWARD_CHEST_NAME : reward.data,
				ItemCreationContext.defaultCreation());
		if (!(item instanceof StackableItem)) {
			logger.warn("Unavailable pending arena reward for " + player.getName()
					+ ": " + reward.kind + ':' + reward.data);
			return Delivery.UNAVAILABLE;
		}
		if (chest) {
			item.setItemData(reward.data);
		}
		if (chest || reward.kind == Kind.BOUND_ITEM) {
			item.setBoundTo(player.getName());
			item.setPersistent(true);
		}
		((StackableItem) item).setQuantity(quantity);
		if (!player.equipToInventoryOnly(item)) {
			return Delivery.NO_SPACE;
		}
		if (reward.kind != Kind.REFUND) {
			player.incObtainedForItem(item.getName(), quantity);
		}
		return Delivery.DELIVERED;
	}

	boolean save() {
		if (!changed) {
			return false;
		}
		final StringJoiner saved = new StringJoiner("|", FORMAT, "");
		pending.forEach((reward, quantity) -> saved.add(reward.kind.name() + ':' + reward.data + ':' + quantity));
		unreadable.forEach(saved::add);
		player.setQuest(QUEST_SLOT, pending.isEmpty() && unreadable.isEmpty() ? null : saved.toString());
		return true;
	}

	static String refund(final Player player, final int amount) {
		final ChallengeArenaPendingRewards refund = new ChallengeArenaPendingRewards(player);
		MoneyUtils.fromCopper(amount).forEach((name, quantity) -> {
			if (quantity > 0) {
				refund.grant(new Reward(Kind.REFUND, name), quantity);
			}
		});
		return refund.save()
				? "Zwolnij miejsce w plecaku i powiedz Mistrzowi Wyzwań #'odbierz nagrody', aby odebrać zwrot wpisowego."
				: "Wpisowe zostało zwrócone.";
	}

	static boolean hasPending(final Player player) {
		return !new ChallengeArenaPendingRewards(player).pending.isEmpty();
	}

	static String claim(final Player player) {
		final ChallengeArenaPendingRewards rewards = new ChallengeArenaPendingRewards(player);
		boolean unavailable = !rewards.unreadable.isEmpty();
		if (unavailable) {
			logger.warn("Unreadable pending arena rewards for " + player.getName() + ": " + rewards.unreadable.size());
		}
		if (rewards.pending.isEmpty() && !unavailable) {
			return "Nie masz nagród do odebrania.";
		}
		boolean awaitingSpace = false;
		for (final Iterator<Map.Entry<Reward, Long>> it = rewards.pending.entrySet().iterator(); it.hasNext();) {
			final Map.Entry<Reward, Long> entry = it.next();
			final int quantity = (int) Math.min(entry.getValue(), Integer.MAX_VALUE);
			final Delivery delivery = rewards.deliver(entry.getKey(), quantity);
			if (delivery == Delivery.DELIVERED) {
				if (quantity == entry.getValue()) {
					it.remove();
				} else {
					entry.setValue(entry.getValue() - quantity);
					awaitingSpace = true;
				}
				rewards.changed = true;
			} else if (delivery == Delivery.NO_SPACE) {
				awaitingSpace = true;
			} else {
				unavailable = true;
			}
		}
		final boolean claimed = rewards.save();
		if (claimed) {
			player.notifyWorldAboutChanges();
		}
		if (unavailable) {
			String message = claimed ? "Odbierasz część zaległych nagród. " : "";
			if (awaitingSpace) {
				message += "Zwolnij miejsce w plecaku na pozostałe dostępne nagrody. ";
			}
			return message + "Co najmniej jednej nagrody nie można teraz wydać. Zgłoś to do wsparcia.";
		}
		if (!claimed) {
			return "Zwolnij miejsce w plecaku, a potem wróć po nagrody.";
		}
		return awaitingSpace ? "Odbierasz część zaległych nagród. Zwolnij miejsce na resztę."
				: "Odbierasz zaległe nagrody z areny.";
	}

	private enum Delivery {
		DELIVERED, NO_SPACE, UNAVAILABLE
	}

	private enum Kind {
		ITEM, BOUND_ITEM, CHEST, REFUND
	}

	private static final class Reward {
		private final Kind kind;
		private final String data;

		private Reward(final Kind kind, final String data) {
			this.kind = kind;
			this.data = data;
		}

		private static Reward item(final String name) {
			return new Reward(ItemAffixRerollService.STONE.equals(name) ? Kind.BOUND_ITEM : Kind.ITEM, name);
		}

		private static Reward read(final String key, final boolean typed) {
			if (!typed) {
				if (ChallengeArenaRewardChest.isValidRewardData(key)) {
					return new Reward(Kind.CHEST, key);
				}
				if (MoneyUtils.toCopper(key, 1) > 0) {
					return new Reward(Kind.REFUND, key);
				}
				return key.indexOf(';') < 0 ? item(key) : null;
			}
			final int separator = key.indexOf(':');
			if (separator < 1 || separator == key.length() - 1) {
				return null;
			}
			final Kind kind = Kind.valueOf(key.substring(0, separator));
			final String data = key.substring(separator + 1);
			if ((kind == Kind.CHEST && !ChallengeArenaRewardChest.isValidRewardData(data))
					|| (kind == Kind.REFUND && MoneyUtils.toCopper(data, 1) == 0)) {
				return null;
			}
			return new Reward(kind, data);
		}

		@Override
		public boolean equals(final Object other) {
			if (!(other instanceof Reward)) {
				return false;
			}
			final Reward reward = (Reward) other;
			return reward.kind == kind && reward.data.equals(data);
		}

		@Override
		public int hashCode() {
			return Objects.hash(kind, data);
		}
	}
}
