package net.dragongemay.hardlife;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.TeamColor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class LifeManager {
    // Compact JSON avoids unnecessary formatting and temporary string allocation.
    private static final Gson GSON = new Gson();
    private static final Map<UUID, Integer> LIVES = new HashMap<>();
    private static net.minecraft.server.MinecraftServer server;
    private static Path saveFile;
    private static boolean started;
    private static final Map<UUID, RollAnimation> ROLLS = new HashMap<>();
    private static final class RollAnimation {
        int ticksUntilNext = 1;
        int interval = 1;
        int elapsed;
        final int result;
        RollAnimation(int result) { this.result = result; }
    }

    private LifeManager() {}

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(currentServer -> {
            server = currentServer;
            saveFile = server.getWorldPath(LevelResource.ROOT).resolve("hardlife-lives.json");
            load();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(currentServer -> save());
        ServerPlayConnectionEvents.JOIN.register((handler, sender, currentServer) -> refreshTabNames());
        ServerTickEvents.END_SERVER_TICK.register(currentServer -> {
            tickRollAnimations();
            removeVanillaTotemsFromInventories();
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(Commands.literal("life")
                .executes(context -> showLives(context.getSource()))
                .then(Commands.literal("start")
                    .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .executes(context -> start(context.getSource()))
                    .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> startForPlayer(
                            context.getSource(),
                            EntityArgument.getPlayer(context, "player")
                        ))))
                .then(Commands.argument("player", EntityArgument.player())
                    .executes(context -> showLives(
                        context.getSource(),
                        EntityArgument.getPlayer(context, "player")
                    )))
                .then(Commands.literal("give")
                    .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                        .then(Commands.argument("player", EntityArgument.player())
                            .executes(context -> giveLives(
                                context.getSource(),
                                IntegerArgumentType.getInteger(context, "amount"),
                                EntityArgument.getPlayer(context, "player")
                            )))))
                .then(Commands.literal("gift")
                    .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                        .then(Commands.argument("player", EntityArgument.player())
                            .executes(context -> gift(
                                context.getSource(),
                                IntegerArgumentType.getInteger(context, "amount"),
                                EntityArgument.getPlayer(context, "player")
                            )))))
            )
        );

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (!(entity instanceof ServerPlayer player) || !started) return;
            int current = LIVES.getOrDefault(player.getUUID(), 0);
            if (current <= 0) return;
            int remaining = current - 1;
            LIVES.put(player.getUUID(), remaining);
            save();
            refreshTabNames();
            if (remaining == 0) {
                player.setGameMode(GameType.SPECTATOR);
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "§cHard Life: You have no lives left. Another player must gift you a life to return."
                ));
            } else {
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "§eHard Life: §f" + remaining + " lives remaining."
                ));
            }
        });
    }

    private static int showLives(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        int amount = LIVES.getOrDefault(player.getUUID(), 0);
        source.sendSuccess(() -> net.minecraft.network.chat.Component.literal(
            "§6Hard Life §8» §fYou have §e" + amount + " §flives."
        ), false);
        return amount;
    }

    private static int showLives(CommandSourceStack source, ServerPlayer target) {
        int amount = LIVES.getOrDefault(target.getUUID(), 0);
        source.sendSuccess(() -> net.minecraft.network.chat.Component.literal(
            "§6Hard Life §8» §f" + target.getName().getString() + " has §e" + amount + " §flives."
        ), false);
        return amount;
    }

    private static int giveLives(CommandSourceStack source, int amount, ServerPlayer target) {
        int current = LIVES.getOrDefault(target.getUUID(), 0);
        LIVES.put(target.getUUID(), current + amount);
        save();
        refreshTabNames();

        boolean revived = target.gameMode.getGameModeForPlayer() == GameType.SPECTATOR && current == 0;
        if (revived) {
            target.setGameMode(GameType.SURVIVAL);
            BlockPos spawn = source.getServer().overworld().getRespawnData().globalPos().pos();
            target.teleportTo(source.getServer().overworld(),
                spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5,
                Set.of(), target.getYRot(), target.getXRot(), false);
        }

        source.sendSuccess(() -> net.minecraft.network.chat.Component.literal(
            "§aAdded §e" + amount + " §alife(s) to §f" + target.getName().getString()
                + "§a. Total: §e" + (current + amount)
        ), true);
        target.sendSystemMessage(net.minecraft.network.chat.Component.literal(
            "§6Hard Life §8» §fAn administrator gave you §e" + amount
                + " §flife(s). Your total: §e" + (current + amount)
        ));
        playTotemActivation(target);
        if (revived) {
            target.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aYou have been revived!"));
        }
        return amount;
    }

    private static int start(CommandSourceStack source) {
        if (started) {
            source.sendFailure(net.minecraft.network.chat.Component.literal("Hard Life has already started."));
            return 0;
        }
        int count = 0;
        for (ServerPlayer player : source.getServer().getPlayerList().getPlayers()) {
            int amount = ThreadLocalRandom.current().nextInt(2, 8);
            LIVES.put(player.getUUID(), amount);
            startRollAnimation(player, amount);
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "§6Hard Life §8» §fYour starting lives: §e" + amount
            ));
            count++;
        }
        started = true;
        save();
        refreshTabNames();
        final int selected = count;
        source.sendSuccess(() -> net.minecraft.network.chat.Component.literal(
            "Hard Life started. Random lives assigned to " + selected + " online players."
        ), true);
        return count;
    }

    private static int startForPlayer(CommandSourceStack source, ServerPlayer target) {
        if (!started) {
            source.sendFailure(net.minecraft.network.chat.Component.literal(
                "Start Hard Life for the server first with /life start."
            ));
            return 0;
        }

        if (LIVES.getOrDefault(target.getUUID(), 0) > 0) {
            source.sendFailure(net.minecraft.network.chat.Component.literal(
                target.getName().getString() + " already has lives."
            ));
            return 0;
        }

        int amount = ThreadLocalRandom.current().nextInt(2, 8);
        LIVES.put(target.getUUID(), amount);
        startRollAnimation(target, amount);
        save();
        refreshTabNames();

        boolean revived = target.gameMode.getGameModeForPlayer() == GameType.SPECTATOR;
        if (revived) {
            target.setGameMode(GameType.SURVIVAL);
            BlockPos spawn = source.getServer().overworld().getRespawnData().globalPos().pos();
            target.teleportTo(source.getServer().overworld(),
                spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5,
                Set.of(), target.getYRot(), target.getXRot(), false);
        }

        net.minecraft.network.chat.Component announcement = net.minecraft.network.chat.Component.literal(
            "§6Hard Life §8» §f" + target.getName().getString()
                + " §areceived a random starting amount of §e" + amount + " §alives!"
        );
        for (ServerPlayer online : source.getServer().getPlayerList().getPlayers()) {
            online.sendSystemMessage(announcement);
        }
        if (revived) {
            target.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "§aYou have been revived and returned to spawn!"
            ));
        }
        source.sendSuccess(() -> net.minecraft.network.chat.Component.literal(
            "Assigned " + amount + " random lives to " + target.getName().getString() + "."
        ), true);
        return amount;
    }

    private static int gift(CommandSourceStack source, int amount, ServerPlayer target)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer sender = source.getPlayerOrException();
        if (!started) {
            source.sendFailure(net.minecraft.network.chat.Component.literal("Hard Life has not started yet."));
            return 0;
        }
        if (sender.getUUID().equals(target.getUUID())) {
            source.sendFailure(net.minecraft.network.chat.Component.literal("You cannot gift lives to yourself."));
            return 0;
        }
        int senderLives = LIVES.getOrDefault(sender.getUUID(), 0);
        if (senderLives < amount) {
            source.sendFailure(net.minecraft.network.chat.Component.literal("You do not have enough lives."));
            return 0;
        }
        int targetLives = LIVES.getOrDefault(target.getUUID(), 0);
        LIVES.put(sender.getUUID(), senderLives - amount);
        LIVES.put(target.getUUID(), targetLives + amount);

        boolean revived = target.gameMode.getGameModeForPlayer() == GameType.SPECTATOR && targetLives == 0;
        if (revived) {
            target.setGameMode(GameType.SURVIVAL);
            BlockPos spawn = source.getServer().overworld().getRespawnData().globalPos().pos();
            target.teleportTo(source.getServer().overworld(),
                spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5,
                Set.of(), target.getYRot(), target.getXRot(), false);
        }
        save();
        refreshTabNames();
        showSoulTransfer(sender, target, amount);

        sender.sendSystemMessage(net.minecraft.network.chat.Component.literal(
            "§aYou donated " + amount + " soul(s) to " + target.getName().getString() + "."
        ));
        target.sendSystemMessage(net.minecraft.network.chat.Component.literal(
            "§6Hard Life §8» §fYou received §e" + amount + " §asoul(s) from " + sender.getName().getString() + "."
        ));
        if (revived) {
            target.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aYou have been revived!"));
        }
        return amount;
    }



    private static void showSoulTransfer(ServerPlayer donor, ServerPlayer receiver, int amount) {
        String donorName = donor.getName().getString();
        String receiverName = receiver.getName().getString();

        ServerPlayNetworking.send(donor, new SoulTransferPayload(donorName, receiverName, amount, true));
        ServerPlayNetworking.send(receiver, new SoulTransferPayload(donorName, receiverName, amount, false));
        playTotemActivation(receiver);

        // Soul particles appear at both players, without affecting gameplay or other players.
        ((ServerLevel) donor.level()).sendParticles(ParticleTypes.SOUL,
                donor.getX(), donor.getY() + 1.0, donor.getZ(),
                18, 0.45, 0.65, 0.45, 0.025);
        ((ServerLevel) receiver.level()).sendParticles(ParticleTypes.SOUL,
                receiver.getX(), receiver.getY() + 1.0, receiver.getZ(),
                24, 0.55, 0.75, 0.55, 0.035);
        ((ServerLevel) receiver.level()).sendParticles(ParticleTypes.END_ROD,
                receiver.getX(), receiver.getY() + 1.0, receiver.getZ(),
                10, 0.35, 0.55, 0.35, 0.015);
    }


    /** Returns the player's current life count, or -1 before Hard Life starts. */
    public static int getLives(ServerPlayer player) {
        if (player == null || !started) return -1;
        return LIVES.getOrDefault(player.getUUID(), 0);
    }

    /** Sets a player's life count and revives a zero-life spectator when needed. */
    public static boolean setLives(ServerPlayer player, int amount) {
        if (player == null || !started || amount < 0) return false;
        int previous = LIVES.getOrDefault(player.getUUID(), 0);
        LIVES.put(player.getUUID(), amount);
        save();
        refreshTabNames();

        if (amount > 0 && previous <= 0
                && player.gameMode.getGameModeForPlayer() == GameType.SPECTATOR) {
            player.setGameMode(GameType.SURVIVAL);
            var currentServer = player.getServer();
            if (currentServer != null) {
                BlockPos spawn = currentServer.overworld().getRespawnData().globalPos().pos();
                player.teleportTo(currentServer.overworld(),
                    spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5,
                    Set.of(), player.getYRot(), player.getXRot(), false);
            }
        }

        player.sendSystemMessage(Component.literal(
            "Hard Life: your life count was restored to " + amount + "."));
        return true;
    }

    /** Adds one life when a Hard Life Heart is used. */
    public static boolean useHeart(ServerPlayer player) {
        if (!started) {
            player.sendSystemMessage(Component.literal("§cHard Life has not started yet."));
            return false;
        }
        int current = LIVES.getOrDefault(player.getUUID(), 0);
        LIVES.put(player.getUUID(), current + 1);
        save();
        refreshTabNames();
        player.sendSystemMessage(Component.literal("§6Hard Life §8» §aYou used a Hard Life Heart and gained §e1 §alife. Total: §e" + (current + 1)));
        playTotemActivation(player);
        return true;
    }

    /** Sends the vanilla totem pop animation without granting or consuming a vanilla totem. */
    private static void playTotemActivation(ServerPlayer player) {
        ServerPlayNetworking.send(player, new TotemActivationPayload());
        ServerLevel level = (ServerLevel) player.level();
        level.playSound(null, player, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                player.getX(), player.getY() + 1.0, player.getZ(),
                40, 0.55, 0.8, 0.55, 0.12);
    }

    /** Vanilla totems are not allowed to remain in a player's inventory. */
    private static void removeVanillaTotemsFromInventories() {
        if (server == null) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            var inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                if (inventory.getItem(slot).is(Items.TOTEM_OF_UNDYING)) {
                    inventory.setItem(slot, ItemStack.EMPTY);
                }
            }
        }
    }

    // Private on-screen rolling title for the selected player only.
    private static void startRollAnimation(ServerPlayer player, int result) {
        ROLLS.put(player.getUUID(), new RollAnimation(result));
        player.connection.send(new ClientboundSetTitlesAnimationPacket(2, 35, 8));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.literal("§e§lHARD LIFE")));
    }

    private static void tickRollAnimations() {
        if (server == null || ROLLS.isEmpty()) return;
        var iterator = ROLLS.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            RollAnimation roll = entry.getValue();
            if (player == null) { iterator.remove(); continue; }
            roll.elapsed++;
            if (--roll.ticksUntilNext > 0) continue;
            if (roll.elapsed >= 42) {
                player.connection.send(new ClientboundSetTitleTextPacket(Component.literal("§6§l❤  " + roll.result + "  ❤")));
                player.sendSystemMessage(Component.literal("§6Hard Life §8» §fYour random result: §e" + roll.result + " §flives."));
                iterator.remove();
                continue;
            }
            int shown = ThreadLocalRandom.current().nextInt(2, 8);
            String color = switch (ThreadLocalRandom.current().nextInt(6)) {
                case 0 -> "§c"; case 1 -> "§6"; case 2 -> "§e";
                case 3 -> "§a"; case 4 -> "§b"; default -> "§d";
            };
            player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(color + "§l❤  " + shown + "  ❤")));
            roll.interval = Math.min(7, roll.interval + 1);
            roll.ticksUntilNext = roll.interval;
        }
    }

    // Update only when life data changes or a player joins; no per-tick work.
    // A private scoreboard team per player controls the TAB name color and life suffix.
    private static void refreshTabNames() {
        if (server == null) return;
        var scoreboard = server.getScoreboard();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Integer lives = LIVES.get(player.getUUID());
            // Players who have not received their first distribution stay completely untouched.
            if (lives == null) continue;

            TeamColor nameColor;
            if (lives == 0) nameColor = TeamColor.GRAY;
            else if (lives == 1) nameColor = TeamColor.DARK_RED;
            else if (lives <= 3) nameColor = TeamColor.RED;
            else if (lives <= 5) nameColor = TeamColor.YELLOW;
            else if (lives == 6) nameColor = TeamColor.GREEN;
            else nameColor = TeamColor.DARK_GREEN;

            String teamName = "hardlife_" + player.getUUID().toString().replace("-", "");
            PlayerTeam team = scoreboard.getPlayerTeam(teamName);
            if (team == null) team = scoreboard.addPlayerTeam(teamName);
            team.setColor(Optional.of(nameColor));
            team.setPlayerSuffix(net.minecraft.network.chat.Component.literal(
                " [ ❤ " + lives + " ]"
            ));
            scoreboard.addPlayerToTeam(player.getScoreboardName(), team);
        }
    }

    private static void load() {
        LIVES.clear();
        started = false;
        if (saveFile == null || !Files.exists(saveFile)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(saveFile)).getAsJsonObject();
            started = root.has("started") && root.get("started").getAsBoolean();
            if (root.has("lives")) {
                JsonObject values = root.getAsJsonObject("lives");
                for (String key : values.keySet()) {
                    try {
                        LIVES.put(UUID.fromString(key), values.get(key).getAsInt());
                    } catch (IllegalArgumentException ignored) {
                        HardLife.LOGGER.warn("Skipping invalid player UUID in Hard Life save: {}", key);
                    }
                }
            }
        } catch (Exception exception) {
            HardLife.LOGGER.error("Could not load Hard Life world data.", exception);
        }
    }

    private static void save() {
        if (saveFile == null) return;
        JsonObject root = new JsonObject();
        root.addProperty("started", started);
        JsonObject values = new JsonObject();
        LIVES.forEach((uuid, amount) -> values.addProperty(uuid.toString(), amount));
        root.add("lives", values);
        try {
            Files.createDirectories(saveFile.getParent());
            Files.writeString(saveFile, GSON.toJson(root));
        } catch (IOException exception) {
            HardLife.LOGGER.error("Could not save Hard Life world data.", exception);
        }
    }
}
