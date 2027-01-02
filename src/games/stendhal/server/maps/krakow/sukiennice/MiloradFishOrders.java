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

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

import games.stendhal.common.MathHelper;
import games.stendhal.common.grammar.Grammar;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.entity.item.money.MoneyUtils;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.action.EquipItemAction;
import games.stendhal.server.entity.npc.shop.ItemShopInventory;
import games.stendhal.server.entity.npc.shop.ShopType;
import games.stendhal.server.entity.player.Player;

/** One order per character and Warsaw calendar day. */
public final class MiloradFishOrders {
	private static final String SLOT = "milorad_fish_orders";
	private static final int OFFERED = 0;
	private static final int DELIVERED = 1;
	private static final int TOTAL = 2;
	private static final List<Order> ORDERS = Arrays.asList(
			new Order("3 okonie i 2 leszcze", "okoń", 3, "leszcz", 2),
			new Order("4 płotki i pstrąga", "płotka", 4, "pstrąg", 1),
			new Order("2 karpie i szczupaka", "karp", 2, "szczupak", 1),
			new Order("karpia lustrzenia i 2 okonie", "karp lustrzeń", 1, "okoń", 2),
			new Order("2 pstrągi i 2 płotki", "pstrąg", 2, "płotka", 2));

	private final Clock clock;

	MiloradFishOrders() {
		this(Clock.system(ZoneId.of("Europe/Warsaw")));
	}

	MiloradFishOrders(final Clock clock) {
		this.clock = clock;
	}

	void addTo(final SpeakerNPC npc) {
		npc.addReply(Arrays.asList("zamówienie", "order", "daily order", "pedido"), null,
				(player, sentence, raiser) -> raiser.say(offer(player)));
		npc.addReply(Arrays.asList("oddaj ryby", "deliver fish", "entregar pescado"), null,
				(player, sentence, raiser) -> raiser.say(deliver(player, npc.getName())));
	}

	public static int completedOrders(final Player player) {
		return MathHelper.parseInt(player.getQuest(SLOT, TOTAL));
	}

	private Order orderFor(final LocalDate day) {
		return ORDERS.get((int) Math.floorMod(day.toEpochDay(), ORDERS.size()));
	}

	private boolean alreadyDelivered(final Player player, final LocalDate day) {
		final String lastDelivery = player.getQuest(SLOT, DELIVERED);
		return lastDelivery != null && lastDelivery.compareTo(day.toString()) >= 0;
	}

	String offer(final Player player) {
		final LocalDate day = LocalDate.now(clock);
		if (alreadyDelivered(player, day)) {
			return "Na dziś mam już wszystko. Zajrzyj jutro.";
		}
		final Order order = orderFor(day);
		final int payment = order.payment();
		if (payment == 0) {
			return "Nie mogę teraz wycenić ryb. Zajrzyj później.";
		}
		player.setQuest(SLOT, OFFERED, day.toString());
		return "Dziś potrzebuję ryb do kuchni. Za " + order.description + " zapłacę "
				+ MoneyUtils.formatPayment(payment) + ".\n"
				+ "Gdy będziesz mieć komplet, powiedz #'oddaj ryby'.";
	}

	String deliver(final Player player, final String merchant) {
		final LocalDate day = LocalDate.now(clock);
		if (alreadyDelivered(player, day)) {
			return "Na dziś mam już wszystko. Zajrzyj jutro.";
		}
		if (!day.toString().equals(player.getQuest(SLOT, OFFERED))) {
			return "Najpierw zapytaj o dzisiejsze #zamówienie.";
		}
		final Order order = orderFor(day);
		final int payment = order.payment();
		if (payment == 0) {
			return "Nie mogę teraz wycenić ryb. Zajrzyj później.";
		}
		final String missing = order.missingFish(player);
		if (!missing.isEmpty()) {
			return "Brakuje ci jeszcze ryb. Przynieś " + missing + ".";
		}
		final Map<String, Integer> taken = new LinkedHashMap<>();
		for (final Map.Entry<String, Integer> fish : order.fish.entrySet()) {
			if (!player.dropSubmittable(fish.getKey(), fish.getValue())) {
				taken.forEach((name, quantity) -> new EquipItemAction(name, quantity).fire(player, null, null));
				return "Nie udało mi się odebrać ryb. Spróbuj jeszcze raz.";
			}
			taken.put(fish.getKey(), fish.getValue());
		}
		final int total = completedOrders(player) + 1;
		player.setQuest(SLOT, DELIVERED, day.toString());
		player.setQuest(SLOT, TOTAL, Integer.toString(total));
		MoneyUtils.giveMoney(player, payment);
		order.fish.forEach(player::incSoldForItem);
		player.incCommerceTransaction(merchant, payment, true);
		player.notifyWorldAboutChanges();
		return "Dzięki za ryby! Oto " + MoneyUtils.formatPrice(payment) + ".\n"
				+ "Zrealizowane zamówienia: " + total + ".";
	}

	private static final class Order {
		private final String description;
		private final Map<String, Integer> fish = new LinkedHashMap<>();

		Order(final String description, final String first, final int firstAmount,
				final String second, final int secondAmount) {
			this.description = description;
			fish.put(first, firstAmount);
			fish.put(second, secondAmount);
		}

		String missingFish(final Player player) {
			final StringJoiner missing = new StringJoiner(" i ");
			for (final Map.Entry<String, Integer> entry : fish.entrySet()) {
				final String name = entry.getKey();
				final int amount = entry.getValue() - player.getNumberOfSubmittableEquipped(name);
				if (amount > 0) {
					missing.add(Grammar.itemQuantityAccusative(amount, name));
				}
			}
			return missing.toString();
		}

		int payment() {
			final ItemShopInventory shop = SingletonRepository.getShopsList().get("buyrybak", ShopType.ITEM_BUY);
			if (shop == null) {
				return 0;
			}
			int value = 0;
			for (final Map.Entry<String, Integer> item : fish.entrySet()) {
				final Integer price = shop.getPrice(item.getKey());
				if (price == null || price <= 0) {
					return 0;
				}
				value += price * item.getValue();
			}
			return value * 2;
		}
	}
}
