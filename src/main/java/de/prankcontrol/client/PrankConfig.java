package de.prankcontrol.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Local, player-controlled opt-in settings. */
public final class PrankConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("prankcontrol.json");

    public boolean asked = false;
    public boolean enabled = false;
    public String relayUrl = "ws://127.0.0.1:8787/client";

    public static PrankConfig load() {
        try {
            if (Files.exists(FILE)) {
                PrankConfig loaded = GSON.fromJson(Files.readString(FILE), PrankConfig.class);
                if (loaded != null) {
                    if (loaded.relayUrl == null || loaded.relayUrl.isBlank()) {
                        loaded.relayUrl = "ws://127.0.0.1:8787/client";
                    }
                    return loaded;
                }
            }
        } catch (Exception exception) {
            System.err.println("[PrankControl] Config konnte nicht gelesen werden: " + exception.getMessage());
        }
        return new PrankConfig();
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException exception) {
            System.err.println("[PrankControl] Config konnte nicht gespeichert werden: " + exception.getMessage());
        }
    }
}
