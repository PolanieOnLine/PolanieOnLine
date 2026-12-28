package games.stendhal.server.maps.krakow.planty;

import java.util.Map;

import games.stendhal.common.Rand;
import games.stendhal.server.core.config.ZoneConfigurator;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.mapstuff.useable.FishSource;

public class VistulaFishing implements ZoneConfigurator {
	// Water tiles along the bank, from north to south, ending just before the boat.
	private static final int[] BANK_X = {89, 89, 88, 88, 87, 86, 85, 84, 84, 83, 82};

	@Override
	public void configureZone(final StendhalRPZone zone, final Map<String, String> attributes) {
		for (int i = 0; i < BANK_X.length; i++) {
			final FishSource water = new FishSource(() -> chooseFish(Rand.roll1D100()));
			water.setPosition(BANK_X[i], 44 + i);
			zone.add(water);
		}
	}

	static String chooseFish(final int roll) {
		if (roll <= 50) {
			return "płotka";
		}
		if (roll <= 80) {
			return "okoń";
		}
		if (roll <= 95) {
			return "karp";
		}
		return "szczupak";
	}
}
