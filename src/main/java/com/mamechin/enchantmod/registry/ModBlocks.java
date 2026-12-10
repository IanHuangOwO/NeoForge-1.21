package com.mamechin.enchantmod.registry;

import com.mamechin.enchantmod.blocks.pedestal.PedestalBlock;
import com.mamechin.enchantmod.blocks.cauldron.CauldronTier0;
import com.mamechin.enchantmod.blocks.press.PrintingPressBlock;
import com.mamechin.enchantmod.blocks.scribing.ScribingTableBlock;
import com.mamechin.enchantmod.blocks.workbench.WorkbenchBlock;
import com.mamechin.enchantmod.blocks.press.TemplateShelfBlock;
import com.mamechin.enchantmod.multiblock.altar.AltarCoreBlock;
import com.mamechin.enchantmod.multiblock.altar.AltarPartBlock;
import com.mamechin.enchantmod.EnchantMod;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(EnchantMod.MODID);

    public static final DeferredBlock<WorkbenchBlock> WORKBENCH = BLOCKS.registerBlock("workbench",
            WorkbenchBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE).noOcclusion().lightLevel(state -> 5));
    // scribes books (author, 2026-12-08); the vanilla enchanting table's look and feel for now
    public static final DeferredBlock<ScribingTableBlock> SCRIBING_TABLE = BLOCKS.registerBlock("scribing_table",
            ScribingTableBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.ENCHANTING_TABLE));

    public static final DeferredBlock<CauldronTier0> SMALL_CAULDRON = BLOCKS.registerBlock("small_cauldron",
            CauldronTier0::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CAULDRON).sound(SoundType.CALCITE));

    public static final DeferredBlock<PedestalBlock> PEDESTAL = BLOCKS.registerBlock("pedestal",
            PedestalBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.ENCHANTING_TABLE).noOcclusion());

    public static final DeferredBlock<TemplateShelfBlock> TEMPLATE_SHELF = BLOCKS.registerBlock("template_shelf",
            TemplateShelfBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_BOOKSHELF).noOcclusion());

    /** Orichalcum (author, 2026-12-09): a metal; its raw block is made at the pedestal from a raw copper block and an empty tier 0 enchant cube (2026-12-10). */
    public static final DeferredBlock<net.minecraft.world.level.block.Block> ORICHALCUM_BLOCK = BLOCKS.registerSimpleBlock("orichalcum_block",
            BlockBehaviour.Properties.ofFullCopy(Blocks.GOLD_BLOCK));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> RAW_ORICHALCUM_BLOCK = BLOCKS.registerSimpleBlock("raw_orichalcum_block",
            BlockBehaviour.Properties.ofFullCopy(Blocks.RAW_GOLD_BLOCK));

    public static final DeferredBlock<PrintingPressBlock> PRINTING_PRESS = BLOCKS.registerBlock("printing_press",
            PrintingPressBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.ANVIL).noOcclusion());

    /** A formed altar core gives a faint light, the enchanting table's 7 like the pedestal (author, 2026-11-23). */
    private static final java.util.function.ToIntFunction<net.minecraft.world.level.block.state.BlockState> FORMED_GLOW = state -> state.getValue(com.mamechin.enchantmod.multiblock.Multiblock.FORMED) ? 7 : 0;

    /** The altar cores, tier 0 to 2 (author, 2026-12-06: one core per altar size; same texture for now). */
    public static final DeferredBlock<AltarCoreBlock> ALTAR_CORE_TIER0 = altarCore(0), ALTAR_CORE_TIER1 = altarCore(1), ALTAR_CORE_TIER2 = altarCore(2);
    public static final java.util.List<DeferredBlock<AltarCoreBlock>> ALTAR_CORES = java.util.List.of(ALTAR_CORE_TIER0, ALTAR_CORE_TIER1, ALTAR_CORE_TIER2);

    private static DeferredBlock<AltarCoreBlock> altarCore(int tier) {
        return BLOCKS.registerBlock("altar_core_tier" + tier, properties -> new AltarCoreBlock(tier, properties),
                BlockBehaviour.Properties.ofFullCopy(Blocks.GOLD_BLOCK).noOcclusion().lightLevel(FORMED_GLOW).pushReaction(PushReaction.BLOCK));
    }

    /** A shell or ring block inside a formed altar; no item, drops what it was. */
    public static final DeferredBlock<AltarPartBlock> ALTAR_PART = BLOCKS.registerBlock("altar_part",
            AltarPartBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).noOcclusion().pushReaction(PushReaction.BLOCK));

    /** Creative bookshelf: endless enchant power for debugging (author, 2026-12-06). */
    public static final DeferredBlock<com.mamechin.enchantmod.blocks.shelf.CreativeShelfBlock> CREATIVE_BOOKSHELF = BLOCKS.registerBlock("creative_bookshelf",
            com.mamechin.enchantmod.blocks.shelf.CreativeShelfBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_BOOKSHELF));

    private ModBlocks() {}
}
