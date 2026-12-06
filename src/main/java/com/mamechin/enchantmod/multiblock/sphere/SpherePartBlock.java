package com.mamechin.enchantmod.multiblock.sphere;

import java.util.List;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import com.mamechin.enchantmod.balance.SphereStructure;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A shell, ring or frame block ({@link #KIND}) that has become part of a formed Armillary sphere of tier {@link #TIER}. Invisible (the
 * core's renderer draws the sphere); it has no item, drops and pick-blocks the block it was ({@link SphereTiers#block}, so formed glass
 * drops without silk touch), and breaking it releases the sphere. Clicks reach the core: shift and a quill scans, a plain click opens
 * the tree slot.
 */
public class SpherePartBlock extends Block {
    public static final MapCodec<SpherePartBlock> CODEC = simpleCodec(SpherePartBlock::new);
    /** What a part was in the structure (author, 2026-12-06: frame added for tier 2's pylons and ring, which its art draws). */
    public enum PartKind implements StringRepresentable {
        SHELL(SphereStructure.Kind.SHELL), RING(SphereStructure.Kind.RING), FRAME(SphereStructure.Kind.FRAME);

        public final SphereStructure.Kind kind;

        PartKind(SphereStructure.Kind kind) {
            this.kind = kind;
        }

        public static PartKind of(SphereStructure.Kind kind) {
            for (PartKind k : values()) if (k.kind == kind) return k;
            throw new IllegalArgumentException(kind + " is not a part");
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<PartKind> KIND = EnumProperty.create("kind", PartKind.class);
    public static final IntegerProperty TIER = IntegerProperty.create("tier", 0, SphereTiers.COUNT - 1);

    public SpherePartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(KIND, PartKind.SHELL).setValue(TIER, 0));
    }

    /**
     * The block the part at {@code pos} was before the sphere formed: its own cell's, found from a core of its tier at a matching offset
     * (formed or not: when it breaks, the sphere is released first), else the first block of its kind.
     */
    public static Block original(BlockGetter level, BlockPos pos, BlockState state) {
        int tier = state.getValue(TIER);
        SphereStructure.Kind kind = state.getValue(KIND).kind;
        if (level != null) {
            for (SphereStructure.Cell c : SphereTiers.offsets(tier, kind)) {
                BlockPos core = pos.offset(-c.dx(), -c.dy(), -c.dz());
                if (level.getBlockState(core).getBlock() instanceof SphereCoreBlock block && block.tier() == tier) return SphereTiers.block(tier, kind, c.dx(), c.dy(), c.dz());
            }
        }
        return SphereTiers.block(tier, kind);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(KIND, TIER);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(original(level, pos, state));
    }

    /** The block it was; set in code because the tier's blocks come from {@code sphere/sphere.json} (no loot table). Always drops, explosions too. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        var origin = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN);
        return List.of(new ItemStack(origin == null ? SphereTiers.block(state.getValue(TIER), state.getValue(KIND).kind)
                : original(params.getLevel(), BlockPos.containing(origin), state)));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos core = SphereCoreBlock.coreAt(level, pos);
        return core == null ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : SphereCoreBlock.scan(held, level, core, player);
    }

    /** Opens the sphere's tree slot. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos core = SphereCoreBlock.coreAt(level, pos);
        return core == null ? InteractionResult.PASS : SphereCoreBlock.openMenu(level, core, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            BlockPos core = SphereCoreBlock.ownerOf(level, pos, state.getValue(TIER), state.getValue(KIND).kind); // the cell already holds the new block
            if (core != null) SphereCoreBlock.unform(level, core);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
