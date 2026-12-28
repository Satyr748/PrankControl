package de.prankcontrol.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Reversible, purely visual overlay. It does not freeze or crash Minecraft. */
public final class PrankBlackScreen extends Screen {
    public PrankBlackScreen() {
        super(Text.literal("PrankControl – Black Screen"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0xFF000000);
        context.drawCenteredTextWithShadow(
            this.textRenderer,
            Text.literal("PrankControl: Schwarzer Bildschirm – ESC zum Beenden"),
            this.width / 2,
            this.height - 24,
            0xFF888888
        );
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }
}
