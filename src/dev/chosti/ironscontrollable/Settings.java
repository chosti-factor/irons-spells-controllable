package dev.chosti.ironscontrollable;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Reads config/ironscontrollable.ini once at startup, creating it with defaults if missing. */
final class Settings {
    private Settings() {}

    static final String FILE_NAME = "ironscontrollable.ini";

    /** 0 = warnings only, 1 = light, 2 = full. */
    static int debugLevel = 0;

    private static final String DEFAULT_FILE = String.join(System.lineSeparator(),
            "; Iron's & Controllable Compatibility Layer settings",
            "; Changes take effect the next time Minecraft starts.",
            "",
            "[Debug]",
            "; 0 = off: only warnings when something breaks (these are always logged)",
            "; 1 = light: startup summary and binding-conflict notes",
            "; 2 = full: every spell wheel press, open, close and right-stick aim",
            "level=0",
            "");

    static void load() {
        Path file;
        try {
            file = FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
        } catch (Throwable t) {
            ClientCompat.LOG.warn("Could not find the config folder; using default settings", t);
            return;
        }
        try {
            if (!Files.exists(file)) {
                Files.writeString(file, DEFAULT_FILE, StandardCharsets.UTF_8);
                return;
            }
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            String section = "";
            for (String raw : lines) {
                String line = raw.strip();
                if (line.isEmpty() || line.startsWith(";") || line.startsWith("#")) continue;
                if (line.startsWith("[") && line.endsWith("]")) {
                    section = line.substring(1, line.length() - 1).strip().toLowerCase();
                    continue;
                }
                int eq = line.indexOf('=');
                if (eq < 0) continue;
                String key = line.substring(0, eq).strip().toLowerCase();
                String value = line.substring(eq + 1).strip();
                if (section.equals("debug") && key.equals("level")) {
                    try {
                        debugLevel = Math.max(0, Math.min(2, Integer.parseInt(value)));
                    } catch (NumberFormatException e) {
                        ClientCompat.LOG.warn("{}: [Debug] level must be 0, 1 or 2 (found '{}'); using 0", FILE_NAME, value);
                    }
                }
            }
        } catch (IOException e) {
            ClientCompat.LOG.warn("Could not read or create config/{}; using default settings", FILE_NAME, e);
        }
    }

    static boolean light() { return debugLevel >= 1; }
    static boolean full()  { return debugLevel >= 2; }
}
