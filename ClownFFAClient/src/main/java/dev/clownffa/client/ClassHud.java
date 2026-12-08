package dev.clownffa.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;

/**
 * Class panel in the bottom-right corner: class name in its rarity colour, ability name,
 * cooldown bar with a countdown (flashes when the ability is ready) and the ultimate charge bar.
 * Data comes from the ClownVerify plugin every 5 ticks; the countdown is smoothed in between.
 */
public final class ClassHud {

    private static final int WIDTH = 134;
    private static final int MARGIN = 6;

    private static volatile Payloads.ClassState state;
    private static volatile long receivedAt;
    private static long readySince = -1L;
    private static float shownCharge = 0f;

    private ClassHud() {
    }

    public static void update(Payloads.ClassState payload) {
        state = payload;
        receivedAt = System.currentTimeMillis();
    }

    public static void clear() {
        state = null;
        readySince = -1L;
        shownCharge = 0f;
    }

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Payloads.ClassState s = state;
        if (mc.player == null || mc.options.hudHidden || s == null || s.name().isEmpty()) {
            return;
        }
        TextRenderer font = mc.textRenderer;
        long now = System.currentTimeMillis();
        int rgb = s.color() & 0xFFFFFF;

        long left = Math.max(0L, s.cooldownLeftMs() - (now - receivedAt));
        boolean ready = left <= 0L;
        if (ready && readySince < 0L) {
            readySince = now;
        } else if (!ready) {
            readySince = -1L;
        }

        boolean charging = s.charge() >= 0f;
        float targetCharge = charging ? s.charge() : 0f;
        shownCharge += (targetCharge - shownCharge) * 0.25f;

        int height = charging ? 42 : 34;
        int x = ctx.getScaledWindowWidth() - WIDTH - MARGIN;
        int y = ctx.getScaledWindowHeight() - height - MARGIN;

        // flash for the first second after the ability becomes ready
        float flash = 0f;
        if (readySince >= 0L && now - readySince < 1000L) {
            flash = 1f - (now - readySince) / 1000f;
        }

        // panel
        ctx.fill(x, y, x + WIDTH, y + height, 0xB00C0C10);
        ctx.fill(x, y, x + WIDTH, y + 1, argb(0x70 + (int) (0x8F * flash), rgb));
        ctx.fill(x, y + height - 1, x + WIDTH, y + height, argb(0x40, rgb));
        ctx.fill(x, y, x + 2, y + height, argb(0xFF, rgb));
        if (flash > 0f) {
            ctx.fill(x, y, x + WIDTH, y + height, argb((int) (0x50 * flash), rgb));
        }

        // class name + verified tick
        Text name = Text.literal(s.name()).styled(st -> st.withColor(rgb).withBold(true));
        ctx.drawTextWithShadow(font, name, x + 7, y + 5, 0xFFFFFFFF);
        ctx.drawTextWithShadow(font, "✔", x + WIDTH - 10, y + 5, 0xFF1DA1F2);

        // ability + status
        ctx.drawTextWithShadow(font, s.ability(), x + 7, y + 16, 0xFFB0B0B8);
        String status;
        int statusColor;
        if (ready) {
            float pulse = 0.65f + 0.35f * (float) Math.sin(now / 160.0);
            status = "READY";
            statusColor = argb(0xFF, scale(0x55FF77, pulse));
        } else {
            status = String.format("%.1fs", left / 1000.0);
            statusColor = 0xFFFFFFFF;
        }
        ctx.drawTextWithShadow(font, status, x + WIDTH - 6 - font.getWidth(status), y + 16, statusColor);

        // cooldown bar
        int barX = x + 7;
        int barW = WIDTH - 14;
        int barY = y + 27;
        float frac = s.cooldownTotalMs() <= 0 ? 1f : 1f - left / (float) s.cooldownTotalMs();
        frac = Math.max(0f, Math.min(1f, frac));
        ctx.fill(barX, barY, barX + barW, barY + 3, 0xFF26262C);
        int fillColor = ready ? argb(0xFF, scale(rgb, 0.8f + 0.2f * (float) Math.sin(now / 160.0)))
                : argb(0xFF, scale(rgb, 0.75f));
        ctx.fill(barX, barY, barX + Math.round(barW * frac), barY + 3, fillColor);

        // ultimate charge bar
        if (charging) {
            int cy = y + 34;
            ctx.fill(barX, cy, barX + barW, cy + 3, 0xFF26262C);
            ctx.fill(barX, cy, barX + Math.round(barW * Math.max(0f, Math.min(1f, shownCharge))), cy + 3, 0xFFFFD24A);
        }
    }

    private static int argb(int alpha, int rgb) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    private static int scale(int rgb, float f) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * f));
        int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * f));
        int b = Math.min(255, Math.round((rgb & 0xFF) * f));
        return (r << 16) | (g << 8) | b;
    }
}
