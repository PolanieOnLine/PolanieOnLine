/***************************************************************************
 *                    (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.client;

import java.util.concurrent.locks.LockSupport;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

/** Blocks between frames, retaining the caller's oversleep compensation. */
final class FramePacer {
	private static final LongSupplier CLOCK = System::nanoTime;
	private static final LongConsumer PARK = LockSupport::parkNanos;

	private FramePacer() {
	}

	static long await(long nanos) {
		return await(nanos, CLOCK, PARK);
	}

	static long await(long nanos, LongSupplier clock, LongConsumer park) {
		long start = clock.getAsLong();
		long remaining = nanos;
		while (remaining > 0L && !Thread.currentThread().isInterrupted()) {
			park.accept(remaining);
			// Recheck the deadline after early/spurious wakeups. No active
			// wait,
			// including at 144/240 FPS or on Java 8 without Thread.onSpinWait.
			remaining = nanos - (clock.getAsLong() - start);
		}
		return remaining;
	}
}
