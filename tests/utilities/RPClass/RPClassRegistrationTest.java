/***************************************************************************
 *                   (C) Copyright 2003-2010 - Stendhal                    *
 ***************************************************************************
 * Licensed under the GNU General Public License, version 2 or later.
 ***************************************************************************/
package utilities.RPClass;

import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import games.stendhal.server.entity.mapstuff.office.ArrestWarrant;
import marauroa.common.game.RPClass;

@RunWith(Parameterized.class)
public class RPClassRegistrationTest {
	@Parameters(name = "{0}")
	public static Object[][] registrations() {
		return new Object[][] {
			{ArrestWarrant.RPCLASS_NAME, (Runnable) ArrestWarrentTestHelper::generateRPClasses},
			{"baby_dragon", (Runnable) BabyDragonTestHelper::generateRPClasses},
			{"blood", (Runnable) BloodTestHelper::generateRPClasses},
			{"cat", (Runnable) CatTestHelper::generateRPClasses},
			{"chest", (Runnable) ChestTestHelper::generateRPClasses},
			{"corpse", (Runnable) CorpseTestHelper::generateRPClasses},
			{"creature", (Runnable) CreatureTestHelper::generateRPClasses},
			{"entity", (Runnable) EntityTestHelper::generateRPClasses},
			{"fish_source", (Runnable) FishSourceTestHelper::generateRPClasses},
			{"item", (Runnable) ItemTestHelper::generateRPClasses},
			{"plant_grower", (Runnable) PassiveEntityRespawnPointTestHelper::generateRPClasses},
			{"pet", (Runnable) PetTestHelper::generateRPClasses},
			{"portal", (Runnable) PortalTestHelper::generateRPClasses},
			{"food", (Runnable) SheepFoodTestHelper::generateRPClasses},
			{"sheep", (Runnable) SheepTestHelper::generateRPClasses}
		};
	}

	private final String name;
	private final Runnable register;

	public RPClassRegistrationTest(final String name, final Runnable register) {
		this.name = name;
		this.register = register;
	}

	@Test
	public void registersExpectedClass() {
		register.run();
		assertTrue("Missing RPClass: " + name, RPClass.hasRPClass(name));
		if ("chest".equals(name)) {
			register.run();
		}
	}
}
