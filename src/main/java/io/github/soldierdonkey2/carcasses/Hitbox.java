package io.github.soldierdonkey2.carcasses;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The space a carcass fills in one pose: one box, in the middle of its block. Where it reaches into the blocks around,
 * those become extra blocks ({@link CarcassExtraBlock}), each with its share of the box. A lying carcass stands on the
 * bottom of its block and reaches up, a hanging one hangs from the top and reaches down.
 */
public final class Hitbox {
    /** The largest side in pixels, so that it never reaches further than one block to a side, or two up or down. */
    static final int MOST = 48;
    static final int SIDE = 1;
    static final int HEIGHT = 2;
    /** Shares thinner than this, in pixels, are left out. */
    private static final double THIN = 0.01;

    /** The box for one direction. {@code extras} has the share of each extra block by its place from the carcass. */
    private record Turned(AABB bounds, VoxelShape own, Map<BlockPos, VoxelShape> extras) {}

    private final Turned northSouth;
    private final Turned eastWest;

    /** In pixels. The width is measured the way the carcass faces, the length across it. */
    Hitbox(double width, double height, double length, boolean hangs) {
        double bottom = hangs ? 16 - height : 0;
        northSouth = turned(length, bottom, height, width);
        eastWest = turned(width, bottom, height, length);
    }

    private static Turned turned(double x, double bottom, double height, double z) {
        AABB box = new AABB(8 - x / 2, bottom, 8 - z / 2, 8 + x / 2, bottom + height, 8 + z / 2);
        Map<BlockPos, VoxelShape> extras = new HashMap<>();
        VoxelShape own = Shapes.empty();
        for (BlockPos place : BlockPos.betweenClosed(-SIDE, -HEIGHT, -SIDE, SIDE, HEIGHT, SIDE)) {
            double minX = Math.max(box.minX - 16 * place.getX(), 0);
            double minY = Math.max(box.minY - 16 * place.getY(), 0);
            double minZ = Math.max(box.minZ - 16 * place.getZ(), 0);
            double maxX = Math.min(box.maxX - 16 * place.getX(), 16);
            double maxY = Math.min(box.maxY - 16 * place.getY(), 16);
            double maxZ = Math.min(box.maxZ - 16 * place.getZ(), 16);
            if (maxX - minX < THIN || maxY - minY < THIN || maxZ - minZ < THIN) {
                continue;
            }
            VoxelShape share = Block.box(minX, minY, minZ, maxX, maxY, maxZ);
            if (place.equals(BlockPos.ZERO)) {
                own = share;
            } else {
                extras.put(place.immutable(), share);
            }
        }
        AABB bounds = new AABB(box.minX / 16, box.minY / 16, box.minZ / 16, box.maxX / 16, box.maxY / 16,
                box.maxZ / 16);
        return new Turned(bounds, own, Map.copyOf(extras));
    }

    private Turned turned(Direction facing) {
        return facing.getAxis() == Direction.Axis.Z ? northSouth : eastWest;
    }

    /** Whether it needs extra blocks. */
    public boolean isLarge() {
        return !northSouth.extras.isEmpty();
    }

    /** The whole box, in blocks from the corner of the carcass's own block. */
    public AABB bounds(Direction facing) {
        return turned(facing).bounds;
    }

    /** The share of the carcass's own block. */
    VoxelShape own(Direction facing) {
        return turned(facing).own;
    }

    /** The share of each extra block, by its place from the carcass. */
    Map<BlockPos, VoxelShape> extras(Direction facing) {
        return turned(facing).extras;
    }

    /** Whether all extra blocks of a carcass at {@code pos} would be inside the world and are {@code free}. */
    boolean fits(Level level, BlockPos pos, Direction facing, Predicate<BlockPos> free) {
        return extras(facing).keySet().stream().map(pos::offset).allMatch(place -> level.isInWorldBounds(place)
                && level.getWorldBorder().isWithinBounds(place) && free.test(place));
    }

    /** Whether no player or other entity that stops blocks from being placed is in the way of any of it. */
    boolean isUnobstructed(Level level, BlockPos pos, Direction facing) {
        VoxelShape whole = isLarge() ? Shapes.create(bounds(facing)) : own(facing);
        return level.isUnobstructed(null, whole.move(pos.getX(), pos.getY(), pos.getZ()));
    }
}
