package net.dragongemay.hardlife.api;

import net.dragongemay.hardlife.HardLifeItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Public integration API for other server-side mods.
 *
 * This API only grants the registered Hard Life Heart item. It does not
 * directly change a player's life count; the player uses the heart in-game.
 */
public final class HardLifeApi {
    private HardLifeApi() {
    }

    /**
     * Gives the target player the registered Hard Life Heart item.
     *
     * @param player target player
     * @param amount number of hearts to grant; must be positive
     * @return true when the request was accepted
     */
    public static boolean giveHeart(ServerPlayer player, int amount) {
        if (player == null || amount < 1) {
            return false;
        }

        int remaining = amount;
        while (remaining > 0) {
            int stackSize = Math.min(remaining, HardLifeItems.HARD_LIFE_HEART.getMaxStackSize());
            ItemStack stack = new ItemStack(HardLifeItems.HARD_LIFE_HEART, stackSize);
            if (!player.getInventory().add(stack) && !stack.isEmpty()) {
                player.drop(stack, false);
            }
            remaining -= stackSize;
        }
        return true;
    }
}
