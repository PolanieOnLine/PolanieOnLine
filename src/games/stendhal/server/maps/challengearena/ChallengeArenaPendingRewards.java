/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.rule.rarity.ItemAffixRerollService;
import games.stendhal.server.core.rule.rarity.ItemCreationContext;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.item.money.MoneyUtils;
import games.stendhal.server.entity.player.Player;

/** Keeps arena payouts on the character when there is no room to deliver them. */
final class ChallengeArenaPendingRewards {
	private static final String QUEST_SLOT = "challenge_arena_pending_rewards";
	static final String FRAGMENT = "fragment glifu";

	private final Player player;
	// Stackable rewards use their item name. Chests use their tier and level payload.
	private final Map<String, Long> pending = new LinkedHashMap<>();
	private boolean changed;

	ChallengeArenaPendingRewards(final Player player) {
		this.player = player;
		final String saved = player.getQuest(QUEST_SLOT);
		if (saved != null) {
			for (final String row : saved.split("\\|")) {
				final int separator = row.lastIndexOf(':');
				if (separator > 0) {
					pending.put(row.substring(0, separator), Long.parseLong(row.substring(separator + 1)));
				}
			}
		}
	}

	void grant(final String reward, final int quantity) {
		if (!deliver(reward, quantity)) {
			pending.merge(reward, (long) quantity, Long::sum);
			changed = true;
		}
	}

	private boolean deliver(final String reward, final int quantity) {
		final boolean chest = reward.indexOf(';') >= 0;
		final Item item = SingletonRepository.getEntityManager().getItem(
				chest ? ChallengeArenaRewardService.REWARD_CHEST_NAME : reward,
				ItemCreationContext.defaultCreation());
		if (!(item instanceof StackableItem)) {
			return false;
		}
		if (chest) {
			item.setItemData(reward);
		}
		if (chest || ItemAffixRerollService.STONE.equals(reward)) {
			item.setBoundTo(player.getName());
			item.setPersistent(true);
		}
		((StackableItem) item).setQuantity(quantity);
		if (!player.equipToInventoryOnly(item)) {
			return false;
		}
		if (!"money".equals(item.getItemClass())) {
			player.incObtainedForItem(item.getName(), quantity);
		}
		return true;
	}

	boolean save() {
		if (!changed) {
			return false;
		}
		final StringJoiner saved = new StringJoiner("|");
		pending.forEach((reward, quantity) -> saved.add(reward + ':' + quantity));
		player.setQuest(QUEST_SLOT, pending.isEmpty() ? null : saved.toString());
		return true;
	}

	static String refund(final Player player, final int amount) {
		final ChallengeArenaPendingRewards refund = new ChallengeArenaPendingRewards(player);
		MoneyUtils.fromCopper(amount).forEach((name, quantity) -> {
			if (quantity > 0) {
				refund.grant(name, quantity);
			}
		});
		return refund.save()
				? "Zwolnij miejsce w plecaku i powiedz Mistrzowi Wyzwań #'odbierz nagrody', aby odebrać zwrot wpisowego."
				: "Wpisowe zostało zwrócone.";
	}

	static boolean hasPending(final Player player) {
		return player.getQuest(QUEST_SLOT) != null;
	}

	static String claim(final Player player) {
		final ChallengeArenaPendingRewards rewards = new ChallengeArenaPendingRewards(player);
		if (rewards.pending.isEmpty()) {
			return "Nie masz nagród do odebrania.";
		}
		for (final Iterator<Map.Entry<String, Long>> it = rewards.pending.entrySet().iterator(); it.hasNext();) {
			final Map.Entry<String, Long> entry = it.next();
			final int quantity = (int) Math.min(entry.getValue(), Integer.MAX_VALUE);
			if (rewards.deliver(entry.getKey(), quantity)) {
				if (quantity == entry.getValue()) {
					it.remove();
				} else {
					entry.setValue(entry.getValue() - quantity);
				}
				rewards.changed = true;
			}
		}
		if (!rewards.save()) {
			return "Zwolnij miejsce w plecaku, a potem wróć po nagrody.";
		}
		player.notifyWorldAboutChanges();
		return rewards.pending.isEmpty() ? "Odbierasz zaległe nagrody z areny."
				: "Odbierasz część zaległych nagród. Zwolnij miejsce na resztę.";
	}
}
