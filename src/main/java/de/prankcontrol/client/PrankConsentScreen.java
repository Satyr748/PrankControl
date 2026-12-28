package de.prankcontrol.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public final class PrankConsentScreen extends Screen {

    private final Screen parent;
    private final boolean firstPrompt;

    private TextFieldWidget relayField;
    private String errorMessage = "";

    public PrankConsentScreen(Screen parent) {
        super(Text.literal("PrankControl – Einstellungen"));

        this.parent = parent;
        this.firstPrompt = !PrankControlClient.getConfig().asked;
    }

    @Override
    protected void init() {
        int center = this.width / 2;

        relayField = new TextFieldWidget(
            this.textRenderer,
            center - 145,
            this.height / 2 - 12,
            290,
            20,
            Text.literal("Relay-Adresse")
        );

        relayField.setMaxLength(240);
        relayField.setText(PrankControlClient.getConfig().relayUrl);

        this.addDrawableChild(relayField);

        this.addDrawableChild(
            ButtonWidget.builder(
                Text.literal("Zustimmen und verbinden"),
                button -> {

                    String endpoint = relayField.getText().trim();

                    if (!(endpoint.startsWith("ws://")
                        || endpoint.startsWith("wss://"))
                        || !endpoint.endsWith("/client")) {

                        errorMessage =
                            "Adresse muss mit ws:// oder wss:// beginnen und auf /client enden.";

                        return;
                    }

                    PrankControlClient.enable(endpoint);
                    this.client.setScreen(parent);
                }
            ).dimensions(
                center - 145,
                this.height / 2 + 20,
                140,
                20
            ).build()
        );

        if (firstPrompt) {

            this.addDrawableChild(
                ButtonWidget.builder(
                    Text.literal("Ablehnen"),
                    button -> {
                        PrankControlClient.markDeclined();
                        this.client.setScreen(parent);
                    }
                ).dimensions(
                    center + 5,
                    this.height / 2 + 20,
                    140,
                    20
                ).build()
            );

        } else {

            this.addDrawableChild(
                ButtonWidget.builder(
                    Text.literal("Deaktivieren"),
                    button -> {

                        PrankControlClient.disable();

                        if (parent instanceof PrankBlackScreen) {
                            this.client.setScreen(null);
                        } else {
                            this.client.setScreen(parent);
                        }
                    }
                ).dimensions(
                    center + 5,
                    this.height / 2 + 20,
                    140,
                    20
                ).build()
            );

            this.addDrawableChild(
                ButtonWidget.builder(
                    Text.literal("Schließen"),
                    button -> this.client.setScreen(parent)
                ).dimensions(
                    center - 70,
                    this.height / 2 + 48,
                    140,
                    20
                ).build()
            );
        }
    }

    @Override
    public void render(
        DrawContext context,
        int mouseX,
        int mouseY,
        float delta
    ) {

        this.renderBackground(context, mouseX, mouseY, delta);

        context.drawCenteredTextWithShadow(
            this.textRenderer,
            Text.literal("PrankControl – optionale Fern-Prank-Verbindung"),
            this.width / 2,
            42,
            0xFFFFFFFF
        );

        context.drawCenteredTextWithShadow(
            this.textRenderer,
            Text.literal("Nur aktivieren, wenn du diese Effekte ausdrücklich erlaubst."),
            this.width / 2,
            65,
            0xFFDDDDDD
        );

        context.drawCenteredTextWithShadow(
            this.textRenderer,
            Text.literal("Ein Admin kann einen schwarzen Bildschirm einblenden."),
            this.width / 2,
            82,
            0xFFDDDDDD
        );

        context.drawCenteredTextWithShadow(
            this.textRenderer,
            Text.literal("ESC schließt den Effekt jederzeit; Taste P öffnet diese Einstellungen."),
            this.width / 2,
            99,
            0xFFDDDDDD
        );

        context.drawCenteredTextWithShadow(
            this.textRenderer,
            Text.literal("Relay-Adresse (vom Betreiber erhalten):"),
            this.width / 2,
            this.height / 2 - 30,
            0xFFFFFFFF
        );

        if (!errorMessage.isEmpty()) {
            context.drawCenteredTextWithShadow(
                this.textRenderer,
                Text.literal(errorMessage),
                this.width / 2,
                this.height / 2 + 75,
                0xFFFF5555
            );
        }

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    @Override
    public void close() {

        if (firstPrompt) {
            PrankControlClient.markDeclined();
        }

        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }
}
