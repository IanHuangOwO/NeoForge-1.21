package com.mamechin.enchantmod.multiblock;

import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** What the multiblocks (the Armillary sphere; the spinning wheel was removed 2026-12-06) share. */
public final class Multiblock {
    /** True on a core and its parts while the structure is formed. */
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    private Multiblock() {}
}
