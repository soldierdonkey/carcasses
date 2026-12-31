package io.github.soldierdonkey2.carcasses;

import io.github.soldierdonkey2.carcasses.client.LargeCarcasses;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.client.extensions.common.IClientBlockExtensions;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.function.Consumer;

/**
 * An invisible block that fills a part of a carcass larger than one block. Its state says where the carcass is; all data
 * stays there, and only the carcass ever drops an item. One that no carcass claims counts as air, and goes away.
 *
 * <p>A carcass is lost or doubled if this breaks: the item is made in one place, as the carcass's own block goes.
 */
public class CarcassExtraBlock extends Block {
    /** The place from the carcass, counted from the lowest there can be: see {@link #place}. */
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 2 * Hitbox.SIDE);
    public static final IntegerProperty Y = IntegerProperty.create("y", 0, 2 * Hitbox.HEIGHT);
    public static final IntegerProperty Z = IntegerProperty.create("z", 0, 2 * Hitbox.SIDE);
    /** Long enough for a pasted or restored carcass to follow its extra blocks. */
    private static final int LEFTOVER_TICKS = 20;

    public CarcassExtraBlock(Properties properties) {
        super(properties);
        registerDefaultState(at(BlockPos.ZERO));
    }

    /** Only called on the client. */
    @Override
    public void initializeClient(Consumer<IClientBlockExtensions> consumer) {
        consumer.accept(LargeCarcasses.BITS);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(X, Y, Z);
    }

    /** The state of an extra block at this place from its carcass. */
    private BlockState at(BlockPos place) {
        return stateDefinition.any().setValue(X, place.getX() + Hitbox.SIDE).setValue(Y, place.getY() + Hitbox.HEIGHT)
                .setValue(Z, place.getZ() + Hitbox.SIDE);
    }

    private static BlockPos place(BlockState state) {
        return new BlockPos(state.getValue(X) - Hitbox.SIDE, state.getValue(Y) - Hitbox.HEIGHT,
                state.getValue(Z) - Hitbox.SIDE);
    }

    /**
     * The carcass that this extra block is a part of, or null if there is none here: it is gone, its hitbox has changed,
     * or its chunk isn't loaded.
     */
    @Nullable
    public static CarcassBlockEntity carcass(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos place = place(state);
        BlockPos at = pos.subtract(place);
        if (level instanceof LevelReader reader && !reader.hasChunkAt(at)
                || !(level.getBlockEntity(at) instanceof CarcassBlockEntity carcass)) {
            return null;
        }
        // While a carcass is being removed, its data is still there, but its block isn't.
        BlockState block = level.getBlockState(at);
        if (!block.is(Carcasses.CARCASS.get())) {
            return null;
        }
        Hitbox hitbox = carcass.hitbox(block);
        return hitbox != null && hitbox.extras(block.getValue(CarcassBlock.FACING)).containsKey(place) ? carcass : null;
    }

    /** Whether it is left over from a carcass that is gone, and so counts as air. */
    static boolean isLeftover(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(Carcasses.CARCASS_EXTRA.get()) && carcass(level, pos, state) == null;
    }

    /** Whether an extra block can go here: into air, or in place of grass, snow or water. */
    static boolean isFree(Level level, BlockPos pos) {
        return level.getBlockState(pos).canBeReplaced() || isLeftover(level, pos);
    }

    /**
     * Puts the extra blocks of the carcass at {@code pos} in place, and takes away those it no longer needs. Returns
     * false if something that can't be replaced is in the way of one. It stays.
     */
    static boolean fill(ServerLevel level, BlockPos pos, BlockState block, CarcassBlockEntity carcass) {
        Hitbox hitbox = carcass.hitbox(block);
        Map<BlockPos, VoxelShape> places = hitbox == null ? Map.of()
                : hitbox.extras(block.getValue(CarcassBlock.FACING));
        clear(level, pos, places);
        boolean complete = true;
        for (BlockPos place : places.keySet()) {
            BlockPos at = pos.offset(place);
            BlockState wanted = Carcasses.CARCASS_EXTRA.get().at(place);
            if (!level.isLoaded(at) || level.getBlockState(at) == wanted) {
                continue;
            }
            complete &= level.getWorldBorder().isWithinBounds(at) && isFree(level, at)
                    && level.setBlock(at, wanted, UPDATE_ALL);
        }
        return complete;
    }

    /** Removes the extra blocks that say they belong to the carcass at {@code pos}, except at the places in {@code keep}. */
    static void clear(Level level, BlockPos pos, Map<BlockPos, VoxelShape> keep) {
        for (BlockPos place : BlockPos.betweenClosed(-Hitbox.SIDE, -Hitbox.HEIGHT, -Hitbox.SIDE, Hitbox.SIDE,
                Hitbox.HEIGHT, Hitbox.SIDE)) {
            BlockPos at = pos.offset(place);
            if (!keep.containsKey(place) && level.isLoaded(at)) {
                BlockState state = level.getBlockState(at);
                if (state.is(Carcasses.CARCASS_EXTRA.get()) && place(state).equals(place)) {
                    level.removeBlock(at, false);
                }
            }
        }
    }

    /** Whoever may not break the carcass may not break a part of it. Other mods see that the carcass is broken. */
    static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getState().is(Carcasses.CARCASS_EXTRA.get()) && event.getLevel() instanceof Level level) {
            CarcassBlockEntity carcass = carcass(level, event.getPos(), event.getState());
            if (carcass != null) {
                BlockPos at = carcass.getBlockPos();
                BlockEvent.BreakEvent whole = new BlockEvent.BreakEvent(level, at, level.getBlockState(at),
                        event.getPlayer());
                if (MinecraftForge.EVENT_BUS.post(whole)) {
                    event.setCanceled(true);
                }
            }
        }
    }

    /** The carcass goes at once, and its item appears where the player broke it. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest,
            FluidState fluid) {
        CarcassBlockEntity carcass = level.isClientSide ? null : carcass(level, pos, state);
        ItemStack item = carcass != null && willHarvest ? carcass.state().toItem() : ItemStack.EMPTY;
        if (!super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid)) {
            return false;
        }
        if (carcass != null && level.removeBlock(carcass.getBlockPos(), false)) {
            popResource(level, pos, item);
        }
        return true;
    }

    /**
     * Gone in any other way: by an explosion, a command, another mod. The carcass breaks on the next tick if it is still
     * there then. Not at once, as the same explosion or command may be about to take it too, or to move all of it.
     */
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        CarcassBlockEntity carcass = carcass(level, pos, state);
        if (carcass != null) {
            carcass.tear();
        }
        super.onRemove(state, level, pos, now, moving);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moving) {
        level.scheduleTick(pos, this, LEFTOVER_TICKS);
    }

    /** Also on random ticks, for one whose carcass went while this chunk wasn't loaded. */
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.isLoaded(pos.subtract(place(state))) && carcass(level, pos, state) == null) {
            level.removeBlock(pos, false);
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        CarcassBlockEntity carcass = carcass(level, pos, state);
        if (carcass == null) {
            return InteractionResult.PASS;
        }
        BlockPos at = carcass.getBlockPos();
        return level.getBlockState(at).use(level, player, hand, hit.withPosition(at));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        CarcassBlockEntity carcass = carcass(level, pos, state);
        if (carcass == null) {
            return Shapes.empty();
        }
        BlockState block = level.getBlockState(carcass.getBlockPos());
        Hitbox hitbox = carcass.hitbox(block);
        return hitbox == null ? Shapes.empty()
                : hitbox.extras(block.getValue(CarcassBlock.FACING)).getOrDefault(place(state), Shapes.empty());
    }

    /** Light and drawing read these from other threads, where the carcass may not be found. */
    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1;
    }

    /** No torch or rail holds on a carcass. */
    @Override
    public VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    /** Mobs walk around it. */
    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return isLeftover(context.getLevel(), context.getClickedPos());
    }

    /** Nothing is drawn, as with the carcass. INVISIBLE would also take away the bits that fly off when it is hit. */
    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        CarcassBlockEntity carcass = carcass(level, pos, state);
        return carcass == null ? ItemStack.EMPTY : carcass.state().toItem();
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return at(place(state).rotate(rotation));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        BlockPos place = place(state);
        return switch (mirror) {
            case NONE -> state;
            case LEFT_RIGHT -> at(new BlockPos(place.getX(), place.getY(), -place.getZ()));
            case FRONT_BACK -> at(new BlockPos(-place.getX(), place.getY(), place.getZ()));
        };
    }
}
