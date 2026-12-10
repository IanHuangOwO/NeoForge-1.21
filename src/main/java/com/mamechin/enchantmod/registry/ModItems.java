package com.mamechin.enchantmod.registry;

import java.util.List;

import com.mamechin.enchantmod.items.template.EnchantTemplate;
import com.mamechin.enchantmod.items.handbook.ResearchHandbook;
import com.mamechin.enchantmod.EnchantMod;
import com.mamechin.enchantmod.balance.InkwellBalance;
import com.mamechin.enchantmod.balance.QuillBalance;
import com.mamechin.enchantmod.items.cube.EnchantCube;
import com.mamechin.enchantmod.items.inkwell.EnchantInkwell;
import com.mamechin.enchantmod.items.quill.CreativeQuill;
import com.mamechin.enchantmod.items.quill.EnchantQuill;

import com.mamechin.enchantmod.items.books.TierBook;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(EnchantMod.MODID);

    // A tier is an instance with its numbers (as vanilla's tools take a Tier); cubes.json, quills.json and inkwells.json can override
    // the numbers by item id. Add a tier = one line here + texture/model/lang/recipe + a tag entry.
    public static final DeferredItem<EnchantQuill> QUILL_TIER0 = ITEMS.registerItem("quill_tier0",
            p -> new EnchantQuill(p.durability(128), new QuillBalance(1, List.of(60, 30, 9, 1))));
    public static final DeferredItem<EnchantInkwell> INKWELL_TIER0 = ITEMS.registerItem("inkwell_tier0",
            p -> new EnchantInkwell(p.durability(64), ModFluids.INK_TIER0.source(), new InkwellBalance(100)));
    public static final DeferredItem<EnchantQuill> QUILL_TIER1 = ITEMS.registerItem("quill_tier1",
            p -> new EnchantQuill(p.durability(256), new QuillBalance(3, List.of(40, 35, 20, 5))));
    public static final DeferredItem<EnchantInkwell> INKWELL_TIER1 = ITEMS.registerItem("inkwell_tier1",
            p -> new EnchantInkwell(p.durability(128), ModFluids.INK_TIER1.source(), new InkwellBalance(75)));
    public static final DeferredItem<EnchantQuill> QUILL_TIER2 = ITEMS.registerItem("quill_tier2",
            p -> new EnchantQuill(p.durability(512), new QuillBalance(5, List.of(20, 35, 30, 15))));
    public static final DeferredItem<CreativeQuill> QUILL_CREATIVE = ITEMS.registerItem("quill_creative", CreativeQuill::new, new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC));
    public static final DeferredItem<EnchantInkwell> INKWELL_TIER2 = ITEMS.registerItem("inkwell_tier2",
            p -> new EnchantInkwell(p.durability(256), ModFluids.INK_TIER2.source(), new InkwellBalance(50)));
    public static final DeferredItem<EnchantCube> ENCHANT_CUBE_TIER0 = ITEMS.registerItem("enchant_cube_tier0", p -> new EnchantCube(p, 1, 5));
    public static final DeferredItem<EnchantCube> ENCHANT_CUBE_TIER1 = ITEMS.registerItem("enchant_cube_tier1", p -> new EnchantCube(p, 3, 10));
    public static final DeferredItem<EnchantCube> ENCHANT_CUBE_TIER2 = ITEMS.registerItem("enchant_cube_tier2", p -> new EnchantCube(p, 6, 25));
    // smelted from lapis lazuli in a furnace (author, 2026-12-08)
    public static final DeferredItem<Item> LAPIS_DUST = ITEMS.registerSimpleItem("lapis_dust");
    public static final DeferredItem<Item> ORICHALCUM_INGOT = ITEMS.registerSimpleItem("orichalcum_ingot");
    public static final DeferredItem<BlockItem> ORICHALCUM_BLOCK = ITEMS.registerSimpleBlockItem("orichalcum_block", ModBlocks.ORICHALCUM_BLOCK);
    public static final DeferredItem<Item> RAW_ORICHALCUM = ITEMS.registerSimpleItem("raw_orichalcum");
    public static final DeferredItem<BlockItem> RAW_ORICHALCUM_BLOCK = ITEMS.registerSimpleBlockItem("raw_orichalcum_block", ModBlocks.RAW_ORICHALCUM_BLOCK);
    public static final DeferredItem<BlockItem> TEMPLATE_SHELF = ITEMS.registerSimpleBlockItem("template_shelf", ModBlocks.TEMPLATE_SHELF);
    public static final DeferredItem<BlockItem> PRINTING_PRESS = ITEMS.registerSimpleBlockItem("printing_press", ModBlocks.PRINTING_PRESS);
    public static final DeferredItem<Item> ENCHANT_TEMPLATE = ITEMS.registerItem("enchant_template", EnchantTemplate::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> RESEARCH_HANDBOOK = ITEMS.registerItem("research_handbook", ResearchHandbook::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> WORKBENCH = ITEMS.registerSimpleBlockItem("workbench", ModBlocks.WORKBENCH);
    public static final DeferredItem<BlockItem> SCRIBING_TABLE = ITEMS.registerSimpleBlockItem("scribing_table", ModBlocks.SCRIBING_TABLE);
    public static final DeferredItem<BlockItem> PEDESTAL = ITEMS.registerSimpleBlockItem("pedestal", ModBlocks.PEDESTAL);
    public static final DeferredItem<BlockItem> SMALL_CAULDRON = ITEMS.registerSimpleBlockItem("small_cauldron", ModBlocks.SMALL_CAULDRON);


    public static final DeferredItem<BlockItem> CREATIVE_BOOKSHELF = ITEMS.registerSimpleBlockItem("creative_bookshelf", ModBlocks.CREATIVE_BOOKSHELF);
    public static final DeferredItem<BlockItem> ALTAR_CORE_TIER0 = ITEMS.registerSimpleBlockItem("altar_core_tier0", ModBlocks.ALTAR_CORE_TIER0);
    public static final DeferredItem<BlockItem> ALTAR_CORE_TIER1 = ITEMS.registerSimpleBlockItem("altar_core_tier1", ModBlocks.ALTAR_CORE_TIER1);
    public static final DeferredItem<BlockItem> ALTAR_CORE_TIER2 = ITEMS.registerSimpleBlockItem("altar_core_tier2", ModBlocks.ALTAR_CORE_TIER2);

    // book tiers (author, 2026-11-22): tier 0 is vanilla; vanilla textures for now
    public static final DeferredItem<com.mamechin.enchantmod.items.allay.AllayCapsule> ALLAY_CAPSULE = ITEMS.registerItem("allay_capsule", com.mamechin.enchantmod.items.allay.AllayCapsule::new);
    public static final DeferredItem<com.mamechin.enchantmod.items.yggdrasil.YggdrasilItem> YGGDRASIL = ITEMS.registerItem("yggdrasil", com.mamechin.enchantmod.items.yggdrasil.YggdrasilItem::new);
    public static final DeferredItem<TierBook> BOOK_TIER1 = ITEMS.registerItem("book_tier1", p -> new TierBook(p, 1));
    public static final DeferredItem<TierBook> BOOK_TIER2 = ITEMS.registerItem("book_tier2", p -> new TierBook(p, 2));
    public static final DeferredItem<Item> ENCHANTED_BOOK_TIER1 = ITEMS.registerItem("enchanted_book_tier1", Item::new, enchantedBook());
    public static final DeferredItem<Item> ENCHANTED_BOOK_TIER2 = ITEMS.registerItem("enchanted_book_tier2", Item::new, enchantedBook());

    /** Like the vanilla enchanted book: one per stack, uncommon, glinting, enchants stored rather than applied. */
    private static Item.Properties enchantedBook() {
        return new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).component(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY)
                .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
    }

    private ModItems() {}
}
