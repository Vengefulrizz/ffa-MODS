package dev.clownffa.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.LivingEntity;

/**
 * Saturation under the hunger bar: a gold line just above the drumsticks, right to left, one drumstick per 2 saturation
 * (same scale as the hunger bar). A dimmer line behind it shows how far your current hunger lets saturation go.
 * Saturation is sent to every client by vanilla, so this works on any server.
 */
public final class SaturationHud {

    private static final int GOLD = 0xFFFFC83D;
    private static final int TRACK = 0x70000000;
    private static final int CAP = 0x50FFC83D;

    private SaturationHud() {
    }

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.options.hudHidden || mc.interactionManager == null
                || !mc.interactionManager.hasStatusBars()) {
            return;
        }
        if (player.getVehicle() instanceof LivingEntity) {
            return; // vanilla shows the mount's health instead of the hunger bar
        }
        float saturation = player.getHungerManager().getSaturationLevel();
        int food = player.getHungerManager().getFoodLevel();

        // hunger bar: 10 icons of 9px, 8px apart, right edge at centre + 91, top at height - 39
        int right = ctx.getScaledWindowWidth() / 2 + 91;
        int y = ctx.getScaledWindowHeight() - 42; // just above the drumsticks (XP bar is below them)
        int full = 80;
        int cap = Math.round(full * Math.min(20, food) / 20f);
        int len = Math.round(full * Math.min(20f, saturation) / 20f);

        ctx.fill(right - full, y, right, y + 2, TRACK);
        ctx.fill(right - cap, y, right, y + 2, CAP);
        if (len > 0) {
            ctx.fill(right - len, y, right, y + 2, GOLD);
        }
    }
}
