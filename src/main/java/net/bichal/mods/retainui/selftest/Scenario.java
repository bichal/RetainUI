package net.bichal.mods.retainui.selftest;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Consumer;

/** A game state to compare, set up from a neutral one on the server and then on the client. */
record Scenario(String name, Consumer<ServerPlayer> onServer, Consumer<Minecraft> onClient, boolean benchmark) {

    static Scenario server(String name, Consumer<ServerPlayer> setup) {
        return new Scenario(name, setup, mc -> { }, false);
    }

    static Scenario client(String name, Consumer<Minecraft> setup) {
        return new Scenario(name, player -> { }, setup, false);
    }

    void prepare(Minecraft mc) {
        Scenarios.resetClient(mc);
        TestWorld.server(mc, player -> {
            Scenarios.resetServer(player);
            onServer.accept(player);
        });
        onClient.accept(mc);
    }
}
