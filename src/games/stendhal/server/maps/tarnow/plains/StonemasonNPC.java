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
package games.stendhal.server.maps.tarnow.plains;

import java.util.Map;

import games.stendhal.server.core.config.ZoneConfigurator;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.npc.SpeakerNPC;

public class StonemasonNPC implements ZoneConfigurator {
	public static final String NAME = "Radosz";

	@Override
	public void configureZone(final StendhalRPZone zone, final Map<String, String> attributes) {
		final SpeakerNPC npc = new SpeakerNPC(NAME) {
			@Override
			protected void createDialog() {
				addGreeting("O, dzień dobry.");
				addJob("Obrabiam kamień. Zajmuję się też tym pomnikiem, odkąd pamiętam.");
				addGoodbye();
			}
		};
		npc.setDescription("Oto kamieniarz Radosz. Opiekuje się pomnikiem na południe od Tarnowa.");
		npc.setGender("M");
		npc.setEntityClass("blacksmithnpc");
		npc.setPosition(118, 14);
		zone.add(npc);
	}
}
