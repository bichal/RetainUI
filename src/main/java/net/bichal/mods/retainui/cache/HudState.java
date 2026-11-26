package net.bichal.mods.retainui.cache;

import net.bichal.mods.retainui.mixin.BossHealthOverlayAccessor;
import net.bichal.mods.retainui.mixin.ChatComponentAccessor;
import net.bichal.mods.retainui.mixin.GuiAccessor;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.Scoreboard;

import java.util.List;

/**
 * Once per tick, a fingerprint of everything the HUD shows (the player's
 * stats, inventory and effects, the chat, the scoreboard sidebar), and whether
 * some HUD animation is running (a title, the item-name fade, a fading chat
 * line, blinking or shaking hearts, a cooldown, a boss bar...). The
 * {@link RefreshMode#CHANGES} mode redraws on the first, and while the second
 * holds, at the animation limit.
 */
final class HudState {

    private static final int CHAT_LIFETIME = 200;
    private static final int CHAT_FADE = 20;
    private static final int BLINKING_EFFECT = 200;

    private static int fingerprint;
    private static boolean animating;

    private HudState() {
    }

    static boolean animating() {
        return animating;
    }

    /** Returns true if the fingerprint changed since the last tick. */
    static boolean update() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        int previous = fingerprint;
        if (player == null || mc.level == null) {
            fingerprint = 0;
            animating = false;
            return previous != 0;
        }
        GuiAccessor gui = (GuiAccessor) mc.gui;
        boolean anim = false;
        int h = 17;

        h = 31 * h + Float.floatToIntBits(player.getHealth());
        h = 31 * h + Float.floatToIntBits(player.getAbsorptionAmount());
        h = 31 * h + Float.floatToIntBits(player.getMaxHealth());
        h = 31 * h + player.getFoodData().getFoodLevel();
        h = 31 * h + Float.floatToIntBits(player.getFoodData().getSaturationLevel());
        h = 31 * h + player.getArmorValue();
        h = 31 * h + player.getAirSupply();
        h = 31 * h + player.experienceLevel;
        h = 31 * h + Float.floatToIntBits(player.experienceProgress);
        h = 31 * h + (player.isFullyFrozen() ? 1 : 0);
        if (player.getVehicle() instanceof LivingEntity mount) {
            h = 31 * h + Float.floatToIntBits(mount.getHealth());
        }
        float health = player.getHealth() + player.getAbsorptionAmount();
        anim |= health <= 4 || player.hasEffect(MobEffects.REGENERATION); // shaking / waving hearts
        anim |= gui.retainui$healthBlinkTime() > gui.retainui$tickCount();
        h = 31 * h + Float.floatToIntBits(player.getFoodData().getExhaustionLevel());
        if (player.getFoodData().getSaturationLevel() <= 0) {
            // the food row jitters on these ticks only
            h = 31 * h + (gui.retainui$tickCount() % (player.getFoodData().getFoodLevel() * 3 + 1) == 0 ? 1 : 0);
        }
        // overlays that preview what eating would restore (AppleSkin) flash
        anim |= player.getMainHandItem().has(DataComponents.FOOD) || player.getOffhandItem().has(DataComponents.FOOD);
        anim |= player.jumpableVehicle() != null || player.isSleeping() || player.isSpectator();
        anim |= mc.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR && player.getAttackStrengthScale(0) < 1;

        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            h = 31 * h + slot;
            h = 31 * h + ItemStack.hashItemAndComponents(stack);
            h = 31 * h + stack.getCount();
            anim |= stack.getPopTime() > 0 || player.getCooldowns().isOnCooldown(stack.getItem());
        }

        for (MobEffectInstance effect : player.getActiveEffects()) {
            h = 31 * h + effect.getEffect().hashCode();
            h = 31 * h + effect.getAmplifier();
            h = 31 * h + effect.getDuration() / 20; // HUDs that print the time left change once a second
            anim |= !effect.isInfiniteDuration() && effect.getDuration() <= BLINKING_EFFECT;
        }

        if (!mc.gui.getChat().isChatFocused()) {
            int now = gui.retainui$tickCount();
            List<GuiMessage.Line> lines = ((ChatComponentAccessor) mc.gui.getChat()).retainui$lines();
            int visible = 0;
            for (GuiMessage.Line line : lines) {
                int age = now - line.addedTime();
                if (age >= CHAT_LIFETIME) {
                    break;
                }
                visible++;
                anim |= age >= CHAT_LIFETIME - CHAT_FADE;
            }
            h = 31 * h + visible;
        }
        h = 31 * h + ((ChatComponentAccessor) mc.gui.getChat()).retainui$lines().size();

        Scoreboard scoreboard = mc.level.getScoreboard();
        Objective sidebar = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (sidebar != null) {
            h = 31 * h + sidebar.getDisplayName().hashCode();
            for (PlayerScoreEntry entry : scoreboard.listPlayerScores(sidebar)) {
                h = 31 * h + entry.owner().hashCode();
                h = 31 * h + entry.value();
            }
        }

        anim |= gui.retainui$titleTime() > 0 || gui.retainui$overlayMessageTime() > 0
                || gui.retainui$toolHighlightTimer() > 0 || gui.retainui$autosaveIndicatorValue() > 0;
        anim |= !((BossHealthOverlayAccessor) mc.gui.getBossOverlay()).retainui$events().isEmpty();
        anim |= mc.options.keyPlayerList.isDown() || mc.options.showSubtitles().get();

        fingerprint = h;
        animating = anim;
        return h != previous;
    }
}
