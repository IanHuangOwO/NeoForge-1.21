package com.mamechin.enchantmod.blocks.cauldron.brewing;

import java.util.List;
import java.util.Optional;

import io.netty.buffer.ByteBuf;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * data/&lt;ns&gt;/recipe/*.json of type enchantmod:cauldron_brewing. The cauldron must hold base_fluid and every ingredient exactly
 * (too few or too many means no brew); min_heat is compared with the heat tier under the cauldron. Two kinds:
 * <ul>
 * <li>a fluid brew ({@code result_fluid}): each ingredient is needed {@code count} times per 1000 mB of fluid (rounded up), and the
 * contents become result_fluid;</li>
 * <li>an item brew ({@code result}, author 2026-12-09): each ingredient is needed {@code count} times, the cauldron must hold exactly
 * {@code fluid_ml} (0 = any amount), and the whole fluid solidifies into the result item, which stays in the cauldron until taken.</li>
 * </ul>
 * Ingredients are written like a plain ingredient with an optional {@code count} (default 1).
 */
public record CauldronBrewingRecipe(List<SizedIngredient> ingredients, ResourceLocation baseFluid, Optional<ResourceLocation> resultFluid, ItemStack result,
        int fluidMl, int brewTicks, int minHeat) implements Recipe<CauldronInput> {

    /** True when the brew makes an item instead of turning the fluid into another. */
    public boolean makesItem() {
        return !result.isEmpty();
    }

    /** The fluid the contents end as, for the colour while brewing: an item brew keeps the base fluid's colour. */
    public ResourceLocation colourFluid() {
        return resultFluid.orElse(baseFluid);
    }

    /** True when the cauldron's fluid amount suits this recipe: an item brew may ask for an exact amount. */
    public boolean fitsAmount(int ml) {
        return fluidMl <= 0 || ml == fluidMl;
    }

    @Override
    public boolean matches(CauldronInput input, Level level) {
        return matches(input, 1);
    }

    /** How many of an ingredient a brew of {@code batches} needs: per batch for a fluid brew, once for an item brew. */
    private int need(SizedIngredient ingredient, int batches) {
        return ingredient.count() * (makesItem() ? 1 : batches);
    }

    /** True when every ingredient is stored exactly as often as the brew needs (one batch brews 1000 mB); too few or too many fails. */
    public boolean matches(CauldronInput input, int batches) {
        int[] left = new int[input.size()];
        for (int i = 0; i < left.length; i++) left[i] = input.getItem(i).getCount();
        for (SizedIngredient sized : ingredients) {
            Ingredient ingredient = sized.ingredient();
            int need = need(sized, batches);
            for (int i = 0; i < left.length && need > 0; i++) {
                if (left[i] > 0 && ingredient.test(input.getItem(i))) {
                    int take = Math.min(left[i], need);
                    left[i] -= take;
                    need -= take;
                }
            }
            if (need > 0) return false;
            // surplus of this ingredient means the items do not fit the fluid amount: no brew
            for (int i = 0; i < left.length; i++) {
                if (left[i] > 0 && ingredient.test(input.getItem(i))) return false;
            }
        }
        return true;
    }

    /** Takes the brew's ingredients out of the inventory. */
    public void consume(IItemHandler inv, int batches) {
        for (SizedIngredient sized : ingredients) {
            int need = need(sized, batches);
            for (int i = 0; i < inv.getSlots() && need > 0; i++) {
                if (!inv.getStackInSlot(i).isEmpty() && sized.ingredient().test(inv.getStackInSlot(i))) {
                    need -= inv.extractItem(i, need, false).getCount();
                }
            }
        }
    }

    @Override
    public ItemStack assemble(CauldronInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.copyOf(ingredients.stream().map(SizedIngredient::ingredient).toList());
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModCauldronRecipes.BREWING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModCauldronRecipes.BREWING_TYPE.get();
    }

    public static class Serializer implements RecipeSerializer<CauldronBrewingRecipe> {
        private static final MapCodec<CauldronBrewingRecipe> CODEC = RecordCodecBuilder.<CauldronBrewingRecipe>mapCodec(i -> i.group(
                SizedIngredient.FLAT_CODEC.listOf().fieldOf("ingredients").forGetter(CauldronBrewingRecipe::ingredients),
                ResourceLocation.CODEC.optionalFieldOf("base_fluid", ResourceLocation.withDefaultNamespace("water")).forGetter(CauldronBrewingRecipe::baseFluid),
                ResourceLocation.CODEC.optionalFieldOf("result_fluid").forGetter(CauldronBrewingRecipe::resultFluid),
                ItemStack.CODEC.optionalFieldOf("result", ItemStack.EMPTY).forGetter(CauldronBrewingRecipe::result),
                Codec.INT.optionalFieldOf("fluid_ml", 0).forGetter(CauldronBrewingRecipe::fluidMl),
                Codec.INT.optionalFieldOf("brew_ticks", 100).forGetter(CauldronBrewingRecipe::brewTicks),
                Codec.INT.optionalFieldOf("min_heat", 1).forGetter(CauldronBrewingRecipe::minHeat)
        ).apply(i, CauldronBrewingRecipe::new)).validate(r -> r.resultFluid().isPresent() == r.makesItem()
                ? DataResult.error(() -> "a cauldron recipe needs exactly one of result_fluid and result") : DataResult.success(r));

        private static final StreamCodec<RegistryFriendlyByteBuf, List<SizedIngredient>> INGREDIENTS = SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list());
        private static final StreamCodec<ByteBuf, Optional<ResourceLocation>> OPTIONAL_ID = ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC);

        // seven fields: more than StreamCodec.composite takes, so written out
        private static final StreamCodec<RegistryFriendlyByteBuf, CauldronBrewingRecipe> STREAM_CODEC = StreamCodec.of((buf, r) -> {
            INGREDIENTS.encode(buf, r.ingredients());
            ResourceLocation.STREAM_CODEC.encode(buf, r.baseFluid());
            OPTIONAL_ID.encode(buf, r.resultFluid());
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.result());
            buf.writeVarInt(r.fluidMl());
            buf.writeVarInt(r.brewTicks());
            buf.writeVarInt(r.minHeat());
        }, buf -> new CauldronBrewingRecipe(INGREDIENTS.decode(buf), ResourceLocation.STREAM_CODEC.decode(buf), OPTIONAL_ID.decode(buf),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

        @Override
        public MapCodec<CauldronBrewingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, CauldronBrewingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
