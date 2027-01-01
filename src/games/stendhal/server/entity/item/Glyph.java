/***************************************************************************
 *                    (C) Copyright 2024 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.entity.item;

import games.stendhal.server.core.rule.glyph.GlyphRecoveryService;
import java.util.Map;

import games.stendhal.server.core.rp.achievement.AchievementNotifier;
import games.stendhal.server.core.rule.glyph.GlyphEffectService;
import games.stendhal.server.entity.RPEntity;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.slot.Slots;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;

public class Glyph extends Item {
	public Glyph(final String name, final String clazz, final String subclass, final Map<String, String> attributes) {
		super(name, clazz, subclass, attributes);
	}

	public Glyph(final Glyph glyph) {
		super(glyph);
	}

	/**
	 * Glyphs have fixed effects defined by their item definition and never take
	 * part in the item rarity or affix systems.
	 */
	@Override
	public void configureRarity(final Boolean enabledOverride,
			final String profile, final int baseValue) {
		super.configureRarity(Boolean.FALSE, profile, baseValue);
	}

	@Override
	public boolean onEquipped(final RPEntity entity, final String slot) {
		if (entity instanceof Player && isGlyphSlot(slot)) {
			/*
			 * Maximum HP is still stateful because base_hp is a persisted player
			 * attribute. skill_atk is intentionally not mutated here: DressedEntity
			 * resolves it dynamically from the currently equipped glyphs.
			 */
			GlyphEffectService.applyHealthOnEquipped((Player) entity, this);
			GlyphRecoveryService.reset((Player) entity);
			AchievementNotifier.get().onGlyphChange((Player) entity);
		}

		return super.onEquipped(entity, slot);
	}

	@Override
	public boolean onUnequipped() {
		final RPObject entity = getBaseContainer();
		if (entity instanceof Player && isInGlyphSlot()) {
			GlyphEffectService.applyHealthOnUnequipped((Player) entity, this);
			GlyphRecoveryService.reset((Player) entity);
		}
		return super.onUnequipped();
	}

	private boolean isGlyphSlot(final String slot) {
		return slot != null && Slots.GLYPHS.getNames().contains(slot);
	}

	private boolean isInGlyphSlot() {
		final RPSlot slot = getContainerSlot();
		return slot != null && isGlyphSlot(slot.getName());
	}
}
