package io.github.soldierdonkey2.carcasses;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;

import java.util.ArrayList;
import java.util.List;

/** Hanging a carcass from a hook, rope or chain. */
final class Hanging {
    static final TagKey<Block> SUPPORTS =
            TagKey.create(Registries.BLOCK, new ResourceLocation(Carcasses.MOD_ID, "hanging_supports"));

    private Hanging() {}

    /**
     * Hangs the held carcass below the clicked support. PASS means it is no support, and the click goes on. FAIL ends
     * it, so that a carcass that can't hang isn't laid against the support instead.
     */
    static InteractionResult use(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockState support = level.getBlockState(context.getClickedPos());
        if (player == null || player.isSecondaryUseActive() || !support.is(SUPPORTS)) {
            return InteractionResult.PASS;
        }
        CarcassState state = CarcassState.of(stack);
        Species species = SpeciesFiles.get(state.species());
        if (species == null) {
            return InteractionResult.FAIL;
        }
        if (!species.canHang()) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("carcasses.hang.too_small"), true);
            }
            return InteractionResult.FAIL;
        }
        BlockPos pos = context.getClickedPos().below();
        int room = species.hangingRoom();
        if (!BlockPos.betweenClosedStream(pos.below(room - 1), pos).allMatch(place -> isEmpty(level, place))) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("carcasses.hang.no_room." + room), true);
            }
            return InteractionResult.FAIL;
        }
        Direction facing = support.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING)
                .orElse(player.getDirection().getOpposite());
        Hitbox hitbox = species.hitboxes().get(CarcassPose.HANGING);
        if (!hitbox.fits(level, pos, facing, place -> isEmpty(level, place))) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("carcasses.hang.no_space"), true);
            }
            return InteractionResult.FAIL;
        }
        if (!hitbox.isUnobstructed(level, pos, facing) || !player.mayUseItemAt(pos, Direction.DOWN, stack)) {
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel server) {
            BlockState block = Carcasses.CARCASS.get().defaultBlockState()
                    .setValue(CarcassBlock.POSE, CarcassPose.HANGING).setValue(CarcassBlock.FACING, facing);
            if (!hang(server, pos, block, state, hitbox, player)) {
                return InteractionResult.FAIL;
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean isEmpty(Level level, BlockPos pos) {
        return level.isEmptyBlock(pos) || CarcassExtraBlock.isLeftover(level, pos);
    }

    private static boolean hang(ServerLevel level, BlockPos pos, BlockState block, CarcassState state, Hitbox hitbox,
            Player player) {
        List<BlockSnapshot> before = new ArrayList<>();
        before.add(BlockSnapshot.create(level.dimension(), level, pos));
        for (BlockPos place : hitbox.extras(block.getValue(CarcassBlock.FACING)).keySet()) {
            before.add(BlockSnapshot.create(level.dimension(), level, pos.offset(place)));
        }
        if (!level.setBlock(pos, block, Block.UPDATE_ALL_IMMEDIATE)) {
            return false;
        }
        if (level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass) {
            carcass.setState(state);
            CarcassExtraBlock.fill(level, pos, block, carcass);
        }
        // Item.useOn reports a placed block to other mods by itself, but this runs before it.
        if (before.size() == 1 ? ForgeEventFactory.onBlockPlace(player, before.get(0), Direction.DOWN)
                : ForgeEventFactory.onMultiBlockPlace(player, before, Direction.DOWN)) {
            // The carcass's own block first: its extra blocks go with it, and then get back what they replaced.
            before.forEach(snapshot -> snapshot.restore(true, false));
            return false;
        }
        CarcassEffects.hang(level, pos);
        level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, block));
        return true;
    }
}
