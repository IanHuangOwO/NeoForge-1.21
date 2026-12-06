package com.mamechin.enchantmod.multiblock.sphere;

import java.util.LinkedHashMap;
import java.util.Map;
import com.mamechin.enchantmod.multiblock.Multiblock;
import com.mamechin.enchantmod.registry.ModBlocks;
import com.mamechin.enchantmod.registry.ModTags;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mamechin.enchantmod.multiblock.GuidedCoreBlockEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * The centre of an Armillary sphere, the altar's frame (author, 2026-12-06: three cores, tier 0 to 2, one per size; the sphere links the
 * bookshelves and binds the allays, and the altar links the sphere). It forms when every shell cell of its tier ({@link SphereTiers})
 * holds the tier's shell block and every ring cell its ring block; they are swapped for the invisible {@link SpherePartBlock} and the
 * core's renderer draws the whole sphere. Breaking the core or any part releases it. No facing: the sphere looks the same every way.
 */
public class SphereCoreBlock extends Block implements EntityBlock {
    public static final MapCodec<SphereCoreBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Codec.INT.fieldOf("tier").forGetter(SphereCoreBlock::tier),
            propertiesCodec()).apply(i, SphereCoreBlock::new));
    public static final BooleanProperty FORMED = Multiblock.FORMED;
    private final int tier;

    public SphereCoreBlock(int tier, Properties properties) {
        super(properties);
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
    }

    public int tier() {
        return tier;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SphereCoreBlockEntity(pos, state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            if (level.getBlockEntity(pos) instanceof SphereCoreBlockEntity sphere) sphere.dropTree();
            if (state.getValue(FORMED)) unform(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /**
     * A quill on the unformed core shows or hides the build guide; the creative quill with shift builds the sphere. Shift and a quill on
     * the formed core links the bookshelves in its tier's area.
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(FORMED)) return scan(held, level, pos, player);
        return GuidedCoreBlockEntity.use(held, false, level, pos, player, () -> blueprint(pos, tier), () -> tryForm(level, pos));
    }

    /** Shift and a quill on a formed sphere (core or part): the sphere links the bookshelves in its tier's area. */
    static ItemInteractionResult scan(ItemStack held, Level level, BlockPos core, Player player) {
        if (!held.is(ModTags.QUILLS) || !player.isShiftKeyDown() || !(level.getBlockEntity(core) instanceof SphereCoreBlockEntity sphere)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) sphere.scan(player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The block each cell of an unformed sphere of {@code tier} needs: its parts, its stand, and air in its empty cells. */
    static Map<BlockPos, Block> blueprint(BlockPos core, int tier) {
        Map<BlockPos, Block> cells = new LinkedHashMap<>();
        for (BlockPos pos : SphereTiers.air(core, tier)) cells.put(pos, Blocks.AIR);
        for (var kind : SphereTiers.PART_KINDS) cells.putAll(SphereTiers.parts(core, tier, kind));
        cells.putAll(SphereTiers.stand(core, tier));
        return cells;
    }

    /** The formed core opens the tree slot (the core sits inside the glass, so the parts open it too: {@link SpherePartBlock}). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return openMenu(level, pos, player);
    }

    static InteractionResult openMenu(Level level, BlockPos core, Player player) {
        BlockState state = level.getBlockState(core);
        if (!(state.getBlock() instanceof SphereCoreBlock) || !state.getValue(FORMED) || !(level.getBlockEntity(core) instanceof SphereCoreBlockEntity sphere)) return InteractionResult.PASS;
        if (!level.isClientSide) player.openMenu(sphere, core);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Placing glass or copper calls no code of ours, so an unformed core tries to form once a second on the server. On the client a
     * formed core runs its animation clock.
     */
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return state.getValue(FORMED) ? (l, pos, s, be) -> {
            if (be instanceof SphereCoreBlockEntity sphere) sphere.clientTick();
        } : null;
        if (state.getValue(FORMED)) return (l, pos, s, be) -> {
            if (be instanceof SphereCoreBlockEntity sphere) sphere.serverTick();
        };
        return (l, pos, s, be) -> {
            if (l.getGameTime() % 20 == 0) tryForm(l, pos);
        };
    }

    static void tryForm(Level level, BlockPos core) {
        BlockState state = level.getBlockState(core);
        if (!(state.getBlock() instanceof SphereCoreBlock block) || state.getValue(FORMED)) return;
        int tier = block.tier();
        if (!SphereTiers.structure(tier).formable()) return;
        for (var kind : SphereTiers.PART_KINDS) {
            for (var cell : SphereTiers.parts(core, tier, kind).entrySet()) if (!level.getBlockState(cell.getKey()).is(cell.getValue())) return;
        }
        if (!SphereTiers.standIntact(level, core, tier)) return;
        for (BlockPos pos : SphereTiers.air(core, tier)) if (!level.getBlockState(pos).isAir()) return; // author, 2026-12-06: the empty space must be air
        for (var kind : SphereTiers.PART_KINDS) {
            BlockState part = ModBlocks.SPHERE_PART.get().defaultBlockState().setValue(SpherePartBlock.KIND, SpherePartBlock.PartKind.of(kind)).setValue(SpherePartBlock.TIER, tier);
            for (BlockPos pos : SphereTiers.parts(core, tier, kind).keySet()) level.setBlock(pos, part, 3);
        }
        level.setBlock(core, state.setValue(FORMED, true), 3);
        if (level.getBlockEntity(core) instanceof GuidedCoreBlockEntity guided) guided.setGuide(false);
    }

    /**
     * Releases a formed sphere: the core first, so the parts changed after it find no owner, then the parts turn back into the tier's
     * shell and ring blocks.
     */
    static void unform(Level level, BlockPos core) {
        if (level.getBlockEntity(core) instanceof SphereCoreBlockEntity sphere) sphere.dropTree(); // the tree only lives in a formed sphere
        BlockState state = level.getBlockState(core);
        if (!(state.getBlock() instanceof SphereCoreBlock block)) return;
        level.setBlock(core, state.setValue(FORMED, false), 3);
        for (var kind : SphereTiers.PART_KINDS) {
            for (var cell : SphereTiers.parts(core, block.tier(), kind).entrySet()) {
                if (level.getBlockState(cell.getKey()).getBlock() instanceof SpherePartBlock) level.setBlock(cell.getKey(), cell.getValue().defaultBlockState(), 3);
            }
        }
    }

    /** The formed core of {@code tier} that owns the part at {@code part}, a cell of {@code kind}, or null. */
    static BlockPos ownerOf(BlockGetter level, BlockPos part, int tier, com.mamechin.enchantmod.balance.SphereStructure.Kind kind) {
        for (var o : SphereTiers.offsets(tier, kind)) {
            BlockPos pos = part.offset(-o.dx(), -o.dy(), -o.dz());
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof SphereCoreBlock core && core.tier() == tier && state.getValue(FORMED)) return pos;
        }
        return null;
    }

    /** The formed core that owns {@code pos} when it is a core or a part of a formed sphere, else null. */
    public static BlockPos coreAt(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof SphereCoreBlock) return state.getValue(FORMED) ? pos : null;
        if (state.getBlock() instanceof SpherePartBlock) return ownerOf(level, pos, state.getValue(SpherePartBlock.TIER), state.getValue(SpherePartBlock.KIND).kind);
        return null;
    }
}
