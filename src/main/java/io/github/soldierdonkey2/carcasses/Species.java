package io.github.soldierdonkey2.carcasses;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * What the data file of a species says: which animal leaves the carcass, what it replaces, how it is hung, bled
 * and cut up, and how one animal can look different from the next. The format is in the README. Points are in pixels
 * from the bottom centre of the block, for a carcass facing north.
 */
public record Species(ResourceLocation id, Predicate<EntityType<?>> entity, Predicate<ItemStack> replaces,
        int stackSize, Map<CarcassPose, Hitbox> hitboxes, int hangingRoom, Optional<Bleeding> bleeding,
        Map<CarcassPose, List<Cut>> cuts, Looks looks) {
    public static final int MIN_STACK = 8;
    public static final int MAX_STACK = 16;
    /**
     * The most blocks a species can need below its support. For more, enlarge the box in which
     * {@link CarcassBlockEntity} says it is drawn, and add a message to the language file: it has one for each number.
     */
    public static final int MAX_ROOM = 3;
    private static final int DEFAULT_ROOM = 2;

    /** Bleeding out takes {@code ticks} once started with one of the tools. It drips from {@code wound}. */
    public record Bleeding(List<TagKey<Item>> tools, int ticks, Vec3 wound) {
        boolean isTool(ItemStack stack) {
            return tools.stream().anyMatch(stack::is);
        }
    }

    /**
     * One click: the parts it takes, what must be gone first, whether it needs no bleeding, its tools, the loot table
     * rolled once, and the effects file with its sound and blood.
     */
    public record Cut(Set<String> parts, Set<String> after, boolean beforeBleeding, List<TagKey<Item>> tools,
            ResourceLocation lootTable, ResourceLocation effects, Map<CarcassPose, Vec3> wounds) {
        boolean isPossible(Set<String> removed) {
            return !removed.containsAll(parts) && removed.containsAll(after);
        }

        boolean isTool(ItemStack stack) {
            return tools.stream().anyMatch(stack::is);
        }
    }

    boolean canHang() {
        return hitboxes.containsKey(CarcassPose.HANGING);
    }

    /** The cuts possible on this carcass. Until it has bled out, only those that are allowed before. */
    List<Cut> possible(CarcassPose pose, CarcassState state) {
        boolean bled = state.drained() || bleeding.isEmpty();
        return cuts.get(pose).stream().filter(cut -> (bled || cut.beforeBleeding()) && cut.isPossible(state.removed()))
                .toList();
    }

    boolean isUsedUp(CarcassPose pose, Set<String> removed) {
        return cuts.get(pose).stream().allMatch(cut -> removed.containsAll(cut.parts()));
    }

    /** The effects files that its cuts name, each once. */
    Stream<ResourceLocation> cutEffects() {
        return cuts.values().stream().flatMap(List::stream).map(Cut::effects).distinct();
    }

    static Species parse(ResourceLocation id, JsonObject json) {
        Map<CarcassPose, Vec3> middles = new EnumMap<>(CarcassPose.class);
        Map<CarcassPose, Hitbox> hitboxes = new EnumMap<>(CarcassPose.class);
        double hangingHeight = 0;
        JsonObject sizes = GsonHelper.getAsJsonObject(json, "hitbox", new JsonObject());
        for (CarcassPose pose : CarcassPose.values()) {
            boolean lying = pose == CarcassPose.LYING;
            double[] size = lying ? new double[] {16, 12} : new double[] {16, 16};
            if (sizes.has(pose.getSerializedName())) {
                size = size(id, sizes, pose.getSerializedName());
            }
            double height = size[1];
            middles.put(pose, new Vec3(0, lying ? height / 2 : 16 - height / 2, 0));
            if (lying || sizes.has(pose.getSerializedName())) {
                hitboxes.put(pose, new Hitbox(size[0], height, size.length > 2 ? size[2] : size[0], !lying));
                hangingHeight = lying ? 0 : height;
            }
        }
        if (json.has("bleeding") && !hitboxes.containsKey(CarcassPose.HANGING)) {
            throw new JsonParseException("bleeding needs a hanging hitbox, as only a hanging carcass bleeds");
        }
        if (json.has("hanging_room") && !hitboxes.containsKey(CarcassPose.HANGING)) {
            Carcasses.LOGGER.warn("[Carcasses] {}: hanging_room does nothing, as it can't be hung without a hanging "
                    + "hitbox", id);
        }
        List<Predicate<ItemStack>> replaces = new ArrayList<>();
        for (JsonElement item : GsonHelper.getAsJsonArray(json, "replaces", new JsonArray())) {
            Predicate<Item> matches = match(id, BuiltInRegistries.ITEM, GsonHelper.convertToString(item, "item"));
            replaces.add(stack -> matches.test(stack.getItem()));
        }
        Map<CarcassPose, List<Cut>> cuts = cuts(json, middles);
        Looks looks = Looks.parse(id, json, parts(cuts.get(CarcassPose.LYING)));
        if (json.has("bleeding")) {
            warnOfLateCuts(id, cuts.values(), looks.startsWithout().keySet());
        }
        return new Species(id, match(id, BuiltInRegistries.ENTITY_TYPE, GsonHelper.getAsString(json, "entity")),
                stack -> replaces.stream().anyMatch(item -> item.test(stack)),
                limited(id, json, "stack_size", MAX_STACK, MIN_STACK, MAX_STACK), Map.copyOf(hitboxes),
                room(id, json, hangingHeight),
                bleeding(json, middles.get(CarcassPose.HANGING)), cuts, looks);
    }

    /** The room it asks for, but never less than its hanging hitbox takes. */
    private static int room(ResourceLocation id, JsonObject json, double hangingHeight) {
        int room = limited(id, json, "hanging_room", DEFAULT_ROOM, 1, MAX_ROOM);
        int needed = Mth.ceil(hangingHeight / 16);
        if (room >= needed) {
            return room;
        }
        if (json.has("hanging_room")) {
            Carcasses.LOGGER.warn("[Carcasses] {}: its hanging hitbox takes more than hanging_room {}, using {}", id,
                    room, needed);
        }
        return needed;
    }

    /** Width, height and maybe length of a hitbox. One out of range gives a warning and is brought into range. */
    private static double[] size(ResourceLocation id, JsonObject sizes, String pose) {
        double[] size = numbers(sizes, pose, 2, 3);
        boolean fits = true;
        for (int i = 0; i < size.length; i++) {
            double wanted = size[i];
            size[i] = Mth.clamp(wanted, 1, Hitbox.MOST);
            fits &= size[i] == wanted;
        }
        if (!fits) {
            Carcasses.LOGGER.warn("[Carcasses] {}: hitbox {} {} is not from 1 to {}, using {}", id, pose,
                    sizes.get(pose), (int) Hitbox.MOST, Arrays.toString(size));
        }
        return size;
    }

    /** A whole number from {@code min} to {@code max}. Any other number gives a warning and is brought into range. */
    private static int limited(ResourceLocation id, JsonObject json, String key, int fallback, int min, int max) {
        double wanted = GsonHelper.getAsDouble(json, key, fallback);
        int number = (int) Mth.clamp(wanted, min, max);
        if (number != wanted) {
            Carcasses.LOGGER.warn("[Carcasses] {}: {} {} is not a whole number from {} to {}, using {}", id, key,
                    json.get(key), min, max, number);
        }
        return number;
    }

    private static Optional<Bleeding> bleeding(JsonObject json, Vec3 middle) {
        if (!json.has("bleeding")) {
            return Optional.empty();
        }
        JsonObject bleeding = GsonHelper.getAsJsonObject(json, "bleeding");
        float seconds = GsonHelper.getAsFloat(bleeding, "seconds");
        if (seconds < 0) {
            throw new JsonParseException("bleeding: seconds is below 0");
        }
        return Optional.of(new Bleeding(toolTags(bleeding), Math.round(seconds * 20),
                point(bleeding, "wound", middle)));
    }

    private static Map<CarcassPose, List<Cut>> cuts(JsonObject json, Map<CarcassPose, Vec3> middles) {
        if (json.has("cuts") == json.has("lying")) {
            throw new JsonParseException("it needs either cuts, or lying and hanging");
        }
        String lyingKey = json.has("cuts") ? "cuts" : "lying";
        List<Cut> lying = cuts(json, lyingKey, middles);
        List<Cut> hanging = json.has("hanging") && !json.has("cuts") ? cuts(json, "hanging", middles) : lying;
        if (!parts(lying).equals(parts(hanging))) {
            throw new JsonParseException("lying and hanging don't name the same parts");
        }
        return Map.of(CarcassPose.LYING, lying, CarcassPose.HANGING, hanging);
    }

    private static List<Cut> cuts(JsonObject json, String key, Map<CarcassPose, Vec3> middles) {
        List<Cut> cuts = new ArrayList<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, key)) {
            JsonObject cut = GsonHelper.convertToJsonObject(element, "cut");
            JsonObject wound = GsonHelper.getAsJsonObject(cut, "wound", new JsonObject());
            Map<CarcassPose, Vec3> wounds = new EnumMap<>(CarcassPose.class);
            for (CarcassPose pose : CarcassPose.values()) {
                wounds.put(pose, point(wound, pose.getSerializedName(), middles.get(pose)));
            }
            cuts.add(new Cut(strings(GsonHelper.getAsJsonArray(cut, "parts")),
                    strings(GsonHelper.getAsJsonArray(cut, "after", new JsonArray())),
                    flag(cut, "before_bleeding", false), toolTags(cut),
                    new ResourceLocation(GsonHelper.getAsString(cut, "loot_table")),
                    cut.has("effects") ? new ResourceLocation(GsonHelper.getAsString(cut, "effects"))
                            : CarcassEffects.DEFAULT,
                    Map.copyOf(wounds)));
        }
        check(key, cuts);
        return List.copyOf(cuts);
    }

    /** Every part must be in exactly one cut, and the cuts must be able to take the whole carcass apart. */
    private static void check(String key, List<Cut> cuts) {
        if (cuts.isEmpty()) {
            throw new JsonParseException(key + ": there are no cuts");
        }
        Set<String> known = new HashSet<>();
        for (Cut cut : cuts) {
            if (cut.parts().isEmpty()) {
                throw new JsonParseException(key + ": a cut takes no parts");
            }
            for (String part : cut.parts()) {
                if (!known.add(part)) {
                    throw new JsonParseException(key + ": " + part + " is in two cuts");
                }
            }
        }
        for (Cut cut : cuts) {
            for (String part : cut.after()) {
                if (!known.contains(part)) {
                    throw new JsonParseException(key + ": no cut takes " + part + ", which is in an after list");
                }
            }
        }
        if (!reach(cuts, Set.of()).equals(known)) {
            throw new JsonParseException(key + ": the after lists never let every part be cut");
        }
    }

    /** What is gone in the end if only these cuts are made, on a carcass that starts without {@code gone}. */
    private static Set<String> reach(List<Cut> cuts, Set<String> gone) {
        Set<String> removed = new HashSet<>(gone);
        boolean progress = true;
        while (progress) {
            progress = false;
            for (Cut cut : cuts) {
                if (cut.isPossible(removed)) {
                    removed.addAll(cut.parts());
                    progress = true;
                }
            }
        }
        return removed;
    }

    /** {@code before_bleeding} does nothing if the cut waits for one that isn't allowed then. */
    private static void warnOfLateCuts(ResourceLocation id, Collection<List<Cut>> lists, Set<String> lostAlive) {
        for (List<Cut> cuts : Set.copyOf(lists)) {
            List<Cut> early = cuts.stream().filter(Cut::beforeBleeding).toList();
            Set<String> gone = reach(early, lostAlive);
            for (Cut cut : early) {
                if (!gone.containsAll(cut.after())) {
                    Carcasses.LOGGER.warn("[Carcasses] {}: {} can't be cut before bleeding, as its after list needs a "
                            + "cut without before_bleeding", id, String.join("+", new TreeSet<>(cut.parts())));
                }
            }
        }
    }

    private static Set<String> parts(List<Cut> cuts) {
        Set<String> parts = new HashSet<>();
        cuts.stream().map(Cut::parts).forEach(parts::addAll);
        return parts;
    }

    private static Set<String> strings(JsonArray array) {
        Set<String> strings = new LinkedHashSet<>();
        array.forEach(element -> strings.add(GsonHelper.convertToString(element, "part")));
        return Set.copyOf(strings);
    }

    private static List<TagKey<Item>> toolTags(JsonObject json) {
        List<TagKey<Item>> tags = new ArrayList<>();
        for (JsonElement tag : GsonHelper.getAsJsonArray(json, "tool_tags")) {
            tags.add(TagKey.create(Registries.ITEM, new ResourceLocation(GsonHelper.convertToString(tag, "tag"))));
        }
        return List.copyOf(tags);
    }

    /** Checked, as the game reads "yes" and 1 as false. */
    static boolean flag(JsonObject json, String key, boolean fallback) {
        if (!json.has(key)) {
            return fallback;
        }
        if (!GsonHelper.isBooleanValue(json, key)) {
            throw new JsonParseException(key + " must be true or false, not " + json.get(key));
        }
        return json.get(key).getAsBoolean();
    }

    private static Vec3 point(JsonObject json, String key, Vec3 fallback) {
        if (!json.has(key)) {
            return fallback;
        }
        double[] point = numbers(json, key, 3, 3);
        return new Vec3(point[0], point[1], point[2]);
    }

    private static double[] numbers(JsonObject json, String key, int least, int most) {
        JsonArray array = GsonHelper.getAsJsonArray(json, key);
        if (array.size() < least || array.size() > most) {
            throw new JsonParseException(key + " needs " + (least == most ? "" : least + " or ") + most + " numbers");
        }
        double[] numbers = new double[array.size()];
        for (int i = 0; i < numbers.length; i++) {
            numbers[i] = GsonHelper.convertToDouble(array.get(i), key);
        }
        return numbers;
    }

    /** Matches an ID, or the entries of a {@code #tag}. */
    private static <T> Predicate<T> match(ResourceLocation species, Registry<T> registry, String name) {
        if (name.startsWith("#")) {
            TagKey<T> tag = TagKey.create(registry.key(), new ResourceLocation(name.substring(1)));
            return entry -> registry.wrapAsHolder(entry).is(tag);
        }
        ResourceLocation wanted = new ResourceLocation(name);
        if (!registry.containsKey(wanted)) {
            Carcasses.LOGGER.warn("[Carcasses] {}: there is no {} in {}", species, wanted,
                    registry.key().location());
        }
        return entry -> wanted.equals(registry.getKey(entry));
    }
}
