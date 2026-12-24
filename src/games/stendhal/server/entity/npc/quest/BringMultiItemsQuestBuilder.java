package games.stendhal.server.entity.npc.quest;

public class BringMultiItemsQuestBuilder extends QuestBuilder<BringMultiItemsTask, SimpleQuestOfferBuilder,
		SimpleQuestCompleteBuilder, QuestHistoryBuilder> {
	public BringMultiItemsQuestBuilder() {
		super(new BringMultiItemsTask());
		offer = new SimpleQuestOfferBuilder();
		complete = new SimpleQuestCompleteBuilder();
		history = new QuestHistoryBuilder();
	}
}
