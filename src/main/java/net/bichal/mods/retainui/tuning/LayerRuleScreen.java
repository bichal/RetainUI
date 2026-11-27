package net.bichal.mods.retainui.tuning;

import net.bichal.mods.retainui.RetainUI;
import net.bichal.mods.retainui.cache.HudPicker;
import net.bichal.mods.retainui.cache.RefreshMode;
import net.bichal.mods.retainui.cache.Resolution;
import net.bichal.mods.retainui.config.RetainUIConfig;
import net.bichal.mods.retainui.config.RetainUIConfig.LayerRule;
import net.bichal.mods.retainui.config.RetainUIConfig.Limit;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Edits the layer rule of one HUD element, picked on screen: what it applies to (the element
 * or all of its mod), its refresh mode, most and fewest redraws per second, image size and
 * whether it is checked for changes. Every change applies at once, so its effect shows on the
 * HUD behind (and in the debug overlay's list); Done keeps it, Cancel puts the rules back.
 */
public final class LayerRuleScreen extends Screen implements TuningScreen {

    private static final ResourceLocation OWN_ROWS = ResourceLocation.fromNamespaceAndPath(RetainUI.MOD_ID, "hud_rows");
    private static final int PANEL_WIDTH = 270;
    private static final int LABEL_WIDTH = 108;
    private static final int ROW = 24;

    private final ResourceLocation layer;
    private final List<String> original;
    /** The rule this element had when the screen opened, replaced by the edited one. */
    @Nullable
    private final String loaded;

    private boolean wholeMod;
    private RefreshMode mode;
    private Resolution resolution;
    private boolean checks;
    private String maxText;
    private String minText;
    @Nullable
    private Component problem;

    private int left;
    private int top;

    public LayerRuleScreen(ResourceLocation layer) {
        super(Component.translatable("retainui.tuning.rule", layer.toString()));
        this.layer = layer;
        this.original = List.copyOf(RetainUIConfig.LAYER_RULES.get());
        String found = null;
        LayerRule rule = null;
        for (String entry : original) { // a rule for the layer itself wins over its mod's
            LayerRule parsed = LayerRule.parse(entry);
            if (parsed != null && layer.equals(parsed.layer())) {
                found = entry;
                rule = parsed;
            } else if (parsed != null && parsed.layer() == null && parsed.namespace().equals(layer.getNamespace())
                    && rule == null) {
                found = entry;
                rule = parsed;
            }
        }
        this.loaded = found;
        if (rule != null) {
            wholeMod = rule.layer() == null;
            mode = rule.mode();
            resolution = rule.resolution();
            checks = rule.checks();
            maxText = String.valueOf(rule.maxFps());
            minText = String.valueOf(rule.minFps());
        } else {
            Limit limit = defaultLimit(layer);
            mode = limit.mode().get();
            resolution = limit.resolution().get();
            checks = true;
            maxText = String.valueOf(limit.maxFps().get());
            minText = "0";
        }
    }

    /** The group an element without a rule of its own falls in (see {@code HudCache#groupOf}). */
    private static Limit defaultLimit(ResourceLocation layer) {
        if (layer.equals(VanillaGuiLayers.DEBUG_OVERLAY)) {
            return RetainUIConfig.DEBUG;
        }
        if (layer.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) || layer.equals(OWN_ROWS)) {
            return RetainUIConfig.VANILLA;
        }
        return RetainUIConfig.MODS;
    }

    @Override
    protected void init() {
        int height = 30 + 6 * ROW + 28;
        left = width / 2 - PANEL_WIDTH / 2;
        top = Math.max(4, this.height / 2 - height / 2);
        int x = left + 8 + LABEL_WIDTH;
        int w = PANEL_WIDTH - 16 - LABEL_WIDTH;
        int y = top + 24;

        String namespace = layer.getNamespace();
        addRenderableWidget(CycleButton.<Boolean>builder(all -> all
                        ? Component.translatable("retainui.tuning.rule.mod", namespace)
                        : Component.translatable("retainui.tuning.rule.element"))
                .withValues(false, true)
                .withInitialValue(wholeMod)
                .displayOnlyValue()
                .create(x, y, w, 20, Component.empty(), (button, value) -> {
                    wholeMod = value;
                    apply();
                }));
        y += ROW;
        addRenderableWidget(CycleButton.<RefreshMode>builder(m -> Component.literal(m.name()))
                .withValues(RefreshMode.values())
                .withInitialValue(mode)
                .displayOnlyValue()
                .create(x, y, w, 20, Component.empty(), (button, value) -> {
                    mode = value;
                    apply();
                }));
        y += ROW;
        addRenderableWidget(number(x, y, w, maxText, text -> {
            maxText = text;
            apply();
        }));
        y += ROW;
        addRenderableWidget(number(x, y, w, minText, text -> {
            minText = text;
            apply();
        }));
        y += ROW;
        addRenderableWidget(CycleButton.<Resolution>builder(r -> Component.literal(r.name()))
                .withValues(Resolution.values())
                .withInitialValue(resolution)
                .displayOnlyValue()
                .create(x, y, w, 20, Component.empty(), (button, value) -> {
                    resolution = value;
                    apply();
                }));
        y += ROW;
        addRenderableWidget(CycleButton.onOffBuilder(checks)
                .displayOnlyValue()
                .create(x, y, w, 20, Component.empty(), (button, value) -> {
                    checks = value;
                    apply();
                }));
        y += ROW + 4;

        int bw = (PANEL_WIDTH - 16 - 8) / 3;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> done())
                .bounds(left + 8, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("retainui.tuning.rule.remove"), b -> remove())
                .bounds(left + 12 + bw, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(left + 16 + 2 * bw, y, bw, 20).build());
    }

    private EditBox number(int x, int y, int w, String value, java.util.function.Consumer<String> responder) {
        EditBox box = new EditBox(font, x + 1, y + 1, w - 2, 18, Component.empty());
        box.setMaxLength(4);
        box.setFilter(text -> text.chars().allMatch(Character::isDigit));
        box.setValue(value);
        box.setResponder(responder);
        return box;
    }

    /** The edited rule, or null (with {@link #problem} set) if a field is not valid. */
    @Nullable
    private LayerRule edited() {
        int max;
        int min;
        try {
            max = Integer.parseInt(maxText);
            min = minText.isEmpty() ? 0 : Integer.parseInt(minText);
        } catch (NumberFormatException e) {
            problem = Component.translatable("retainui.tuning.rule.bad_max");
            return null;
        }
        if (max < 1 || max > 1000) {
            problem = Component.translatable("retainui.tuning.rule.bad_max");
            return null;
        }
        if (min > max) {
            problem = Component.translatable("retainui.tuning.rule.bad_min");
            return null;
        }
        problem = null;
        return new LayerRule(layer.getNamespace(), wholeMod ? null : layer, mode, max, resolution, min, checks);
    }

    /** Puts the edited rule in place of the loaded one, live (not saved yet). */
    private void apply() {
        LayerRule rule = edited();
        if (rule != null) {
            RetainUIConfig.LAYER_RULES.set(rules(rule));
        }
    }

    private List<String> rules(@Nullable LayerRule rule) {
        List<String> rules = new ArrayList<>();
        for (String entry : original) {
            LayerRule parsed = LayerRule.parse(entry);
            boolean replaced = entry.equals(loaded) || rule != null && parsed != null && parsed.target().equals(rule.target());
            if (!replaced) {
                rules.add(entry);
            }
        }
        if (rule != null) {
            rules.add(rule.toString());
        }
        return rules;
    }

    private void done() {
        if (edited() == null) {
            return;
        }
        apply();
        RetainUIConfig.LAYER_RULES.save();
        close();
    }

    private void remove() {
        RetainUIConfig.LAYER_RULES.set(rules(null));
        RetainUIConfig.LAYER_RULES.save();
        close();
    }

    /** Esc or Cancel: the rules as they were. */
    @Override
    public void onClose() {
        RetainUIConfig.LAYER_RULES.set(original);
        close();
    }

    private void close() {
        if (minecraft != null) {
            minecraft.setScreen(new HudPickerScreen());
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        HudPickerScreen.outline(graphics, HudPicker.boundsOf(layer), 0x20FFFFFF);
        int height = 30 + 6 * ROW + 28;
        graphics.fill(left, top, left + PANEL_WIDTH, top + height, 0xE0101010);
        graphics.renderOutline(left, top, PANEL_WIDTH, height, 0xFF606060);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, top + 8, 0xFFFFFFFF);
        String[] labels = {"applies", "mode", "max", "min", "resolution", "checks"};
        int y = top + 24 + 6;
        for (String label : labels) {
            graphics.drawString(font, Component.translatable("retainui.tuning.rule." + label), left + 8, y, 0xFFC0C0C0, false);
            y += ROW;
        }
        if (problem != null) {
            graphics.drawCenteredString(font, problem, width / 2, top + 30 + 6 * ROW + 28 + 4, 0xFFFF6060);
        }
    }

}
