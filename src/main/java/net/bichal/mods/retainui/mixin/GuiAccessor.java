package net.bichal.mods.retainui.mixin;

import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Timers of vanilla HUD animations, read by {@code HudState}. */
@Mixin(Gui.class)
public interface GuiAccessor {

    @Accessor("titleTime")
    int retainui$titleTime();

    @Accessor("overlayMessageTime")
    int retainui$overlayMessageTime();

    @Accessor("toolHighlightTimer")
    int retainui$toolHighlightTimer();

    @Accessor("healthBlinkTime")
    long retainui$healthBlinkTime();

    @Accessor("tickCount")
    int retainui$tickCount();

    @Accessor("autosaveIndicatorValue")
    float retainui$autosaveIndicatorValue();
}
