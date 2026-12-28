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
import java.lang.reflect.Method;

public final class PrankControlClient implements ClientModInitializer {
    private static PrankConfig config;
    private static KeyBinding settingsKey;
    private static boolean firstPromptPending;
    private static int reconnectTicks;

    @Override
    public void onInitializeClient() {
        config = PrankConfig.load();
        settingsKey = KeyBindingHelper.registerKeyBinding(createSettingsKey());

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            firstPromptPending = !config.asked;

            if (config.asked && config.enabled) {
                RelayClient.connect(config.relayUrl);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (firstPromptPending && client.currentScreen instanceof TitleScreen) {
                firstPromptPending = false;
                client.setScreen(new PrankConsentScreen(client.currentScreen));
            }

            while (settingsKey.wasPressed()) {
                client.setScreen(new PrankConsentScreen(client.currentScreen));
            }

            if (config.asked && config.enabled) {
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
        try {
            Constructor<KeyBinding> legacy = KeyBinding.class.getConstructor(
                String.class,
                InputUtil.Type.class,
                int.class,
                String.class
            );

            return legacy.newInstance(
                "key.prankcontrol.open_settings",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_P,
                "category.prankcontrol"
            );

        } catch (NoSuchMethodException ignored) {
            try {
                Class<?> categoryClass = Class.forName(
                    "net.minecraft.client.option.KeyBinding$Category"
                );

                Method categoryFactory = categoryClass.getMethod(
                    "create",
                    Identifier.class
                );

                Object category = categoryFactory.invoke(
                    null,
                    Identifier.of("prankcontrol", "settings")
                );

                Constructor<KeyBinding> modern = KeyBinding.class.getConstructor(
                    String.class,
                    InputUtil.Type.class,
                    int.class,
                    categoryClass
                );

                return modern.newInstance(
                    "key.prankcontrol.open_settings",
                    InputUtil.Type.KEYSYM,
                    GLFW.GLFW_KEY_P,
                    category
                );

            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException(exception);
            }

        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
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
        closeBlackScreen();
    }

    public static void markDeclined() {
        config.asked = true;
        config.enabled = false;
        config.save();

        RelayClient.disconnect();
    }

    public static void openBlackScreen() {
        if (config == null || !config.enabled) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();

        client.execute(() -> {
            if (config.enabled) {
                client.setScreen(new PrankBlackScreen());
            }
        });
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
