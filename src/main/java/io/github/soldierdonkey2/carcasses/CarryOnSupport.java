package io.github.soldierdonkey2.carcasses;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import tschipp.carryon.common.carry.CarryOnData;
import tschipp.carryon.common.carry.CarryOnDataManager;
import tschipp.carryon.common.carry.PickupHandler;
import tschipp.carryon.common.config.ListHandler;

/**
 * Lets the mod Carry On move carcasses larger than a block. It knows only single blocks: it must take the carcass's own
 * block when an extra one is clicked, and ask for room before it puts one down. Only loaded if that mod is installed.
 */
final class CarryOnSupport {
    private CarryOnSupport() {}

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, CarryOnSupport::pickUp);
        MinecraftForge.EVENT_BUS.addListener(CarryOnSupport::putDown);
    }

    /** Before Carry On looks at the click itself. It decides whether the player may carry, and measures the distance. */
    private static void pickUp(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        BlockState state = level.getBlockState(event.getPos());
        if (!state.is(Carcasses.CARCASS_EXTRA.get()) || CarryOnDataManager.getCarryData(player).isCarrying()) {
            return;
        }
        CarcassBlockEntity carcass = CarcassExtraBlock.carcass(level, event.getPos(), state);
        if (carcass != null && PickupHandler.tryPickUpBlock(player, carcass.getBlockPos(), level,
                (block, pos) -> !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, block, player)))) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    /**
     * Carry On asks other mods before it places a block, while its place is still free. If this says no, the player goes
     * on carrying. One that is placed without asking, as when the player dies, is checked by
     * {@link CarcassBlockEntity#checkExtras}.
     */
    private static void putDown(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getPlacedBlock().canBeReplaced()) {
            return;
        }
        CarryOnData carried = CarryOnDataManager.getCarryData(player);
        if (!carried.isCarrying(CarryOnData.CarryType.BLOCK)
                || !(carried.getBlockEntity(event.getPos()) instanceof CarcassBlockEntity carcass)) {
            return;
        }
        // As Carry On turns it: like a block placed by hand, except that it keeps the pose, unless its config says not to.
        BlockState block = carried.getBlock().setValue(CarcassBlock.FACING, player.getDirection().getOpposite());
        if (ListHandler.isPropertyException(CarcassBlock.POSE)) {
            block = block.setValue(CarcassBlock.POSE, CarcassPose.LYING);
        }
        Hitbox hitbox = carcass.hitbox(block);
        Direction facing = block.getValue(CarcassBlock.FACING);
        if (hitbox != null && !CarcassItem.hasRoomToLie(hitbox, player.level(), event.getPos(), facing, player)) {
            event.setCanceled(true);
        }
    }
}
