package com.mamechin.enchantmod.multiblock;

import com.mamechin.enchantmod.items.quill.CreativeQuill;
import com.mamechin.enchantmod.registry.ModTags;

import java.util.Map;
import java.util.function.Supplier;
import com.mamechin.enchantmod.blocks.pedestal.PedestalBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A multiblock core (the altar's). It can show a build guide: a quill on the unformed core turns the guide on or off
 * (synced, saved), and forming turns it off; the core's renderer draws the missing blocks as ghosts while it is on. It also remembers
 * the pedestal whose scan last linked it (synced), so the renderer can follow that pedestal's enchanting. Shift and right click with the
 * creative quill builds the missing blocks and forms it.
 */
public abstract class GuidedCoreBlockEntity extends BlockEntity {
    private boolean guide;
    private BlockPos pedestal;

    protected GuidedCoreBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public boolean guide() {
        return guide;
    }

    public void setGuide(boolean on) {
        if (guide == on) return;
        guide = on;
        sync();
    }

    /** The pedestal that linked this core, or null. */
    public BlockPos pedestal() {
        return pedestal;
    }

    public void setPedestal(BlockPos pos) {
        pedestal = pos;
        sync();
    }

    /**
     * The core block's quill click on an unformed core: toggles the guide, or with the creative quill and shift places the block the
     * {@code blueprint} wants in every cell, replacing whatever was there (no drops), then runs {@code form}.
     */
    public static ItemInteractionResult use(ItemStack held, boolean formed, Level level, BlockPos pos, Player player, Supplier<Map<BlockPos, Block>> blueprint, Runnable form) {
        if (!held.is(ModTags.QUILLS) || formed || !(level.getBlockEntity(pos) instanceof GuidedCoreBlockEntity core)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (held.getItem() instanceof CreativeQuill && player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                for (var cell : blueprint.get().entrySet()) {
                    if (!level.getBlockState(cell.getKey()).is(cell.getValue())) level.setBlock(cell.getKey(), cell.getValue().defaultBlockState(), 3);
                }
                form.run();
                player.displayClientMessage(Component.translatable("message.enchantmod.guide.built"), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            core.setGuide(!core.guide);
            player.displayClientMessage(Component.translatable(core.guide ? "message.enchantmod.guide.on" : "message.enchantmod.guide.off"), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    protected void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("guide", guide);
        if (pedestal != null) tag.putLong("pedestal", pedestal.asLong());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        guide = tag.getBoolean("guide");
        pedestal = tag.contains("pedestal") ? BlockPos.of(tag.getLong("pedestal")) : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
