/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.server.maps.quests.mithrilring;

final class BringItems {
	void addToWorld() {
		MithrilRingDialogue.reply(MithrilRingInfo.SMITH, "składniki mithrilu", p -> MithrilRingProgress.smithDirections());
		MithrilRingDialogue.reply(MithrilRingInfo.SMITH, "próba kowalska", MithrilRingProgress::beginPractice);
	}
}
