package io.github.soldierdonkey2.carcasses;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.advancements.critereon.NbtPredicate;
import net.minecraft.commands.arguments.NbtPathArgument;
import net.minecraft.commands.arguments.NbtPathArgument.NbtPath;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * What a species file says about the looks of one animal, such as its {@code coat}, and about parts it may have lost
 * alive. A carcass keeps the name of each look, such as {@code black}; what the animal saves is only read when it dies.
 */
public record Looks(ResourceLocation species, Map<String, Look> looks, Map<String, Missing> startsWithout) {
    private static final Pattern NAME = Pattern.compile("[a-z0-9_]+");
    private static final Set<List<?>> WARNED = new HashSet<>();

    /**
     * Where the animal saves it, what to call each value, and the name for any other value. It is forgotten once
     * {@code part} is gone, if there is one.
     */
    record Look(NbtPath nbt, Map<String, String> names, String fallback, @Nullable String part) {
        /** What this look is on a carcass that saved it as {@code saved}, or null if its part is gone. */
        @Nullable
        String of(CarcassState state, @Nullable String saved) {
            if (part != null && state.removed().contains(part)) {
                return null;
            }
            return saved != null && names.containsValue(saved) ? saved : fallback;
        }
    }

    /** An animal with one of these values has already lost a part. */
    record Missing(NbtPath nbt, Set<String> values) {}

    /** What a look of a carcass is, for drawing and loot, or null if it has no such look. */
    @Nullable
    public static String of(CarcassState state, String look) {
        Species species = SpeciesFiles.get(state.species());
        Look known = species == null ? null : species.looks().looks().get(look);
        String saved = state.looks().get(look);
        return known == null ? saved : known.of(state, saved);
    }

    /** The carcass that this animal leaves. */
    CarcassState fresh(LivingEntity animal) {
        CarcassState state = CarcassState.fresh(species);
        if (looks.isEmpty() && startsWithout.isEmpty()) {
            return state;
        }
        CompoundTag tag = NbtPredicate.getEntityTagToCompare(animal);
        tag.putString("id", EntityType.getKey(animal.getType()).toString());
        Map<String, String> found = new HashMap<>();
        looks.forEach((name, look) -> found.put(name, name(name, look, tag)));
        Set<String> removed = new HashSet<>();
        startsWithout.forEach((part, missing) -> {
            String value = read(missing.nbt, tag);
            if (value != null && missing.values.contains(value)) {
                removed.add(part);
            }
        });
        return state.withLooks(found).withRemoved(removed);
    }

    private String name(String name, Look look, CompoundTag tag) {
        String value = read(look.nbt, tag);
        String known = value == null ? null : look.names.get(value);
        if (known != null) {
            return known;
        }
        if (WARNED.add(value == null ? List.of(species, name) : List.of(species, name, value))) {
            if (value == null) {
                Carcasses.LOGGER.warn("[Carcasses] {}: there is no {} for {}; using {}", species, look.nbt, name,
                        look.fallback);
            } else {
                Carcasses.LOGGER.warn("[Carcasses] {}: {} is {}, which has no name in {}; using {}", species, look.nbt,
                        value, name, look.fallback);
            }
        }
        return look.fallback;
    }

    /**
     * The looks to save on an item: with the default where one is missing, and without those whose part is gone, so
     * that equal carcasses stack. What nobody knows is kept.
     */
    Map<String, String> complete(CarcassState state) {
        if (looks.isEmpty()) {
            return state.looks();
        }
        Map<String, String> complete = new HashMap<>(state.looks());
        looks.forEach((name, look) -> {
            if (look.of(state, null) == null) {
                complete.remove(name);
            } else {
                complete.putIfAbsent(name, look.fallback);
            }
        });
        return complete;
    }

    // ---- what an animal saves ----

    /** A saved value as text, without its type, or null if there is none. */
    @Nullable
    private static String read(NbtPath path, CompoundTag tag) {
        if (path.countMatching(tag) == 0) {
            return null;
        }
        try {
            Tag value = path.get(tag).get(0);
            if (value instanceof NumericTag number) {
                long whole = number.getAsLong();
                return whole == number.getAsDouble() ? Long.toString(whole) : number.getAsNumber().toString();
            }
            return value instanceof StringTag ? value.getAsString() : null;
        } catch (CommandSyntaxException e) { // nothing there after all
            return null;
        }
    }

    // ---- reading ----

    /** @param parts every part that the cuts of the species take */
    static Looks parse(ResourceLocation species, JsonObject json, Set<String> parts) {
        Map<String, Look> looks = new HashMap<>();
        GsonHelper.getAsJsonObject(json, "looks", new JsonObject()).asMap().forEach((name, value) -> {
            check("looks", name);
            looks.put(name, look("looks: " + name, GsonHelper.convertToJsonObject(value, "looks: " + name), parts));
        });
        Map<String, Missing> missing = new HashMap<>();
        GsonHelper.getAsJsonObject(json, "starts_without", new JsonObject()).asMap().forEach((part, value) -> {
            checkPart("starts_without", part, parts);
            String where = "starts_without: " + part;
            JsonObject rule = GsonHelper.convertToJsonObject(value, where);
            missing.put(part, new Missing(path(where, rule), values(where, rule)));
        });
        return new Looks(species, Map.copyOf(looks), Map.copyOf(missing));
    }

    private static Look look(String where, JsonObject json, Set<String> parts) {
        NbtPath nbt = path(where, json);
        Map<String, String> names = new HashMap<>();
        object(where, json, "names").asMap().forEach((value, name) -> {
            String text = GsonHelper.convertToString(name, where + ": " + value);
            check(where, text);
            names.put(value, text);
        });
        if (names.isEmpty()) {
            throw new JsonParseException(where + ": names is empty");
        }
        String fallback = string(where, json, "default");
        if (!names.containsValue(fallback)) {
            throw new JsonParseException(where + ": the default '" + fallback + "' is not one of its names");
        }
        String part = json.has("part") ? string(where, json, "part") : null;
        if (part != null) {
            checkPart(where, part, parts);
        }
        return new Look(nbt, Map.copyOf(names), fallback, part);
    }

    private static Set<String> values(String where, JsonObject json) {
        Set<String> values = new HashSet<>();
        for (JsonElement value : GsonHelper.getAsJsonArray(json, "values", new JsonArray())) {
            if (!(value instanceof JsonPrimitive primitive) || primitive.isBoolean()) {
                throw new JsonParseException(where + ": use numbers or text; true and false are 1 and 0");
            }
            values.add(primitive.isNumber() && primitive.getAsDouble() == primitive.getAsLong()
                    ? Long.toString(primitive.getAsLong()) : primitive.getAsString());
        }
        if (values.isEmpty()) {
            throw new JsonParseException(where + ": values is missing or empty");
        }
        return Set.copyOf(values);
    }

    private static NbtPath path(String where, JsonObject json) {
        String text = string(where, json, "nbt");
        StringReader reader = new StringReader(text);
        try {
            NbtPath path = NbtPathArgument.nbtPath().parse(reader);
            if (!reader.canRead()) {
                return path;
            }
        } catch (CommandSyntaxException e) {
            throw new JsonParseException(where + ": '" + text + "' is no NBT path: " + e.getMessage());
        }
        throw new JsonParseException(where + ": '" + text + "' is no NBT path: '" + reader.getRemaining()
                + "' is left over");
    }

    private static void check(String where, String name) {
        if (!NAME.matcher(name).matches()) {
            throw new JsonParseException(where + ": '" + name + "' is no name; use a-z, 0-9 and _");
        }
    }

    private static void checkPart(String where, String part, Set<String> parts) {
        if (!parts.contains(part)) {
            throw new JsonParseException(where + ": no cut takes " + part);
        }
    }

    private static String string(String where, JsonObject json, String key) {
        if (!json.has(key)) {
            throw new JsonParseException(where + ": " + key + " is missing");
        }
        return GsonHelper.convertToString(json.get(key), where + ": " + key);
    }

    private static JsonObject object(String where, JsonObject json, String key) {
        if (!json.has(key)) {
            throw new JsonParseException(where + ": " + key + " is missing");
        }
        return GsonHelper.convertToJsonObject(json.get(key), where + ": " + key);
    }
}
