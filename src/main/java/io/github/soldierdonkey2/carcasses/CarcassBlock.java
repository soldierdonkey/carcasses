package io.github.soldierdonkey2.carcasses;

import io.github.soldierdonkey2.carcasses.client.LargeCarcasses;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.client.extensions.common.IClientBlockExtensions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** A dead animal, lying or hanging. It faces the way its belly points. The model reaches outside the block. */
public class CarcassBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<CarcassPose> POSE = EnumProperty.create("pose", CarcassPose.class);

    /** For a species without a file, or where the block entity can't be read. */
    private static final VoxelShape LYING = box(0, 0, 0, 16, 12, 16);
    private static final VoxelShape HANGING = box(2, 0, 2, 14, 16, 14);

    public CarcassBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(POSE, CarcassPose.LYING));
    }

    /** Only called on the client. */
    @Override
    public void initializeClient(Consumer<IClientBlockExtensions> consumer) {
        consumer.accept(LargeCarcasses.BITS);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POSE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CarcassBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Hitbox hitbox = level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass ? carcass.hitbox(state) : null;
        if (hitbox != null) {
            return hitbox.own(state.getValue(FACING));
        }
        return state.getValue(POSE) == CarcassPose.HANGING ? HANGING : LYING;
    }

    /** Mobs try to walk over a carcass in one block, as over a slab, but around a larger one. */
    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        Hitbox hitbox = level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass ? carcass.hitbox(state) : null;
        return (hitbox == null || !hitbox.isLarge()) && super.isPathfindable(state, level, pos, type);
    }

    /** No carcass blocks light. The default asks for the shape, which light can't read from another thread. */
    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    /** Nor does it darken the corners of blocks beside it, even where it fills its block. */
    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1;
    }

    /** Turns a point given for a carcass facing north, in pixels, into a place in the world, as the renderer does. */
    static Vec3 toWorld(BlockPos pos, BlockState state, Vec3 point) {
        double turn = Math.toRadians(180 - state.getValue(FACING).toYRot());
        return Vec3.atBottomCenterOf(pos).add(point.scale(1 / 16.0).yRot((float) turn));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        return Butchering.use(state, level, pos, player, hand, hit);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (state.getValue(POSE) != CarcassPose.HANGING || !(level instanceof ServerLevel server)) {
            return null;
        }
        return createTickerHelper(type, Carcasses.CARCASS_ENTITY.get(),
                (world, pos, block, carcass) -> Butchering.tick(server, pos, block, carcass));
    }

    /** However it is broken, it gives itself back as it is, with what has been cut off still missing. */
    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof CarcassBlockEntity carcass
                ? List.of(carcass.state().toItem()) : List.of();
    }

    /** Falls when its support goes. Other neighbours don't matter, so one placed by command without a hook stays. */
    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        return side == Direction.UP && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(POSE) != CarcassPose.HANGING || level.getBlockState(pos.above()).is(Hanging.SUPPORTS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /**
     * The server has read the item's data by now, and adds the extra blocks. They are part of the same placing for other
     * mods, which can undo all of it. The client only takes over the data: it would show a whole, fresh carcass until
     * the server's arrives.
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
            ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass) {
            if (level instanceof ServerLevel server) {
                CarcassExtraBlock.fill(server, pos, state, carcass);
            } else {
                carcass.setState(CarcassState.of(stack));
            }
        }
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moving) {
        CarcassBlockEntity.placed(level, pos);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass) {
            carcass.checkExtras(level, state);
        }
    }

    /** However it goes, its extra blocks go with it. They drop nothing. Its data may already be gone here. */
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (!now.is(this)) {
            CarcassBlockEntity.settle(level, pos);
            CarcassExtraBlock.clear(level, pos, Map.of());
        }
        super.onRemove(state, level, pos, now, moving);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass ? carcass.state().toItem()
                : super.getCloneItemStack(level, pos, state);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
