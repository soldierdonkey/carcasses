package io.github.soldierdonkey2.carcasses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.soldierdonkey2.carcasses.CarcassPose;
import io.github.soldierdonkey2.carcasses.CarcassState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/** Draws the item as the lying carcass, in the state the item carries. */
public final class CarcassItemRenderer extends BlockEntityWithoutLevelRenderer {
    /** How large an animal has to look, in blocks, to fill its slot. Just less than the polar bear. */
    private static final double SLOT_FULL_SIZE = 2.21;
    /**
     * How much smaller than the slot a smaller animal is drawn: 0 fills the slot with every animal, 1 keeps their true
     * sizes to each other.
     */
    private static final double SLOT_SIZE_DIFFERENCE = 0.25;

    private static CarcassItemRenderer instance;

    /** See {@link #carried}. Only for the next item that is drawn. */
    @Nullable
    private CarcassState carried;

    /** How large each mesh looks in a slot, turned by {@link #slotView}. */
    private final Map<CarcassMesh, CarcassMesh.Seen> seenInSlot = new WeakHashMap<>();
    @Nullable
    private ItemTransform slotView;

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
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        if (context == ItemDisplayContext.GUI) {
            // What was cut off still counts, so that the rest keeps its size and place.
            CarcassMesh.Seen seen = seenInSlot(mesh, stack);
            float scale = slotScale(seen.size());
            pose.scale(scale, scale, scale);
            pose.translate(-seen.centre().x, -seen.centre().y, -seen.centre().z);
        } else {
            // True size, with the middle of the animal in the middle of the item.
            Vec3 centre = mesh.bounds().getCenter();
            pose.translate(-centre.x, -centre.y, -centre.z);
        }
        mesh.draw(state, pose, buffers, light, overlay);
        pose.popPose();
    }

    /**
     * Scales an animal that looks {@code size} blocks large to fit in one block, which is a slot at the scale 1 of
     * {@code gui} in models/item/carcass.json. The largest ones fill it, and smaller ones stay somewhat smaller.
     */
    private static float slotScale(float size) {
        return (float) (Math.min(1, Math.pow(size / SLOT_FULL_SIZE, SLOT_SIZE_DIFFERENCE)) / size);
    }

    /** Worked out once for each mesh, and again if {@code gui} has changed. */
    private CarcassMesh.Seen seenInSlot(CarcassMesh mesh, ItemStack stack) {
        ItemTransform gui = Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(stack)
                .getTransforms().gui;
        if (gui != slotView) {
            seenInSlot.clear();
            slotView = gui;
        }
        return seenInSlot.computeIfAbsent(mesh, key -> {
            PoseStack turned = new PoseStack();
            gui.apply(false, turned);
            return key.seen(turned.last().normal());
        });
    }
}
