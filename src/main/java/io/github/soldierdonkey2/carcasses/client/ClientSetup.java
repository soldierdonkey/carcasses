package io.github.soldierdonkey2.carcasses.client;

import io.github.soldierdonkey2.carcasses.Carcasses;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Carcasses.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Carcasses.CARCASS_ENTITY.get(), context -> new CarcassRenderer());
    }

    @SubscribeEvent
    public static void reloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new CarcassLayouts());
    }

    @SubscribeEvent
    public static void models(ModelEvent.ModifyBakingResult event) {
        if (ModList.get().isLoaded("carryon")) {
            event.getModels().computeIfPresent(new ModelResourceLocation(Carcasses.CARCASS_ITEM.getId(), "inventory"),
                    (id, model) -> new CarryOnModel(model));
        }
    }
}
