
package de.prankcontrol.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class RelayClient {

    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(8))
        .build();

    private static volatile WebSocket socket;

    private static final AtomicBoolean connecting =
        new AtomicBoolean(false);

    private static final AtomicLong generation =
        new AtomicLong(0);

    private RelayClient() {}

    public static boolean isConnectedOrConnecting() {
        WebSocket current = socket;

        return connecting.get()
            || (current != null && !current.isOutputClosed());
    }

    public static synchronized void connect(String endpoint) {
        if (!PrankControlClient.isEnabled()
            || endpoint == null
            || endpoint.isBlank()) return;

        if (isConnectedOrConnecting()) return;

        if (!connecting.compareAndSet(false, true)) return;

        long currentGeneration = generation.get();

        try {
            HTTP.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .buildAsync(URI.create(endpoint), new WebSocket.Listener() {

                    private final StringBuilder fragments =
                        new StringBuilder();

                    @Override
                    public void onOpen(WebSocket ws) {
                        if (currentGeneration != generation.get()
                            || !PrankControlClient.isEnabled()) {

                            ws.sendClose(
                                WebSocket.NORMAL_CLOSURE,
                                "Disabled"
                            );

                            connecting.set(false);
                            return;
                        }

                        socket = ws;
                        connecting.set(false);

                        String name = "Minecraft-Spieler";

                        try {
                            Session session =
                                MinecraftClient.getInstance().getSession();

                            name = session.getUsername();
                        } catch (Exception ignored) {}

                        JsonObject hello = new JsonObject();
                        hello.addProperty("type", "hello");
                        hello.addProperty("name", name);

                        ws.sendText(hello.toString(), true);
                        ws.request(1);

                        System.out.println(
                            "[PrankControl] Relay verbunden."
                        );
                    }

                    @Override
                    public CompletionStage<?> onText(
                        WebSocket ws,
                        CharSequence data,
                        boolean last
                    ) {
                        fragments.append(data);

                        if (last) {
                            handleMessage(fragments.toString());
                            fragments.setLength(0);
                        }

                        ws.request(1);

                        return CompletableFuture.completedFuture(null);
                    }

                    @Override
                    public CompletionStage<?> onClose(
                        WebSocket ws,
                        int status,
                        String reason
                    ) {
                        if (socket == ws) socket = null;

                        if (currentGeneration == generation.get()) {
                            connecting.set(false);
                        }

                        return CompletableFuture.completedFuture(null);
                    }

                    @Override
                    public void onError(
                        WebSocket ws,
                        Throwable error
                    ) {
                        if (socket == ws) socket = null;

                        if (currentGeneration == generation.get()) {
                            connecting.set(false);
                        }

                        System.err.println(
                            "[PrankControl] Relay-Fehler: "
                            + error.getMessage()
                        );
                    }
                })
                .whenComplete((ws, error) -> {
                    if (error != null
                        && currentGeneration == generation.get()) {

                        connecting.set(false);

                        System.err.println(
                            "[PrankControl] Verbindung fehlgeschlagen: "
                            + error.getMessage()
                        );
                    }
                });

        } catch (Exception error) {
            connecting.set(false);

            System.err.println(
                "[PrankControl] Relay-Verbindung fehlgeschlagen: "
                + error.getMessage()
            );
        }
    }

    private static void handleMessage(String raw) {
        try {
            if (!PrankControlClient.isEnabled()) return;

            JsonObject message =
                JsonParser.parseString(raw).getAsJsonObject();

            if (!message.has("type")
                || !"action".equals(message.get("type").getAsString())) {
                return;
            }

            if (!message.has("action")) return;

            String action = message.get("action").getAsString();

            switch (action) {
                case "black_screen" ->
                    PrankControlClient.openBlackScreen();

                case "freeze_frame" ->
                    PrankControlClient.openFreezeFrame();

                case "clear_screen" ->
                    PrankControlClient.closeActiveEffect();

                default ->
                    System.out.println(
                        "[PrankControl] Unbekannte Aktion."
                    );
            }

        } catch (Exception error) {
            System.err.println(
                "[PrankControl] Nachricht konnte nicht verarbeitet werden."
            );
        }
    }

    public static synchronized void disconnect() {
        generation.incrementAndGet();
        connecting.set(false);

        WebSocket current = socket;
        socket = null;

        if (current != null && !current.isOutputClosed()) {
            current.sendClose(
                WebSocket.NORMAL_CLOSURE,
                "Player disabled PrankControl"
            );
        }
    }
}
