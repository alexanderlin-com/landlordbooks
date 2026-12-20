package com.alexanderlin.landlordbooks.config;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

/** Resolves the per-user app-data folder for each OS, without hardcoded separators. */
public final class AppDataPaths {

    private AppDataPaths() {
    }

    public static Path defaultDataDir() {
        return defaultDataDir(System.getProperty("os.name"), System.getenv(), Path.of(System.getProperty("user.home")));
    }

    static Path defaultDataDir(String osName, Map<String, String> env, Path userHome) {
        String os = osName.toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            return baseDir(env.get("LOCALAPPDATA"), userHome.resolve("AppData").resolve("Local")).resolve("LandlordBooks");
        }
        if (os.contains("mac")) {
            return userHome.resolve("Library").resolve("Application Support").resolve("LandlordBooks");
        }
        return baseDir(env.get("XDG_DATA_HOME"), userHome.resolve(".local").resolve("share")).resolve("landlordbooks");
    }

    private static Path baseDir(String fromEnv, Path fallback) {
        return fromEnv == null || fromEnv.isBlank() ? fallback : Path.of(fromEnv);
    }
}
