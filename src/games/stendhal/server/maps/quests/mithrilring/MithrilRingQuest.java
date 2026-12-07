/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.server.maps.quests.mithrilring;

import games.stendhal.server.core.engine.SingletonRepository;

public final class MithrilRingQuest {
	public void addToWorld() {
		new SearchingSchemes().addToWorld();
		new MakingScheme().addToWorld();
		new BringItems().addToWorld();
		new MakingRing().addToWorld();
		MithrilRingWorkshop.register(SingletonRepository.getRPWorld().getZone(MithrilRingWorkshop.PUBLIC_ZONE));
	}
}
