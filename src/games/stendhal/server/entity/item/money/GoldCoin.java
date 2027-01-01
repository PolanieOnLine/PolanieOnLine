/***************************************************************************
 *                    (C) Copyright 2025 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.entity.item.money;

public class GoldCoin extends AbstractCoin {
	public GoldCoin() {
		super("dukat", 10000);
	}

	public GoldCoin(int amount) {
		this();
		setQuantity(amount);
	}

	public GoldCoin(GoldCoin item) {
		super(item);
	}

	@Override
	protected boolean canConvert() {
		return false;
	}

	@Override
	protected AbstractCoin createHigherTier(int amount) {
		return null; // brak wyższej jednostki
	}

	@Override
	protected String getHigherTierName() {
		return null; // brak wyższej monety
	}
}
