package net.bichal.mods.retainui.mixin;

import net.bichal.mods.retainui.hud.HudState;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game handles packets before each frame, not just in ticks. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {

    /** At the end, which only the call on the main thread gets to. */
    @Inject(method = {"handleContainerSetSlot", "handleContainerContent"}, at = @At("TAIL"))
    private void retainui$itemsChanged(CallbackInfo callback) {
        HudState.changed();
    }
}
