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

/** Match the desktop glyph palette while leaving alpha and animation untouched. */
export function glyphColourFilter(level: number): string {
    return level === 1 ? "saturate(0.55)" : level === 3 ? "saturate(1.55)" : "none";
}
