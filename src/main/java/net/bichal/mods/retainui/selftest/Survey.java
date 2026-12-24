package net.bichal.mods.retainui.selftest;

import net.bichal.mods.retainui.RetainUI;
import net.bichal.mods.retainui.hud.RetainedLayer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * What a list of scenarios cannot have, because it depends on the mods: every item in the game, and the screen of every
 * block that opens one when used. {@code -Dretainui.selftest.survey=items,screens}
 */
final class Survey {

    private static final String WANTED = System.getProperty("retainui.selftest.survey", "");
    private static final int CELL = 18;
    private static final int OPENING_TICKS = 8, SETTLE_TICKS = 6;

    private static final Set<String> seen = new HashSet<>();
    private static List<Block> blocks;
    private static int index, waited, compared, failed;
    private static boolean itemsDone, used;

    private Survey() {
    }

    /** One step per tick. False once there is nothing left to do. */
    static boolean tick(Minecraft mc, Path directory, List<String> out) throws IOException {
        if (!itemsDone) {
            itemsDone = true;
            Scenarios.resetClient(mc);
            if (WANTED.contains("items")) {
                items(mc, directory, out);
            }
            blocks = !WANTED.contains("screens") ? List.of() : BuiltInRegistries.BLOCK.stream()
                    .filter(block -> block.defaultBlockState().hasBlockEntity() || block == Blocks.CRAFTING_TABLE
                            || block == Blocks.ANVIL || block == Blocks.STONECUTTER || block == Blocks.GRINDSTONE)
                    .toList();
            TestWorld.server(mc, Scenarios::fullInventory);
        }
        if (index == blocks.size()) {
            if (!blocks.isEmpty()) {
                out.add("survey of screens: " + compared + " compared, " + failed + " FAIL");
            }
            return false;
        }
        if (!used) {
            use(mc, blocks.get(index));
            used = true;
            waited = 0;
        } else if (++waited > (mc.screen == null ? OPENING_TICKS : SETTLE_TICKS)) {
            if (mc.screen != null && seen.add(mc.screen.getClass().getName())) {
                screen(mc, directory, out);
            }
            leave(mc);
            index++;
            used = false;
        }
        return true;
    }

    static boolean passed() {
        return failed == 0;
    }

    private static void screen(Minecraft mc, Path directory, List<String> out) throws IOException {
        String name = "screen-" + mc.screen.getClass().getSimpleName();
        SelfTest.LOGGER.info("Survey: {} of {}", mc.screen.getClass().getName(), blocks.get(index));
        HudCapture.Result result = HudCapture.compare(mc, name, directory, HudCapture.gui(mc, false));
        compared++;
        if (!result.pass()) {
            failed++;
            out.add("survey: " + mc.screen.getClass().getName() + ": " + result.describe());
        }
    }

    private static void use(Minecraft mc, Block block) {
        TestWorld.server(mc, player -> {
            BlockPos pos = TestWorld.SPAWN.south(2);
            var level = player.serverLevel();
            try {
                BlockState state = block.defaultBlockState();
                level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                block.setPlacedBy(level, pos, state, player, new ItemStack(block));
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
                if (!level.getBlockState(pos).useItemOn(ItemStack.EMPTY, level, player, InteractionHand.MAIN_HAND, hit).consumesAction()) {
                    level.getBlockState(pos).useWithoutItem(level, player, hit);
                }
            } catch (RuntimeException | LinkageError e) {
                SelfTest.LOGGER.info("Survey: {} cannot be used here: {}", block, e.toString());
            }
        });
    }

    private static void leave(Minecraft mc) {
        if (mc.player.containerMenu != mc.player.inventoryMenu) {
            mc.player.closeContainer();
        }
        mc.setScreen(null);
        TestWorld.server(mc, player -> {
            try {
                player.closeContainer();
                player.serverLevel().removeBlockEntity(TestWorld.SPAWN.south(2));
                player.serverLevel().setBlock(TestWorld.SPAWN.south(2), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            } catch (RuntimeException e) {
                SelfTest.LOGGER.info("Survey: cannot clear: {}", e.toString());
            }
        });
    }

    /** Pages of them, in the HUD. */
    private static void items(Minecraft mc, Path directory, List<String> out) throws IOException {
        List<ItemStack> all = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).map(ItemStack::new).toList();
        int columns = mc.getWindow().getGuiScaledWidth() / CELL, rows = mc.getWindow().getGuiScaledHeight() / CELL;
        int scale = (int) mc.getWindow().getGuiScale();
        Set<ResourceLocation> wrong = new TreeSet<>();
        int page = 0;
        for (int from = 0; from < all.size(); from += columns * rows, page++) {
            List<ItemStack> stacks = all.subList(from, Math.min(from + columns * rows, all.size()));
            var layer = new RetainedLayer(ResourceLocation.fromNamespaceAndPath(RetainUI.MOD_ID, "items"), (graphics, delta) -> page(graphics, stacks, columns));
            HudCapture.Result result = HudCapture.compare(mc, "items-" + page, directory, (graphics, retained) -> layer.render(graphics, DeltaTracker.ZERO));
            result.differing().stream().forEach(pixel -> {
                int cell = pixel / result.width() / scale / CELL * columns + pixel % result.width() / scale / CELL;
                if (cell < stacks.size()) {
                    wrong.add(BuiltInRegistries.ITEM.getKey(stacks.get(cell).getItem()));
                }
            });
            if (layer.refused() || !result.pass()) {
                failed++;
                out.add("survey: page " + page + (layer.refused() ? " not retained: " : ": ") + result.describe());
            }
        }
        out.add("survey of items: " + all.size() + " in " + page + " pages, " + wrong.size() + " differ"
                + (wrong.isEmpty() ? "" : ": " + new ArrayList<>(wrong)));
    }

    private static void page(GuiGraphics graphics, List<ItemStack> stacks, int columns) {
        for (int i = 0; i < stacks.size(); i++) {
            graphics.renderItem(stacks.get(i), i % columns * CELL + 1, i / columns * CELL + 1);
        }
    }
}
