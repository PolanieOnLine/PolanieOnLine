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
package games.stendhal.server.maps.quests.trail;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.quests.trail.TrailQuestLine.Step;
import marauroa.common.game.RPSlot;

/** Supplies consumed by the mine rescue and the scholar's water sample. */
final class SaltMineSupplies {
	static final String SAMPLE = "próbka solanki";
	static final String DELIVERY = "agrypin;sample";

	private SaltMineSupplies() { }

	static boolean brace(Player player) {
		if (!SaltMineProgress.active(player, Step.SALT_RESCUE)
				|| !player.isQuestInState(Step.SALT_RESCUE.slot, "brace"))
			return false;
		if (!player.drop("polano", 1)) {
			player.sendPrivateText("Potrzebujesz jednego polana, żeby wyciąć kliny i umocować rozpórki pod belką.");
			return false;
		}
		player.setQuest(Step.SALT_RESCUE.slot, "fight");
		return true;
	}

	static Item carriedSample(Player player) {
		for (Item item : player.getAllEquipped(SAMPLE)) {
			if (player.getName().equals(item.getBoundTo())) return item;
		}
		return null;
	}

	static boolean needsSample(Player player) {
		return SaltMineProgress.active(player, Step.SALT_SAMPLE)
				&& (player.isQuestInState(Step.SALT_SAMPLE.slot, "sample")
						|| (player.isQuestInState(Step.SALT_SAMPLE.slot, DELIVERY)
								&& carriedSample(player) == null));
	}

	static boolean collect(Player player) {
		if (!needsSample(player)) return false;
		Item bottle = player.getFirstEquipped("butelka");
		if (bottle == null) {
			player.sendPrivateText("Przynieś jedną pustą butelkę, żeby nabrać solanki dla Agrypina.");
			return false;
		}
		Item sample = SingletonRepository.getEntityManager().getItem(SAMPLE);
		sample.setBoundTo(player.getName());
		sample.setUndroppableOnDeath(true);
		RPSlot bottleSlot = bottle.getContainerSlot();
		int bottleQuantity = bottle.getQuantity();
		boolean replacesBottle = bottleQuantity == 1
				&& sample.getPossibleSlots().contains(bottleSlot.getName());
		if (player.getSlotToEquip(sample) == null && !replacesBottle) {
			player.sendPrivateText("Zwolnij jedno miejsce w plecaku na próbkę solanki. Butelka nie została zużyta.");
			return false;
		}
		if (!player.drop(bottle, 1)) return false;
		boolean equipped = false;
		try {
			equipped = player.equipToInventoryOnly(sample);
		} finally {
			if (!equipped) {
				if (bottleQuantity > 1) ((StackableItem) bottle).setQuantity(bottleQuantity);
				else bottleSlot.add(bottle);
			}
		}
		if (!equipped) {
			player.sendPrivateText("Zwolnij miejsce w plecaku na próbkę solanki.");
			return false;
		}
		player.setQuest(Step.SALT_SAMPLE.slot, DELIVERY);
		return true;
	}
}
