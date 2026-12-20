package net.dragongemay.hardlife;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common entrypoint for dedicated and integrated servers. */
public final class HardLife implements ModInitializer {
    public static final String MOD_ID = "hardlife";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(SoulTransferPayload.TYPE, SoulTransferPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(TotemActivationPayload.TYPE, TotemActivationPayload.CODEC);
        HardLifeItems.register();
        LifeManager.register();
        LOGGER.info("Hard Life gameplay systems registered.");
    }
}
