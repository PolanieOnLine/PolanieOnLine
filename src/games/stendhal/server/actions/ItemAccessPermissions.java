/***************************************************************************
 *                   (C) Copyright 2003-2012 - Stendhal                    *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.actions;

import java.util.Collection;
import java.util.List;

import games.stendhal.common.constants.Actions;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.item.Corpse;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.mapstuff.chest.Chest;
import games.stendhal.server.entity.mapstuff.useable.GoldenCauldronEntity;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.slot.EntitySlot;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;

/**
 * Utilities for checking permissions to access items.
 */
public class ItemAccessPermissions {
	/** Resolves an exact item path rooted in one of the player's allowed carrying slots. */
	static Item findCarriedItem(final Player player, final RPAction action,
			final Collection<String> rootSlots, final int maxDepth) {
		if (!action.has(Actions.TARGET_PATH) || (action.has("zone")
				&& !action.get("zone").equals(player.getZone().getName()))) {
			return null;
		}
		try {
			final List<String> path = action.getList(Actions.TARGET_PATH);
			if (path == null || path.size() < 3 || path.size() % 2 == 0 || path.size() > 1 + 2 * maxDepth
					|| !Integer.toString(player.getID().getObjectID()).equals(path.get(0))
					|| !rootSlots.contains(path.get(1))) {
				return null;
			}
			Entity parent = player;
			for (int index = 1; index < path.size(); index += 2) {
				final String slotName = path.get(index);
				if ((index > 1 && !"content".equals(slotName)) || !parent.hasSlot(slotName)) {
					return null;
				}
				final RPSlot slot = parent.getSlot(slotName);
				final RPObject.ID id = new RPObject.ID(Integer.parseInt(path.get(index + 1)), "");
				final RPObject child = slot.has(id) ? slot.get(id) : null;
				if (!(child instanceof Entity)) {
					return null;
				}
				parent = (Entity) child;
			}
			return parent instanceof Item ? (Item) parent : null;
		} catch (IllegalArgumentException | ClassCastException exception) {
			return null;
		}
	}

	/**
	 * Check if a player may access the location of a contained  item. Note that
	 * access rights to the item itself is <em>not</em> checked.
	 *
	 * @param player
	 * @param entity
	 * @return <code>true</code> if the player may access items in the location
	 * of item
	 */
	public static boolean mayAccessContainedEntity(Player player, Entity entity) {
		RPObject parent = entity.getContainer();
		while ((parent != null) && (parent != entity)) {
			EntitySlot slot = getContainingSlot(entity);
			if ((slot == null) || !slot.isReachableForTakingThingsOutOfBy(player)) {
				return false;
			}
			if (parent instanceof Item) {
				entity = (Item) parent;
				if (isItemBoundToOtherPlayer(player, entity)) {
					return false;
				}
				parent = entity.getContainer();
			} else if (parent instanceof Corpse) {
				Corpse corpse = (Corpse) parent;
				if (!corpse.mayUse(player)) {
					player.sendPrivateText("Teraz tylko " + corpse.getCorpseOwner() + " może uzyskać dostęp do zwłok.");
					return false;
				}
				// Corpses are top level objects
				return true;
			} else if (parent instanceof Player) {
				// Only allowed to use item of our own player.
				return player == parent;
			} else if (parent instanceof Chest) {
				// No bound chests
				return true;
			} else if (parent instanceof GoldenCauldronEntity) {
				// Golden cauldron enforces access through its slot checks.
				return true;
			} else {
				// Only allow to use objects from players, corpses, chests or
				// containing items
				return false;
			}
		}

		return true;
	}

	/**
	 * Make sure nobody uses items bound to someone else. This also notifies
	 * the player trying to use the item, if it is not allowed.
	 *
	 * @param player
	 * @param object
	 * @return true if item is bound false otherwise
	 */
	static boolean isItemBoundToOtherPlayer(final Player player, final RPObject object) {
		if (object instanceof Item) {
			final Item item = (Item) object;
			if (item.isBound() && !player.isBoundTo(item)) {
				player.sendPrivateText(""
						+ item.getName()
						+ " jest specjalną nagrodą dla " + item.getBoundTo()
						+ ". Nie zasługujesz na to, aby tego używać.");
				return true;
			}
		}
		return false;
	}

	/**
	 * Get the slot containing an entity.
	 *
	 * @param entity
	 * @return containing slot
	 */
	private static EntitySlot getContainingSlot(Entity entity) {
		RPSlot slot = entity.getContainerSlot();
		if (slot instanceof EntitySlot) {
			return (EntitySlot) slot;
		}
		return null;
	}
}
