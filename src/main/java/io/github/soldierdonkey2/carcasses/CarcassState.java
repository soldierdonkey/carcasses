package io.github.soldierdonkey2.carcasses;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * What is saved on a carcass, in the world and as an item: the species, whether it has bled out, for how many ticks it
 * has been bleeding, the parts already gone, and the name of each look of this animal. A missing key means "not
 * started", and for a look its default. Parts and looks nobody knows are kept, so data from a newer version survives.
 */
public record CarcassState(ResourceLocation species, boolean drained, int bleed, Set<String> removed,
        Map<String, String> looks) {
    public static final CarcassState DEFAULT = fresh(new ResourceLocation(Carcasses.MOD_ID, "cow"));

    private static final String SPECIES = "Species";
    private static final String DRAINED = "Drained";
    private static final String BLEED = "Bleed";
    private static final String REMOVED = "Removed";
    private static final String LOOKS = "Looks";

    public CarcassState {
        removed = Collections.unmodifiableSet(new LinkedHashSet<>(removed));
        looks = Map.copyOf(looks);
    }

    public static CarcassState fresh(ResourceLocation species) {
        return new CarcassState(species, false, 0, Set.of(), Map.of());
    }

    public CarcassState withBleed(int ticks) {
        return new CarcassState(species, drained, ticks, removed, looks);
    }

    public CarcassState withDrained() {
        return new CarcassState(species, true, 0, removed, looks);
    }

    public CarcassState withRemoved(Collection<String> parts) {
        return new CarcassState(species, drained, bleed, new LinkedHashSet<>(parts), looks);
    }

    public CarcassState withLooks(Map<String, String> names) {
        return new CarcassState(species, drained, bleed, removed, names);
    }

    public static CarcassState read(CompoundTag tag) {
        Set<String> removed = new LinkedHashSet<>();
        ListTag list = tag.getList(REMOVED, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            removed.add(list.getString(i));
        }
        Map<String, String> looks = new HashMap<>();
        CompoundTag names = tag.getCompound(LOOKS);
        for (String look : names.getAllKeys()) {
            if (names.contains(look, Tag.TAG_STRING)) {
                looks.put(look, names.getString(look));
            }
        }
        return new CarcassState(species(tag), tag.getBoolean(DRAINED),
                Math.max(0, tag.getInt(BLEED)), removed, looks);
    }

    /** Only the species in saved data. */
    static ResourceLocation species(CompoundTag tag) {
        ResourceLocation species = tag.contains(SPECIES, Tag.TAG_STRING)
                ? ResourceLocation.tryParse(tag.getString(SPECIES)) : null;
        return species == null ? DEFAULT.species() : species;
    }

    public static CarcassState of(ItemStack stack) {
        CompoundTag tag = BlockItem.getBlockEntityData(stack);
        return tag == null ? DEFAULT : read(tag);
    }

    /**
     * Leaves out what has not started, but always writes the species: Forge ignores an update packet without data. The
     * parts are sorted, as items only stack when their lists are in the same order.
     */
    public void write(CompoundTag tag) {
        tag.putString(SPECIES, species.toString());
        if (drained) {
            tag.putBoolean(DRAINED, true);
        }
        if (bleed > 0) {
            tag.putInt(BLEED, bleed);
        }
        if (!removed.isEmpty()) {
            ListTag list = new ListTag();
            removed.stream().sorted().forEach(part -> list.add(StringTag.valueOf(part)));
            tag.put(REMOVED, list);
        }
        if (!looks.isEmpty()) {
            CompoundTag names = new CompoundTag();
            looks.forEach(names::putString);
            tag.put(LOOKS, names);
        }
    }

    /**
     * An untouched cow gets no tag, so that it stacks with one from a recipe, a loot table or a plain command. One
     * taken down while bleeding is untouched again. Looks are written in full, the default too, so that a later change
     * of the default doesn't change the carcasses there are.
     */
    public ItemStack toItem() {
        ItemStack stack = new ItemStack(Carcasses.CARCASS_ITEM.get());
        Species rules = SpeciesFiles.get(species);
        CarcassState saved = withBleed(0).withLooks(rules == null ? looks : rules.looks().complete(this));
        if (saved.equals(DEFAULT)) {
            return stack;
        }
        CompoundTag tag = new CompoundTag();
        saved.write(tag);
        BlockItem.setBlockEntityData(stack, Carcasses.CARCASS_ENTITY.get(), tag);
        return stack;
    }
}
