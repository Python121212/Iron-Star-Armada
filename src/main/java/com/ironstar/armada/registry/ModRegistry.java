package com.ironstar.armada.registry;

import com.ironstar.armada.IronStarArmada;
import com.ironstar.armada.block.PhysicsAssemblerBlock;
import com.ironstar.armada.entity.PhysicsBlockEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Mod のブロック・アイテム・エンティティの登録。
 */
public final class ModRegistry {

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, IronStarArmada.MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, IronStarArmada.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, IronStarArmada.MODID);

    /** 物理アセンブラー（金属フレーム＋木の板）。 */
    public static final RegistryObject<Block> PHYSICS_ASSEMBLER = BLOCKS.register(
            "physics_assembler",
            () -> new PhysicsAssemblerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0f, 12.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()));

    public static final RegistryObject<Item> PHYSICS_ASSEMBLER_ITEM = ITEMS.register(
            "physics_assembler",
            () -> new BlockItem(PHYSICS_ASSEMBLER.get(), new Item.Properties()));

    /** 物理化されたブロックを表示するエンティティ。 */
    public static final RegistryObject<EntityType<PhysicsBlockEntity>> PHYSICS_BLOCK_ENTITY =
            ENTITIES.register("physics_block", () -> EntityType.Builder
                    .<PhysicsBlockEntity>of(PhysicsBlockEntity::new, MobCategory.MISC)
                    .sized(1.0f, 1.0f)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build(IronStarArmada.MODID + ":physics_block"));

    private ModRegistry() {
    }
}
