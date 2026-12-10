package com.mamechin.enchantmod.registry;


import com.mamechin.enchantmod.EnchantMod;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, EnchantMod.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ENCHANTMOD_TAB = TABS.register("enchantmod_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.enchantmod"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> ModItems.RESEARCH_HANDBOOK.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(ModItems.QUILL_TIER0.get());
                output.accept(ModItems.QUILL_TIER1.get());
                output.accept(ModItems.QUILL_TIER2.get());
                output.accept(ModItems.QUILL_CREATIVE.get());
                output.accept(ModItems.LAPIS_DUST.get());
                output.accept(ModItems.ORICHALCUM_INGOT.get());
                output.accept(ModItems.ORICHALCUM_BLOCK.get());
                output.accept(ModItems.RAW_ORICHALCUM.get());
                output.accept(ModItems.RAW_ORICHALCUM_BLOCK.get());
                output.accept(ModItems.INKWELL_TIER0.get());
                output.accept(ModItems.INKWELL_TIER1.get());
                output.accept(ModItems.INKWELL_TIER2.get());
                output.accept(ModFluids.LIQUID_OF_ENCHANTING.bucket().get());
                output.accept(ModFluids.INK_TIER0.bucket().get());
                output.accept(ModFluids.INK_TIER1.bucket().get());
                output.accept(ModFluids.INK_TIER2.bucket().get());
                output.accept(ModItems.WORKBENCH.get());
                output.accept(ModItems.SCRIBING_TABLE.get());
                output.accept(ModItems.ENCHANT_TEMPLATE.get());
                output.accept(ModItems.RESEARCH_HANDBOOK.get());
                output.accept(ModItems.SMALL_CAULDRON.get());
                output.accept(ModItems.PEDESTAL.get());
                output.accept(ModItems.ALTAR_CORE_TIER0.get());
                output.accept(ModItems.ALTAR_CORE_TIER1.get());
                output.accept(ModItems.ALTAR_CORE_TIER2.get());
                output.accept(ModItems.CREATIVE_BOOKSHELF.get());
                output.accept(ModItems.ALLAY_CAPSULE.get());
                output.accept(com.mamechin.enchantmod.items.allay.AllayCapsule.filled(ModItems.ALLAY_CAPSULE.get()));
                com.mamechin.enchantmod.items.yggdrasil.YggdrasilItem.stages(ModItems.YGGDRASIL.get()).forEach(output::accept);
                output.accept(ModItems.BOOK_TIER1.get());
                output.accept(ModItems.BOOK_TIER2.get());
                output.accept(ModItems.ENCHANTED_BOOK_TIER1.get());
                output.accept(ModItems.ENCHANTED_BOOK_TIER2.get());
                output.accept(ModItems.TEMPLATE_SHELF.get());
                output.accept(ModItems.PRINTING_PRESS.get());
                output.accept(ModItems.ENCHANT_CUBE_TIER0.get());
                output.accept(ModItems.ENCHANT_CUBE_TIER1.get());
                output.accept(ModItems.ENCHANT_CUBE_TIER2.get());
            }).build());

    private ModCreativeTabs() {}
}
