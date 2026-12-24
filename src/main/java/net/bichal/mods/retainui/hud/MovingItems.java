package net.bichal.mods.retainui.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** The items that look different in every frame, and not just in every tick. Glinting ones are Stasis's business. */
public final class MovingItems {

    private MovingItems() {
    }

    /** It is cooling down, or was just picked up and still bounces in the hotbar. */
    public static boolean moves(Player player, ItemStack stack) {
        return !stack.isEmpty() && (stack.getPopTime() > 0 || player.getCooldowns().isOnCooldown(stack.getItem()));
    }

    /** Whether the hotbar has one. That of a spectator is a menu which fades. */
    public static boolean inHotbar() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode.getPlayerMode() == GameType.SPECTATOR || !(mc.getCameraEntity() instanceof Player player)) {
            return true;
        }
        for (int slot = 0; slot < 9; slot++) {
            if (moves(player, player.getInventory().items.get(slot))) {
                return true;
            }
        }
        return moves(player, player.getOffhandItem());
    }
}
