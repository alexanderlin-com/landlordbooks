package com.alexanderlin.landlordbooks.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AppDataPathsTest {

    private final Path home = Path.of("home", "pat");

    @Test
    void windowsUsesLocalAppData() {
        Path local = Path.of("appdata-local");
        assertThat(AppDataPaths.defaultDataDir("Windows 11", Map.of("LOCALAPPDATA", local.toString()), home))
                .isEqualTo(local.resolve("LandlordBooks"));
    }

    @Test
    void windowsFallsBackWithoutLocalAppData() {
        assertThat(AppDataPaths.defaultDataDir("Windows 11", Map.of(), home))
                .isEqualTo(home.resolve("AppData").resolve("Local").resolve("LandlordBooks"));
    }

    @Test
    void macUsesApplicationSupport() {
        assertThat(AppDataPaths.defaultDataDir("Mac OS X", Map.of(), home))
                .isEqualTo(home.resolve("Library").resolve("Application Support").resolve("LandlordBooks"));
    }

    @Test
    void linuxUsesXdgDataHome() {
        Path xdg = Path.of("xdg-data");
        assertThat(AppDataPaths.defaultDataDir("Linux", Map.of("XDG_DATA_HOME", xdg.toString()), home))
                .isEqualTo(xdg.resolve("landlordbooks"));
        assertThat(AppDataPaths.defaultDataDir("Linux", Map.of(), home))
                .isEqualTo(home.resolve(".local").resolve("share").resolve("landlordbooks"));
    }
}
