package io.github.soldierdonkey2.carcasses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.soldierdonkey2.carcasses.CarcassPose;
import io.github.soldierdonkey2.carcasses.CarcassState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Draws the item as the lying carcass, in the state the item carries. */
public final class CarcassItemRenderer extends BlockEntityWithoutLevelRenderer {
    /** The longest animal, in blocks, that a slot shows whole at the scale in models/item/carcass.json. */
    private static final double SLOT = 2.4;

    private static CarcassItemRenderer instance;

    /** See {@link #carried}. Only for the next item that is drawn. */
    @Nullable
    private CarcassState carried;

    private CarcassItemRenderer(Minecraft game) {
        super(game.getBlockEntityRenderDispatcher(), game.getEntityModels());
    }

    public static CarcassItemRenderer get() {
        if (instance == null) {
            instance = new CarcassItemRenderer(Minecraft.getInstance());
        }
        return instance;
    }

    /**
     * What to draw if the next item turns out to be the carcass that a player carries with Carry On: that mod draws it
     * without a display context. Null if it can't be one.
     */
    void carried(@Nullable CarcassState state) {
        carried = state;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        CarcassState state = carried != null && context == ItemDisplayContext.NONE ? carried : CarcassState.of(stack);
        carried = null;
        CarcassMesh mesh = CarcassLayouts.get(state.species(), CarcassPose.LYING);
        if (mesh == null) {
            return;
        }
        // Centred, so that an animal of any shape sits in the middle of its slot.
        AABB bounds = mesh.bounds();
        Vec3 centre = bounds.getCenter();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        if (context == ItemDisplayContext.GUI) {
            // A longer one is drawn smaller there. The others keep their true size.
            float scale = (float) Math.min(1, SLOT / Math.max(bounds.getXsize(), bounds.getZsize()));
            pose.scale(scale, scale, scale);
        }
        pose.translate(-centre.x, -centre.y, -centre.z);
        mesh.draw(state, pose, buffers, light, overlay);
        pose.popPose();
    }
}
