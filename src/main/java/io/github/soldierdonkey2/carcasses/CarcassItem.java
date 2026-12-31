package io.github.soldierdonkey2.carcasses;

import io.github.soldierdonkey2.carcasses.client.CarcassItemRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.function.Consumer;

/** A carcass as an item. Its state is in {@code BlockEntityTag}, which vanilla copies to the block when placed. */
public class CarcassItem extends BlockItem {
    public CarcassItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** Named after the species, e.g. {@code carcass.carcasses.cow}. */
    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(nameKey(CarcassState.of(stack).species()));
    }

    private static String nameKey(ResourceLocation species) {
        return "carcass." + species.getNamespace() + "." + species.getPath().replace('/', '.');
    }

    /**
     * Tells apart stacks that look alike but don't merge. A look has a line if the language file has a name for it. If
     * it has a name for every part that is gone, those are shown, and otherwise that the carcass was cut.
     */
    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        CarcassState state = CarcassState.of(stack);
        String name = nameKey(state.species());
        List<String> keys = new ArrayList<>();
        for (String look : new TreeSet<>(state.looks().keySet())) {
            String key = name + "." + look + "." + Looks.of(state, look);
            if (Language.getInstance().has(key)) {
                keys.add(key);
            }
        }
        if (state.drained()) {
            keys.add("carcasses.tooltip.drained");
        }
        List<String> gone = state.removed().stream().sorted().map(part -> name + ".without." + part).toList();
        keys.addAll(gone.stream().allMatch(Language.getInstance()::has) ? gone : List.of("carcasses.tooltip.cut"));
        keys.forEach(key -> lines.add(Component.translatable(key).withStyle(ChatFormatting.GRAY)));
    }

    /** All of it needs room, not only its own block. What is in the way is named, as it may be out of sight. */
    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        if (!super.canPlace(context, state)) {
            return false;
        }
        Species species = SpeciesFiles.get(CarcassState.of(context.getItemInHand()).species());
        return species == null || hasRoomToLie(species.hitboxes().get(CarcassPose.LYING), context.getLevel(),
                context.getClickedPos(), state.getValue(CarcassBlock.FACING), context.getPlayer());
    }

    /** Whether a carcass can be laid down here. If blocks are in the way, the player is told. */
    static boolean hasRoomToLie(Hitbox hitbox, Level level, BlockPos pos, Direction facing, @Nullable Player player) {
        if (!hitbox.isLarge()) {
            return true;
        }
        if (!hitbox.fits(level, pos, facing, place -> CarcassExtraBlock.isFree(level, place))) {
            if (player != null && !level.isClientSide) {
                player.displayClientMessage(Component.translatable("carcasses.lay.no_space"), true);
            }
            return false;
        }
        return hitbox.isUnobstructed(level, pos, facing);
    }

    /** Asked for very often, so it only reads the species. */
    @Override
    public int getMaxStackSize(ItemStack stack) {
        CompoundTag tag = getBlockEntityData(stack);
        Species species = SpeciesFiles.get(tag == null ? CarcassState.DEFAULT.species() : CarcassState.species(tag));
        return species == null ? super.getMaxStackSize(stack) : species.stackSize();
    }

    /** Runs before the support's own click, as Butchery's hook may answer every click itself. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return Hanging.use(stack, context);
    }

    /** Only called on the client. */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return CarcassItemRenderer.get();
            }
        });
    }
}
