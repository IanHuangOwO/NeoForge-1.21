package com.mamechin.enchantmod.blocks.scribing;

import java.util.List;

import com.mamechin.enchantmod.items.books.Books;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;

/**
 * What a scribed book becomes (moved out of {@link ScribingTableBlockEntity}): a rarity rolled on the quill's odds, a random enchant of
 * that rarity (or the next lower one that has any), at a random level up to its maximum, trimmed to the book's tier.
 */
public final class BookRoll {
    private BookRoll() {}

    /** The enchanted book and the rarity it shines up to. */
    public record Result(ItemStack book, int rarity) {}

    /** The enchantments the scribing table can roll: those the enchanting table offers, else every one. */
    public static List<Holder<Enchantment>> pool(Level level) {
        var registry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        return registry.getTag(EnchantmentTags.IN_ENCHANTING_TABLE).map(set -> set.stream().toList())
                .orElseGet(() -> registry.holders().map(h -> (Holder<Enchantment>) h).toList());
    }

    /** Rolls the enchanted book that {@code book} (a plain book of any tier) becomes. */
    public static Result roll(RandomSource random, List<Integer> odds, List<Holder<Enchantment>> pool, ItemStack book) {
        int rarity = BookScribing.rarity(odds, random.nextInt(BookScribing.oddsTotal(odds)));
        Holder<Enchantment> enchant = null;
        for (int r = rarity; r >= 0 && enchant == null; r--) { // no enchant of that rarity: the next lower one
            int want = r;
            List<Holder<Enchantment>> of = pool.stream().filter(h -> BookScribing.rarityOfWeight(h.value().getWeight()) == want).toList();
            if (!of.isEmpty()) {
                enchant = of.get(random.nextInt(of.size()));
                rarity = r;
            }
        }
        ItemStack result = new ItemStack(Books.enchanted(Books.tier(book)));
        if (enchant != null) {
            ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            stored.set(enchant, 1 + random.nextInt(enchant.value().getMaxLevel()));
            result.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
            Books.trim(result);
        }
        return new Result(result, rarity);
    }
}
