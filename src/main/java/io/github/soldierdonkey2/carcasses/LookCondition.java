package io.github.soldierdonkey2.carcasses;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSerializationContext;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Loot condition {@code carcasses:look}: the carcass that is cut has each of these looks, such as a black coat. */
record LookCondition(Map<String, String> looks) implements LootItemCondition {
    @Override
    public LootItemConditionType getType() {
        return Carcasses.LOOK_CONDITION.get();
    }

    @Override
    public Set<LootContextParam<?>> getReferencedContextParams() {
        return Set.of(LootContextParams.BLOCK_ENTITY);
    }

    @Override
    public boolean test(LootContext context) {
        return context.getParamOrNull(LootContextParams.BLOCK_ENTITY) instanceof CarcassBlockEntity carcass
                && looks.entrySet().stream()
                        .allMatch(look -> look.getValue().equals(Looks.of(carcass.state(), look.getKey())));
    }

    static final class Serializer implements net.minecraft.world.level.storage.loot.Serializer<LookCondition> {
        @Override
        public void serialize(JsonObject json, LookCondition condition, JsonSerializationContext context) {
            JsonObject looks = new JsonObject();
            condition.looks.forEach(looks::addProperty);
            json.add("looks", looks);
        }

        @Override
        public LookCondition deserialize(JsonObject json, JsonDeserializationContext context) {
            Map<String, String> looks = new HashMap<>();
            GsonHelper.getAsJsonObject(json, "looks").asMap()
                    .forEach((look, name) -> looks.put(look, GsonHelper.convertToString(name, look)));
            if (looks.isEmpty()) {
                throw new JsonParseException("carcasses:look needs a look");
            }
            return new LookCondition(Map.copyOf(looks));
        }
    }
}
