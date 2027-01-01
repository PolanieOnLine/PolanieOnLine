/***************************************************************************
 *                    (C) Copyright 2021 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.entity.mapstuff.useable;

import org.apache.log4j.Logger;

import games.stendhal.common.Rand;
import games.stendhal.common.constants.SoundLayer;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.events.ImageEffectEvent;
import games.stendhal.server.events.SoundEvent;

public class SourceEntity extends PlayerActivityEntity {
	private static final Logger logger = Logger.getLogger(SourceEntity.class);

	/**
	 * The chance that prospecting is successful.
	 */
	private static final double FINDING_PROBABILITY = 0.02;
	private static final double UPGRADED_FINDING_PROBABILITY = 0.035;

	private final String startSound = "pickaxe_01";
	private final String successSound = "rocks-1";
	private final int SOUND_RADIUS = 20;

	protected enum Pickaxe {
		RUSTY("zardzewiały kilof"),
		BASIC("kilof"),
		STEEL("kilof stalowy"),
		GOLD("kilof złoty"),
		OBSIDIAN("kilof obsydianowy");

		private final String itemName;

		Pickaxe(final String itemName) {
			this.itemName = itemName;
		}
	}

	private final Pickaxe minimumPickaxe;

	public SourceEntity() {
		this(Pickaxe.RUSTY);
	}

	protected SourceEntity(final Pickaxe minimumPickaxe) {
		this.minimumPickaxe = minimumPickaxe;
	}

	@Override
	public String describe() {
		return super.describe() + " " + pickaxeRequirement();
	}

	private String pickaxeRequirement() {
		return "Wymagany " + minimumPickaxe.itemName
				+ (minimumPickaxe == Pickaxe.OBSIDIAN ? "." : " lub lepszy.");
	}


	/**
	 * Calculates the probability that the given player finds stone. This is
	 * based on the player's mining skills, however even players with no skills
	 * at all have a 5% probability of success.
	 *
	 * @param player
	 *            The player,
	 *
	 * @return The probability of success.
	 */
	private double getSuccessProbability(final Player player) {
		double probability = FINDING_PROBABILITY;

		final String skill = player.getSkill("mining");
		if (skill != null) {
			probability = UPGRADED_FINDING_PROBABILITY;
			probability = probability * (player.getMining()/5);
		}

		return probability + player.useKarma(0.02);
	}

	@Override
	protected int getDuration(final Player player) {
		if (player.isEquipped(Pickaxe.OBSIDIAN.itemName)) {
			return 6 + Rand.rand(4);
		} else if (player.isEquipped(Pickaxe.GOLD.itemName)) {
			return 12 + Rand.rand(4);
		} else if (player.isEquipped(Pickaxe.STEEL.itemName)) {
			return 16 + Rand.rand(4);
		} else if (player.isEquipped(Pickaxe.BASIC.itemName)) {
			return 20 + Rand.rand(4);
		}

		return 30 + Rand.rand(4);
	}

	@Override
	protected boolean isPrepared(final Player player) {
		for (final Pickaxe pickaxe : Pickaxe.values()) {
			if (pickaxe.ordinal() >= minimumPickaxe.ordinal() && player.isEquipped(pickaxe.itemName)) {
				return true;
			}
		}

		player.sendPrivateText(pickaxeRequirement());
		return false;
	}

	/**
	 * Decides if the activity was successful.
	 *
	 * @return <code>true</code> if successful.
	 */
	@Override
	protected boolean isSuccessful(final Player player) {
		final int random = Rand.roll1D100();
		return (random <= (getSuccessProbability(player) * 100));
	}

	/**
	 * Called when the activity has finished.
	 *
	 * @param player
	 *            The player that did the activity.
	 * @param successful
	 *            If the activity was successful.
	 * @param itemName
	 *            The name of the item to be prospected.
	 * @param xp
	 *            The xp how much we will get.
	 */
	public void setMiningXP(final Player player, final boolean successful, final String itemName, final int xp) {
		final String skill = player.getSkill("mining");

		if (successful) {
			addEvent(new SoundEvent(successSound, SOUND_RADIUS, 100, SoundLayer.AMBIENT_SOUND));
	        notifyWorldAboutChanges();

			final Item item = SingletonRepository.getEntityManager().getItem(itemName);
			if (item != null) {
				if (player.isEquipped(Pickaxe.OBSIDIAN.itemName)) {
					int amount = Rand.throwCoin();
					((StackableItem) item).setQuantity(amount);
				}

				player.equipOrPutOnGround(item);
				player.incMinedForItem(item.getName(), item.getQuantity());
				if (skill != null) {
					player.incMiningXP(xp);
				}

				player.sendPrivateText(player.getGenderVerb("Wydobyłeś") + " " + item.getTitle() + ".");
			} else {
				logger.error("could not find item: " + itemName);
			}
		} else {
			if (skill != null) {
				player.incMiningXP((xp) / 10);
			}
			player.sendPrivateText("Nic nie " + player.getGenderVerb("wydobyłeś") + ".");
		}
	}

	/**
	 * Called when the activity has started.
	 *
	 * @param player
	 *            The player starting the activity.
	 * @param mes
	 *            The message what player will get after activity.
	 */
	public void sendMessage(final Player player, final String mes) {
		addEvent(new SoundEvent(startSound, SOUND_RADIUS, 100, SoundLayer.AMBIENT_SOUND));
		player.sendPrivateText(mes);
		notifyWorldAboutChanges();
		addEvent(new ImageEffectEvent("mining", true));
		notifyWorldAboutChanges();
	}

	/**
	 * Called when the activity has finished.
	 *
	 * @param player
	 *            The player that did the activity.
	 * @param successful
	 *            If the activity was successful.
	 */
	@Override
	protected void onFinished(final Player player, final boolean successful) {
		// Do nothing
	}

	/**
	 * Called when the activity has started.
	 *
	 * @param player
	 *            The player starting the activity.
	 */
	@Override
	protected void onStarted(final Player player) {
		sendMessage(player, player.getGenderVerb("Rozpocząłeś") + " wydobywanie surowca.");
	}
}
