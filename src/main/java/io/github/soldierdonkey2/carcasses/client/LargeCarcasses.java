package io.github.soldierdonkey2.carcasses.client;

import io.github.soldierdonkey2.carcasses.CarcassBlock;
import io.github.soldierdonkey2.carcasses.CarcassBlockEntity;
import io.github.soldierdonkey2.carcasses.CarcassExtraBlock;
import io.github.soldierdonkey2.carcasses.Carcasses;
import io.github.soldierdonkey2.carcasses.Hitbox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.extensions.common.IClientBlockExtensions;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/**
 * Makes a carcass with extra blocks look like one: its outline, the cracks while it is broken and the bits that fly off
 * then. One that fits in its block is left to the game.
 */
@Mod.EventBusSubscriber(modid = Carcasses.MOD_ID, value = Dist.CLIENT)
public final class LargeCarcasses implements IClientBlockExtensions {
    public static final LargeCarcasses BITS = new LargeCarcasses();
    /** Between two bits, in blocks, as for any block. */
    private static final double BIT = 0.25;

    /** The carcass that shows cracks because one of its extra blocks is being broken. */
    @Nullable
    private static BlockPos cracked;

    private LargeCarcasses() {}

    /** The box in the world of the large carcass that this block is a part of, or null. */
    @Nullable
    private static AABB box(Level level, BlockPos pos, BlockState state) {
        CarcassBlockEntity carcass = null;
        if (state.is(Carcasses.CARCASS_EXTRA.get())) {
            carcass = CarcassExtraBlock.carcass(level, pos, state);
        } else if (state.is(Carcasses.CARCASS.get()) && level.getBlockEntity(pos) instanceof CarcassBlockEntity own) {
            carcass = own;
        }
        if (carcass == null) {
            return null;
        }
        BlockPos at = carcass.getBlockPos();
        BlockState block = at.equals(pos) ? state : level.getBlockState(at);
        Hitbox hitbox = carcass.hitbox(block);
        return hitbox == null || !hitbox.isLarge() ? null
                : hitbox.bounds(block.getValue(CarcassBlock.FACING)).move(at);
    }

    @SubscribeEvent
    public static void outline(RenderHighlightEvent.Block event) {
        ClientLevel level = Minecraft.getInstance().level;
        BlockPos pos = event.getTarget().getBlockPos();
        AABB box = level == null ? null : box(level, pos, level.getBlockState(pos));
        if (box != null) {
            Vec3 eye = event.getCamera().getPosition();
            LevelRenderer.renderLineBox(event.getPoseStack(), event.getMultiBufferSource().getBuffer(RenderType.lines()),
                    box.move(-eye.x, -eye.y, -eye.z), 0, 0, 0, 0.4F);
            event.setCanceled(true);
        }
    }

    /** The game draws cracks where it breaks a block, and an extra block has nothing to draw them on. */
    @SubscribeEvent
    public static void cracks(TickEvent.ClientTickEvent event) {
        Minecraft game = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || game.level == null || game.player == null || game.gameMode == null) {
            return;
        }
        BlockPos now = null;
        if (game.gameMode.isDestroying() && game.hitResult instanceof BlockHitResult hit) {
            BlockState state = game.level.getBlockState(hit.getBlockPos());
            if (state.is(Carcasses.CARCASS_EXTRA.get())) {
                CarcassBlockEntity carcass = CarcassExtraBlock.carcass(game.level, hit.getBlockPos(), state);
                now = carcass == null ? null : carcass.getBlockPos();
            }
        }
        // Cracks are kept by who makes them. No entity has a number below 0, so these are apart from the player's own.
        int breaker = -1 - game.player.getId();
        if (now != null) {
            game.level.destroyBlockProgress(breaker, now, game.gameMode.getDestroyStage());
        } else if (cracked != null) {
            game.level.destroyBlockProgress(breaker, cracked, -1);
        }
        cracked = now;
    }

    /** Bits all over the carcass, as many as the game makes for a box of that size. */
    @Override
    public boolean addDestroyEffects(BlockState state, Level level, BlockPos pos, ParticleEngine manager) {
        AABB box = box(level, pos, state);
        if (box == null || !(level instanceof ClientLevel client)) {
            return false;
        }
        int x = Mth.ceil(box.getXsize() / BIT);
        int y = Mth.ceil(box.getYsize() / BIT);
        int z = Mth.ceil(box.getZsize() / BIT);
        for (int i = 0; i < x * y * z; i++) {
            double dx = (i % x + 0.5) / x;
            double dy = (i / x % y + 0.5) / y;
            double dz = (i / x / y + 0.5) / z;
            manager.add(new TerrainParticle(client, box.minX + dx * box.getXsize(), box.minY + dy * box.getYsize(),
                    box.minZ + dz * box.getZsize(), dx - 0.5, dy - 0.5, dz - 0.5, state, pos).updateSprite(state, pos));
        }
        return true;
    }

    /** The game can't make bits for a block without a shape, such as one left over from a carcass that just went. */
    @Override
    public boolean addHitEffects(BlockState state, Level level, HitResult target, ParticleEngine manager) {
        return target instanceof BlockHitResult hit && state.getShape(level, hit.getBlockPos()).isEmpty();
    }
}
