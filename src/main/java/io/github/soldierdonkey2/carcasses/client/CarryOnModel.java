package io.github.soldierdonkey2.carcasses.client;

import io.github.soldierdonkey2.carcasses.CarcassBlockEntity;
import io.github.soldierdonkey2.carcasses.CarryOnSupport;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.BakedModelWrapper;

import javax.annotation.Nullable;

/**
 * The item's model, if the mod Carry On is installed. That mod draws a carried block as a new item without any data,
 * which would be a whole cow. But first it asks for the item's model and says for whom, so the carcass this player
 * carries is looked up here and handed to {@link CarcassItemRenderer}.
 */
final class CarryOnModel extends BakedModelWrapper<BakedModel> {
    private final ItemOverrides overrides = new ItemOverrides() {
        @Nullable
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                @Nullable LivingEntity holder, int seed) {
            CarcassBlockEntity carcass = holder instanceof Player player && BlockItem.getBlockEntityData(stack) == null
                    ? CarryOnSupport.carried(player, player.blockPosition()) : null;
            // One taken down half-bled has to start again, so it looks unbled, as the item does.
            CarcassItemRenderer.get().carried(carcass == null ? null : carcass.state().withBleed(0));
            return originalModel.getOverrides().resolve(model, stack, level, holder, seed);
        }
    };

    CarryOnModel(BakedModel model) {
        super(model);
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }
}
