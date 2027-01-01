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
package games.stendhal.server.maps.warszawa.forest;

import java.util.Map;

import games.stendhal.server.core.config.ZoneConfigurator;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.behaviour.impl.idle.RandomPatrolBehaviour;

public class ForestWatchmanNPC implements ZoneConfigurator {
	public static final String NAME = "Dargomir";

	@Override
	public void configureZone(final StendhalRPZone zone, final Map<String, String> attributes) {
		final SpeakerNPC npc = new SpeakerNPC(NAME) {
			@Override
			protected void createDialog() {
				addGreeting("Witaj. Trzymaj się skraju polany, jeśli idziesz dalej.");
				addJob("Pilnuję tej drogi. Sporo ludzi tędy chodzi do Warszawy.");
				addGoodbye();
			}
		};
		npc.setDescription("Oto wartownik Dargomir. Patroluje las na południowy zachód od Warszawy.");
		npc.setGender("M");
		npc.setEntityClass("royalguard2npc");
		npc.setPosition(43, 59);
		npc.setBaseSpeed(0.5);
		npc.setIdleBehaviour(new RandomPatrolBehaviour());
		zone.add(npc);
	}
}
