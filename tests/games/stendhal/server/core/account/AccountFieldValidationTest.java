/* $Id$ */
/***************************************************************************
 *                   (C) Copyright 2003-2010 - Stendhal                    *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.core.account;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import marauroa.common.game.Result;

public class AccountFieldValidationTest {

	@Test
	public void rejectsValuesOnlyWhenTheyExceedTheMaximumLength() {
		assertNull(new MaxLengthValidator("four", 4).validate());
		assertNull(new MaxLengthValidator("four", 5).validate());
		assertEquals(Result.FAILED_STRING_TOO_LONG, new MaxLengthValidator("four", 3).validate());
	}

	@Test
	public void rejectsEmptyOrMissingValues() {
		assertEquals(Result.FAILED_EMPTY_STRING, new NotEmptyValidator("").validate());
		assertEquals(Result.FAILED_EMPTY_STRING, new NotEmptyValidator(null).validate());
		assertNull(new NotEmptyValidator(" ").validate());
	}

	@Test
	public void rejectsNamesContainingAdmin() {
		for (String name : new String[] { "tadmin", "admint", "admin", "tAdmin" }) {
			assertEquals(name, Result.FAILED_RESERVED_NAME, new ReservedSubStringValidator(name).validate());
		}
		assertNull(new ReservedSubStringValidator("admi").validate());
	}

	@Test
	public void rejectsGmAsAFullName() {
		assertEquals(Result.FAILED_RESERVED_NAME, new ReservedSubStringValidator("gm").validate());
		assertNull(new ReservedSubStringValidator("tgm").validate());
		assertNull(new ReservedSubStringValidator("egmond").validate());
	}
}
