package net.bichal.mods.retainui.selftest;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Consumer;

/**
 * A game state to compare, set up from a neutral one on the server and then on the client.
 *
 * @param meanwhile what happens between two frames of the same tick, just before the comparison
 * @param steady    whether it looks the same twice in a row even without the mod. If not, the pictures are for people
 */
record Scenario(String name, Consumer<ServerPlayer> onServer, Consumer<Minecraft> onClient, Consumer<Minecraft> meanwhile,
                boolean benchmark, boolean steady) {

    Scenario(String name, Consumer<ServerPlayer> onServer, Consumer<Minecraft> onClient, boolean benchmark) {
        this(name, onServer, onClient, mc -> { }, benchmark, true);
    }

    static Scenario server(String name, Consumer<ServerPlayer> setup) {
        return new Scenario(name, setup, mc -> { }, false);
    }

    static Scenario client(String name, Consumer<Minecraft> setup) {
        return new Scenario(name, player -> { }, setup, false);
    }

    Scenario then(Consumer<Minecraft> action) {
        return new Scenario(name, onServer, onClient, action, benchmark, steady);
    }

    Scenario unsteady() {
        return new Scenario(name, onServer, onClient, meanwhile, benchmark, false);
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
