package net.dragongemay.hardlife.client;

import net.dragongemay.hardlife.SoulTransferPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

/** Short animated ghost-style confirmation shown only to the two players involved. */
final class SoulTransferHud {
    private static final long DISPLAY_TIME_MS = 4_800L;
    private static volatile SoulTransferPayload activeTransfer;
    private static volatile long shownAt;

    private SoulTransferHud() {}

    static void show(SoulTransferPayload payload) {
        activeTransfer = payload;
        shownAt = Util.getMillis();
    }

    static void render(GuiGraphicsExtractor graphics, DeltaTracker tickCounter) {
        Minecraft minecraft = Minecraft.getInstance();
        SoulTransferPayload transfer = activeTransfer;
        if (minecraft.player == null || transfer == null) return;

        long elapsed = Util.getMillis() - shownAt;
        if (elapsed < 0 || elapsed >= DISPLAY_TIME_MS) {
            activeTransfer = null;
            return;
        }

        float progress = elapsed / (float) DISPLAY_TIME_MS;
        float pulse = 0.5F + 0.5F * (float) Math.sin(elapsed / 180.0);
        int alpha = (int) (150 * Math.min(1.0F, Math.min(progress * 5.0F, (1.0F - progress) * 5.0F)));
        alpha = Math.max(0, Math.min(150, alpha));

        int centerX = graphics.guiWidth() / 2;
        int centerY = graphics.guiHeight() / 2 - 42;
        int left = centerX - 116;
        int top = centerY - 76;

        // Dark translucent panel with a cool soul-blue border.
        graphics.fill(left, top, left + 232, top + 142, (alpha << 24) | 0x0010182C);
        graphics.fill(left, top, left + 232, top + 2, (alpha << 24) | 0x0038DFFF);
        graphics.fill(left, top + 140, left + 232, top + 142, (alpha << 24) | 0x0038DFFF);

        // Pixel-art ghost silhouette: head, tapering body and a wavy lower edge.
        int ghostAlpha = Math.min(255, alpha + 85);
        int ghost = (ghostAlpha << 24) | 0x00DDF8FF;
        int glow = ((int) (alpha * (0.45F + pulse * 0.35F)) << 24) | 0x0037CFFF;
        graphics.fill(centerX - 23, top + 14, centerX + 23, top + 60, glow);
        graphics.fill(centerX - 17, top + 18, centerX + 17, top + 48, ghost);
        graphics.fill(centerX - 22, top + 35, centerX + 22, top + 66, ghost);
        graphics.fill(centerX - 22, top + 58, centerX - 8, top + 72, ghost);
        graphics.fill(centerX - 5, top + 58, centerX + 8, top + 70, ghost);
        graphics.fill(centerX + 11, top + 58, centerX + 22, top + 72, ghost);

        // Eyes and a small mouth give the spirit a clear, friendly ghost face.
        int face = (ghostAlpha << 24) | 0x0013263D;
        graphics.fill(centerX - 12, top + 32, centerX - 6, top + 42, face);
        graphics.fill(centerX + 6, top + 32, centerX + 12, top + 42, face);
        graphics.fill(centerX - 3, top + 47, centerX + 3, top + 51, face);

        String heading = transfer.donorView() ? "SOUL DONATED" : "SOUL RECEIVED";
        String detail = transfer.donorView()
                ? "You donated " + transfer.amount() + " soul(s) to " + transfer.receiver()
                : "You received " + transfer.amount() + " soul(s) from " + transfer.donor();

        int textAlpha = Math.min(255, alpha + 90);
        int bright = (textAlpha << 24) | 0x00FFFFFF;
        int gold = (textAlpha << 24) | 0x00FFD76A;
        graphics.centeredText(minecraft.font, heading, centerX, top + 83, gold);
        graphics.centeredText(minecraft.font, detail, centerX, top + 101, bright);
        graphics.centeredText(minecraft.font, "✦  HARD LIFE  ✦", centerX, top + 120,
                (Math.max(0, alpha - 20) << 24) | 0x007DDFFF);
    }
}
