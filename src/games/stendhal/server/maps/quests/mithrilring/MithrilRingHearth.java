/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.server.maps.quests.mithrilring;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.events.TurnListener;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.core.events.UseListener;
import games.stendhal.server.core.events.ZoneEnterExitListener;
import games.stendhal.server.entity.RPEntity;
import games.stendhal.server.entity.mapstuff.area.AreaEntity;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.player.Player;
import marauroa.common.game.RPObject;

/** One shared visible fire. Its animation never gates the player's card or costs. */
public final class MithrilRingHearth extends AreaEntity implements UseListener, TurnListener, ZoneEnterExitListener {
	static final String WARM = "object/mithril_ring_flame";
	static final String BLUE = "object/mithril_ring_flame_blue";
	static final int BLUE_TURNS = 34;
	public static final String NAME = "palenisko Czarnoksiężnika";
	private final StendhalRPZone room;
	private final HearthBase base;
	private int blueTurns;
	private int frame;
	private boolean scheduled;

	private MithrilRingHearth(StendhalRPZone room, HearthBase base) {
		super(1, 1);
		this.room = room;
		this.base = base;
		setRPClass("block"); put("type", "block"); put("class", "questuseable");
		put("name", NAME); put("z", 8000);
		put("tileset", WARM); put("tile_index", 0); put("tileset_columns", 4);
		put("tileset_tile_width", 48); put("tileset_tile_height", 64);
		// The 64px image is centred on its tile: lifting it one tile puts its
		// foot on the firewood, while the interaction and collision stay below.
		setPosition(base.getX(), base.getY() - 1); setResistance(0); setCursor("ACTIVITY"); setMenu("Użyj");
		setDescription("Oto palenisko Czarnoksiężnika. Jego płomień pomaga odsłonić wyblakłe pismo na karcie stopu.");
	}

	public static void register(StendhalRPZone room) {
		if (room == null || !room.getEntitiesOfClass(MithrilRingHearth.class).isEmpty()) return;
		HearthBase base = new HearthBase();
		MithrilRingHearth hearth = new MithrilRingHearth(room, base);
		base.hearth = hearth;
		room.add(base);
		room.add(hearth); room.addZoneEnterExitListener(hearth); hearth.schedule();
	}

	private static final class HearthBase extends AreaEntity implements UseListener {
		private MithrilRingHearth hearth;
		HearthBase() {
			super(1, 1);
			setRPClass("block"); put("type", "block"); put("class", "questuseable");
			put("name", NAME); put("z", 2000); setPosition(11, 5);
			put("tileset", "item/campfires"); put("tile_index", 1); put("tileset_columns", 3);
			setResistance(100); setCursor("ACTIVITY"); setMenu("Użyj");
			setDescription("Oto palenisko Czarnoksiężnika. Jego płomień pomaga odsłonić wyblakłe pismo na karcie stopu.");
		}
		@Override public boolean onUsed(RPEntity user) { return hearth.onUsed(user); }
	}

	public static String revealAlloy(Player player) {
		boolean alreadyEarned = MithrilRingProgress.hasPage(player, 1);
		String result = MithrilRingProgress.revealAlloy(player);
		if (!alreadyEarned && MithrilRingProgress.hasPage(player, 1)) {
			SpeakerNPC mage = SingletonRepository.getNPCList().get(MithrilRingInfo.MAGE);
			if (mage != null && mage.getZone() != null && player.getZone() == mage.getZone()) {
				for (games.stendhal.server.entity.Entity hearth : mage.getZone().getEntitiesOfClass(MithrilRingHearth.class))
					((MithrilRingHearth) hearth).turnBlue();
			}
		}
		return result;
	}

	private void turnBlue() {
		blueTurns = BLUE_TURNS;
		put("tileset", BLUE); notifyWorldAboutChanges(); schedule();
	}

	private void schedule() {
		// Zone-entry callbacks run before the first player is added to getPlayers().
		// Allow one pending tick; an empty room stops itself without rescheduling.
		if (!scheduled && getZone() == room) {
			scheduled = true; TurnNotifier.get().notifyInTurns(0, this);
		}
	}

	@Override public void onTurnReached(int turn) {
		scheduled = false;
		if (getZone() != room) return;
		if (room.getPlayers().isEmpty()) { reset(); return; }
		if (blueTurns > 0) blueTurns--;
		frame = (frame + 1) % 4;
		put("tileset", blueTurns > 0 ? BLUE : WARM); put("tile_index", frame);
		notifyWorldAboutChanges(); schedule();
	}

	private void reset() {
		TurnNotifier.get().dontNotify(this); scheduled = false; blueTurns = 0; frame = 0;
		put("tileset", WARM); put("tile_index", 0); notifyWorldAboutChanges();
	}

	@Override public boolean onUsed(RPEntity user) {
		if (!(user instanceof Player) || user.getZone() != room || !user.nextTo(base)) return false;
		user.sendPrivateText(revealAlloy((Player) user));
		return true;
	}

	@Override public String getDescriptionName() { return NAME; }
	@Override public void onEntered(RPObject object, StendhalRPZone zone) {
		if (object instanceof Player) schedule();
	}
	@Override public void onExited(RPObject object, StendhalRPZone zone) {
		if (object instanceof Player && room.getPlayers().stream().noneMatch(player -> player != object)) reset();
	}
}
