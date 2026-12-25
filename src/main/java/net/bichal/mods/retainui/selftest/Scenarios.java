package net.bichal.mods.retainui.selftest;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ShareToLanScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.neoforged.neoforge.client.ClientHooks;

import java.util.List;

/** The list of game states, and the neutral state each of them starts from. */
final class Scenarios {

    static final List<Scenario> ALL = List.of(
            Scenario.server("full-health", player -> { }),
            Scenario.server("hurt-armor-food", player -> {
                player.setHealth(7);
                wearArmor(player);
                food(player, 13);
            }),
            Scenario.server("two-heart-rows", player -> {
                player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(30);
                player.setHealth(27);
                effect(player, MobEffects.ABSORPTION, 1);
            }),
            Scenario.server("poison", player -> effect(player, MobEffects.POISON, 0)),
            Scenario.server("hunger-effect", player -> {
                food(player, 11);
                effect(player, MobEffects.HUNGER, 0);
            }),
            Scenario.server("underwater", player -> {
                column(player.serverLevel(), Blocks.WATER, Blocks.BARRIER);
                player.setAirSupply(160);
            }),
            Scenario.server("horse", Scenarios::rideHorse),
            Scenario.server("creative", player -> player.setGameMode(GameType.CREATIVE)),
            Scenario.server("spectator", player -> player.setGameMode(GameType.SPECTATOR)),
            Scenario.client("hide-gui", mc -> mc.options.hideGui = true),
            Scenario.client("chat", Scenarios::chat),
            experience("xp-empty", 0f),
            experience("xp-partial", 0.37f),
            experience("xp-full", 1f),
            Scenario.server("items", Scenarios::items),
            Scenario.server("all-kinds-of-items", Scenarios::allKindsOfItems),
            Scenario.server("cooldown", player -> {
                items(player);
                player.getCooldowns().addCooldown(Items.APPLE, 200);
            }),
            Scenario.server("effects", player -> {
                effect(player, MobEffects.DIG_SPEED, 1);
                effect(player, MobEffects.NIGHT_VISION, 0);
                effect(player, MobEffects.MOVEMENT_SLOWDOWN, 0);
            }),
            Scenario.server("stasis", player -> { }),
            Scenario.server("sidebar", Scenarios::sidebar),
            new Scenario("player-list", Scenarios::sidebar, mc -> mc.options.keyPlayerList.setDown(true), false),
            new Scenario("inventory", Scenarios::items, mc -> mc.setScreen(new InventoryScreen(mc.player)), false),
            Scenario.server("mouse-wheel", Scenarios::items).then(mc -> mc.player.getInventory().selected = 5),
            new Scenario("click-in-inventory", Scenarios::items, mc -> mc.setScreen(new InventoryScreen(mc.player)), false)
                    .then(mc -> clickSlot(mc, 37)),
            new Scenario("debug-screen", player -> { }, mc -> mc.getDebugOverlay().toggleOverlay(), true).unsteady(),
            new Scenario("creative-inventory", player -> player.setGameMode(GameType.CREATIVE), mc -> mc.setScreen(
                    new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), true)), false),
            Scenario.client("advancements", mc -> mc.setScreen(new AdvancementsScreen(mc.player.connection.getAdvancements()))),
            Scenario.client("chat-screen", mc -> mc.setScreen(new ChatScreen("/gamemode "))),
            Scenario.client("options", mc -> mc.setScreen(new OptionsScreen(new ShareToLanScreen(null), mc.options))),
            Scenario.client("title", mc -> {
                mc.gui.setTitle(Component.literal("Title"));
                mc.gui.setSubtitle(Component.literal("Subtitle").withStyle(ChatFormatting.YELLOW));
                mc.gui.setOverlayMessage(Component.literal("Action bar"), false);
            }),
            new Scenario("full-inventory", Scenarios::fullInventory, mc -> mc.setScreen(new InventoryScreen(mc.player)), true),
            new Scenario("benchmark", player -> {
                wearArmor(player);
                food(player, 17);
                experienceLevels(player, 0.5f);
                items(player);
            }, mc -> {
                for (int i = 1; i <= 10; i++) {
                    say(mc, Component.literal("Benchmark chat line " + i + " of ten"));
                }
            }, true));

    private Scenarios() {
    }

    static void resetClient(Minecraft mc) {
        mc.setScreen(null);
        mc.options.hideGui = false;
        mc.options.keyPlayerList.setDown(false);
        mc.gui.getChat().clearMessages(true);
        mc.gui.clear();
        mc.gui.resetTitleTimes();
        if (mc.getDebugOverlay().showDebugScreen()) {
            mc.getDebugOverlay().toggleOverlay();
        }
        mc.player.getInventory().selected = 0;
    }

    static void resetServer(ServerPlayer player) {
        var vehicle = player.getVehicle();
        if (vehicle != null) {
            player.stopRiding();
            vehicle.discard();
        }
        Scoreboard scoreboard = player.serverLevel().getScoreboard();
        List.copyOf(scoreboard.getObjectives()).forEach(scoreboard::removeObjective);
        player.getCooldowns().removeCooldown(Items.APPLE);
        player.setGameMode(GameType.SURVIVAL);
        player.removeAllEffects();
        player.getInventory().clearContent();
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
        player.setHealth(20);
        player.setAbsorptionAmount(0);
        food(player, 20);
        player.setAirSupply(player.getMaxAirSupply());
        experienceLevels(player, 0);
        column(player.serverLevel(), Blocks.AIR, Blocks.AIR);
        BlockPos spawn = TestWorld.SPAWN;
        player.teleportTo(player.serverLevel(), spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0, 0);
    }

    static String clientState(Minecraft mc) {
        var p = mc.player;
        return "gui=" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight()
                + " mode=" + mc.gameMode.getPlayerMode().getName() + " health=" + p.getHealth() + "/" + p.getMaxHealth()
                + " absorption=" + p.getAbsorptionAmount() + " armor=" + p.getArmorValue()
                + " food=" + p.getFoodData().getFoodLevel() + " air=" + p.getAirSupply() + " xp=" + p.experienceProgress
                + " vehicle=" + (p.getVehicle() == null ? "none" : p.getVehicle().getType().toShortString());
    }

    private static Scenario experience(String name, float progress) {
        return Scenario.server(name, player -> experienceLevels(player, progress));
    }

    private static void experienceLevels(ServerPlayer player, float progress) {
        player.experienceProgress = progress;
        player.setExperienceLevels(progress == 0 ? 0 : 7);
    }

    private static void food(ServerPlayer player, int level) {
        player.getFoodData().setFoodLevel(level);
        player.getFoodData().setSaturation(5);
    }

    private static void effect(ServerPlayer player, Holder<MobEffect> effect, int amplifier) {
        player.addEffect(new MobEffectInstance(effect, 20 * 600, amplifier));
    }

    private static void wearArmor(ServerPlayer player) {
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
    }

    private static void items(ServerPlayer player) {
        ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
        tool.setDamageValue(180);
        var inventory = player.getInventory();
        inventory.setItem(0, tool);
        inventory.setItem(1, new ItemStack(Items.APPLE, 64));
        inventory.setItem(2, new ItemStack(Blocks.GRASS_BLOCK, 12));
        inventory.setItem(8, new ItemStack(Items.DIAMOND_SWORD));
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TORCH, 16));
    }

    /** In both places a player sees one, so that the player list opens in a world of one's own. */
    private static void sidebar(ServerPlayer player) {
        Scoreboard scoreboard = player.serverLevel().getScoreboard();
        Objective objective = scoreboard.addObjective("selftest", ObjectiveCriteria.DUMMY,
                Component.literal("Scores").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                ObjectiveCriteria.RenderType.INTEGER, false, null);
        for (int i = 0; i < 10; i++) {
            scoreboard.getOrCreatePlayerScore(ScoreHolder.forNameOnly("holder " + i), objective).set(i * 7);
        }
        scoreboard.getOrCreatePlayerScore(player, objective).set(42);
        scoreboard.setDisplayObjective(DisplaySlot.SIDEBAR, objective);
        scoreboard.setDisplayObjective(DisplaySlot.LIST, objective);
    }

    /** Flat, block, see-through, tinted, damaged, glinting, animated, and drawn by code of its own. */
    private static void allKindsOfItems(ServerPlayer player) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        sword.setDamageValue(700);
        ItemStack tunic = new ItemStack(Items.LEATHER_CHESTPLATE);
        tunic.set(DataComponents.DYED_COLOR, new DyedItemColor(0x3377CC, true));
        List<ItemStack> stacks = List.of(sword, new ItemStack(Blocks.RED_STAINED_GLASS, 3), new ItemStack(Blocks.CHEST, 5),
                new ItemStack(Blocks.MAGMA_BLOCK, 64), tunic, new ItemStack(Items.COMPASS), new ItemStack(Blocks.OAK_LEAVES, 9),
                new ItemStack(Items.SHIELD), new ItemStack(Blocks.RED_STAINED_GLASS_PANE, 2));
        for (int slot = 0; slot < stacks.size(); slot++) {
            player.getInventory().setItem(slot, stacks.get(slot));
        }
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Blocks.OAK_STAIRS, 7));
    }

    static void fullInventory(ServerPlayer player) {
        allKindsOfItems(player);
        wearArmor(player);
        List<ItemLike> more = List.of(Items.BREAD, Blocks.STONE, Blocks.FURNACE, Items.IRON_INGOT, Blocks.OAK_LOG, Items.STICK,
                Items.BUCKET, Blocks.CACTUS, Items.POTION, Blocks.SLIME_BLOCK, Items.ARROW, Blocks.RAIL, Blocks.ANVIL, Items.CLOCK);
        for (int slot = 9; slot < 36; slot++) {
            ItemStack stack = new ItemStack(more.get(slot % more.size()));
            stack.setCount(Math.min(stack.getMaxStackSize(), slot));
            player.getInventory().setItem(slot, stack);
        }
    }

    private static void column(ServerLevel level, Block inside, Block wall) {
        for (int y = 0; y < 3; y++) {
            BlockPos pos = TestWorld.SPAWN.above(y);
            for (BlockPos side : List.of(pos.north(), pos.south(), pos.east(), pos.west())) {
                level.setBlockAndUpdate(side, wall.defaultBlockState());
            }
            level.setBlockAndUpdate(pos, inside.defaultBlockState());
        }
    }

    private static void rideHorse(ServerPlayer player) {
        Horse horse = EntityType.HORSE.create(player.serverLevel());
        horse.moveTo(player.getX(), player.getY(), player.getZ(), 0, 0);
        horse.setNoAi(true);
        horse.setTamed(true);
        horse.equipSaddle(new ItemStack(Items.SADDLE), null);
        horse.getAttribute(Attributes.MAX_HEALTH).setBaseValue(26);
        horse.setHealth(17);
        player.serverLevel().addFreshEntity(horse);
        player.startRiding(horse, true);
    }

    /** As the mouse handler does it. */
    private static void clickSlot(Minecraft mc, int index) {
        var screen = (InventoryScreen) mc.screen;
        Slot slot = screen.getMenu().slots.get(index);
        double x = screen.getGuiLeft() + slot.x + 8, y = screen.getGuiTop() + slot.y + 8;
        ClientHooks.onScreenMouseClickedPre(screen, x, y, 0);
        screen.mouseClicked(x, y, 0);
        if (slot.hasItem() || screen.getMenu().getCarried().isEmpty()) {
            throw new IllegalStateException("The click did not take the item");
        }
    }

    private static void chat(Minecraft mc) {
        say(mc, Component.literal("Plain white line"));
        say(mc, Component.literal("Red ").withStyle(ChatFormatting.RED)
                .append(Component.literal("green ").withStyle(ChatFormatting.GREEN))
                .append(Component.literal("blue").withStyle(ChatFormatting.BLUE)));
        say(mc, Component.literal("Bold text").withStyle(ChatFormatting.BOLD));
        say(mc, Component.literal("Italic text").withStyle(ChatFormatting.ITALIC));
        say(mc, Component.literal("Underlined text").withStyle(ChatFormatting.UNDERLINE));
        say(mc, Component.literal("Non-ASCII: \u00e9 \u00f1 \u65e5\u672c"));
        say(mc, Component.literal("A long line that has to wrap. ".repeat(5).trim()).withStyle(ChatFormatting.GOLD));
        // What the player typed, which vanilla keeps for the up arrow and never draws on the HUD.
        mc.gui.getChat().addRecentChat("typed by the player, not a received message");
    }

    private static void say(Minecraft mc, Component message) {
        mc.gui.getChat().addMessage(message);
    }
}
