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

import java.util.Map;
import games.stendhal.common.Direction;
import games.stendhal.server.core.config.ZoneConfigurator;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.maps.quests.trail.TrailQuestLine.Step;

/**
 * Private delivery clues and a carrier follow each visitor's progress.
 */
public final class SemosTrailSites implements ZoneConfigurator {
	@Override
	public void configureZone(StendhalRPZone zone,
			Map<String, String> attributes) {
		switch (zone.getName()) {
		case "int_semos_bank":
			evidence(zone, TrailEvidence.Kind.SEMOS_PAYMENT, 11, 24);
			break;
		case "int_semos_library":
			evidence(zone, TrailEvidence.Kind.SEMOS_ARCHIVE, 3, 26);
			break;
		case "0_semos_city":
			evidence(zone, TrailEvidence.Kind.SEMOS_CRATE, 46, 40);
			final SpeakerNPC carrier = new SpeakerNPC("Tragarz Olek") {
				@Override
				protected void createDialog() {
					addGreeting("Cześć. Czekam na przesyłkę.");
					addJob("Przenoszę skrzynie i worki. Jak ktoś płaci, to noszę.");
					addHelp("Jeśli czegoś szukasz, zapytaj w gospodzie. Ja tylko czekam na zlecenie.");
					addGoodbye("Trzymaj się.");
					add(ConversationStates.ATTENDING, "", null,
							ConversationStates.ATTENDING,
							"Chyba czekam na kogoś innego.", null);
				}
			};
			carrier.setEntityClass("seller3npc");
			carrier.setGender("M");
			carrier.setDescription(
					"Oto Olek. Czeka przy skrzyni, co chwilę zerkając w stronę gospody.");
			carrier.setPosition(48, 40);
			carrier.setDirection(Direction.LEFT);
			TrailSceneRegistry.actor(zone, carrier,
					player -> Step.SEMOS_PICKUP.available(player)
							&& (player.isQuestInState(Step.SEMOS_PICKUP.slot, "crate")
									|| player.isQuestInState(Step.SEMOS_PICKUP.slot, "contact")
									|| player.isQuestInState(Step.SEMOS_PICKUP.slot, "question")
									|| player.isQuestInState(Step.SEMOS_PICKUP.slot, "return")));
			break;
		default:
			throw new IllegalArgumentException(
					"No Semos story site in " + zone.getName());
		}
	}

	private void evidence(StendhalRPZone zone, TrailEvidence.Kind kind, int x,
			int y) {
		TrailSceneRegistry.prop(zone, "semos-evidence-" + kind.name(),
				player -> TrailEvidence.needed(player, kind), () -> {
					TrailEvidence prop = new TrailEvidence(kind);
					prop.setPosition(x, y);
					return prop;
				});
	}
}
