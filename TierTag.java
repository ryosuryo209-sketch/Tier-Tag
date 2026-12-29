package com.tiertag;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class TierTag implements ClientModInitializer {

    record Entry(String tier, String mode) {
    }

    private static final List<String> TIERS = List.of(
            "HT1", "LT1", "HT2", "LT2", "HT3", "LT3", "HT4", "LT4", "HT5", "LT5");

    /** Mode dan item yang dipakai sebagai logonya. */
    private static final Map<String, String> ICONS = new LinkedHashMap<>();

    static {
        ICONS.put("mace", "mace");
        ICONS.put("sword", "diamond_sword");
        ICONS.put("axe", "diamond_axe");
        ICONS.put("spear", "diamond_spear");
        ICONS.put("crystal", "end_crystal");
        ICONS.put("cart", "tnt_minecart");
        ICONS.put("pot", "splash_potion");
        ICONS.put("smp", "netherite_chestplate");
        ICONS.put("uhc", "lava_bucket");
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    /** Kunci: nickname huruf kecil. */
    private static Map<String, Entry> entries = new HashMap<>();

    /** Tambahkan tier di depan nama kalau nickname ini sudah diatur. */
    public static Component decorate(String nickname, Component name) {
        Entry entry = entries.get(nickname.toLowerCase(Locale.ROOT));
        // "all" berlaku untuk semua pemain kecuali kamu; tier per nickname tetap diutamakan
        Minecraft client = Minecraft.getInstance();
        boolean self = client.player != null && client.player.getScoreboardName().equalsIgnoreCase(nickname);
        if (entry == null && !self) entry = entries.get("all");
        if (entry == null) return name;
        MutableComponent icon = Component.object(new AtlasSprite(
                Identifier.withDefaultNamespace("items"),
                Identifier.withDefaultNamespace("item/" + ICONS.getOrDefault(entry.mode(), "mace"))));
        return Component.empty()
                .append(icon.withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" " + entry.tier()).withStyle(color(entry.tier())))
                .append(Component.literal(" | ").withStyle(ChatFormatting.GRAY))
                .append(name);
    }

    public static boolean has(String nickname) {
        return entries.containsKey(nickname.toLowerCase(Locale.ROOT));
    }

    private static ChatFormatting color(String tier) {
        return switch (tier.charAt(2)) {
            case '1' -> ChatFormatting.GOLD;
            case '2' -> ChatFormatting.YELLOW;
            case '3' -> ChatFormatting.GREEN;
            case '4' -> ChatFormatting.AQUA;
            default -> ChatFormatting.GRAY;
        };
    }

    @Override
    public void onInitializeClient() {
        load();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> dispatcher.register(
                ClientCommands.literal("tier")
                        .then(ClientCommands.literal("set")
                                .then(ClientCommands.argument("nick", StringArgumentType.word())
                                        .suggests((c, b) -> {
                                            List<String> names = new ArrayList<>(c.getSource().getOnlinePlayerNames());
                                            names.add(0, "all");
                                            return SharedSuggestionProvider.suggest(names, b);
                                        })
                                        .then(ClientCommands.argument("tier", StringArgumentType.word())
                                                .suggests((c, b) -> SharedSuggestionProvider.suggest(TIERS, b))
                                                .then(ClientCommands.argument("mode", StringArgumentType.word())
                                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(ICONS.keySet(), b))
                                                        .executes(c -> {
                                                            String nick = StringArgumentType.getString(c, "nick");
                                                            String tier = StringArgumentType.getString(c, "tier").toUpperCase(Locale.ROOT);
                                                            String mode = StringArgumentType.getString(c, "mode").toLowerCase(Locale.ROOT);
                                                            if (!TIERS.contains(tier) || !ICONS.containsKey(mode)) {
                                                                c.getSource().sendFeedback(Component.literal("Tier HT1-LT5, mode: " + ICONS.keySet()));
                                                                return 0;
                                                            }
                                                            entries.put(nick.toLowerCase(Locale.ROOT), new Entry(tier, mode));
                                                            save();
                                                            c.getSource().sendFeedback(Component.literal(nick.equalsIgnoreCase("all")
                                                                    ? "Semua pemain selain kamu: " + tier + " " + mode
                                                                    : nick + ": " + tier + " " + mode));
                                                            return 1;
                                                        })))))
                        .then(ClientCommands.literal("hapus")
                                .then(ClientCommands.argument("nick", StringArgumentType.word())
                                        .suggests((c, b) -> {
                                            List<String> names = new ArrayList<>(entries.keySet());
                                            names.add(0, "all");
                                            return SharedSuggestionProvider.suggest(names, b);
                                        })
                                        .executes(c -> {
                                            String nick = StringArgumentType.getString(c, "nick");
                                            boolean removed = entries.remove(nick.toLowerCase(Locale.ROOT)) != null;
                                            save();
                                            c.getSource().sendFeedback(Component.literal(
                                                    removed ? "Tier " + nick + " dihapus" : nick + " belum punya tier"));
                                            return 1;
                                        })))
                        .then(ClientCommands.literal("list")
                                .executes(c -> {
                                    if (entries.isEmpty()) c.getSource().sendFeedback(Component.literal("Belum ada tier"));
                                    entries.keySet().forEach(n -> c.getSource().sendFeedback(decorate(n, Component.literal(n))));
                                    return 1;
                                }))));
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("tiertag.json");
    }

    private static void load() {
        try {
            if (!Files.exists(path())) return;
            Map<String, Entry> loaded = GSON.fromJson(Files.readString(path()),
                    new TypeToken<HashMap<String, Entry>>() { }.getType());
            if (loaded != null) entries = loaded;
        } catch (IOException | RuntimeException e) {
            System.err.println("[TierTag] Config gagal dibaca: " + e.getMessage());
        }
    }

    private static void save() {
        try {
            Files.writeString(path(), GSON.toJson(entries));
        } catch (IOException e) {
            System.err.println("[TierTag] Config gagal disimpan: " + e.getMessage());
        }
    }
}
