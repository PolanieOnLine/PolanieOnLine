package games.stendhal.server.maps.quests;

import games.stendhal.server.entity.npc.action.EquipItemAction;
import games.stendhal.server.entity.npc.action.IncreaseXPAction;
import games.stendhal.server.entity.npc.quest.BringMultiItemsQuestBuilder;
import games.stendhal.server.entity.npc.quest.QuestManuscript;
import games.stendhal.server.maps.Region;
import games.stendhal.server.maps.tarnow.plains.StonemasonNPC;

public class TarnowMonumentBench implements QuestManuscript {
	private static final int REWARD_XP = 1500;
	private static final int REWARD_COINS = 200;

	@Override
	public BringMultiItemsQuestBuilder story() {
		final BringMultiItemsQuestBuilder quest = new BringMultiItemsQuestBuilder();
		quest.info()
			.name("Ławka przy pomniku")
			.description("Pomóż Radoszowi postawić ławkę przy pomniku na południe od Tarnowa.")
			.internalName("tarnow_monument_bench")
			.region(Region.TARNOW_VILLAGE)
			.rewards(new QuestRewards(REWARD_XP, REWARD_COINS).build())
			.questGiverNpc(StonemasonNPC.NAME);

		quest.history()
			.whenNpcWasMet("Radosz opiekuje się pomnikiem na południowej równinie pod Tarnowem.")
			.whenQuestWasRejected("Radosz nadal potrzebuje materiałów na ławkę.")
			.whenQuestWasAccepted("Zdobądź trzy polana i jedną sztabkę żelaza na ławkę i jej okucia.")
			.whenTaskWasCompleted("Wróć do Radosza przy pomniku i powiedz mu, że masz materiały na ławkę.")
			.whenQuestWasCompleted("Radosz dostał drewno i żelazo. Może zabrać się za ławkę.");

		quest.offer()
			.respondToRequest("Ludzie przystają przy pomniku, a nawet nie ma tu gdzie usiąść. Kamienie na podpory już mam. Pomożesz mi zrobić ławkę?")
			.respondToAccept("Przynieś trzy polana i jedną sztabkę żelaza na okucia. Jak wrócisz, zagadaj o #ławce.")
			.respondToReject("Jasne. Jak zmienisz zdanie, będę przy pomniku.")
			.respondToUnrepeatableRequest("Drewno i żelazo już mam. Resztą zajmę się sam.")
			.remind("Na #ławkę potrzebuję trzech polan i jednej sztabki żelaza.")
			.rejectionKarmaPenalty(0);

		quest.task().requestItem(3, "polano").requestItem(1, "sztabka żelaza");
		quest.complete()
			.reportOn("Masz materiały na #ławkę?",
					"Drewno jest, żelazo też. Dzięki. Póki jasno, zdążę jeszcze przyciąć deski.",
					"Na razie je zatrzymaj. Będą mi potrzebne trzy polana i jedna sztabka żelaza naraz.",
					"ławka", "ławce", "ławkę", "ławki", "materiały", "bench", "banco")
			.rewardWith(new IncreaseXPAction(REWARD_XP))
			.rewardWith(new EquipItemAction("money", REWARD_COINS));
		return quest;
	}
}
