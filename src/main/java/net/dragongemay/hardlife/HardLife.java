package net.dragongemay.hardlife;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common entrypoint for dedicated and integrated servers. */
public final class HardLife implements ModInitializer {
    public static final String MOD_ID = "hardlife";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Hard Life is loading.");
        // Gameplay modules are registered here as they are implemented.
    }
}
