/***************************************************************************
 *                   (C) Copyright 2003-2020 - Stendhal                    *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.maps.zakopane.church;

import games.stendhal.common.Rand;
import games.stendhal.common.grammar.ItemParserResult;
import games.stendhal.common.parser.Sentence;
import games.stendhal.server.core.config.ZoneConfigurator;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.npc.ChatAction;
import games.stendhal.server.core.pathfinder.FixedPath;
import games.stendhal.server.core.pathfinder.Node;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.action.BehaviourAction;
import games.stendhal.server.entity.npc.behaviour.impl.Behaviour;
import games.stendhal.server.entity.player.Player;

import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

/**
 * @author Legolas
 */
public class WikaryNPC implements ZoneConfigurator {
	private static final int MARK_REMOVAL_FEE = 100_000;
	private static final String DONATION_OFFER =
			"Za datek na organy dostaniesz gigantyczny eliksir. Powiedz #'datek 4000 money'.";
	private static final String MARK_REMOVAL_OFFER =
			"Mogę zdjąć z ciebie piętno zabójcy za 100 000 monet. Powiedz #'zdejmij 100000 money'.";

	/**
	 * Configure a zone.
	 *
	 * @param zone
	 *            The zone to be configured.
	 * @param attributes
	 *            Configuration attributes.
	 */
	@Override
	public void configureZone(final StendhalRPZone zone, final Map<String, String> attributes) {
		buildNPC(zone);
	}

	private void buildNPC(final StendhalRPZone zone) {
		final SpeakerNPC npc = new SpeakerNPC("Wikary") {

			@Override
			protected void createPath() {
				List<Node> nodes = new LinkedList<Node>();
				nodes.add(new Node(3, 12));
				nodes.add(new Node(8, 12));
				nodes.add(new Node(8, 11));
				nodes.add(new Node(10, 11));
				nodes.add(new Node(10, 10));
				nodes.add(new Node(13, 10));
				nodes.add(new Node(13, 11));
				nodes.add(new Node(15, 11));
				nodes.add(new Node(15, 12));
				nodes.add(new Node(20, 12));
				nodes.add(new Node(15, 12));
				nodes.add(new Node(15, 11));
				nodes.add(new Node(13, 11));
				nodes.add(new Node(13, 10));
				nodes.add(new Node(10, 10));
				nodes.add(new Node(10, 11));
				nodes.add(new Node(8, 11));
				nodes.add(new Node(8, 12));
				setPath(new FixedPath(nodes, true));
			}

			@Override
			protected void createDialog() {
				addGreeting(null, new ChatAction() {
					@Override
					public void fire(final Player player, final Sentence sentence, final EventRaiser raiser) {
						if (player.isBadBoy()) {
							raiser.say(MARK_REMOVAL_OFFER);
						} else if (player.isEquipped("gigantyczny eliksir")) {
							// give some money to get
							// giant potion
							if (Rand.throwCoin() == 1) {
								raiser.say("Widzę, że potrzebujesz więcej.");
							} else {
								raiser.say("Witaj ponownie.");
							}
						} else {
							raiser.say("Witaj! Czyżbyś przybył tutaj, aby złożyć #'datek'?");
						}
					}
				});

				addReply("nic", "Dobrze.");
				addJob("Jestem wikarym w Zakopanem. Zbieram pieniądze na zakup organów do kaplicy, zapytaj mnie o #ofertę, aby dowiedzieć się jak mogę Cię wynagrodzić za ten gest.");
				addHelp("Na organy możesz dać #datek. Jeśli chcesz zdjąć piętno zabójcy, powiedz #'zdejmij 100000 money'.");
				addQuest("Zbieram na organy do kaplicy. Jeśli chcesz pomóc, możesz złożyć #datek.");
				addOffer("Za #datek na organy dam ci gigantyczny eliksir. Zdjęcie piętna zabójcy kosztuje 100 000 monet. Powiedz #'zdejmij 100000 money'.");

				addReply("datek", null,
					new BehaviourAction(new Behaviour("money"), Arrays.asList("charity", "datek"), "offer") {
					@Override
					public void fireSentenceError(Player player, Sentence sentence, EventRaiser raiser) {
						raiser.say(sentence.getErrorString() + " Próbujesz mnie oszukać?");
					}

					@Override
						public void fireRequestOK(final ItemParserResult res, final Player player, final Sentence sentence, final EventRaiser raiser) {
						final int amount = res.getAmount();

						if (sentence.getExpressions().size() == 1) {
							// player only said 'datek'
							raiser.say(DONATION_OFFER);
						} else {
							if (amount < 4000) {
								// Less than 4000 is not money for him
								raiser.say("Nie masz tyle pieniędzy, aby wesprzeć zakup organów. Przyjdź kiedy indziej.");
							} else {
								if (player.isEquipped("money", amount)) {
									player.drop("money", amount);
									raiser.say("Bóg Ci zapłać. Jesteśmy coraz bliżej zakupu nowych organów!");
									final Item drink = SingletonRepository.getEntityManager().getItem(
											"gigantyczny eliksir");
									player.equipOrPutOnGround(drink);
								} else {
									// player gave enough but doesn't have
									// the cash
									raiser.say("Nie masz " + amount + " money, aby wesprzeć zakup organów. Przyjdź kiedy indziej.");
								}
							}
						}
					}

					@Override
					public void fireRequestError(final ItemParserResult res, final Player player, final Sentence sentence, final EventRaiser raiser) {
						if (res.getChosenItemName() == null) {
							fireRequestOK(res, player, sentence, raiser);
						} else {
							// This bit is just in case the player says 'datek X potatoes', not money
							raiser.say(DONATION_OFFER);
						}
					}
				});

				addReply("zdejmij", null,
						new BehaviourAction(new Behaviour("money"), Arrays.asList("remove", "zdejmij"), "offer") {
					@Override
					public void fireSentenceError(Player player, Sentence sentence, EventRaiser raiser) {
						raiser.say(sentence.getErrorString() + " Próbujesz mnie oszukać?");
					}

					@Override
						public void fireRequestOK(final ItemParserResult res, final Player player, final Sentence sentence, final EventRaiser raiser) {
						final int amount = res.getAmount();

						if (!player.isBadBoy()) {
							raiser.say("Nie masz piętna zabójcy.");
						} else if (amount < MARK_REMOVAL_FEE) {
							raiser.say(MARK_REMOVAL_OFFER);
						} else if (!player.drop("money", amount)) {
							raiser.say("Masz za mało monet, żebym mógł zdjąć piętno zabójcy.");
						} else {
							player.rehabilitate();
							player.notifyWorldAboutChanges();
							raiser.say("Zdjąłem z Ciebie piętno zabójcy. Uważaj na siebie!");
						}
					}

					@Override
					public void fireRequestError(final ItemParserResult res, final Player player, final Sentence sentence, final EventRaiser raiser) {
						if (res.getChosenItemName() == null) {
							fireRequestOK(res, player, sentence, raiser);
						} else {
							raiser.say(MARK_REMOVAL_OFFER);
						}
					}
				});

				addGoodbye("Bywaj!");
			}
		};

		npc.setDescription("Oto Wikary. Zbiera pieniądze na zakup organów do kaplicy.");
		/*
		 * We don't seem to be using the recruiter images that lenocas made for
		 * the Fado Raid area so I'm going to put him to use here. If the raid
		 * part ever gets done, this image can change.
		 */
		npc.setEntityClass("npcwikary");
		npc.setGender("M");
		npc.setPosition(3, 12);
		zone.add(npc);
	}
}
