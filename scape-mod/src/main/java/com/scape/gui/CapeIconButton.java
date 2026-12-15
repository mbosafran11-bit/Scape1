package com.scape.gui;

import com.scape.cape.CapeManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Original Minecraft-style 20x20 square stone button (matching Language / Accessibility buttons)
 * with the clean transparent SCape icon centered inside (no black background square).
 */
public class CapeIconButton extends AbstractWidget {

    private static final WidgetSprites VANILLA_BUTTON_SPRITES = new WidgetSprites(
        Identifier.withDefaultNamespace("widget/button"),
        Identifier.withDefaultNamespace("widget/button_disabled"),
        Identifier.withDefaultNamespace("widget/button_highlighted")
    );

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
        graphics.blitSprite(
            RenderPipelines.GUI_TEXTURED,
            VANILLA_BUTTON_SPRITES.get(this.active, this.isHoveredOrFocused()),
            this.getX(),
            this.getY(),
            this.getWidth(),
            this.getHeight()
        );

        int pad = 3;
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
