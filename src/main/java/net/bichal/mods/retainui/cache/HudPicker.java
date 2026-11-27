package net.bichal.mods.retainui.cache;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Finds which HUD layer is under the mouse, for picking one on screen and
 * editing its rule. While picking, the HUD is drawn live (no cache) and every
 * batch a layer draws widens that layer's box, in GUI pixels.
 */
public final class HudPicker {

    /** A layer and the box it drew in, in GUI pixels. */
    public record Pick(ResourceLocation layer, int x1, int y1, int x2, int y2) {
    }

    /** Layers covering more of the screen than this (a vignette, a tint) can't be picked. */
    private static final float MAX_COVER = 0.8f;

    private static boolean picking;
    @Nullable
    private static ResourceLocation drawing;
    private static final Map<ResourceLocation, float[]> bounds = new LinkedHashMap<>();
    private static Map<ResourceLocation, float[]> last = Map.of();
    private static final Vector3f point = new Vector3f();

    private HudPicker() {
    }

    public static boolean picking() {
        return picking;
    }

    /** Starts or stops picking; the HUD's images are redrawn after. */
    public static void setPicking(boolean on) {
        if (picking != on) {
            picking = on;
            bounds.clear();
            ChangeTracker.invalidateAll();
        }
    }

    static void beginFrame() {
        if (picking) {
            last = new LinkedHashMap<>(bounds);
            bounds.clear();
        }
        drawing = null;
    }

    static void beginLayer(ResourceLocation layer) {
        drawing = layer;
    }

    static void endLayer() {
        drawing = null;
    }

    /** A batch is about to be drawn: widens the box of the layer drawing it. */
    public static void onBatch(MeshData mesh) {
        if (!picking || drawing == null || FrameProbe.isOffscreen()) {
            return; // drawing into a framebuffer of its own (a minimap's map) is not where it shows
        }
        MeshData.DrawState state = mesh.drawState();
        VertexFormat format = state.format();
        if (!format.contains(VertexFormatElement.POSITION) || state.vertexCount() == 0) {
            return;
        }
        ByteBuffer data = mesh.vertexBuffer().duplicate().order(ByteOrder.nativeOrder());
        int base = data.position();
        int stride = format.getVertexSize();
        int offset = format.getOffset(VertexFormatElement.POSITION);
        Matrix4f view = RenderSystem.getModelViewMatrix();
        float[] box = bounds.computeIfAbsent(drawing,
                l -> new float[]{Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE});
        for (int v = 0; v < state.vertexCount(); v++) {
            int at = base + v * stride + offset;
            view.transformPosition(data.getFloat(at), data.getFloat(at + 4), data.getFloat(at + 8), point);
            box[0] = Math.min(box[0], point.x);
            box[1] = Math.min(box[1], point.y);
            box[2] = Math.max(box[2], point.x);
            box[3] = Math.max(box[3], point.y);
        }
    }

    /**
     * The layer drawn under {@code (x, y)} on the last frame, if any: the one with the
     * smallest box, so a small element is not hidden by a wide one drawn over it.
     */
    @Nullable
    public static Pick pick(double x, double y) {
        Minecraft mc = Minecraft.getInstance();
        float screen = (float) mc.getWindow().getGuiScaledWidth() * mc.getWindow().getGuiScaledHeight();
        Pick found = null;
        float smallest = Float.MAX_VALUE;
        for (Map.Entry<ResourceLocation, float[]> entry : last.entrySet()) {
            float[] box = entry.getValue();
            float area = (box[2] - box[0]) * (box[3] - box[1]);
            if (area > screen * MAX_COVER) {
                continue;
            }
            if (x >= box[0] && x < box[2] && y >= box[1] && y < box[3] && area <= smallest) {
                smallest = area;
                found = toPick(entry.getKey(), box);
            }
        }
        return found;
    }

    /** Where {@code layer} drew when it was last picked from, if it did. */
    @Nullable
    public static Pick boundsOf(ResourceLocation layer) {
        float[] box = last.get(layer);
        return box == null ? null : toPick(layer, box);
    }

    private static Pick toPick(ResourceLocation layer, float[] box) {
        return new Pick(layer, (int) Math.floor(box[0]), (int) Math.floor(box[1]),
                (int) Math.ceil(box[2]), (int) Math.ceil(box[3]));
    }
}
