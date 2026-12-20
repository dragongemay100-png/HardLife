package net.dragongemay.hardlife;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Requests the vanilla totem activation visual on the receiving client. */
public record TotemActivationPayload() implements CustomPacketPayload {
    public static final Type<TotemActivationPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(HardLife.MOD_ID, "totem_activation")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, TotemActivationPayload> CODEC =
            StreamCodec.unit(new TotemActivationPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
