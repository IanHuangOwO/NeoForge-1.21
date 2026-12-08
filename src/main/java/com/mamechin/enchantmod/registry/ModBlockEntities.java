package com.mamechin.enchantmod.registry;

import com.mamechin.enchantmod.blocks.pedestal.PedestalBlockEntity;
import com.mamechin.enchantmod.blocks.press.PrintingPressBlockEntity;
import com.mamechin.enchantmod.blocks.press.TemplateShelfBlockEntity;
import com.mamechin.enchantmod.blocks.cauldron.CauldronBlockEntity;
import com.mamechin.enchantmod.blocks.cauldron.CauldronSize;
import java.util.function.Supplier;

import com.mamechin.enchantmod.multiblock.altar.AltarCoreBlockEntity;

import com.mamechin.enchantmod.EnchantMod;
import com.mamechin.enchantmod.blocks.scribing.ScribingTableBlockEntity;
import com.mamechin.enchantmod.blocks.workbench.WorkbenchBlockEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, EnchantMod.MODID);

    public static final Supplier<BlockEntityType<CauldronBlockEntity>> SMALL_CAULDRON = BLOCK_ENTITIES.register("small_cauldron",
            () -> BlockEntityType.Builder.of((pos, state) -> new CauldronBlockEntity(ModBlockEntities.SMALL_CAULDRON.get(), CauldronSize.SMALL, pos, state),
                    ModBlocks.SMALL_CAULDRON.get()).build(null));

    /** Lives on the left half of the scribing table only. */
    public static final Supplier<BlockEntityType<WorkbenchBlockEntity>> WORKBENCH = BLOCK_ENTITIES.register("workbench",
            () -> BlockEntityType.Builder.of(WorkbenchBlockEntity::new, ModBlocks.WORKBENCH.get()).build(null));
    public static final Supplier<BlockEntityType<ScribingTableBlockEntity>> SCRIBING_TABLE = BLOCK_ENTITIES.register("scribing_table",
            () -> BlockEntityType.Builder.of(ScribingTableBlockEntity::new, ModBlocks.SCRIBING_TABLE.get()).build(null));

    public static final Supplier<BlockEntityType<com.mamechin.enchantmod.blocks.shelf.CreativeShelfBlockEntity>> CREATIVE_SHELF = BLOCK_ENTITIES.register("creative_bookshelf",
            () -> BlockEntityType.Builder.of(com.mamechin.enchantmod.blocks.shelf.CreativeShelfBlockEntity::new, ModBlocks.CREATIVE_BOOKSHELF.get()).build(null));
    public static final Supplier<BlockEntityType<PedestalBlockEntity>> PEDESTAL = BLOCK_ENTITIES.register("pedestal",
            () -> BlockEntityType.Builder.of(PedestalBlockEntity::new, ModBlocks.PEDESTAL.get()).build(null));

    public static final Supplier<BlockEntityType<TemplateShelfBlockEntity>> TEMPLATE_SHELF = BLOCK_ENTITIES.register("template_shelf",
            () -> BlockEntityType.Builder.of(TemplateShelfBlockEntity::new, ModBlocks.TEMPLATE_SHELF.get()).build(null));

    public static final Supplier<BlockEntityType<PrintingPressBlockEntity>> PRINTING_PRESS = BLOCK_ENTITIES.register("printing_press",
            () -> BlockEntityType.Builder.of(PrintingPressBlockEntity::new, ModBlocks.PRINTING_PRESS.get()).build(null));


    public static final Supplier<BlockEntityType<AltarCoreBlockEntity>> ALTAR_CORE = BLOCK_ENTITIES.register("altar_core",
            () -> BlockEntityType.Builder.of(AltarCoreBlockEntity::new, ModBlocks.ALTAR_CORES.stream().map(b -> b.get()).toArray(net.minecraft.world.level.block.Block[]::new)).build(null));

    private ModBlockEntities() {}
}
