package games.stendhal.server.maps.quests;

import games.stendhal.server.entity.npc.action.EquipItemAction;
import games.stendhal.server.entity.npc.action.IncreaseXPAction;
import games.stendhal.server.entity.npc.quest.KillCreaturesQuestBuilder;
import games.stendhal.server.entity.npc.quest.QuestManuscript;
import games.stendhal.server.maps.Region;
import games.stendhal.server.maps.warszawa.forest.ForestWatchmanNPC;

public class WarsawRoadBandits implements QuestManuscript {
	private static final int REWARD_XP = 3000;
	private static final int REWARD_COINS = 500;

	@Override
	public KillCreaturesQuestBuilder story() {
		final KillCreaturesQuestBuilder quest = new KillCreaturesQuestBuilder();
		quest.info()
			.name("Zbójnicy na trakcie")
			.description("Pomóż wartownikowi Dargomirowi przepędzić zbójników spod Warszawy.")
			.internalName("warsaw_road_bandits")
			.minLevel(30)
			.region(Region.WARSZAWA)
			.rewards(new QuestRewards(REWARD_XP, REWARD_COINS).build())
			.questGiverNpc(ForestWatchmanNPC.NAME);

		quest.history()
			.whenNpcWasMet("Dargomir stoi przy zachodnim skraju polany na południowy zachód od Warszawy.")
			.whenQuestWasRejected("Dargomir nadal szuka pomocy przy rozprawieniu się ze zbójnikami.")
			.whenQuestWasAccepted("Na wschód od wartownika pokonaj dwóch zbójników leśnych i jednego starszego zbójnika leśnego.")
			.whenTaskWasCompleted("Wróć do Dargomira na skraj polany i opowiedz mu o zbójnikach.")
			.whenQuestWasCompleted("Dargomir wypłacił nagrodę za przepędzenie zbójników z traktu.");

		quest.offer()
			.respondToRequest("Zbójnicy wyszli wczoraj z lasu i zabrali kupcowi cały utarg. Sam nie mogę zejść z posterunku. Pomożesz mi ich przepędzić?")
			.respondToAccept("Idź na wschód. Pokonaj dwóch zbójników leśnych i jednego starszego. Jak wrócisz, powiedz mi, co ze #zbójnikami.")
			.respondToReject("Rozumiem. Zostanę tutaj i ostrzegę tych, którzy tędy idą.")
			.respondToUnrepeatableRequest("Od twojego powrotu nikt nie zgłaszał napadu. Zostanę tu jeszcze na wszelki wypadek.")
			.remind("Chodzi o dwóch zbójników leśnych i jednego starszego. Szukaj ich na wschód od polany.")
			.rejectionKarmaPenalty(0);

		quest.task().requestKill(2, "zbójnik leśny").requestKill(1, "zbójnik leśny starszy");
		quest.complete()
			.reportOn("Masz wiadomości o #zbójnikach?",
					"To przy następnej zmianie dam znać w mieście, że można tędy przejechać. Trzymaj, to za pomoc.",
					"Jeszcze nie wszyscy. Wróć, gdy pokonasz dwóch zbójników leśnych i jednego starszego.",
					"zbójnicy", "zbójnikami", "zbójnikach", "zbójników", "bandits", "bandidos")
			.rewardWith(new IncreaseXPAction(REWARD_XP))
			.rewardWith(new EquipItemAction("money", REWARD_COINS));
		return quest;
	}
}
