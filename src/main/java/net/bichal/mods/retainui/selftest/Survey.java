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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * What a list of scenarios cannot have, because it depends on the mods: every item in the game, and the screen of every
 * block that opens one when used. {@code -Dretainui.selftest.survey=items,screens}
 */
final class Survey {

    private static final String WANTED = System.getProperty("retainui.selftest.survey", "");
    private static final int CELL = 18;
    private static final int PLACING_TICKS = 20, OPENING_TICKS = 6, SETTLE_TICKS = 6;

    /** Blocks whose menu throws the player out when opened by nobody. */
    private static final List<String> SKIPPED = Stream.of(System.getProperty("retainui.selftest.skip", "").split(","))
            .filter(start -> !start.isBlank()).toList();
    private static final Set<String> seen = new HashSet<>();
    private static List<Block> blocks;
    private static int index, waited, compared, failed;
    private static boolean itemsDone, placed, used;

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
                    .filter(block -> SKIPPED.stream().noneMatch(BuiltInRegistries.BLOCK.getKey(block).toString()::startsWith))
                    .toList();
            TestWorld.server(mc, Scenarios::fullInventory);
        }
        if (index == blocks.size()) {
            if (!blocks.isEmpty()) {
                out.add("survey of screens: " + compared + " compared, " + failed + " FAIL");
            }
            return false;
        }
        if (!placed) {
            place(mc, blocks.get(index));
            placed = true;
            waited = 0;
        } else if (!used) {
            // The client has to know of the block first.
            waited++;
            if (waited > 1 && mc.level.getBlockState(place()).is(blocks.get(index))) {
                use(mc, blocks.get(index));
                used = true;
                waited = 0;
            } else if (waited > PLACING_TICKS) {
                index++;
                placed = false;
            }
        } else if (++waited > (mc.screen == null ? OPENING_TICKS : SETTLE_TICKS)) {
            if (mc.screen != null && seen.add(mc.screen.getClass().getName())) {
                screen(mc, directory, out);
            }
            leave(mc);
            index++;
            placed = used = false;
        }
        return true;
    }

    static boolean passed() {
        return failed == 0;
    }

    private static void screen(Minecraft mc, Path directory, List<String> out) throws IOException {
        String name = "screen-" + mc.screen.getClass().getSimpleName();
        SelfTest.LOGGER.info("Survey: {} of {}", mc.screen.getClass().getName(), blocks.get(index));
        RetainedLayer.recordAgain();
        HudCapture.Result result = HudCapture.compare(mc, name, directory, HudCapture.gui(mc, false));
        compared++;
        if (!result.pass()) {
            failed++;
            out.add("survey: " + mc.screen.getClass().getName() + ": " + result.describe());
        }
    }

    /** In turns, for what still comes from a block after its turn. */
    private static BlockPos place() {
        return TestWorld.SPAWN.offset(index % 5 - 2, 0, 2 + index / 5 % 2);
    }

    private static void place(Minecraft mc, Block block) {
        BlockPos pos = place();
        onServer(mc, player -> {
            var level = player.serverLevel();
            level.removeBlockEntity(pos);
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
            block.setPlacedBy(level, pos, block.defaultBlockState(), player, new ItemStack(block));
        });
    }

    private static void use(Minecraft mc, Block block) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(place()), Direction.NORTH, place(), false);
        onServer(mc, player -> {
            var level = player.serverLevel();
            var state = level.getBlockState(hit.getBlockPos());
            if (state.is(block) && !state.useItemOn(ItemStack.EMPTY, level, player, InteractionHand.MAIN_HAND, hit).consumesAction()) {
                state.useWithoutItem(level, player, hit);
            }
        });
    }

    private static void leave(Minecraft mc) {
        if (mc.player.containerMenu != mc.player.inventoryMenu) {
            mc.player.closeContainer();
        }
        mc.setScreen(null);
        onServer(mc, ServerPlayer::closeContainer);
    }

    /** Not every block takes to being placed by nobody. */
    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        String block = blocks.get(index).toString();
        TestWorld.server(mc, player -> {
            try {
                action.accept(player);
            } catch (RuntimeException | LinkageError e) {
                SelfTest.LOGGER.info("Survey: {} does not work here: {}", block, e.toString());
            }
        });
    }

    /** Pages of them, in the HUD. */
    private static void items(Minecraft mc, Path directory, List<String> out) throws IOException {
        List<ItemStack> all = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).map(ItemStack::new).toList();
        int columns = mc.getWindow().getGuiScaledWidth() / CELL, rows = mc.getWindow().getGuiScaledHeight() / CELL;
        int scale = (int) mc.getWindow().getGuiScale();
        Map<ResourceLocation, Integer> wrong = new TreeMap<>();
        int page = 0;
        for (int from = 0; from < all.size(); from += columns * rows, page++) {
            List<ItemStack> stacks = all.subList(from, Math.min(from + columns * rows, all.size()));
            var layer = new RetainedLayer(ResourceLocation.fromNamespaceAndPath(RetainUI.MOD_ID, "items"), (graphics, delta) -> page(graphics, stacks, columns));
            HudCapture.Result result = HudCapture.compare(mc, "items-" + page, directory, (graphics, retained) -> layer.render(graphics, DeltaTracker.ZERO));
            result.differing().stream().forEach(pixel -> {
                int cell = pixel / result.width() / scale / CELL * columns + pixel % result.width() / scale / CELL;
                if (cell < stacks.size()) {
                    wrong.merge(BuiltInRegistries.ITEM.getKey(stacks.get(cell).getItem()), 1, Integer::sum);
                }
            });
            if (layer.refused() || !result.pass()) {
                failed++;
                out.add("survey: page " + page + (layer.refused() ? " not retained: " : ": ") + result.describe());
            }
        }
        out.add("survey of items: " + all.size() + " in " + page + " pages, " + wrong.size() + " differ"
                + (wrong.isEmpty() ? "" : ", by pixels: " + wrong));
    }

    private static void page(GuiGraphics graphics, List<ItemStack> stacks, int columns) {
        for (int i = 0; i < stacks.size(); i++) {
            graphics.renderItem(stacks.get(i), i % columns * CELL + 1, i / columns * CELL + 1);
        }
    }
}
