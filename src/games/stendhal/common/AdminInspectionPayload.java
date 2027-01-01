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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

import marauroa.common.game.Attributes;

/** Keeps large administrator snapshots below the existing network message limits. */
public final class AdminInspectionPayload {
	public static final String COMPRESSED_ATTRIBUTE = "payload_compressed";
	public static final int MAX_WIRE_BYTES = 64 * 1024;
	public static final int MAX_UNCOMPRESSED_BYTES = 4 * 1024 * 1024;
	private static final String LEGACY_NOTICE = "{\"title\":\"Podgląd dużego obiektu\",\"sections\":[{"
			+ "\"id\":\"update\",\"title\":\"Aktualizacja klienta\",\"columns\":[\"Informacja\"],"
			+ "\"rows\":[[\"Zaktualizuj klienta gry, aby wyświetlić pełne dane tego obiektu.\"]],\"details\":[]}]}";

	private AdminInspectionPayload() {
	}

	public static void write(Attributes event, String payload) {
		if (payload.length() > MAX_UNCOMPRESSED_BYTES) {
			throw new TooLargeException();
		}
		byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
		if (bytes.length > MAX_UNCOMPRESSED_BYTES) {
			throw new TooLargeException();
		}
		if (bytes.length <= MAX_WIRE_BYTES) {
			event.put("payload", payload);
			return;
		}
		ByteArrayOutputStream compressed = new ByteArrayOutputStream();
		Deflater compressor = new Deflater(Deflater.DEFAULT_COMPRESSION, true);
		try (DeflaterOutputStream output = new DeflaterOutputStream(compressed, compressor)) {
			output.write(bytes);
		} catch (IOException failure) {
			throw new IllegalStateException("Cannot compress administrator snapshot", failure);
		} finally {
			compressor.end();
		}
		String encoded = Base64.getEncoder().encodeToString(compressed.toByteArray());
		if (encoded.length() > MAX_WIRE_BYTES) {
			throw new TooLargeException();
		}
		// Old clients can still open the window and explain why an update is needed.
		event.put("payload", LEGACY_NOTICE);
		event.put(COMPRESSED_ATTRIBUTE, encoded);
	}

	public static String read(Attributes event) throws IOException {
		if (!event.has(COMPRESSED_ATTRIBUTE)) {
			return event.get("payload");
		}
		String encoded = event.get(COMPRESSED_ATTRIBUTE);
		if (encoded.length() > MAX_WIRE_BYTES) {
			throw new IOException("Administrator snapshot exceeds the wire limit");
		}
		final byte[] compressed;
		try {
			compressed = Base64.getDecoder().decode(encoded);
		} catch (IllegalArgumentException invalid) {
			throw new IOException("Invalid administrator snapshot encoding", invalid);
		}
		Inflater decompressor = new Inflater(true);
		try (InflaterInputStream input = new InflaterInputStream(new ByteArrayInputStream(compressed), decompressor);
				ByteArrayOutputStream output = new ByteArrayOutputStream()) {
			byte[] buffer = new byte[8192];
			int count;
			while ((count = input.read(buffer)) != -1) {
				if (output.size() + count > MAX_UNCOMPRESSED_BYTES) {
					throw new IOException("Administrator snapshot exceeds the decoded limit");
				}
				output.write(buffer, 0, count);
			}
			return new String(output.toByteArray(), StandardCharsets.UTF_8);
		} finally {
			decompressor.end();
		}
	}

	public static final class TooLargeException extends IllegalArgumentException {
		private static final long serialVersionUID = 1L;
	}
}
