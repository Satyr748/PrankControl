
package de.prankcontrol.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Constructor;

public final class PrankControlClient implements ClientModInitializer {

    private static PrankConfig config;
    private static KeyBinding settingsKey;
    private static boolean firstPromptPending;
    private static int reconnectTicks;

    @Override
    public void onInitializeClient() {
        config = PrankConfig.load();

        settingsKey = KeyBindingHelper.registerKeyBinding(
            createSettingsKey()
        );

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            firstPromptPending = !config.asked;

            if (isEnabled()) {
                RelayClient.connect(config.relayUrl);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (firstPromptPending &&
                client.currentScreen instanceof TitleScreen) {

                firstPromptPending = false;

                client.setScreen(
                    new PrankConsentScreen(client.currentScreen)
                );
            }

            while (settingsKey.wasPressed()) {
                if (!(client.currentScreen instanceof PrankBlackScreen)
                    && !(client.currentScreen instanceof PrankFreezeFrameScreen)) {

                    client.setScreen(
                        new PrankConsentScreen(client.currentScreen)
                    );
                }
            }

            if (isEnabled()) {
                reconnectTicks++;

                if (reconnectTicks >= 200) {
                    reconnectTicks = 0;

                    if (!RelayClient.isConnectedOrConnecting()) {
                        RelayClient.connect(config.relayUrl);
                    }
                }
            } else {
                reconnectTicks = 0;
            }
        });
    }

    private static KeyBinding createSettingsKey() {

        for (Constructor<?> constructor :
            KeyBinding.class.getConstructors()) {

            Class<?>[] params = constructor.getParameterTypes();

            if (params.length != 4
                || params[0] != String.class
                || params[1] != InputUtil.Type.class
                || params[2] != int.class) {
                continue;
            }

            try {
                Object category;

                if (params[3] == String.class) {
                    category = "category.prankcontrol";
                } else {
                    Constructor<?> categoryConstructor =
                        params[3].getConstructor(Identifier.class);

                    category = categoryConstructor.newInstance(
                        Identifier.of("prankcontrol", "settings")
                    );
                }

                return (KeyBinding) constructor.newInstance(
                    "key.prankcontrol.open_settings",
                    InputUtil.Type.KEYSYM,
                    GLFW.GLFW_KEY_P,
                    category
                );

            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException(
                    "PrankControl: Tasteneinstellung fehlgeschlagen.",
                    error
                );
            }
        }

        throw new IllegalStateException(
            "PrankControl: Keine kompatible Taste gefunden."
        );
    }

    public static PrankConfig getConfig() {
        return config;
    }

    public static boolean isEnabled() {
        return config != null
            && config.asked
            && config.enabled;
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
        closeActiveEffect();
    }

    public static void markDeclined() {
        config.asked = true;
        config.enabled = false;
        config.save();

        RelayClient.disconnect();
    }

    public static void openBlackScreen() {
        if (!isEnabled()) return;

        MinecraftClient client = MinecraftClient.getInstance();

        client.execute(() -> {
            if (isEnabled()) {
                client.setScreen(new PrankBlackScreen());
            }
        });
    }

    public static void openFreezeFrame() {
        if (!isEnabled()) return;

        MinecraftClient client = MinecraftClient.getInstance();

        client.execute(() -> {
            if (isEnabled()) {
                PrankFreezeFrameScreen.captureAndShow(client);
            }
        });
    }

    public static void closeActiveEffect() {
        MinecraftClient client = MinecraftClient.getInstance();

        client.execute(() -> {
            if (client.currentScreen instanceof PrankBlackScreen
                || client.currentScreen instanceof PrankFreezeFrameScreen) {

                client.setScreen(null);
            }
        });
    }
}
