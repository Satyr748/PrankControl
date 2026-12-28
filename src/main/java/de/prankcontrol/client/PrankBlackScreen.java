
package de.prankcontrol.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public final class PrankBlackScreen extends Screen {

    public PrankBlackScreen() {
        super(Text.literal("PrankControl"));
    }

    @Override
    public void render(
        DrawContext context,
        int mouseX,
        int mouseY,
        float delta
    ) {
        // Vollständig schwarzer Bildschirm ohne Text.
        context.fill(
            0,
            0,
            this.width,
            this.height,
            0xFF000000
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
