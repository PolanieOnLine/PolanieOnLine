/***************************************************************************
 *                 (C) Copyright 2019-2024 - PolanieOnLine                 *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.maps.tarnow.city;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import games.stendhal.common.Direction;
import games.stendhal.common.Translation;
import games.stendhal.common.parser.Expression;
import games.stendhal.common.parser.Sentence;
import games.stendhal.server.core.config.ZoneConfigurator;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rule.glyph.GlyphUpgradePresentation;
import games.stendhal.server.entity.mapstuff.useable.GlyphWorkbench;
import games.stendhal.server.core.rule.glyph.GlyphUpgradeService;
import games.stendhal.server.core.rule.glyph.GlyphCraftingService;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.RPEntity;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.npc.ChatAction;
import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.npc.ConversationPhrases;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.condition.AndCondition;
import games.stendhal.server.entity.npc.condition.NotCondition;
import games.stendhal.server.entity.npc.condition.QuestInStateCondition;
import games.stendhal.server.entity.npc.condition.QuestNotInStateCondition;
import games.stendhal.server.entity.player.Player;

/**
 * @author KarajuSs
 */
public class RuneMasterNPC implements ZoneConfigurator {
	private static final String QUEST_SLOT = "glyph_creator";

	private GlyphManager glyphManager;

	private void initializeGlyphs() {
		Map<String, Map<String, Integer>> glyphConfig = GlyphCraftingService.getRecipes();
		glyphConfig.forEach((glyphName, resources) -> {
			Glyph glyph = glyphManager.createGlyph(glyphName);
			resources.forEach(glyph::addResource);
		});
	}


	/**
	 * Configure a zone.
	 *
	 * @param   zone		The zone to be configured.
	 * @param   attributes  Configuration attributes.
	 */
	@Override
	public void configureZone(final StendhalRPZone zone, final Map<String, String> attributes) {
		glyphManager = new GlyphManager();
		initializeGlyphs();

		buildNPC(zone);
	}

	private void buildNPC(final StendhalRPZone zone) {
		final SpeakerNPC npc = new SpeakerNPC("Zoryk Runiczny") {

			@Override
			protected void createDialog() {
				add(ConversationStates.ATTENDING, Arrays.asList("przemiana", "przemianę", "przemiane", "kamień przemiany", "kamien przemiany", "zmiana afiksu", "affix", "reroll", "transformation", "transformación"),
						null, ConversationStates.ATTENDING, null,
						(player, sentence, raiser) -> raiser.say(text(player, "Przemianą właściwości wyposażenia zajmuje się Przemir Zaklinacz. Ma pracownię w małym domu z czerwonym dachem na południu Tarnowa. Szukaj szyldu i niebieskich kryształów przy wejściu.")));
                add(ConversationStates.ATTENDING, Arrays.asList("ulepsz", "ulepszenie", "ulepszanie", "upgrade", "mejorar", "stół", "stół runiczny", "stole runicznym", "runic workbench", "mesa rúnica"),
                        null, ConversationStates.ATTENDING, null, (player, sentence, raiser) ->
                        raiser.say(text(player, "Kliknij stół runiczny obok mnie. Zobaczysz, jakie glify możesz stworzyć i czego potrzebujesz, żeby ulepszyć te, które już masz.")));
				addGreeting("Witaj. Szukasz glifu? Mogę ci pokazać moje wzory.");
				addJob("Z czystych fragmentów odtwarzam glify. Jeśli chcesz wiedzieć, skąd je wziąć, zapytaj mnie o #Omara.");
				addOffer("Do odtworzenia glifu potrzebuję czystego fragmentu i kilku składników. Poproś o #'listę glifów', a pokażę ci, co potrafię odtworzyć. Glify możesz też tworzyć i ulepszać przy #'stole runicznym' obok mnie.");
				addGoodbye("Powodzenia. Zajrzyj, kiedy zechcesz odtworzyć kolejny glif.");

				String allGlyphNames = glyphManager.getAllGlyphs().stream()
					.map(glyph -> "#'" + glyph.getName() + "'")
					.reduce((name1, name2) -> name1 + ", " + name2)
					.orElse("Brak glifów.");

				add(ConversationStates.ATTENDING,
					Arrays.asList("Omar", "omar", "Omara", "fragment", "fragmenty", "matryca", "matryce"),
					null,
					ConversationStates.ATTENDING,
					"Omar szuka na pustyni dawnych matryc i oczyszcza znalezione fragmenty. Przynieś mi taki fragment, a odtworzę z niego wybrany glif.",
					null
				);

				add(ConversationStates.ATTENDING,
					Arrays.asList("lista glifów", "lista"),
					new QuestNotInStateCondition(QUEST_SLOT, 0, "start"),
					ConversationStates.ATTENDING,
					"Znam następujące wzory glifów: " + allGlyphNames + ". Każdy wymaga odzyskanego fragmentu oraz składników związanych z mocą danego znaku.",
					null
				);

				add(ConversationStates.ATTENDING,
					Arrays.asList("glyph", "glif", "glify"),
					new QuestInStateCondition(QUEST_SLOT, 0, "start"),
					ConversationStates.ATTENDING,
					null,
					new ChatAction() {
						@Override
						public void fire(final Player player, final Sentence sentence, final EventRaiser raiser) {
							String glyphName = player.getQuest(QUEST_SLOT, 1);
							final Glyph glyph = glyphManager.getGlyph(glyphName);
							if (glyph == null) {
								raiser.say("Tego wzoru już nie odtworzę. Powiedz #zamień, żeby wybrać inny.");
								return;
							}
							raiser.say("Wybrany wzór to #'" + glyphName + "'. Przygotuj składniki z listy. "
									+ glyph.getFormattedResources() + ". Jeśli wolisz inny wzór, powiedz #zamień.");
						}
					}
				);

				add(ConversationStates.ATTENDING,
					Arrays.asList("another", "change", "inny", "zmień", "zamień", "zamienić"),
					new QuestInStateCondition(QUEST_SLOT, 0, "start"),
					ConversationStates.ATTENDING,
					null,
					new ChatAction() {
						@Override
						public void fire(final Player player, final Sentence sentence, final EventRaiser raiser) {
							raiser.say("Dobrze. Powiedz, jaki znak mam odtworzyć. Znam następujące glify: " + allGlyphNames + ".");
							player.removeQuest(QUEST_SLOT);
						}
					}
				);

				for (Glyph glyph : glyphManager.getAllGlyphs()) {
					addDialogForGlyph(glyph);
				}
			}

			private void addDialogForGlyph(Glyph glyph) {
				final String glyphName = glyph.getName();

				add(ConversationStates.ATTENDING,
					glyphName,
					new QuestNotInStateCondition(QUEST_SLOT, 0, "start"),
					ConversationStates.SERVICE_OFFERED,
					null,
					new ChatAction() {
						@Override
						public void fire(final Player player, final Sentence sentence, final EventRaiser raiser) {
							Expression obj = sentence.getObject(0);
							if (obj != null && !obj.getNormalized().equalsIgnoreCase(glyphName)) {
								raiser.say("Nie znam takiego glifu jak " + obj.getOriginal() + ".");
							} else {
								raiser.say(text(player, getGlyphDescription(glyphName)) + " " + text(player, "Moc na poziomie I: ") + GlyphUpgradePresentation.describe(player, glyph.getItem(), 1) + ". " + text(player, "Do wytworzenia potrzebuję: ") + glyph.getFormattedResources() + text(player, ". Mam odtworzyć ten glif?"));
								player.setQuest("glyph_request", glyphName);
							}
						}
					}
				);

				add(ConversationStates.SERVICE_OFFERED,
					ConversationPhrases.YES_MESSAGES,
					new QuestInStateCondition("glyph_request", glyphName),
					ConversationStates.ATTENDING,
					null,
					new ChatAction() {
						@Override
						public void fire(final Player player, final Sentence sentence, final EventRaiser raiser) {
							String glyphName = player.getQuest("glyph_request", 0);
							Glyph selectedGlyph = glyphManager.getGlyph(glyphName);
							if (selectedGlyph == null) {
								raiser.say("Nie mogę znaleźć wybranego glifu: " + glyphName + ".");
								return;
							}

							raiser.say("Umowa stoi. Wróć z tymi składnikami. " + selectedGlyph.getFormattedResources() + ".");
							player.setQuest(QUEST_SLOT, "start;" + glyphName);
							player.removeQuest("glyph_request");
						}
					}
				);

				add(ConversationStates.SERVICE_OFFERED,
					ConversationPhrases.NO_MESSAGES,
					new QuestInStateCondition("glyph_request", glyphName),
					ConversationStates.ATTENDING,
					null,
					new ChatAction() {
						@Override
						public void fire(final Player player, final Sentence sentence, final EventRaiser raiser) {
							raiser.say("W porządku. Możesz wybrać inny wzór.");
							player.removeQuest("glyph_request");
						}
					}
				);

				final ChatCondition resourceConditions = new ChatCondition() {
				    @Override
				    public boolean fire(Player player, Sentence sentence, Entity npc) {
				        String glyphName = player.getQuest(QUEST_SLOT, 1);
				        Glyph selectedGlyph = glyphManager.getGlyph(glyphName);

				        if (selectedGlyph != null) {
				            List<ChatCondition> conditions = selectedGlyph.getResourceConditions();
				            return new AndCondition(conditions.toArray(new ChatCondition[0])).fire(player, sentence, npc);
				        }
				        return false;
				    }
				};

				add(ConversationStates.ATTENDING,
					glyphName,
					new AndCondition(new QuestInStateCondition(QUEST_SLOT, 1, glyphName), resourceConditions),
					ConversationStates.ATTENDING,
					null,
					new ChatAction() {
						@Override
						public void fire(final Player player, final Sentence sentence, final EventRaiser raiser) {
							String glyphName = player.getQuest(QUEST_SLOT, 1);
							Glyph selectedGlyph = glyphManager.getGlyph(glyphName);
							if (selectedGlyph == null) {
								raiser.say("Nie mogę znaleźć wybranego glifu: " + glyphName + ".");
								return;
							}

							if (!selectedGlyph.consumeResources(player)) {
								raiser.say("Wróć z czystymi fragmentami glifu i pozostałymi składnikami.");
								return;
							}
							raiser.say("Gotowe. To twój " + glyphName + ".");

							player.setQuest(QUEST_SLOT, "done");
							player.notifyWorldAboutChanges();
							player.equipOrPutOnGround(selectedGlyph.getItem());
							player.incProducedForItem(glyphName, selectedGlyph.getItem().getQuantity());
						}
					}
				);

				add(ConversationStates.ATTENDING,
					glyphName,
					new AndCondition(new QuestInStateCondition(QUEST_SLOT, 1, glyphName), new NotCondition(resourceConditions)),
					ConversationStates.ATTENDING,
					"Do odtworzenia wzoru #'" + glyphName + "' wciąż brakuje ci składników. Wróć, gdy zbierzesz wszystko z listy. "
							+ glyph.getFormattedResources() + ".",
					null
				);
			}

            private String getGlyphDescription(String glyphName) {
                return glyphManager.getGlyph(glyphName).getItem().getDescription();
            }

            private String text(Player player, String value) {
                return Translation.getText(player.getLanguage(), value);
            }


			@Override
			protected void onGoodbye(RPEntity player) {
				setDirection(Direction.DOWN);
			}
		};

		npc.setDescription("Oto Zoryk Runiczny. Odtwarza glify z fragmentów dawnych matryc.");
		npc.setEntityClass("oldwizardnpc");
		npc.setGender("M");
		npc.setPosition(60, 18);
		zone.add(npc);
        GlyphWorkbench table = new GlyphWorkbench();
        table.setPosition(60, 19);
        zone.add(table);
	}
}

class Glyph { 
	private String name;
	private TreeMap<String, Integer> resources;

	public Glyph(String name) {
		this.name = name;
		this.resources = new TreeMap<>();
	}

	public String getName() {
		return name;
	}

	public Item getItem() {
		return SingletonRepository.getEntityManager().getItem(getName());
	}

	public void addResource(String resourceName, int amount) {
		resources.put(resourceName,  resources.getOrDefault(resourceName, 0) + amount);
	}

	public Map<String, Integer> getResources() {
		return resources;
	}

	/**
	 * Generate a list of conditions for the required resources.
	 * Each condition checks if the player has a specific resource in the required quantity.
	 */
	public List<ChatCondition> getResourceConditions() {
		List<ChatCondition> conditions = new ArrayList<>();
		resources.forEach((resourceName, amount) -> {
			conditions.add(new ChatCondition() {
				@Override
				public boolean fire(Player player, Sentence sentence, Entity npc) {
					return hasResource(player, resourceName, amount);
				}
			});
		});
		return conditions;
	}

    private boolean hasResource(final Player player, final String name, final int amount) {
        return GlyphUpgradeService.getInstance().getResourceCount(player, name) >= amount;
    }

    public boolean consumeResources(final Player player) {
        return GlyphUpgradeService.getInstance().consumeResources(player, resources);
    }

	public String getFormattedResources() {
		StringBuilder resourcesList = new StringBuilder();
		resources.forEach((resource, amount) -> {
			resourcesList.append("#'" + resource + "' (" + amount + " szt.), ");
		});

		// Remove the last comma and space if the list is not empty
		if (resourcesList.length() > 0) {
			resourcesList.setLength(resourcesList.length() - 2);
		}

		return resourcesList.toString();
	}
}

class GlyphManager {
	private TreeMap<String, Glyph> glyphs;

	public GlyphManager() {
		glyphs = new TreeMap<>();
	}

	public Glyph createGlyph(String glyphName) {
		Glyph glyph = new Glyph(glyphName);
		glyphs.put(glyphName, glyph);
		return glyph;
	}

	public Glyph getGlyph(String glyphName) {
		return glyphs.get(glyphName);
	}

	public List<Glyph> getAllGlyphs() {
		return new ArrayList<>(glyphs.values());
	}
}
