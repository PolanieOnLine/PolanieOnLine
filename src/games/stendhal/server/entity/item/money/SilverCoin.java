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

public class SilverCoin extends AbstractCoin {
	public SilverCoin() {
		super("talar", 100);
	}

	public SilverCoin(int amount) {
		this();
		setQuantity(amount);
	}

	public SilverCoin(SilverCoin item) {
		super(item);
	}

	@Override
	protected boolean canConvert() {
		return true; // srebrniki można zamieniać dalej
	}

	@Override
	protected AbstractCoin createHigherTier(int amount) {
		return new GoldCoin(amount);
	}

	@Override
	protected String getHigherTierName() {
		return "dukat";
	}
}
