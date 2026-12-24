package games.stendhal.server.maps.warszawa.forest;

import java.util.Map;

import games.stendhal.server.core.config.ZoneConfigurator;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.npc.SpeakerNPC;

public class ForestWatchmanNPC implements ZoneConfigurator {
	public static final String NAME = "Wartownik Dargomir";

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
		npc.setDescription("Oto wartownik Dargomir. Pilnuje skraju lasu na południowy zachód od Warszawy.");
		npc.setGender("M");
		npc.setEntityClass("royalguard2npc");
		npc.setPosition(43, 59);
		zone.add(npc);
	}
}
