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
package games.stendhal.server.maps.gdansk.forest;

import java.awt.Rectangle;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import games.stendhal.server.core.config.ZoneConfigurator;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.events.TurnListener;
import games.stendhal.server.core.pathfinder.FixedPath;
import games.stendhal.server.core.pathfinder.Node;
import games.stendhal.server.core.pathfinder.Path;
import games.stendhal.server.core.rp.StendhalRPAction;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.behaviour.adder.ProducerAdder;
import games.stendhal.server.entity.npc.behaviour.impl.ProducerBehaviour;
import games.stendhal.server.entity.npc.behaviour.impl.idle.RandomPatrolBehaviour;

public class ForestNPCs implements ZoneConfigurator {
	public static final String WOODCUTTER = "Sambor";
	public static final String FORESTER = "Miłowan";
	public static final String MUSHROOM_PICKER = "Jarek";

	private static final String FOREST = "0_gdansk_forest";
	private static final String EAST = "0_gdansk_forest_e";
	private static final String WEST = "0_gdansk_forest_w";

	@Override
	public void configureZone(final StendhalRPZone zone, final Map<String, String> attributes) {
		if (EAST.equals(zone.getName())) {
			final SpeakerNPC forester = place(zone, FORESTER, "man_005_npc", 44, 65,
					"Oto leśniczy Miłowan. Pilnuje lasu pod Gdańskiem.",
					"Dzień dobry. Idziesz dalej w las?");
			forester.setBaseSpeed(0.5);
			forester.setIdleBehaviour(new RandomPatrolBehaviour());
		} else if (FOREST.equals(zone.getName())) {
			final SpeakerNPC sambor = place(zone, WOODCUTTER, "hoeingmannpc", 29, 6,
					"Oto drwal Sambor. Wozi drewno do Gdańska.",
					"Cześć! Jeśli potrzebujesz desek, przynieś polana do tartaku.");
			final ProducerBehaviour sawmill = new ProducerBehaviour("sambor_saw_boards",
					Arrays.asList("przetnij", "saw", "sierra"), "deski", Collections.singletonMap("polano", 1), 10);
			new ProducerAdder().addProducer(sambor, sawmill, null);

			final MushroomPicker picker = new MushroomPicker();
			zone.add(picker);
			picker.waitFor(MushroomPicker.STOP_SECONDS);
		}
	}

	private SpeakerNPC place(final StendhalRPZone zone, final String name, final String sprite,
			final int x, final int y, final String description, final String greeting) {
		final SpeakerNPC npc = new SpeakerNPC(name) {
			@Override
			protected void createDialog() {
				addGreeting(greeting);
				addGoodbye();
			}
		};
		npc.setDescription(description);
		npc.setEntityClass(sprite);
		npc.setPosition(x, y);
		zone.add(npc);
		return npc;
	}

	private static final class MushroomPicker extends SpeakerNPC implements TurnListener {
		private static final int STOP_SECONDS = 120;
		private static final int RETRY_SECONDS = 2;
		private static final int STUCK_TURNS = 10;
		private static final Waypoint CENTRAL_STOP = new Waypoint(FOREST, 47, 30, true);
		private static final Waypoint CENTRAL_EAST_EDGE = new Waypoint(FOREST, 127, 34, false);
		private static final Waypoint EAST_EDGE = new Waypoint(EAST, 0, 34, false);
		private static final Waypoint CENTRAL_WEST_EDGE = new Waypoint(FOREST, 0, 16, false);
		private static final Waypoint WEST_EDGE = new Waypoint(WEST, 127, 16, false);
		private static final Waypoint[] ROUTE = {
			CENTRAL_STOP, CENTRAL_EAST_EDGE, EAST_EDGE, new Waypoint(EAST, 13, 42, true),
			EAST_EDGE, CENTRAL_EAST_EDGE, CENTRAL_STOP,
			CENTRAL_WEST_EDGE, WEST_EDGE, new Waypoint(WEST, 118, 16, true), WEST_EDGE, CENTRAL_WEST_EDGE
		};

		private int next = 1;
		private boolean readyToMove;
		private int turnsWithoutMovement;

		MushroomPicker() {
			super(MUSHROOM_PICKER);
			setDescription("Oto Jarek, brat Adeli. Wybrał się na grzyby do gdańskiego lasu.");
			setEntityClass("manwithhatnpc");
			setPosition(CENTRAL_STOP.x, CENTRAL_STOP.y);
			setBaseSpeed(0.4);
			setAllowToActAlone(true);
		}

		@Override
		protected void createDialog() {
			addGreeting("O, cześć. Też jesteś na grzybach?");
			addGoodbye();
		}

		@Override
		public void onTurnReached(final int currentTurn) {
			readyToMove = true;
		}

		@Override
		public void preLogic() {
			// Let the NPC answer greetings queued during the last turn before moving.
			super.preLogic();
			if (!readyToMove || isTalking()) {
				return;
			}
			if (hasPath()) {
				if (++turnsWithoutMovement >= STUCK_TURNS) {
					waitFor(RETRY_SECONDS);
				}
				return;
			}

			final Waypoint target = ROUTE[next];
			if (!getZone().getName().equals(target.zone)) {
				final StendhalRPZone destination = SingletonRepository.getRPWorld().getZone(target.zone);
				if (destination == null || destination.collides(this, target.x, target.y)) {
					waitFor(RETRY_SECONDS);
					return;
				}
				StendhalRPAction.placeat(destination, this, target.x, target.y);
			} else if (!target.area.contains(getX(), getY())) {
				final double range = 4 * (Math.abs(target.x - getX()) + Math.abs(target.y - getY())) + 80;
				final List<Node> path = Path.searchPath(this, getX(), getY(), target.area, range);
				if (path.isEmpty()) {
					waitFor(RETRY_SECONDS);
				} else {
					setPath(new FixedPath(path, false));
				}
				return;
			}

			next = (next + 1) % ROUTE.length;
			if (target.rest) {
				waitFor(STOP_SECONDS);
			}
		}

		@Override
		protected void onMoved(final int oldX, final int oldY, final int newX, final int newY) {
			super.onMoved(oldX, oldY, newX, newY);
			turnsWithoutMovement = 0;
		}

		@Override
		protected void handleObjectCollision() {
			waitFor(RETRY_SECONDS);
		}

		@Override
		protected void handleSimpleCollision(final int x, final int y) {
			waitFor(RETRY_SECONDS);
		}

		private void waitFor(final int seconds) {
			stop();
			clearPath();
			turnsWithoutMovement = 0;
			readyToMove = false;
			SingletonRepository.getTurnNotifier().notifyInSeconds(seconds, this);
		}
	}

	private static final class Waypoint {
		private final String zone;
		private final int x;
		private final int y;
		private final boolean rest;
		private final Rectangle area;

		Waypoint(final String zone, final int x, final int y, final boolean rest) {
			this.zone = zone;
			this.x = x;
			this.y = y;
			this.rest = rest;
			area = rest ? new Rectangle(x - 1, y - 1, 3, 3) : new Rectangle(x, y, 1, 1);
		}
	}
}
