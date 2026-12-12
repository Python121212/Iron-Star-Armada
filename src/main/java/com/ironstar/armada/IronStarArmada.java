package com.ironstar.armada;

import com.ironstar.armada.block.PhysicsAssemblerBlock;
import com.ironstar.armada.physics.PhysicsManager;
import com.ironstar.armada.registry.ModRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

/**
 * Iron Star Armada - メインの Mod クラス。
 */
@Mod(IronStarArmada.MODID)
public class IronStarArmada {

    public static final String MODID = "ironstararmada";
    public static final Logger LOGGER = LogUtils.getLogger();

    /** クリエイティブタブ。 */
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final RegistryObject<CreativeModeTab> TAB = CREATIVE_TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.ironstararmada"))
                    .icon(() -> ModRegistry.PHYSICS_ASSEMBLER_ITEM.get().getDefaultInstance())
                    .displayItems((params, output) ->
                            output.accept(ModRegistry.PHYSICS_ASSEMBLER_ITEM.get()))
                    .build());

    public IronStarArmada() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModRegistry.BLOCKS.register(modBus);
        ModRegistry.ITEMS.register(modBus);
        ModRegistry.ENTITIES.register(modBus);
        CREATIVE_TABS.register(modBus);

        modBus.addListener(this::addCreative);

        MinecraftForge.EVENT_BUS.register(this);

        LOGGER.info("[Iron Star Armada] Mod が読み込まれました (Minecraft 1.20.1 / Forge)");
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModRegistry.PHYSICS_ASSEMBLER_ITEM);
        }
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        PhysicsManager.get().initialize();
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        var server = event.getServer();
        if (server == null) {
            return;
        }
        // 全ディメンションの物理ブロックを更新する
        for (var level : server.getAllLevels()) {
            PhysicsManager.get().tick(level);
        }
    }

    /**
     * 物理化されたブロックをたたく動作。
     * サーバー側で「左クリック」を受けたら、物理化済みなら力を加える。
     */
    @SubscribeEvent
    public void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        var level = event.getLevel();
        if (level.isClientSide) {
            return;
        }
        var state = level.getBlockState(event.getPos());
        if (state.getBlock() instanceof PhysicsAssemblerBlock assembler) {
            assembler.hitBlockState(level, event.getPos(), state, event.getEntity());
            // 通常の破壊をキャンセル（叩く動作として扱う）
            event.setCanceled(true);
        }
    }

    /**
     * 物理化済みブロックの座標にあるブロックが破壊されたら、
     * 物理ボディも破棄する（整合性維持）。
     */
    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            var physical = PhysicsManager.get().findByOrigin(serverLevel, event.getPos());
            if (physical != null) {
                PhysicsManager.get().removeBlock(serverLevel, physical);
            }
        }
    }
}
