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
import { AdminInspectDialog } from "../ui/dialog/AdminInspectDialog";
export class AdminInspectEvent extends RPEvent {
    public execute(_entity:any):void {AdminInspectDialog.show(this as any);}
}
