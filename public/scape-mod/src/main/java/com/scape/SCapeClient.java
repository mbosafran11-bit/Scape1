package com.scape;

import com.scape.cape.CapeManager;
import com.scape.gui.CapeIconButton;
import com.scape.net.CapeClientNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;

import java.util.List;

public class SCapeClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        CapeManager.init();
        CapeClientNetworking.init();

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof TitleScreen) {
                List<AbstractWidget> widgets = Screens.getWidgets(screen);
                int btnX = scaledWidth / 2 + 104;
                int btnY = scaledHeight / 4 + 48 + 48;

                // Anchor right next to the 3rd wide menu button (Minecraft Realms) like vanilla icon buttons
                int wideCount = 0;
                for (AbstractWidget w : widgets) {
                    if (w.getWidth() == 200 && Math.abs(w.getX() - (scaledWidth / 2 - 100)) <= 2) {
                        wideCount++;
                        if (wideCount == 3) {
                            btnX = w.getX() + w.getWidth() + 4;
                            btnY = w.getY();
                            break;
                        }
                    }
                }
                widgets.add(new CapeIconButton(btnX, btnY, 20, 20, screen));
            } else if (screen instanceof PauseScreen) {
                List<AbstractWidget> widgets = Screens.getWidgets(screen);
                int btnX = scaledWidth / 2 + 104;
                int btnY = scaledHeight / 4 + 96;
                widgets.add(new CapeIconButton(btnX, btnY, 20, 20, screen));
            } else if (screen instanceof SkinCustomizationScreen) {
                Screens.getWidgets(screen).add(
                    new CapeIconButton(scaledWidth - 28, 8, 20, 20, screen)
                );
            }
        });
    }
}
