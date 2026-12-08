package dev.clownffa.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

import java.util.HashMap;
import java.util.Map;

/**
 * Real 3D class armor on the body, arms and legs, rendered the same way vanilla renders a 3D helmet:
 * an item model from the FFAClasses resource pack, attached to the body part so it moves with it.
 *
 * Wearing "ffaclasses:<class>_chestplate" draws <class>_worn_chest_body / _chest_arm_left / _chest_arm_right,
 * leggings draw _worn_legs_belt / _legs_left / _legs_right, boots draw _worn_boots_left / _boots_right.
 * Parts the loaded pack doesn't have are skipped (no purple/black boxes on an old pack).
 * The normal flat armor texture still renders underneath.
 */
public final class WornArmorFeature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {

    private static final String NS = "ffaclasses";

    /** model name -> exists in the loaded resource packs (re-checked every few seconds while missing). */
    private static final Map<String, Long> missingSince = new HashMap<>();
    private static final Map<String, ItemStack> stacks = new HashMap<>();

    public WornArmorFeature(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    /** Forget cached lookups (call when leaving a server: its resource pack goes away). */
    public static void clearCache() {
        missingSince.clear();
        stacks.clear();
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state,
                       float limbAngle, float limbDistance) {
        if (state.invisible) {
            return;
        }
        PlayerEntityModel model = getContextModel();

        String chest = classOf(state.equippedChestStack, "_chestplate");
        if (chest != null) {
            part(matrices, queue, light, state, model.body, 0f, 6f, chest + "_worn_chest_body");
            part(matrices, queue, light, state, model.leftArm, 1f, 4f, chest + "_worn_chest_arm_left");
            part(matrices, queue, light, state, model.rightArm, -1f, 4f, chest + "_worn_chest_arm_right");
        }
        String legs = classOf(state.equippedLegsStack, "_leggings");
        if (legs != null) {
            part(matrices, queue, light, state, model.body, 0f, 6f, legs + "_worn_legs_belt");
            part(matrices, queue, light, state, model.leftLeg, 0f, 6f, legs + "_worn_legs_left");
            part(matrices, queue, light, state, model.rightLeg, 0f, 6f, legs + "_worn_legs_right");
        }
        String boots = classOf(state.equippedFeetStack, "_boots");
        if (boots != null) {
            part(matrices, queue, light, state, model.leftLeg, 0f, 6f, boots + "_worn_boots_left");
            part(matrices, queue, light, state, model.rightLeg, 0f, 6f, boots + "_worn_boots_right");
        }
    }

    /** "ffaclasses:assassin_chestplate" -> "assassin"; null for anything that isn't class armor. */
    private static String classOf(ItemStack stack, String suffix) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        Identifier id = stack.get(DataComponentTypes.ITEM_MODEL);
        if (id == null || !NS.equals(id.getNamespace()) || !id.getPath().endsWith(suffix)) {
            return null;
        }
        return id.getPath().substring(0, id.getPath().length() - suffix.length());
    }

    /**
     * Draws one worn model on one body part. Models are made in pixels with the limb's cube centred on (8,8,8),
     * so: move to the part's pivot + rotation, then to the centre of its cube (cx, cy in model pixels, y down),
     * then flip into item space exactly like vanilla does for head items.
     */
    private static void part(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state,
                             ModelPart limb, float cx, float cy, String name) {
        if (!limb.visible || !available(name)) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        ItemRenderState item = new ItemRenderState();
        mc.getItemModelManager().clearAndUpdate(item, stack(name), ItemDisplayContext.NONE, mc.world, null, 0);
        if (item.isEmpty()) {
            return;
        }
        matrices.push();
        limb.applyTransform(matrices);
        matrices.translate(cx / 16f, cy / 16f, 0f);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f));
        matrices.scale(1f, -1f, -1f);
        item.render(matrices, queue, light, OverlayTexture.DEFAULT_UV, state.outlineColor);
        matrices.pop();
    }

    private static ItemStack stack(String name) {
        return stacks.computeIfAbsent(name, n -> {
            ItemStack s = new ItemStack(Items.PAPER);
            s.set(DataComponentTypes.ITEM_MODEL, Identifier.of(NS, n));
            return s;
        });
    }

    private static boolean available(String name) {
        Long since = missingSince.get(name);
        long now = System.currentTimeMillis();
        if (since != null && since == 0L) {
            return true; // known present
        }
        if (since != null && now - since < 5000L) {
            return false; // known missing, check again later (the server pack may still be loading)
        }
        boolean present = MinecraftClient.getInstance().getResourceManager()
                .getResource(Identifier.of(NS, "items/" + name + ".json")).isPresent();
        missingSince.put(name, present ? 0L : now);
        return present;
    }
}
