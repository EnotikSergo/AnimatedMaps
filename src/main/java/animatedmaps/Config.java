package animatedmaps;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** config/animated-maps.properties */
public final class Config {
	/** Ticks each frame stays on screen unless the map has its own speed (20 ticks = 1 second). */
	public static int ticksPerFrame = 4;
	/** Most frames one animated map may hold. */
	public static int maxFrames = 64;
	/** Players closer than this (in blocks) get every frame's picture sent in advance. */
	public static int sendDistance = 128;
	/** Text language: en, ru, or auto (each player's client language). */
	public static String language = "en";

	private Config() {
	}

	public static void load(Path file) {
		Properties p = new Properties();
		if (Files.exists(file)) {
			try (Reader r = Files.newBufferedReader(file)) {
				p.load(r);
			} catch (IOException e) {
				AnimatedMaps.LOGGER.warn("Could not read {}, using defaults", file, e);
			}
		}
		ticksPerFrame = clamp(intOr(p, "ticks-per-frame", ticksPerFrame), 1, 1200);
		maxFrames = clamp(intOr(p, "max-frames", maxFrames), 2, 1024);
		sendDistance = clamp(intOr(p, "send-distance", sendDistance), 16, 1024);
		language = p.getProperty("language", language).trim().toLowerCase(java.util.Locale.ROOT);
		if (!language.equals("en") && !language.equals("ru") && !language.equals("auto")) {
			AnimatedMaps.LOGGER.warn("Unknown language '{}' in {}, using en", language, file);
			language = "en";
		}

		try {
			Files.createDirectories(file.getParent());
			try (Writer w = Files.newBufferedWriter(file)) {
				w.write("# Animated Maps\n");
				w.write("# Default speed: ticks per frame (20 ticks = 1 second). 4 = 5 frames per second.\n");
				w.write("# Each map can override it with /animatedmap speed <ticks>.\n");
				w.write("ticks-per-frame=" + ticksPerFrame + "\n");
				w.write("# Most frames in one animated map.\n");
				w.write("max-frames=" + maxFrames + "\n");
				w.write("# Players within this many blocks of an animated frame receive all its pictures in advance.\n");
				w.write("send-distance=" + sendDistance + "\n");
				w.write("# Language of item names, tooltips and command messages: en, ru, or auto\n");
				w.write("# (auto = each player's own client language: Russian for ru_*, English otherwise).\n");
				w.write("language=" + language + "\n");
			}
		} catch (IOException e) {
			AnimatedMaps.LOGGER.warn("Could not write {}", file, e);
		}
	}

	private static int intOr(Properties p, String key, int def) {
		try {
			return Integer.parseInt(p.getProperty(key, String.valueOf(def)).trim());
		} catch (NumberFormatException e) {
			return def;
		}
	}

	private static int clamp(int v, int min, int max) {
		return Math.max(min, Math.min(max, v));
	}
}
