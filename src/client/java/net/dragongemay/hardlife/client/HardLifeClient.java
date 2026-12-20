package net.dragongemay.hardlife.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;
import net.dragongemay.hardlife.HardLife;
import net.dragongemay.hardlife.SoulTransferPayload;

public final class HardLifeClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(SoulTransferPayload.TYPE, (payload, context) ->
                SoulTransferHud.show(payload));

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(HardLife.MOD_ID, "soul_transfer_hud"),
                SoulTransferHud::render
        );
    }
}
