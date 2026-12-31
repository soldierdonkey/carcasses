package io.github.soldierdonkey2.carcasses;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.OnDatapackSyncEvent;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public class CarcassBlockEntity extends BlockEntity {
    /** Every carcass in a loaded chunk on the server's side, to look at them again when the species files change. */
    private static final Set<CarcassBlockEntity> LOADED = Collections.newSetFromMap(new WeakHashMap<>());
    /**
     * Where a carcass was just placed and waits for its first check. A waiting tick doesn't tell: one that is asked for
     * while a chunk loads is saved with it if the chunk goes again before.
     */
    private static final Map<Level, Set<BlockPos>> PLACED = new WeakHashMap<>();

    private CarcassState state = CarcassState.DEFAULT;
    /** One of its extra blocks was taken away. Not saved: after a restart in between, the block is put back instead. */
    private boolean torn;

    public CarcassBlockEntity(BlockPos pos, BlockState block) {
        super(Carcasses.CARCASS_ENTITY.get(), pos, block);
    }

    public CarcassState state() {
        return state;
    }

    /** The space it fills with its block in this state, or null for a species without a working file. */
    @Nullable
    public Hitbox hitbox(BlockState block) {
        Species species = SpeciesFiles.get(state.species());
        return species == null || !block.hasProperty(CarcassBlock.POSE) ? null
                : species.hitboxes().get(block.getValue(CarcassBlock.POSE));
    }

    /** By a player, a command or another mod. Its data may only come after this, so its room is checked a tick later. */
    static void placed(Level level, BlockPos pos) {
        PLACED.computeIfAbsent(level, key -> new HashSet<>()).add(pos.immutable());
        level.scheduleTick(pos, Carcasses.CARCASS.get(), 1);
    }

    /** Returns whether it was just placed. From now on it counts as one that already stood here. */
    static boolean settle(Level level, BlockPos pos) {
        Set<BlockPos> placed = PLACED.get(level);
        return placed != null && placed.remove(pos);
    }

    /** An extra block was taken away, so all of it breaks on the next tick. */
    void tear() {
        torn = true;
        check();
    }

    /** Asks for {@link #checkExtras} on the next tick. It is asked for then, as blocks can't be changed while loading. */
    private void check() {
        if (level != null) {
            level.scheduleTick(worldPosition, Carcasses.CARCASS.get(), 1);
        }
    }

    /**
     * Makes sure that it has its extra blocks: just placed, loaded, or after its species changed. One that was just
     * placed, by whatever means, breaks if there is no room for them. One that stood here before stays as it is.
     */
    void checkExtras(ServerLevel level, BlockState block) {
        boolean placed = settle(level, worldPosition);
        boolean whole = !torn && (CarcassExtraBlock.fill(level, worldPosition, block, this) || !placed);
        torn = false;
        if (!whole) {
            level.destroyBlock(worldPosition, true);
        }
    }

    /** After {@code /reload}: a hitbox may have grown or shrunk, or its species may be gone or back. */
    static void speciesChanged(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            MinecraftServer server = event.getPlayerList().getServer();
            LOADED.removeIf(carcass -> carcass.isRemoved() || carcass.level == null
                    || carcass.level.getServer() != server);
            for (CarcassBlockEntity carcass : List.copyOf(LOADED)) {
                carcass.check();
            }
        }
    }

    /** Changes the state, saves it and sends it to players nearby. */
    public void setState(CarcassState state) {
        this.state = state;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** One more tick of bleeding. It is only marked to be saved: players need no count, only that it bleeds. */
    void countBleed() {
        state = state.withBleed(state.bleed() + 1);
        if (level != null) {
            level.blockEntityChanged(worldPosition);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        state = CarcassState.read(tag);
    }

    /**
     * Only a hanging carcass bleeds, so one laid down half-bled starts again. Carry On moves the data as it is, and
     * loads it before the block has its new pose, so this looks at the block in the world.
     */
    @Override
    public void onLoad() {
        super.onLoad();
        if (level == null || level.isClientSide) {
            return;
        }
        LOADED.add(this);
        Hitbox hitbox = hitbox(level.getBlockState(worldPosition));
        if (hitbox != null && hitbox.isLarge()) {
            check();
        }
        if (state.bleed() > 0
                && level.getBlockState(worldPosition).getOptionalValue(CarcassBlock.POSE).orElse(null)
                        == CarcassPose.LYING) {
            setState(state.withBleed(0));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        state.write(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The model reaches out of its own block: down by up to two blocks, for {@link Species#MAX_ROOM}. */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(2);
    }
}
