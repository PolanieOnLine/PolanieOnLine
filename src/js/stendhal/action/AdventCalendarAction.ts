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

import { SlashAction } from "./SlashAction";
import { AdventCalendarDialog } from "../ui/dialog/AdventCalendarDialog";

export class AdventCalendarAction extends SlashAction {
    readonly minParams = 0;
    readonly maxParams = 0;
    override readonly desc = "Otwiera kalendarz adwentowy.";

    execute(_type: string, _params: string[], _remainder: string): boolean {
        AdventCalendarDialog.open();
        return true;
    }
}
