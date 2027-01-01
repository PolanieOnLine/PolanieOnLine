/***************************************************************************
 *                    (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU Affero General Public License as        *
 *   published by the Free Software Foundation; either version 3 of the    *
 *   License, or (at your option) any later version.                       *
 *                                                                         *
 ***************************************************************************/

import { marauroa, RPEvent } from "marauroa";
import { AffixRerollDialog } from "../ui/dialog/AffixRerollDialog";

/** Private workbench replies belong only to the currently controlled player. */
export class AffixRerollEvent extends RPEvent {
	public execute(entity: any): void {
		if (entity === marauroa.me && entity) AffixRerollDialog.show(this as any);
	}
}
