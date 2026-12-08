package com.mamechin.enchantmod.items.inkwell;

import java.util.List;
import java.util.function.Supplier;

import com.mamechin.enchantmod.balance.Balance;
import com.mamechin.enchantmod.balance.InkwellBalance;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/** An inkwell; each tier is an instance registered in {@code ModItems} with its fluid and numbers. */
public class EnchantInkwell extends Item {
    private final Supplier<? extends Fluid> inkFluid;
    private final InkwellBalance scribe;

    public EnchantInkwell(Properties properties, Supplier<? extends Fluid> inkFluid, InkwellBalance scribe) {
        super(properties);
        this.inkFluid = inkFluid;
        this.scribe = scribe;
    }

    /** Ink spent per book when the scribing table scribes books, from {@code inkwells.json} by item id, else the numbers it is registered with. */
    public InkwellBalance scribe() {
        return Balance.current().inkwell(BuiltInRegistries.ITEM.getKey(this).toString(), scribe);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        if (stack.isDamageableItem()) {
            tooltip.add(Component.translatable("tooltip.enchantmod.ink", remaining(stack), stack.getMaxDamage()).withStyle(ChatFormatting.GRAY));
        }
    }

    /** The placeable ink fluid of this tier (what the cauldron holds when it makes this inkwell). */
    public Fluid getInkFluid() {
        return inkFluid.get();
    }

    /** Uses left in the stack; an item that cannot wear down never runs out. */
    public static int remaining(ItemStack stack) {
        return stack.isDamageableItem() ? stack.getMaxDamage() - stack.getDamageValue() : Integer.MAX_VALUE;
    }

    /** Spends ink for drawing: wears the stack down to 0 left but never breaks it. */
    public static void spend(ItemStack stack, int amount) {
        if (stack.isDamageableItem()) stack.setDamageValue(Math.min(stack.getMaxDamage(), stack.getDamageValue() + amount));
    }

    /** Spend one use of the given stack. Breaks it at 0 durability. */
    public void wear(ItemStack stack, LivingEntity user, EquipmentSlot slot) {
        stack.hurtAndBreak(1, user, slot);
    }
}
