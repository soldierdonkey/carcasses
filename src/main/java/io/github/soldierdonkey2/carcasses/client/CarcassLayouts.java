package io.github.soldierdonkey2.carcasses.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import io.github.soldierdonkey2.carcasses.CarcassPose;
import io.github.soldierdonkey2.carcasses.Carcasses;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.IOException;
import java.io.Reader;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Loads {@code assets/<namespace>/carcasses/<path>.json}, the look of species {@code <namespace>:<path>}. */
final class CarcassLayouts extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new Gson();
    private static final ResourceLocation GORE =
            new ResourceLocation(Carcasses.MOD_ID, "textures/entity/gore.json");

    private static Map<ResourceLocation, Map<CarcassPose, CarcassMesh>> meshes = Map.of();
    private static final Set<Object> WARNED = new HashSet<>();

    CarcassLayouts() {
        super(GSON, "carcasses");
    }

    /** The mesh of a species, or null if it has no layout that works. In a pose that its layout lacks, it lies. */
    static CarcassMesh get(ResourceLocation species, CarcassPose pose) {
        Map<CarcassPose, CarcassMesh> poses = meshes.get(species);
        if (poses == null) {
            warnOnce(species, "[Carcasses] no carcass layout for {}, so it is not drawn", species);
            return null;
        }
        CarcassMesh mesh = poses.get(pose);
        if (mesh == null) { // an animal that can't be hung, such as a fish, needs only the lying pose
            warnOnce(List.of(species, pose), "[Carcasses] the layout of {} has no pose {}, so it is drawn lying", species,
                    pose.getSerializedName());
            return poses.get(CarcassPose.LYING);
        }
        return mesh;
    }

    /** Logs a warning about {@code what} the first time after each load, as drawing comes back to it every frame. */
    static void warnOnce(Object what, String message, Object... values) {
        if (WARNED.add(what)) {
            Carcasses.LOGGER.warn(message, values);
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources,
            ProfilerFiller profiler) {
        WARNED.clear();
        Map<ResourceLocation, Map<CarcassPose, CarcassMesh>> loaded = new HashMap<>();
        try (Reader reader = resources.openAsReader(GORE)) {
            JsonObject gore = GsonHelper.fromJson(GSON, reader, JsonObject.class);
            files.forEach((species, json) -> {
                try {
                    loaded.put(species, bake(species, CarcassLayout.parse(json, gore)));
                } catch (RuntimeException e) { // whatever is wrong with one file, the other species still load
                    Carcasses.LOGGER.error("[Carcasses] carcass layout {} skipped: {}", species, e.getMessage());
                }
            });
        } catch (IOException | JsonParseException e) {
            Carcasses.LOGGER.error("[Carcasses] no carcasses can be drawn: {} is unreadable", GORE, e);
        }
        meshes = Map.copyOf(loaded);
        Carcasses.LOGGER.info("[Carcasses] loaded {} carcass layouts", loaded.size());
    }

    private static Map<CarcassPose, CarcassMesh> bake(ResourceLocation species, CarcassLayout layout) {
        Map<CarcassPose, CarcassMesh> poses = new EnumMap<>(CarcassPose.class);
        for (CarcassPose pose : CarcassPose.values()) {
            if (layout.hasPose(pose)) {
                CarcassMesh mesh = layout.bake(pose);
                poses.put(pose, mesh);
                Carcasses.LOGGER.debug("[Carcasses] {} {}: {}", species, pose.getSerializedName(), mesh.describe());
            }
        }
        if (!poses.containsKey(CarcassPose.LYING)) {
            throw new JsonParseException("it has no lying pose");
        }
        return poses;
    }
}
