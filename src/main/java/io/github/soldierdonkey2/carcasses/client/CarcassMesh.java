package io.github.soldierdonkey2.carcasses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.soldierdonkey2.carcasses.CarcassState;
import io.github.soldierdonkey2.carcasses.Carcasses;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3fc;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * A carcass layout in one pose, as quads. They are in blocks, for a carcass facing north, with the origin at the
 * bottom centre of its block.
 */
final class CarcassMesh {
    static final RenderType GORE = RenderType.entityCutoutNoCull(
            new ResourceLocation(Carcasses.MOD_ID, "textures/entity/gore.png"));
    /** In texels. Keeps a face from picking up its neighbour in the texture along its edge. */
    private static final float EDGE = 0.02F;

    /** What must hold for a quad to be drawn. A null {@code drained} means either; bleeding counts as drained. */
    record When(Set<String> present, Set<String> gone, Boolean drained, List<LayoutLook.Test> looks) {
        /** Whether the whole, fresh animal shows it, with the first name of every look. */
        boolean holdsForWhole() {
            return gone.isEmpty() && !Boolean.TRUE.equals(drained)
                    && looks.stream().allMatch(LayoutLook.Test::holdsForFirst);
        }

        boolean holds(CarcassState state) {
            if (drained != null && drained != (state.drained() || state.bleed() > 0)) {
                return false;
            }
            for (String part : present) {
                if (state.removed().contains(part)) {
                    return false;
                }
            }
            if (!state.removed().containsAll(gone)) {
                return false;
            }
            for (LayoutLook.Test look : looks) {
                if (!look.holds(state)) {
                    return false;
                }
            }
            return true;
        }
    }

    /** A texture that quads are painted from, which may depend on a look, and the size its coordinates are given in. */
    record Paint(LayoutLook.Values<RenderType> type, float[] size) {}

    /** Quads with the same condition and tint (or null), 8 numbers a vertex: position, texture, normal. */
    private record Group(When when, @Nullable LayoutLook.Values<Integer> tint, float[] vertices) {}

    /** The quads of one texture. */
    private record Layer(LayoutLook.Values<RenderType> type, List<Group> groups) {}

    /** How large the mesh looks from one side, in blocks, and the point of it that is in the middle of what is seen. */
    record Seen(float size, Vector3f centre) {}

    private final List<Layer> layers;
    private final AABB bounds;

    private CarcassMesh(List<Layer> layers, AABB bounds) {
        this.layers = layers;
        this.bounds = bounds;
    }

    /**
     * Draws one batch for each texture that shows: hide, further textures, gore. The pose stack must be at the bottom
     * centre, turned to the facing.
     */
    void draw(CarcassState state, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        for (Layer layer : layers) {
            draw(layer, state, pose, buffers, light, overlay);
        }
    }

    private static void draw(Layer layer, CarcassState state, PoseStack pose, MultiBufferSource buffers, int light,
            int overlay) {
        VertexConsumer buffer = null;
        PoseStack.Pose last = pose.last();
        for (Group group : layer.groups) {
            if (!group.when.holds(state)) {
                continue;
            }
            if (buffer == null) {
                buffer = buffers.getBuffer(layer.type.of(state));
            }
            int tint = group.tint == null ? 0xFFFFFF : group.tint.of(state);
            int red = tint >> 16 & 255;
            int green = tint >> 8 & 255;
            int blue = tint & 255;
            float[] v = group.vertices;
            for (int i = 0; i < v.length; i += 8) {
                buffer.vertex(last.pose(), v[i], v[i + 1], v[i + 2]).color(red, green, blue, 255).uv(v[i + 3], v[i + 4])
                        .overlayCoords(overlay).uv2(light).normal(last.normal(), v[i + 5], v[i + 6], v[i + 7])
                        .endVertex();
            }
        }
    }

    /** How far the whole, fresh animal reaches, in blocks. */
    AABB bounds() {
        return bounds;
    }

    /**
     * Measures the whole, fresh animal as seen along z once {@code view} has turned it: its width or its height,
     * whichever is larger. Goes through every vertex, so keep the result.
     */
    Seen seen(Matrix3fc view) {
        Vector3f low = new Vector3f(Float.POSITIVE_INFINITY);
        Vector3f high = new Vector3f(Float.NEGATIVE_INFINITY);
        Vector3f point = new Vector3f();
        for (Layer layer : layers) {
            for (Group group : layer.groups) {
                if (!group.when.holdsForWhole()) {
                    continue;
                }
                for (int i = 0; i < group.vertices.length; i += 8) {
                    view.transform(point.set(group.vertices[i], group.vertices[i + 1], group.vertices[i + 2]));
                    low.min(point);
                    high.max(point);
                }
            }
        }
        float size = Math.max(high.x - low.x, high.y - low.y);
        if (!(size > 0 && size < Float.POSITIVE_INFINITY)) { // nothing shows when whole
            return new Seen(1, bounds.getCenter().toVector3f());
        }
        return new Seen(size, view.transformTranspose(low.add(high).mul(0.5F)));
    }

    /** Size of the whole, fresh animal, in pixels, to compare with tools/preview_layout.py. */
    String describe() {
        int quads = 0;
        for (Layer layer : layers) {
            for (Group group : layer.groups) {
                quads += group.when.holdsForWhole() ? group.vertices.length / 32 : 0;
            }
        }
        return String.format(Locale.ROOT, "%d quads, [%.1f %.1f %.1f] to [%.1f %.1f %.1f]", quads, bounds.minX * 16,
                bounds.minY * 16, bounds.minZ * 16, bounds.maxX * 16, bounds.maxY * 16, bounds.maxZ * 16);
    }

    static final class Builder {
        private final Map<Paint, List<Group>> layers = new LinkedHashMap<>();
        private AABB bounds;

        /** @param paints every texture, in the order they are drawn */
        Builder(List<Paint> paints) {
            paints.forEach(paint -> layers.put(paint, new ArrayList<>()));
        }

        /** Adds a quad given in pose space: pixels, with x and y pointing the other way than in blocks. */
        void add(Paint paint, When when, @Nullable LayoutLook.Values<Integer> tint, Vector3f[] corners,
                Vector3f normal, float[] uv) {
            float u = Math.signum(uv[2] - uv[0]) * EDGE;
            float v = Math.signum(uv[3] - uv[1]) * EDGE;
            float[] us = {uv[0] + u, uv[0] + u, uv[2] - u, uv[2] - u};
            float[] vs = {uv[1] + v, uv[3] - v, uv[3] - v, uv[1] + v};
            float[] vertices = new float[32];
            for (int i = 0; i < 4; i++) {
                float x = -corners[i].x / 16;
                float y = -corners[i].y / 16;
                float z = corners[i].z / 16;
                float[] vertex = {x, y, z, us[i] / paint.size[0], vs[i] / paint.size[1], -normal.x, -normal.y,
                        normal.z};
                System.arraycopy(vertex, 0, vertices, 8 * i, 8);
                if (when.holdsForWhole()) {
                    AABB point = new AABB(x, y, z, x, y, z);
                    bounds = bounds == null ? point : bounds.minmax(point);
                }
            }
            layers.get(paint).add(new Group(when, tint, vertices));
        }

        CarcassMesh build() {
            AABB size = bounds == null ? new AABB(0, 0, 0, 1, 1, 1) : bounds;
            return new CarcassMesh(layers.entrySet().stream()
                    .map(layer -> new Layer(layer.getKey().type, merge(layer.getValue()))).toList(), size);
        }

        /** Joins neighbours with the same condition and tint, so that they are looked up once. */
        private static List<Group> merge(List<Group> groups) {
            List<Group> merged = new ArrayList<>();
            int end;
            for (int start = 0; start < groups.size(); start = end) {
                Group first = groups.get(start);
                end = start;
                while (end < groups.size() && groups.get(end).when.equals(first.when)
                        && Objects.equals(groups.get(end).tint, first.tint)) {
                    end++;
                }
                float[] vertices = new float[32 * (end - start)];
                for (int i = start; i < end; i++) {
                    System.arraycopy(groups.get(i).vertices, 0, vertices, 32 * (i - start), 32);
                }
                merged.add(new Group(first.when, first.tint, vertices));
            }
            return List.copyOf(merged);
        }
    }
}
