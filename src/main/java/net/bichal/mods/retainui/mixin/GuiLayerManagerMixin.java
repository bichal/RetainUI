package net.bichal.mods.retainui.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.bichal.mods.retainui.experimental.HudSnapshot;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.GuiLayerManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GuiLayerManager.class, remap = false)
abstract class GuiLayerManagerMixin {

    @Shadow
    private void renderInner(GuiGraphics graphics, DeltaTracker delta) {
        throw new AssertionError();
    }

    @WrapMethod(method = "render")
    private void retainui$render(GuiGraphics graphics, DeltaTracker delta, Operation<Void> original) {
        if (!HudSnapshot.draw(graphics, to -> original.call(to, delta), to -> renderInner(to, delta))) {
            original.call(graphics, delta);
        }
    }

    /** A canceled one skips the layer, and its other event. */
    @WrapOperation(method = "renderInner", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/neoforged/bus/api/IEventBus;post(Lnet/neoforged/bus/api/Event;)Lnet/neoforged/bus/api/Event;"))
    private Event retainui$layer(IEventBus bus, Event event, Operation<Event> original) {
        if (event instanceof RenderGuiLayerEvent.Pre layer && !HudSnapshot.wants(layer.getName())) {
            layer.setCanceled(true);
            return layer;
        }
        return original.call(bus, event);
    }
}
