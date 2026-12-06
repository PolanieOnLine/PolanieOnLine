/***************************************************************************
 *                   (C) Copyright 2026 - Stendhal                         *
 ***************************************************************************/
package games.stendhal.server.entity.status;

import games.stendhal.common.constants.GameTiming;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.entity.RPEntity;
import games.stendhal.server.entity.player.Player;

/** Durable state for poison and shock only; never stores the attacking entity. */
public final class PlayerStatusPersistence {
	public static final String POISON = "persistent_poison";
	public static final String SHOCK = "persistent_shock_expires";

	private PlayerStatusPersistence() {
	}

	static void save(StatusList statuses) {
		RPEntity entity = statuses.getEntity();
		if (!(entity instanceof Player)) {
			return;
		}
		StringBuilder poisons = new StringBuilder();
		for (PoisonStatus poison : statuses.getAllStatusByClass(PoisonStatus.class)) {
			if (!poison.consumed()) {
				if (poisons.length() > 0) {
					poisons.append(';');
				}
				poisons.append(poison.getRemaining()).append(',')
						.append(poison.getFrecuency()).append(',').append(poison.getRegen());
			}
		}
		if (poisons.length() == 0) {
			entity.remove(POISON);
		} else {
			entity.put(POISON, poisons.toString());
		}
		ShockStatus shock = statuses.getFirstStatusByClass(ShockStatus.class);
		if (shock == null) {
			entity.remove(SHOCK);
		} else {
			entity.put(SHOCK, Long.toString(shock.getExpiresAt()));
		}
	}

	/** Called once after player construction. Poison pauses offline; shock ages. */
	public static void restore(Player player) {
		String poisonState = player.has(POISON) ? player.get(POISON) : "";
		String shockState = player.has(SHOCK) ? player.get(SHOCK) : "";
		// Old volatile flags are not evidence of an active, resumable effect.
		player.remove("poisoned");
		player.remove("status_shock");
		StatusList statuses = player.getStatusList();
		if (!poisonState.isEmpty() && poisonState.length() <= 1024) {
			String[] entries = poisonState.split(";");
			for (int i = 0; i < Math.min(7, entries.length); i++) {
				try {
					String[] values = entries[i].split(",");
					if (values.length != 3) {
						continue;
					}
					int left = Integer.parseInt(values[0]);
					int frequency = Integer.parseInt(values[1]);
					int regen = Integer.parseInt(values[2]);
					if (left < 0 && left != Integer.MIN_VALUE && frequency > 0
							&& regen < 0 && regen != Integer.MIN_VALUE) {
						statuses.addInternal(new PoisonStatus(left, frequency, regen));
					}
				} catch (NumberFormatException ignored) {
					// Ignore malformed legacy state without blocking login.
				}
			}
		}
		if (statuses.hasStatus(StatusType.POISONED)) {
			statuses.activateStatusAttribute("poisoned");
			TurnNotifier.get().notifyInTurns(0, new PoisonStatusTurnListener(statuses));
		}
		try {
			long expiresAt = Long.parseLong(shockState);
			long now = System.currentTimeMillis();
			long remaining = expiresAt - now;
			if (expiresAt > now && remaining <= 301000L) {
				ShockStatus shock = new ShockStatus();
				shock.setExpiresAt(expiresAt);
				statuses.addInternal(shock);
				statuses.activateStatusAttribute("status_shock");
				int turns = (int) ((remaining + GameTiming.MILLISECONDS_PER_TURN - 1)
						/ GameTiming.MILLISECONDS_PER_TURN);
				shock.schedule(statuses, Math.max(0, turns - 1));
			}
		} catch (NumberFormatException ignored) {
			// Missing, expired or malformed state must not recreate shock.
		}
		save(statuses);
	}
}
