/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.server.maps.quests.mithrilring;

import java.util.function.Function;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.NPCList;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.condition.TriggerExactlyInListCondition;
import games.stendhal.server.entity.player.Player;

/** Dedicated phrases leave existing quest offers and their confirmations alone. */
final class MithrilRingDialogue {
	private MithrilRingDialogue() { }
	static void reply(String name, String phrase, Function<Player, String> action) {
		SpeakerNPC npc = NPCList.get().get(name);
		npc.add(ConversationStates.ATTENDING, "", new TriggerExactlyInListCondition(phrase),
				ConversationStates.ATTENDING, null,
				(player, sentence, speaker) -> speaker.say(action.apply(player)));
	}
}
