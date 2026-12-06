package com.mamechin.enchantmod.items.yggdrasil;

import java.util.List;
import java.util.Map;

import com.mamechin.enchantmod.items.books.Books;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * The Yggdrasil's book refill (author, 2026-11-23): one enchant of an enchanted book goes up one level, and a plain book (an empty one,
 * or one the pedestal drained) gets one random enchant from the enchanting table's pool at level I.
 */
public final class Refill {
    private Refill() {}

    /**
     * The enchant a refill would add a level to, or null when {@code book} can take none: for a plain book of any tier a random one from
     * the enchanting table's pool, for an enchanted book below its level cap ({@link Books#cap}) a random one of its own below its maximum.
     */
    public static Holder<Enchantment> pick(ItemStack book, RegistryAccess registries, RandomSource random) {
        if (Books.isPlainBook(book)) {
            var pool = registries.registryOrThrow(Registries.ENCHANTMENT).getTag(EnchantmentTags.IN_ENCHANTING_TABLE);
            return pool.flatMap(tag -> tag.getRandomElement(random)).orElse(null);
        }
        if (!Books.isEnchantedBook(book)) return null;
        ItemEnchantments stored = book.get(DataComponents.STORED_ENCHANTMENTS);
        if (stored == null || stored.isEmpty()) return null;
        int cap = Books.cap(book);
        if (cap >= 0 && Books.totalLevels(stored) >= cap) return null;
        List<Holder<Enchantment>> open = stored.entrySet().stream().filter(e -> e.getIntValue() < e.getKey().value().getMaxLevel()).map(Map.Entry::getKey).toList();
        return open.isEmpty() ? null : open.get(random.nextInt(open.size()));
    }

    /**
     * Adds one level of {@code enchant}, as {@link #pick} chose it. An enchanted book is changed in place and returned; a plain book gives
     * a new stack, its tier's enchanted book, which the caller puts in its place.
     */
    public static ItemStack addLevel(ItemStack book, Holder<Enchantment> enchant) {
        ItemStack out = Books.isPlainBook(book) ? book.transmuteCopy(Books.enchanted(Books.tier(book)), 1) : book;
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(out.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY));
        stored.set(enchant, stored.getLevel(enchant) + 1);
        out.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        return out;
    }
}
