package games.stendhal.server.maps.river;

import java.util.Map;

import games.stendhal.common.Rand;
import games.stendhal.server.core.config.ZoneConfigurator;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.mapstuff.useable.FishSource;

public class VistulaFishing implements ZoneConfigurator {
	@Override
	public void configureZone(final StendhalRPZone zone, final Map<String, String> attributes) {
		for (final String point : attributes.get("water").trim().split("\\s+")) {
			final String[] coordinates = point.split(",");
			final FishSource water = new FishSource(() -> chooseFish(Rand.roll1D100()));
			water.setPosition(Integer.parseInt(coordinates[0]), Integer.parseInt(coordinates[1]));
			zone.add(water);
		}
	}

	static String chooseFish(final int roll) {
		if (roll <= 30) {
			return "płotka";
		}
		if (roll <= 55) {
			return "okoń";
		}
		if (roll <= 70) {
			return "leszcz";
		}
		if (roll <= 82) {
			return "pstrąg";
		}
		if (roll <= 92) {
			return "karp";
		}
		if (roll <= 97) {
			return "szczupak";
		}
		return "karp lustrzeń";
	}
}
