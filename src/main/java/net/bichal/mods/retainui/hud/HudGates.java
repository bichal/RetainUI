package net.bichal.mods.retainui.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * Which vanilla HUD rows RetainUI draws itself this tick. A row is replaced
 * only in the plain case its widget reproduces exactly; anything else (creative
 * mode, absorption or more than ten hearts, poison/wither/frozen/hardcore
 * hearts, the damage blink, low-health shake, regeneration wave, the hunger
 * effect, riding a mount...) is left to vanilla, and RetainUI's widget for that
 * row draws nothing. Updated once per client tick, before the widgets poll, so
 * the layer events and the baked widgets always agree.
 */
public final class HudGates {

    private static boolean health;
    private static boolean armor;
    private static boolean food;
    private static boolean experience;

    private HudGates() {
    }

    public static void update() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        boolean hud = player != null && mc.gameMode != null && !mc.options.hideGui && !player.isSpectator();
        boolean survival = hud && mc.gameMode.canHurtPlayer();
        health = survival && plainHearts(player, mc);
        // Armor sits one row above the hearts, so it follows the hearts' layout.
        armor = health;
        food = survival && !(player.getVehicle() instanceof LivingEntity)
                && !player.hasEffect(MobEffects.HUNGER) && player.getFoodData().getSaturationLevel() > 0f;
        experience = hud && mc.gameMode.hasExperience() && player.jumpableVehicle() == null;
    }

    private static boolean plainHearts(LocalPlayer player, Minecraft mc) {
        return player.getMaxHealth() <= 20f && player.getAbsorptionAmount() <= 0f
                && player.getHealth() > 4f && player.invulnerableTime <= 0
                && !player.hasEffect(MobEffects.POISON) && !player.hasEffect(MobEffects.WITHER)
                && !player.hasEffect(MobEffects.REGENERATION) && !player.isFullyFrozen()
                && !mc.level.getLevelData().isHardcore();
    }

    public static boolean health() {
        return health;
    }

    public static boolean armor() {
        return armor;
    }

    public static boolean food() {
        return food;
    }

    public static boolean experience() {
        return experience;
    }

    /** Whether RetainUI draws any row at all this tick. */
    public static boolean any() {
        return health || armor || food || experience;
    }
}
