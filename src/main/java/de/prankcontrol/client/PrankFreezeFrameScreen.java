
package de.prankcontrol.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.concurrent.atomic.AtomicLong;

public final class PrankFreezeFrameScreen extends Screen {

    private static final AtomicLong COUNTER = new AtomicLong();

    private final Identifier textureId;
    private final int imageWidth;
    private final int imageHeight;

    private PrankFreezeFrameScreen(
        Identifier textureId,
        int imageWidth,
        int imageHeight
    ) {
        super(Text.literal("PrankControl Standbild"));
        this.textureId = textureId;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
    }

    public static void captureAndShow(MinecraftClient client) {
        if (!PrankControlClient.isEnabled()) return;

        ScreenshotRecorder.takeScreenshot(
            client.getFramebuffer(),
            image -> client.execute(() -> {

                if (!PrankControlClient.isEnabled()) {
                    image.close();
                    return;
                }

                Identifier id = Identifier.of(
                    "prankcontrol",
                    "freeze_" + COUNTER.incrementAndGet()
                );

                NativeImageBackedTexture texture =
                    new NativeImageBackedTexture(
                        () -> "PrankControl Freeze Frame",
                        image
                    );

                client.getTextureManager().registerTexture(id, texture);

                client.setScreen(
                    new PrankFreezeFrameScreen(
                        id,
                        image.getWidth(),
                        image.getHeight()
                    )
                );
            })
        );
    }

    @Override
    public void render(
        DrawContext context,
        int mouseX,
        int mouseY,
        float delta
    ) {
        context.drawTexture(
            RenderPipelines.GUI_TEXTURED,
            textureId,
            0,
            0,
            0.0F,
            0.0F,
            this.width,
            this.height,
            imageWidth,
            imageHeight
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

    @Override
    public void removed() {
        if (this.client != null) {
            this.client.getTextureManager().destroyTexture(textureId);
        }

        super.removed();
    }
}
