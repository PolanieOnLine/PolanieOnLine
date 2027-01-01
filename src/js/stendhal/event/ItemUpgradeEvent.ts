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

import { RPEvent } from "marauroa";
import { ItemUpgradeDialog } from "../ui/dialog/ItemUpgradeDialog";

/** Opens or refreshes the web Item Upgrades 2.0 dialog. */
export class ItemUpgradeEvent extends RPEvent {
	public execute(_entity: any): void {
		ItemUpgradeDialog.show(this as any);
	}
}
