package com.mamechin.enchantmod.registry;

import com.mamechin.enchantmod.blocks.altar.AltarBlock;
import com.mamechin.enchantmod.blocks.cauldron.CauldronTier0;
import com.mamechin.enchantmod.blocks.press.PrintingPressBlock;
import com.mamechin.enchantmod.blocks.scribing.ScribingTableBlock;
import com.mamechin.enchantmod.blocks.press.TemplateShelfBlock;
import com.mamechin.enchantmod.multiblock.sphere.SphereCoreBlock;
import com.mamechin.enchantmod.multiblock.sphere.SpherePartBlock;
import com.mamechin.enchantmod.EnchantMod;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(EnchantMod.MODID);

    public static final DeferredBlock<ScribingTableBlock> SCRIBING_TABLE = BLOCKS.registerBlock("scribing_table",
            ScribingTableBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE).noOcclusion().lightLevel(state -> 5));

    public static final DeferredBlock<CauldronTier0> SMALL_CAULDRON = BLOCKS.registerBlock("small_cauldron",
            CauldronTier0::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CAULDRON).sound(SoundType.CALCITE));

    public static final DeferredBlock<AltarBlock> ALTAR = BLOCKS.registerBlock("altar",
            AltarBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.ENCHANTING_TABLE).noOcclusion());

    public static final DeferredBlock<TemplateShelfBlock> TEMPLATE_SHELF = BLOCKS.registerBlock("template_shelf",
            TemplateShelfBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_BOOKSHELF).noOcclusion());

    public static final DeferredBlock<PrintingPressBlock> PRINTING_PRESS = BLOCKS.registerBlock("printing_press",
            PrintingPressBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.ANVIL).noOcclusion());

    /** A formed sphere core gives a faint light, the enchanting table's 7 like the altar (author, 2026-11-23). */
    private static final java.util.function.ToIntFunction<net.minecraft.world.level.block.state.BlockState> FORMED_GLOW = state -> state.getValue(com.mamechin.enchantmod.multiblock.Multiblock.FORMED) ? 7 : 0;

    /** The Armillary cores, tier 0 to 2 (author, 2026-12-06: one core per sphere size; same texture for now). */
    public static final DeferredBlock<SphereCoreBlock> SPHERE_CORE_TIER0 = sphereCore(0), SPHERE_CORE_TIER1 = sphereCore(1), SPHERE_CORE_TIER2 = sphereCore(2);
    public static final java.util.List<DeferredBlock<SphereCoreBlock>> SPHERE_CORES = java.util.List.of(SPHERE_CORE_TIER0, SPHERE_CORE_TIER1, SPHERE_CORE_TIER2);

    private static DeferredBlock<SphereCoreBlock> sphereCore(int tier) {
        return BLOCKS.registerBlock("sphere_core_tier" + tier, properties -> new SphereCoreBlock(tier, properties),
                BlockBehaviour.Properties.ofFullCopy(Blocks.GOLD_BLOCK).noOcclusion().lightLevel(FORMED_GLOW).pushReaction(PushReaction.BLOCK));
    }

    /** A shell or ring block inside a formed sphere; no item, drops what it was. */
    public static final DeferredBlock<SpherePartBlock> SPHERE_PART = BLOCKS.registerBlock("sphere_part",
            SpherePartBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).noOcclusion().pushReaction(PushReaction.BLOCK));

    /** Creative bookshelf: endless enchant power for debugging (author, 2026-12-06). */
    public static final DeferredBlock<com.mamechin.enchantmod.blocks.shelf.CreativeShelfBlock> CREATIVE_BOOKSHELF = BLOCKS.registerBlock("creative_bookshelf",
            com.mamechin.enchantmod.blocks.shelf.CreativeShelfBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_BOOKSHELF));

    private ModBlocks() {}
}
