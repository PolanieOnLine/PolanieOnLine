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
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** Optional RAR writer for Ant. Uses only Java 8 and an installed RAR executable. */
public final class CreateRarArchive {
	private CreateRarArchive() {
	}

	public static void main(String[] args) throws Exception {
		if (args.length != 4) {
			throw new IllegalArgumentException("Expected staging directory, archive, RAR executable and required flag");
		}
		Path stage = Paths.get(args[0]).toAbsolutePath().normalize();
		Path archive = Paths.get(args[1]).toAbsolutePath().normalize();
		if (!Files.isDirectory(stage) || archive.startsWith(stage)) {
			throw new IOException("RAR output must be outside the existing staging directory");
		}
		Path executable = findRar(args[2].trim());
		if (executable == null) {
			if (Boolean.parseBoolean(args[3])) {
				throw new IOException("RAR executable unavailable. Install RAR/WinRAR or set -Ddist.rar.executable=path");
			}
			Files.deleteIfExists(archive);
			System.out.println("WARNING: RAR executable unavailable; ZIP and TAR.GZ were created. Set -Ddist.rar.executable=path to enable RAR.");
			return;
		}
		Files.createDirectories(archive.getParent());
		Path temporary = Files.createTempFile(archive.getParent(), ".polanie-rar-", ".rar");
		Files.delete(temporary);
		try {
			System.out.println("Creating RAR with " + executable);
			Process process = new ProcessBuilder(executable.toString(), "a", "-cfg-", "-idq", "-y", "-r", "-ep1",
					temporary.toString(), "*").directory(stage.toFile()).inheritIO().start();
			int result = process.waitFor();
			if (result != 0 || !Files.isRegularFile(temporary) || Files.size(temporary) == 0) {
				throw new IOException("RAR process failed (exit " + result + "); archive was not published");
			}
			try {
				Files.move(temporary, archive, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException exception) {
				Files.move(temporary, archive, StandardCopyOption.REPLACE_EXISTING);
			}
			System.out.println("Created " + archive);
		} finally {
			Files.deleteIfExists(temporary);
		}
	}

	private static Path findRar(String configured) throws Exception {
		boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows");
		if (!configured.isEmpty()) {
			Path explicit = findFile(configured, windows);
			if (explicit == null) {
				throw new IOException("RAR executable not found: " + configured);
			}
			return explicit;
		}
		Path fromPath = findFile(windows ? "Rar.exe" : "rar", windows);
		if (fromPath != null || !windows) {
			return fromPath;
		}
		for (String variable : new String[] {"ProgramW6432", "ProgramFiles", "ProgramFiles(x86)"}) {
			String directory = System.getenv(variable);
			if (directory != null) {
				Path candidate = Paths.get(directory, "WinRAR", "Rar.exe");
				if (Files.isRegularFile(candidate)) {
					return candidate;
				}
			}
		}
		// Registered portable/non-standard WinRAR installations need no hard-coded drive.
		for (String hive : new String[] {"HKEY_CURRENT_USER", "HKEY_LOCAL_MACHINE"}) {
			for (String view : new String[] {"64", "32"}) {
				Path registered = registeredRar(hive, view);
				if (registered != null) {
					return registered;
				}
			}
		}
		return null;
	}

	private static Path findFile(String name, boolean windows) {
		Path candidate = Paths.get(name);
		if (Files.isRegularFile(candidate)) {
			return candidate.toAbsolutePath().normalize();
		}
		if (candidate.getParent() != null) {
			return null;
		}
		String path = System.getenv("PATH");
		if (path != null) {
			for (String directory : path.split(File.pathSeparator)) {
				if (directory.isEmpty()) {
					continue;
				}
				try {
					candidate = Paths.get(directory.replace("\"", "").trim(), name);
				} catch (InvalidPathException invalidEntry) {
					continue;
				}
				if (Files.isRegularFile(candidate)) {
					return candidate.toAbsolutePath().normalize();
				}
				if (windows && !name.toLowerCase(Locale.ROOT).endsWith(".exe") && Files.isRegularFile(Paths.get(candidate + ".exe"))) {
					return Paths.get(candidate + ".exe").toAbsolutePath().normalize();
				}
			}
		}
		return null;
	}

	private static Path registeredRar(String hive, String view) throws Exception {
		// PowerShell returns UTF-8 explicitly, including non-ASCII installation paths.
		String key = "Registry::" + hive + "\\SOFTWARE\\"
				+ ("32".equals(view) ? "WOW6432Node\\" : "")
				+ "Microsoft\\Windows\\CurrentVersion\\App Paths\\WinRAR.exe";
		String script = "$ErrorActionPreference='Stop'; [Console]::OutputEncoding=[System.Text.Encoding]::UTF8; "
				+ "(Get-ItemProperty -LiteralPath '" + key + "').'(default)'";
		Process process;
		try {
			process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", script)
					.redirectErrorStream(true).start();
		} catch (IOException unavailable) {
			return null;
		}
		if (!process.waitFor(5, TimeUnit.SECONDS)) {
			process.destroyForcibly();
			return null;
		}
		if (process.exitValue() != 0) {
			return null;
		}
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		try (InputStream input = process.getInputStream()) {
			byte[] buffer = new byte[1024];
			int count;
			while ((count = input.read(buffer)) != -1) {
				output.write(buffer, 0, count);
			}
		}
		String value = new String(output.toByteArray(), StandardCharsets.UTF_8).replace("\uFEFF", "").trim();
		if (value.isEmpty()) {
			return null;
		}
		Path candidate = Paths.get(value.replace("\"", "")).resolveSibling("Rar.exe");
		return Files.isRegularFile(candidate) ? candidate : null;
	}
}
