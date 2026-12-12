package io.github.beykusy.hopperwright;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class StonecutterControlScreen extends AbstractContainerScreen<StonecutterControlMenu> {
    private static final int LABEL = 0xff404040;
    private Button previous;
    private Button next;
    private Button mode;

    public StonecutterControlScreen(StonecutterControlMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 187);
        inventoryLabelY = 92;
    }

    @Override protected void init() {
        super.init();
        previous = addRenderableWidget(Button.builder(Component.literal("<"), b -> request(StonecutterControlMenu.PREVIOUS))
            .bounds(leftPos + 56, topPos + 32, 18, 20)
            .tooltip(Component.translatable("screen.hopperwright.previous")).build());
        next = addRenderableWidget(Button.builder(Component.literal(">"), b -> request(StonecutterControlMenu.NEXT))
            .bounds(leftPos + 102, topPos + 32, 18, 20)
            .tooltip(Component.translatable("screen.hopperwright.next")).build());
        mode = addRenderableWidget(Button.builder(modeText(), b -> request(StonecutterControlMenu.TOGGLE))
            .bounds(leftPos + 8, topPos + 55, 160, 20)
            .tooltip(Component.translatable("screen.hopperwright.mode_hint")).build());
        refreshButtons();
    }

    private void request(int action) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
    }

    private Component modeText() {
        return Component.translatable(menu.continuous() ? "screen.hopperwright.continuous" : "screen.hopperwright.pulse");
    }

    private void refreshButtons() {
        previous.active = next.active = menu.getSlot(AutomaticStonecutterEntity.INPUT).hasItem();
        mode.setMessage(modeText());
    }

    @Override protected void containerTick() {
        refreshButtons();
    }

    @Override public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int right = leftPos + imageWidth, bottom = topPos + imageHeight;
        graphics.fill(leftPos, topPos, right, bottom, 0xff202020);
        graphics.fill(leftPos + 1, topPos + 1, right - 1, bottom - 1, 0xff777777);
        graphics.fill(leftPos + 1, topPos + 1, right - 2, bottom - 2, 0xffffffff);
        graphics.fill(leftPos + 3, topPos + 3, right - 3, bottom - 3, 0xffc6c6c6);
        for (var slot : menu.slots) {
            int x = leftPos + slot.x, y = topPos + slot.y;
            graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xffeeeeee);
            graphics.fill(x - 1, y - 1, x + 16, y + 16, 0xff383838);
            graphics.fill(x, y, x + 16, y + 16,
                slot.index == StonecutterControlMenu.PREVIEW ? 0xff998f7a : 0xff8b8b8b);
        }
    }

    @Override protected void extractLabels(GuiGraphicsExtractor graphics) {
        super.extractLabels(graphics);
        label(graphics, "screen.hopperwright.input", 34);
        label(graphics, "screen.hopperwright.recipe", 88);
        label(graphics, "screen.hopperwright.output", 142);
        var preview = menu.getSlot(StonecutterControlMenu.PREVIEW).getItem();
        Component description = preview.isEmpty()
            ? Component.translatable("screen.hopperwright.pick_recipe")
            : Component.translatable("screen.hopperwright.recipe_count", preview.getHoverName(), preview.getCount());
        if (font.width(description) > 160) {
            description = Component.literal(font.plainSubstrByWidth(description.getString(), 160 - font.width("…")) + "…");
        }
        graphics.text(font, description, 88 - font.width(description) / 2, 78, LABEL, false);
    }

    private void label(GuiGraphicsExtractor graphics, String key, int center) {
        Component text = Component.translatable(key);
        graphics.text(font, text, center - font.width(text) / 2, 22, LABEL, false);
    }
}
