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
package games.stendhal.server.core.rp.achievement.condition;

import java.util.function.Function;

import games.stendhal.common.parser.Sentence;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.creature.DomesticAnimal;
import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.player.Player;

public final class PetWeightCondition implements ChatCondition {
	private final Function<Player, DomesticAnimal> animal;
	private final int minimumWeight;

	public PetWeightCondition(final Function<Player, DomesticAnimal> animal, final int minimumWeight) {
		this.animal = animal;
		this.minimumWeight = minimumWeight;
	}

	@Override
	public boolean fire(final Player player, final Sentence sentence, final Entity npc) {
		final DomesticAnimal pet = animal.apply(player);
		return pet != null && pet.getWeight() >= minimumWeight;
	}
}
