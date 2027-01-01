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
package games.stendhal.server.core.rule.item.upgrade;

/** Result of a server-side item-upgrade request. */
public final class ItemUpgradeResult {
	public enum Status {
		READY,
		SUCCESS,
		FAILURE,
		INVALID_REQUEST,
		INVALID_ITEM,
		STALE_PREVIEW,
		NOT_UPGRADEABLE,
		MAX_LEVEL,
		MISSING_CONFIGURATION,
		NOT_ENOUGH_MONEY,
		MISSING_RESOURCES,
		TRANSACTION_FAILED,
		SELECT_ITEM,
		NO_UPGRADEABLE_ITEMS,
		NPC_TOO_FAR
	}

	private final Status status;
	private final String message;

	public ItemUpgradeResult(final Status status, final String message) {
		this.status = status;
		this.message = message;
	}

	public Status getStatus() {
		return status;
	}

	public String getMessage() {
		return message;
	}

	public boolean isSuccess() {
		return status == Status.SUCCESS;
	}
}
