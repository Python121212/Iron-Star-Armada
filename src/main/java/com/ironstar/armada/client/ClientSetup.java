package com.ironstar.armada.client;

import com.ironstar.armada.IronStarArmada;
import com.ironstar.armada.registry.ModRegistry;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * クライアント専用の初期化。
 */
@Mod.EventBusSubscriber(modid = IronStarArmada.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {

    private ClientSetup() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModRegistry.PHYSICS_BLOCK_ENTITY.get(),
                PhysicsBlockRenderer::new);
    }
}
