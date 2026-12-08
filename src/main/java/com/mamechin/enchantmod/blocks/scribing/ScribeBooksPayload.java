package com.mamechin.enchantmod.blocks.scribing;

import com.mamechin.enchantmod.EnchantMod;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** The Scribe button on the scribing table's book page. */
public record ScribeBooksPayload() implements CustomPacketPayload {
    public static final Type<ScribeBooksPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EnchantMod.MODID, "scribe_books"));
    public static final StreamCodec<ByteBuf, ScribeBooksPayload> STREAM_CODEC = StreamCodec.unit(new ScribeBooksPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(TYPE, STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof ScribingTableMenu menu) menu.scribe(context.player());
        });
    }
}
