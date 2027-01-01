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

public class CopperCoin extends AbstractCoin {
	public CopperCoin() {
		super("miedziak", 1);
	}

	public CopperCoin(int amount) {
		this();
		setQuantity(amount);
	}

	public CopperCoin(CopperCoin item) {
		super(item);
	}

	@Override
	protected boolean canConvert() {
		return true; // miedziaki można zamieniać
	}

	@Override
	protected AbstractCoin createHigherTier(int amount) {
		return new SilverCoin(amount);
	}

	@Override
	protected String getHigherTierName() {
		return "talar";
	}
}
