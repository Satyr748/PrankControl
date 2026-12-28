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

/** Outbound WebSocket connection to the independent relay (not the Minecraft server). */
public final class RelayClient {
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    private static volatile WebSocket socket;

    private RelayClient() { }

    public static synchronized void connect(String endpoint) {
        if (endpoint == null || endpoint.isBlank()) return;
        if (socket != null && !socket.isOutputClosed()) return;

        try {
            URI uri = URI.create(endpoint);
            HTTP.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .buildAsync(uri, new WebSocket.Listener() {
                    private final StringBuilder fragments = new StringBuilder();

                    @Override
                    public void onOpen(WebSocket webSocket) {
                        if (!PrankControlClient.getConfig().enabled) {
                            webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "Player has not enabled PrankControl");
                            return;
                        }
                        socket = webSocket;
                        String playerName = "Minecraft-Spieler";
                        try {
                            Session session = MinecraftClient.getInstance().getSession();
                            playerName = session.getUsername();
                        } catch (Exception ignored) { }

                        JsonObject hello = new JsonObject();
                        hello.addProperty("type", "hello");
                        hello.addProperty("name", playerName);
                        webSocket.sendText(hello.toString(), true);
                        webSocket.request(1);
                    }

                    @Override
                    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                        fragments.append(data);
                        if (last) {
                            handleMessage(fragments.toString());
                            fragments.setLength(0);
                        }
                        webSocket.request(1);
                        return CompletableFuture.completedFuture(null);
                    }

                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        if (socket == webSocket) socket = null;
                        return CompletableFuture.completedFuture(null);
                    }

                    @Override
                    public void onError(WebSocket webSocket, Throwable error) {
                        if (socket == webSocket) socket = null;
                        System.err.println("[PrankControl] Relay-Verbindung: " + error.getMessage());
                    }
                })
                .exceptionally(error -> {
                    System.err.println("[PrankControl] Verbindung zum Relay fehlgeschlagen: " + error.getMessage());
                    return null;
                });
        } catch (IllegalArgumentException exception) {
            System.err.println("[PrankControl] Ungültige Relay-Adresse: " + exception.getMessage());
        }
    }

    private static void handleMessage(String raw) {
        try {
            JsonObject message = JsonParser.parseString(raw).getAsJsonObject();
            if (!message.has("type") || !"action".equals(message.get("type").getAsString())) return;
            if (!message.has("action")) return;
            String action = message.get("action").getAsString();
            if ("black_screen".equals(action)) {
                PrankControlClient.openBlackScreen();
            } else if ("clear_screen".equals(action)) {
                PrankControlClient.closeBlackScreen();
            }
        } catch (Exception exception) {
            System.err.println("[PrankControl] Ungültige Relay-Nachricht ignoriert.");
        }
    }

    public static synchronized void disconnect() {
        WebSocket current = socket;
        socket = null;
        if (current != null && !current.isOutputClosed()) {
            current.sendClose(WebSocket.NORMAL_CLOSURE, "Player disabled PrankControl");
        }
    }
}
