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
package games.stendhal.common;

import static org.junit.Assert.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Random;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

import org.junit.Test;

import marauroa.common.game.RPObject;

public class AdminInspectionPayloadTest {
	@Test
	public void smallSnapshotsRemainCompatibleWithExistingClients() throws Exception {
		RPObject event = new RPObject();
		String payload = "{\"title\":\"Zadania\",\"sections\":[]}";
		AdminInspectionPayload.write(event, payload);
		assertFalse(event.has(AdminInspectionPayload.COMPRESSED_ATTRIBUTE));
		assertEquals(payload, event.get("payload"));
		assertEquals(payload, AdminInspectionPayload.read(event));
	}

	@Test
	public void largeUnicodeSnapshotsRoundTripWithoutTruncation() throws Exception {
		RPObject event = new RPObject();
		String payload = repeat("żółć😀", 40000);
		AdminInspectionPayload.write(event, payload);
		assertTrue(event.has(AdminInspectionPayload.COMPRESSED_ATTRIBUTE));
		assertTrue(event.get(AdminInspectionPayload.COMPRESSED_ATTRIBUTE).length() < AdminInspectionPayload.MAX_WIRE_BYTES);
		assertEquals(payload, AdminInspectionPayload.read(event));
	}

	@Test(expected = AdminInspectionPayload.TooLargeException.class)
	public void uncompressedLimitCountsUtf8BytesRatherThanCharacters() {
		AdminInspectionPayload.write(new RPObject(), repeat("ż", AdminInspectionPayload.MAX_UNCOMPRESSED_BYTES / 2 + 1));
	}

	private static String repeat(String value, int count) {
		StringBuilder repeated = new StringBuilder(value.length() * count);
		for (int i = 0; i < count; i++) {
			repeated.append(value);
		}
		return repeated.toString();
	}

	@Test(expected = AdminInspectionPayload.TooLargeException.class)
	public void poorlyCompressingSnapshotsCannotExceedTheWireBudget() {
		Random random = new Random(7);
		StringBuilder payload = new StringBuilder();
		for (int i = 0; i < 100000; i++) {
			payload.append((char) (32 + random.nextInt(95)));
		}
		AdminInspectionPayload.write(new RPObject(), payload.toString());
	}

	@Test(expected = IOException.class)
	public void invalidCompressedDataIsRejected() throws Exception {
		RPObject event = new RPObject();
		event.put(AdminInspectionPayload.COMPRESSED_ATTRIBUTE, "not valid base64");
		AdminInspectionPayload.read(event);
	}

	@Test(expected = IOException.class)
	public void oversizedDecodedDataIsRejectedWhileInflating() throws Exception {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		Deflater compressor = new Deflater(Deflater.DEFAULT_COMPRESSION, true);
		try (DeflaterOutputStream output = new DeflaterOutputStream(bytes, compressor)) {
			output.write(new byte[AdminInspectionPayload.MAX_UNCOMPRESSED_BYTES + 1]);
		} finally {
			compressor.end();
		}
		RPObject event = new RPObject();
		event.put(AdminInspectionPayload.COMPRESSED_ATTRIBUTE, Base64.getEncoder().encodeToString(bytes.toByteArray()));
		AdminInspectionPayload.read(event);
	}
}
