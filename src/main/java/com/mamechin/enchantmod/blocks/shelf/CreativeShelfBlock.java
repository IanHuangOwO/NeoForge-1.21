package com.mamechin.enchantmod.blocks.shelf;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * Creative bookshelf (author, 2026-12-06, for debugging): an altar's scan links it like a chiseled bookshelf, and it gives endless
 * enchant power. The pedestal picks it as {@code books_per_shelf} books that never drain ({@link CreativeShelfBlockEntity#INFINITE}).
 * It holds no books, so allays and the Yggdrasil leave it alone. Faces the player who placed it, so the ribbons leave its front.
 */
public class CreativeShelfBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<CreativeShelfBlock> CODEC = simpleCodec(CreativeShelfBlock::new);

    public CreativeShelfBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CreativeShelfBlockEntity(pos, state);
    }
}
