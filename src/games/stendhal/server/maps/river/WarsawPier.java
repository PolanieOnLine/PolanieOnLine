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
package games.stendhal.server.maps.river;

import static games.stendhal.server.maps.river.WarsawPierProgress.BOARDS;
import static games.stendhal.server.maps.river.WarsawPierProgress.IRON;

import java.awt.Point;
import java.awt.Rectangle;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Map;

import org.apache.log4j.Logger;

import games.stendhal.common.Rand;
import games.stendhal.server.core.config.ZoneConfigurator;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.engine.db.StendhalGroupQuestDAO;
import games.stendhal.server.core.events.TurnListener;
import games.stendhal.server.core.events.ZoneEnterExitListener;
import games.stendhal.server.core.rp.StendhalRPAction;
import games.stendhal.server.entity.mapstuff.area.AreaEntity;
import games.stendhal.server.entity.mapstuff.area.WalkBlocker;
import games.stendhal.server.entity.mapstuff.useable.FishSource;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.action.EquipItemAction;
import games.stendhal.server.entity.player.Player;
import marauroa.common.game.RPObject;
import marauroa.server.db.DBTransaction;
import marauroa.server.db.TransactionPool;
import marauroa.server.game.db.DAORegister;

/** The pier is shared by everyone on the Warsaw riverbank. */
public final class WarsawPier implements ZoneConfigurator, TurnListener, ZoneEnterExitListener {
	private static final Logger logger = Logger.getLogger(WarsawPier.class);
	private static final String PROJECT = "warsaw_pier";
	private static final int X = 38;
	private static final int BANK = 87;
	private static final int LENGTH = 4;
	private static final String UNAVAILABLE = "Nie mogę teraz sprawdzić dostaw. Spróbuj później.";

	private final Clock clock;
	private final WalkBlocker[] blockers = new WalkBlocker[LENGTH];
	private StendhalRPZone zone;
	private WarsawPierProgress progress;
	private AreaEntity deck;
	private FishSource fishing;
	private int stage = -1;

	public WarsawPier() {
		this(Clock.system(ZoneId.of("Europe/Warsaw")));
	}

	WarsawPier(final Clock clock) {
		this.clock = clock;
	}

	@Override
	public void configureZone(final StendhalRPZone zone, final Map<String, String> attributes) {
		this.zone = zone;
		refresh();
		zone.addZoneEnterExitListener(this);
		zone.add(fisherman());
		SingletonRepository.getTurnNotifier().notifyInSeconds(60, this);
	}

	private SpeakerNPC fisherman() {
		final SpeakerNPC npc = new SpeakerNPC("Rybak Witosz") {
			@Override
			protected void createDialog() {
				addGreeting("Witaj! Chcesz pomóc nam odbudować #pomost?");
				addJob("Dbam o pomost nad Wisłą. Jeśli przez cały tydzień nikt nie przyniesie materiałów, rzeka zabierze nam kawałek pomostu.");
				addHelp("Zapytaj o #pomost, żeby sprawdzić postępy. Powiedz #deski albo #żelazo, a odbiorę tyle, ile potrzeba. Za każdą deskę dostaniesz 100 PD, a za sztabkę 1000 PD.");
				addReply(Arrays.asList("pomost", "pier", "muelle"), null,
						(player, sentence, raiser) -> raiser.say(status()));
				addReply(Arrays.asList("deski", "deska", "boards", "tablas"), null,
						(player, sentence, raiser) -> raiser.say(deliver(player, BOARDS)));
				addReply(Arrays.asList("żelazo", "sztabka żelaza", "iron", "hierro"), null,
						(player, sentence, raiser) -> raiser.say(deliver(player, IRON)));
				addGoodbye();
			}
		};
		npc.setEntityClass("fishermannpc");
		npc.setGender("M");
		npc.setPosition(36, 86);
		npc.setDescription("Oto Rybak Witosz. Opiekuje się pomostem nad Wisłą.");
		return npc;
	}

	@Override
	public void onTurnReached(final int currentTurn) {
		refresh();
		SingletonRepository.getTurnNotifier().notifyInSeconds(60, this);
	}

	private void refresh() {
		refresh(LocalDate.now(clock));
	}

	synchronized void refresh(final LocalDate today) {
		if (progress == null) {
			final DBTransaction transaction = TransactionPool.get().beginWork();
			try {
				final Map<LocalDate, Map<String, Integer>> deliveries = dao().loadByDay(transaction, PROJECT);
				TransactionPool.get().commit(transaction);
				progress = new WarsawPierProgress(deliveries, today);
			} catch (final SQLException e) {
				TransactionPool.get().rollback(transaction);
				logger.error("Could not load Warsaw pier deliveries", e);
			}
		} else {
			progress.advance(today);
		}
		updateMap(progress == null ? 0 : progress.stage());
	}

	private StendhalGroupQuestDAO dao() {
		return DAORegister.get().get(StendhalGroupQuestDAO.class);
	}

	String status() {
		refresh();
		return progress == null ? UNAVAILABLE : progress.status();
	}

	synchronized String deliver(final Player player, final String material) {
		final LocalDate today = LocalDate.now(clock);
		refresh(today);
		if (progress == null) {
			return UNAVAILABLE;
		}
		final int needed = progress.needed(material);
		if (needed == 0) {
			return progress.status();
		}
		final int amount = Math.min(needed, player.getNumberOfSubmittableEquipped(material));
		if (amount <= 0 || !player.dropSubmittable(material, amount)) {
			return BOARDS.equals(material) ? "Nie masz przy sobie desek." : "Nie masz przy sobie sztabek żelaza.";
		}
		final DBTransaction transaction = TransactionPool.get().beginWork();
		try {
			dao().update(transaction, PROJECT, player.getName(), material, amount, today.toString());
			TransactionPool.get().commit(transaction);
		} catch (final SQLException e) {
			TransactionPool.get().rollback(transaction);
			new EquipItemAction(material, amount).fire(player, null, null);
			logger.error("Could not save Warsaw pier delivery", e);
			return UNAVAILABLE;
		}
		progress.add(material, amount);
		updateMap(progress.stage());
		final int xp = amount * (BOARDS.equals(material) ? 100 : 1000);
		player.addXP(xp);
		player.notifyWorldAboutChanges();
		return "Dzięki za pomoc! Otrzymujesz " + xp + " PD.\n" + progress.status();
	}

	private int length(final int stage) {
		return stage < 2 ? 0 : stage == 2 ? 2 : LENGTH;
	}

	private void updateMap(final int nextStage) {
		if (stage == nextStage) {
			return;
		}
		stage = nextStage;
		final int open = length(stage);
		if (fishing != null) {
			fishing.cancelPendingActivities();
			zone.remove(fishing.getID());
			fishing = null;
		}
		if (deck != null) {
			zone.remove(deck.getID());
			deck = null;
		}
		for (int i = 0; i < LENGTH; i++) {
			if (i >= open && blockers[i] == null) {
				final WalkBlocker blocker = new WalkBlocker();
				blocker.setPosition(X, BANK + i + 1);
				zone.add(blocker);
				blockers[i] = blocker;
			} else if (i < open && blockers[i] != null) {
				zone.remove(blockers[i].getID());
				blockers[i] = null;
			}
		}
		if (stage > 0) {
			deck = new AreaEntity(3, open + 1);
			deck.setName("warsaw_pier");
			deck.setPosition(X - 1, BANK);
			zone.add(deck);
		}
		if (open == LENGTH) {
			fishing = new FishSource(() -> VistulaFishing.choosePierFish(Rand.roll1D100()));
			fishing.setPosition(X, BANK + LENGTH + 1);
			zone.add(fishing);
		}
		for (final Player player : zone.getPlayers()) {
			returnToBank(player);
		}
	}

	private void returnToBank(final Player player) {
		if (player.getX() == X && player.getY() > BANK + length(stage) && player.getY() <= BANK + LENGTH) {
			player.stop();
			final Rectangle bank = new Rectangle(0, 0, zone.getWidth(), BANK + 1);
			final Point shore = StendhalRPAction.findFreePosition(zone, player, bank, X, BANK);
			if (shore == null) {
				logger.warn("No free place on the Warsaw riverbank for " + player.getName());
				return;
			}
			player.setPosition(shore.x, shore.y);
			if (player.getZone() == zone) {
				player.notifyWorldAboutChanges();
			}
			player.sendPrivateText("Woda podmyła pomost. Wracasz na brzeg.");
		}
	}

	@Override
	public void onEntered(final RPObject object, final StendhalRPZone zone) {
		if (object instanceof Player) {
			returnToBank((Player) object);
		}
	}

	@Override
	public void onExited(final RPObject object, final StendhalRPZone zone) {
		// The pier stays in place when the last visitor leaves.
	}
}
