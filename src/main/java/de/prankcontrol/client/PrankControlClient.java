package de.prankcontrol.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import net.minecraft.util.Identifier;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

public final class PrankControlClient implements ClientModInitializer {
    private static PrankConfig config;
    private static KeyBinding settingsKey;

    @Override
    public void onInitializeClient() {
        config = PrankConfig.load();

        settingsKey = KeyBindingHelper.registerKeyBinding(createSettingsKey());

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            if (!config.asked) {
                // Beim ersten Start ist eine ausdrückliche Zustimmung erforderlich.
                client.setScreen(new PrankConsentScreen(null));
            } else if (config.enabled) {
                RelayClient.connect(config.relayUrl);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (settingsKey.wasPressed()) {
                client.setScreen(new PrankConsentScreen(client.currentScreen));
            }
        });
    }

    /**
     * Minecraft 1.21.9+ changed KeyBinding categories from strings to Category objects.
     * Reflection keeps one source file compatible with both APIs through 1.21.11.
     */
    private static KeyBinding createSettingsKey() {
        try {
            Constructor<KeyBinding> legacy = KeyBinding.class.getConstructor(
                String.class, InputUtil.Type.class, int.class, String.class
            );
            return legacy.newInstance(
                "key.prankcontrol.open_settings",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_P,
                "category.prankcontrol"
            );
        } catch (NoSuchMethodException ignored) {
            try {
                Class<?> categoryClass = Class.forName("net.minecraft.client.option.KeyBinding$Category");
                Method categoryFactory = categoryClass.getMethod("create", Identifier.class);
                Object category = categoryFactory.invoke(null, Identifier.of("prankcontrol", "settings"));
                Constructor<KeyBinding> modern = KeyBinding.class.getConstructor(
                    String.class, InputUtil.Type.class, int.class, categoryClass
                );
                return modern.newInstance(
                    "key.prankcontrol.open_settings",
                    InputUtil.Type.KEYSYM,
                    GLFW.GLFW_KEY_P,
                    category
                );
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("PrankControl konnte die Einstellungenstaste nicht registrieren.", exception);
            }
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("PrankControl konnte die Einstellungenstaste nicht registrieren.", exception);
        }
    }

    public static PrankConfig getConfig() {
        return config;
    }

    public static void enable(String relayUrl) {
        config.relayUrl = relayUrl.trim();
        config.asked = true;
        config.enabled = true;
        config.save();
        RelayClient.disconnect();
        RelayClient.connect(config.relayUrl);
    }

    public static void disable() {
        config.asked = true;
        config.enabled = false;
        config.save();
        RelayClient.disconnect();
    }

    public static void markDeclined() {
        config.asked = true;
        config.enabled = false;
        config.save();
        RelayClient.disconnect();
    }

    public static void openBlackScreen() {
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> client.setScreen(new PrankBlackScreen()));
    }

    public static void closeBlackScreen() {
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> {
            if (client.currentScreen instanceof PrankBlackScreen) {
                client.setScreen(null);
            }
        });
    }
}
