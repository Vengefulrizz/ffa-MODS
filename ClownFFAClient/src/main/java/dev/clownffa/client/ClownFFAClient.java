package dev.clownffa.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.util.Identifier;

public final class ClownFFAClient implements ClientModInitializer {

    public static final String MOD_ID = "clownffa";
    /** Re-send the hello every 30 s so the checkmark comes back after a server restart or plugin reload. */
    private static final int HELLO_EVERY_TICKS = 600;

    private static String version = "0";
    private int ticksSinceHello = 0;

    @Override
    public void onInitializeClient() {
        version = FabricLoader.getInstance().getModContainer(MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("0");

        PayloadTypeRegistry.playC2S().register(Payloads.Hello.ID, Payloads.Hello.CODEC);
        PayloadTypeRegistry.playS2C().register(Payloads.ClassState.ID, Payloads.ClassState.CODEC);
        PayloadTypeRegistry.playS2C().register(Payloads.Players.ID, Payloads.Players.CODEC);
        PayloadTypeRegistry.playS2C().register(Payloads.Cast.ID, Payloads.Cast.CODEC);

        ClientPlayNetworking.registerGlobalReceiver(Payloads.ClassState.ID,
                (payload, context) -> ClassHud.update(payload));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Players.ID,
                (payload, context) -> ClassVisuals.updatePlayers(payload));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Cast.ID,
                (payload, context) -> ClassVisuals.onCast(payload));

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ticksSinceHello = 0;
            sendHello();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClassHud.clear();
            ClassVisuals.clear();
            WornArmorFeature.clearCache();
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClassVisuals.tick(client);
            if (client.getNetworkHandler() == null) {
                return;
            }
            if (++ticksSinceHello >= HELLO_EVERY_TICKS) {
                ticksSinceHello = 0;
                sendHello();
            }
        });

        // 3D class armor on every player (body, arms, legs, boots)
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
            if (entityRenderer instanceof PlayerEntityRenderer) {
                helper.register(new WornArmorFeature(playerContext(entityRenderer)));
            }
        });

        HudElementRegistry.attachElementAfter(VanillaHudElements.FOOD_BAR,
                Identifier.of(MOD_ID, "saturation"), SaturationHud::render);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.of(MOD_ID, "class_hud"), ClassHud::render);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static FeatureRendererContext<net.minecraft.client.render.entity.state.PlayerEntityRenderState,
            net.minecraft.client.render.entity.model.PlayerEntityModel> playerContext(Object renderer) {
        return (FeatureRendererContext) renderer;
    }

    private static void sendHello() {
        try {
            ClientPlayNetworking.send(new Payloads.Hello(version));
        } catch (RuntimeException ignored) {
            // not connected yet / server doesn't accept it: nothing to do
        }
    }
}
