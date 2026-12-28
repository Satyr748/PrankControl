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

    private static final AtomicLong connectionGeneration =
        new AtomicLong(0);

    private RelayClient() {
    }

    public static boolean isConnectedOrConnecting() {

        WebSocket current = socket;

        return connecting.get()
            || (current != null && !current.isOutputClosed());
    }

    public static synchronized void connect(String endpoint) {

        if (!PrankControlClient.getConfig().enabled
            || endpoint == null
            || endpoint.isBlank()) {
            return;
        }

        WebSocket current = socket;

        if (current != null && !current.isOutputClosed()) {
            return;
        }

        if (!connecting.compareAndSet(false, true)) {
            return;
        }

        final long generation = connectionGeneration.get();

        try {

            URI uri = URI.create(endpoint);

            HTTP.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .buildAsync(uri, new WebSocket.Listener() {

                    private final StringBuilder fragments =
                        new StringBuilder();

                    @Override
                    public void onOpen(WebSocket webSocket) {

                        if (generation != connectionGeneration.get()
                            || !PrankControlClient.getConfig().enabled) {

                            webSocket.sendClose(
                                WebSocket.NORMAL_CLOSURE,
                                "PrankControl is not enabled"
                            );

                            connecting.set(false);
                            return;
                        }

                        socket = webSocket;
                        connecting.set(false);

                        String playerName = "Minecraft-Spieler";

                        try {
                            Session session =
                                MinecraftClient.getInstance().getSession();

                            playerName = session.getUsername();

                        } catch (Exception ignored) {
                            // Generic name if session information is unavailable.
                        }

                        JsonObject hello = new JsonObject();

                        hello.addProperty("type", "hello");
                        hello.addProperty("name", playerName);

                        webSocket.sendText(hello.toString(), true);
                        webSocket.request(1);
                    }

                    @Override
                    public CompletionStage<?> onText(
                        WebSocket webSocket,
                        CharSequence data,
                        boolean last
                    ) {

                        fragments.append(data);

                        if (last) {
                            handleMessage(fragments.toString());
                            fragments.setLength(0);
                        }

                        webSocket.request(1);

                        return CompletableFuture.completedFuture(null);
                    }

                    @Override
                    public CompletionStage<?> onClose(
                        WebSocket webSocket,
                        int statusCode,
                        String reason
                    ) {

                        if (socket == webSocket) {
                            socket = null;
                        }

                        if (generation == connectionGeneration.get()) {
                            connecting.set(false);
                        }

                        return CompletableFuture.completedFuture(null);
                    }

                    @Override
                    public void onError(
                        WebSocket webSocket,
                        Throwable error
                    ) {

                        if (socket == webSocket) {
                            socket = null;
                        }

                        if (generation == connectionGeneration.get()) {
                            connecting.set(false);
                        }

                        System.err.println(
                            "[PrankControl] Relay nicht erreichbar; Minecraft läuft normal weiter: "
                            + error.getMessage()
                        );
                    }
                })
                .whenComplete((webSocket, error) -> {

                    if (error != null
                        && generation == connectionGeneration.get()) {

                        connecting.set(false);

                        System.err.println(
                            "[PrankControl] Relay nicht erreichbar; Minecraft läuft normal weiter: "
                            + error.getMessage()
                        );
                    }
                });

        } catch (Exception exception) {

            connecting.set(false);

            System.err.println(
                "[PrankControl] Relay-Verbindung übersprungen; Minecraft läuft normal weiter: "
                + exception.getMessage()
            );
        }
    }

    private static void handleMessage(String raw) {

        try {

            if (!PrankControlClient.getConfig().enabled) {
                return;
            }

            JsonObject message =
                JsonParser.parseString(raw).getAsJsonObject();

            if (!message.has("type")
                || !"action".equals(message.get("type").getAsString())) {
                return;
            }

            if (!message.has("action")) {
                return;
            }

            String action = message.get("action").getAsString();

            if ("black_screen".equals(action)) {

                PrankControlClient.openBlackScreen();

            } else if ("clear_screen".equals(action)) {

                PrankControlClient.closeBlackScreen();
            }

        } catch (Exception exception) {

            System.err.println(
                "[PrankControl] Ungültige Relay-Nachricht ignoriert."
            );
        }
    }

    public static synchronized void disconnect() {

        connectionGeneration.incrementAndGet();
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
