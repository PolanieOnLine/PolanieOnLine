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
import { NpcShopDialog } from "../ui/dialog/NpcShopDialog";

/** Wyswietla katalog lub wynik rozmowy z handlarzem. */
export class NpcShopEvent extends RPEvent {
    public execute(_entity: any): void {
        NpcShopDialog.show(this as any);
    }
}
