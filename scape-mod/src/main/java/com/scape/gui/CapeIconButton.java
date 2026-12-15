package com.scape.gui;

import com.scape.cape.CapeManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Clean transparent cape icon button placed on game UI screens.
 * Intentionally renders with NO black square background box.
 */
public class CapeIconButton extends AbstractWidget {

    private static final Identifier CAPE_ICON_TEXTURE =
        Identifier.fromNamespaceAndPath(CapeManager.MOD_ID, "textures/gui/cape_icon.png");

    private final Screen parentScreen;

    public CapeIconButton(int x, int y, int width, int height, Screen parentScreen) {
        super(x, y, width, height, Component.translatable("gui.scape.button.tooltip"));
        this.parentScreen = parentScreen;
        this.setTooltip(Tooltip.create(Component.translatable("gui.scape.button.tooltip")));
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        boolean hovered = this.isHoveredOrFocused();

        // Subtle translucent highlight only on hover/focus; never draw a black background box
        if (hovered) {
            int x1 = this.getX();
            int y1 = this.getY();
            int x2 = x1 + this.getWidth();
            int y2 = y1 + this.getHeight();
            graphics.fill(x1, y1, x2, y2, 0x2EFFFFFF);
            graphics.fill(x1, y1, x2, y1 + 1, 0xCCF59E0B);
            graphics.fill(x1, y2 - 1, x2, y2, 0xCCF59E0B);
            graphics.fill(x1, y1 + 1, x1 + 1, y2 - 1, 0xCCF59E0B);
            graphics.fill(x2 - 1, y1 + 1, x2, y2 - 1, 0xCCF59E0B);
        }

        int pad = hovered ? 1 : 2;
        int iconW = Math.max(8, this.getWidth() - pad * 2);
        int iconH = Math.max(8, this.getHeight() - pad * 2);

        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            CAPE_ICON_TEXTURE,
            this.getX() + pad,
            this.getY() + pad,
            0.0F,
            0.0F,
            iconW,
            iconH,
            iconW,
            iconH
        );
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        Minecraft.getInstance().gui.setScreen(new SCapeScreen(parentScreen));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}
