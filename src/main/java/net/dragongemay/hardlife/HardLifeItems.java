package net.dragongemay.hardlife;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.player.ItemEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class HardLifeItems {
    public static final Identifier HEART_ID = Identifier.fromNamespaceAndPath(HardLife.MOD_ID, "hard_life_heart");
    public static final Item HARD_LIFE_HEART = Registry.register(
            BuiltInRegistries.ITEM,
            ResourceKey.create(Registries.ITEM, HEART_ID),
            new Item(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, HEART_ID)).stacksTo(16))
    );

    private HardLifeItems() {}

    public static void register() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS)
                .register(entries -> entries.accept(HARD_LIFE_HEART));

        ItemEvents.USE.register((level, player, hand) -> {
            ItemStack held = player.getItemInHand(hand);
            if (!held.is(HARD_LIFE_HEART)) return null;
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                    && LifeManager.useHeart(serverPlayer)) {
                held.shrink(1);
            }
            return InteractionResult.SUCCESS;
        });
    }
}
