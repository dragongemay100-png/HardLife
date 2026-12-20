package net.dragongemay.hardlife;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client notification that a player donated lives to another player. */
public record SoulTransferPayload(String donor, String receiver, int amount, boolean donorView)
        implements CustomPacketPayload {
    public static final Type<SoulTransferPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(HardLife.MOD_ID, "soul_transfer")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, SoulTransferPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, SoulTransferPayload::donor,
                    ByteBufCodecs.STRING_UTF8, SoulTransferPayload::receiver,
                    ByteBufCodecs.VAR_INT, SoulTransferPayload::amount,
                    ByteBufCodecs.BOOL, SoulTransferPayload::donorView,
                    SoulTransferPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
