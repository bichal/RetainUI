package net.bichal.mods.retainui.selftest;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.util.function.Consumer;

/** A flat world with nothing moving in it: fixed time and weather, no mobs, no regeneration. */
final class TestWorld {

    static final BlockPos SPAWN = new BlockPos(0, -60, 0);
    private static final String NAME = "retainui-selftest";
    private static final int GUI_SCALE = 2;

    private TestWorld() {
    }

    static void open(Minecraft mc) {
        var flows = mc.createWorldOpenFlows();
        if (mc.getLevelSource().levelExists(NAME)) {
            flows.openWorld(NAME, () -> SelfTest.LOGGER.error("The world did not open"));
            return;
        }
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, null);
        rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, null);
        // Not peaceful: that would refill health and food.
        var settings = new LevelSettings(NAME, GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules,
                WorldDataConfiguration.DEFAULT);
        flows.createFreshLevel(NAME, settings, new WorldOptions(1L, false, false), access -> access
                .lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), null);
    }

    static boolean ready(Minecraft mc) {
        return mc.getSingleplayerServer() != null && mc.levelRenderer.hasRenderedAllSections();
    }

    static void freeze(Minecraft mc) {
        mc.options.pauseOnLostFocus = false;
        // Its place is a matter of the clock, and there is time between two pictures.
        mc.options.glintSpeed().set(0.0);
        mc.options.guiScale().set(GUI_SCALE);
        mc.resizeDisplay();
        server(mc, player -> {
            ServerLevel level = player.serverLevel();
            level.setDayTime(6000);
            level.setWeatherParameters(1_000_000, 0, false, false);
        });
    }

    /** Runs on the server thread, with the server's copy of the local player. */
    static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }
}
