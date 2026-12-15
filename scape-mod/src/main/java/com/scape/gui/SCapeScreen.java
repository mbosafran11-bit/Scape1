package com.scape.gui;

import com.scape.cape.CapeManager;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;
import java.util.List;

/**
 * In-game SCape Manager screen for adding, previewing (Cape / Auto-Elytra / Sheet),
 * equipping, and removing local client-side capes.
 */
public class SCapeScreen extends Screen {

    private enum PreviewMode {
        CAPE,
        ELYTRA,
        SHEET
    }

    private final Screen parent;
    private int selectedIndex = -1;
    private int scrollOffset = 0;
    private PreviewMode previewMode = PreviewMode.CAPE;

    @Nullable
    private CapeManager.UploadedTexture previewTexture;
    @Nullable
    private String previewedFileName;
    @Nullable
    private String statusNote;

    private Button equipButton;
    private Button unequipButton;
    private Button removeButton;
    private Button modeCapeButton;
    private Button modeElytraButton;
    private Button modeSheetButton;

    // Layout geometry computed in init()
    private int listX, listY, listW, listH;
    private int previewX, previewY, previewW, previewH;
    private static final int ROW_H = 30;

    public SCapeScreen(Screen parent) {
        super(Component.translatable("gui.scape.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        CapeManager.refreshList();

        int panelW = Math.min(540, this.width - 28);
        int panelH = Math.min(310, this.height - 32);
        int panelX = (this.width - panelW) / 2;
        int panelY = (this.height - panelH) / 2;

        this.listX = panelX + 12;
        this.listY = panelY + 38;
        this.listW = Math.max(180, (int) (panelW * 0.44));
        this.listH = panelH - 82;

        this.previewX = listX + listW + 12;
        this.previewY = panelY + 38;
        this.previewW = panelX + panelW - 12 - previewX;
        this.previewH = panelH - 110;

        // Top-right Done button
        this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.back"), b -> this.onClose())
                .bounds(panelX + panelW - 70, panelY + 10, 58, 20)
                .build()
        );

        // Left pane bottom buttons: Add, Folder, Refresh
        int leftBtnY = listY + listH + 8;
        int addW = Math.max(82, listW - 88);
        this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.add"), b -> openNativeFilePicker())
                .bounds(listX, leftBtnY, addW, 20)
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.literal("Folder"), b -> Util.getPlatform().openFile(CapeManager.getCapesDir().toFile()))
                .bounds(listX + addW + 4, leftBtnY, 44, 20)
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.literal("↻"), b -> {
                CapeManager.refreshList();
                syncSelection();
            }).bounds(listX + addW + 52, leftBtnY, 36, 20).build()
        );

        // Preview mode tabs above preview box
        int tabW = (previewW - 8) / 3;
        int tabY = previewY + previewH + 6;
        this.modeCapeButton = this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.view.cape"), b -> {
                this.previewMode = PreviewMode.CAPE;
                updateButtonStates();
            }).bounds(previewX, tabY, tabW, 20).build()
        );
        this.modeElytraButton = this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.view.elytra"), b -> {
                this.previewMode = PreviewMode.ELYTRA;
                updateButtonStates();
            }).bounds(previewX + tabW + 4, tabY, tabW, 20).build()
        );
        this.modeSheetButton = this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.view.sheet"), b -> {
                this.previewMode = PreviewMode.SHEET;
                updateButtonStates();
            }).bounds(previewX + (tabW + 4) * 2, tabY, previewW - (tabW + 4) * 2, 20).build()
        );

        // Action bar below tabs: Equip, Unequip, Remove
        int actionY = tabY + 26;
        int equipW = Math.max(78, previewW - 122);
        this.equipButton = this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.equip"), b -> equipSelected())
                .bounds(previewX, actionY, equipW, 20)
                .build()
        );
        this.unequipButton = this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.unequip"), b -> {
                CapeManager.unequip();
                statusNote = "Cape unequipped";
                updateButtonStates();
            }).bounds(previewX + equipW + 4, actionY, 58, 20).build()
        );
        this.removeButton = this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.remove"), b -> removeSelected())
                .bounds(previewX + equipW + 66, actionY, previewW - equipW - 66, 20)
                .build()
        );

        syncSelection();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        int panelW = Math.min(540, this.width - 28);
        int panelH = Math.min(310, this.height - 32);
        int panelX = (this.width - panelW) / 2;
        int panelY = (this.height - panelH) / 2;

        // Clean high-contrast slate container
        graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xEB10141D);
        drawBorder(graphics, panelX, panelY, panelW, panelH, 0xFF2B3548);

        // Title & subtitle
        graphics.text(this.font, Component.translatable("gui.scape.title"), panelX + 14, panelY + 11, 0xFFF8FAFC, true);
        graphics.text(this.font, Component.translatable("gui.scape.subtitle"), panelX + 14, panelY + 23, 0xFF94A3B8, false);

        // Left list background & rows
        graphics.fill(listX, listY, listX + listW, listY + listH, 0xFF0A0D14);
        drawBorder(graphics, listX, listY, listW, listH, 0xFF232C3D);

        List<CapeManager.CapeEntry> entries = CapeManager.getEntries();
        if (entries.isEmpty()) {
            graphics.text(this.font, "No capes added yet.", listX + 10, listY + 16, 0xFF94A3B8, false);
            graphics.text(this.font, "Click Add Cape or drop .png", listX + 10, listY + 30, 0xFF64748B, false);
        } else {
            int visibleRows = Math.max(1, listH / ROW_H);
            int maxScroll = Math.max(0, entries.size() - visibleRows);
            if (scrollOffset > maxScroll) scrollOffset = maxScroll;

            String activeName = CapeManager.getActiveCapeFileName();
            for (int i = 0; i < visibleRows && (i + scrollOffset) < entries.size(); i++) {
                int idx = i + scrollOffset;
                CapeManager.CapeEntry entry = entries.get(idx);
                int ry = listY + 2 + i * ROW_H;
                boolean selected = idx == selectedIndex;
                boolean equipped = entry.fileName().equals(activeName);
                boolean rowHover = mouseX >= listX + 2 && mouseX <= listX + listW - 2 && mouseY >= ry && mouseY < ry + ROW_H - 2;

                int bg = selected ? 0xFF1E293B : (rowHover ? 0xFF141B29 : 0x00000000);
                if (bg != 0) {
                    graphics.fill(listX + 2, ry, listX + listW - 2, ry + ROW_H - 2, bg);
                }
                if (selected) {
                    drawBorder(graphics, listX + 2, ry, listW - 4, ROW_H - 2, 0xFFF59E0B);
                }

                // Title & format line
                String name = this.font.plainSubstrByWidth(entry.displayName(), listW - 56);
                graphics.text(this.font, name, listX + 8, ry + 5, 0xFFF1F5F9, false);

                String meta = entry.format().displayName() + " · " + entry.sourceWidth() + "x" + entry.sourceHeight();
                String trimmedMeta = this.font.plainSubstrByWidth(meta, listW - 56);
                graphics.text(this.font, trimmedMeta, listX + 8, ry + 16, 0xFF94A3B8, false);

                if (equipped) {
                    graphics.text(this.font, "ON", listX + listW - 24, ry + 10, 0xFF22C55E, true);
                }
            }
        }

        // Preview viewport
        graphics.fill(previewX, previewY, previewX + previewW, previewY + previewH, 0xFF0A0D14);
        drawBorder(graphics, previewX, previewY, previewW, previewH, 0xFF232C3D);

        renderCapePreview(graphics);

        if (statusNote != null && !statusNote.isEmpty()) {
            graphics.text(this.font, statusNote, panelX + 14, panelY + panelH - 12, 0xFFFBBF24, false);
        } else {
            graphics.text(this.font, Component.translatable("gui.scape.drop_hint"), panelX + 14, panelY + panelH - 12, 0xFF64748B, false);
        }
    }

    private void renderCapePreview(GuiGraphicsExtractor graphics) {
        if (previewTexture == null) {
            String msg = "Select a cape to preview";
            int tw = this.font.width(msg);
            graphics.text(this.font, msg, previewX + (previewW - tw) / 2, previewY + previewH / 2 - 4, 0xFF64748B, false);
            return;
        }

        Identifier texId = previewTexture.textureId();
        int sheetW = previewTexture.width();
        int sheetH = previewTexture.height();
        int scale = Math.max(1, sheetW / 64);

        if (previewMode == PreviewMode.CAPE) {
            // Animated subtle breeze sway on the 10x16 front cape panel
            int capeH = Math.min(previewH - 28, 128);
            int capeW = (int) (capeH * (10.0f / 16.0f));
            double t = (System.currentTimeMillis() % 4000L) / 4000.0 * Math.PI * 2.0;
            int swayX = (int) Math.round(Math.sin(t) * 2.0);
            int swayH = (int) Math.round(Math.cos(t * 2.0) * 1.5);

            int cx = previewX + (previewW - capeW) / 2 + swayX;
            int cy = previewY + (previewH - capeH) / 2 - 4;

            // Subtle drop shadow
            graphics.fill(cx + 4, cy + 4, cx + capeW + 4, cy + capeH + swayH + 4, 0x55000000);
            graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                texId,
                cx, cy,
                (float) (1 * scale), (float) (1 * scale),
                capeW, capeH + swayH,
                10 * scale, 16 * scale,
                sheetW, sheetH
            );
            String caption = previewTexture.format().displayName();
            int cw = this.font.width(caption);
            graphics.text(this.font, caption, previewX + (previewW - cw) / 2, previewY + previewH - 13, 0xFF94A3B8, false);
        } else if (previewMode == PreviewMode.ELYTRA) {
            // Auto-converted or native Elytra wing pair sampled from (34s, 2s, 10s, 20s)
            int wingH = Math.min(previewH - 30, 124);
            int wingW = (int) (wingH * (10.0f / 20.0f));
            int gap = 10;
            int totalW = wingW * 2 + gap;
            int startX = previewX + (previewW - totalW) / 2;
            int startY = previewY + (previewH - wingH) / 2 - 4;

            // Left wing & right wing
            graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                texId,
                startX, startY,
                (float) (34 * scale), (float) (2 * scale),
                wingW, wingH,
                10 * scale, 20 * scale,
                sheetW, sheetH
            );
            graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                texId,
                startX + wingW + gap, startY,
                (float) (34 * scale), (float) (2 * scale),
                wingW, wingH,
                10 * scale, 20 * scale,
                sheetW, sheetH
            );

            String caption = previewTexture.elytraAutoGenerated()
                ? "Auto-converted Elytra (" + sheetW + "x" + sheetH + ")"
                : "Native Elytra (" + sheetW + "x" + sheetH + ")";
            int cw = this.font.width(caption);
            graphics.text(this.font, caption, previewX + (previewW - cw) / 2, previewY + previewH - 13, 0xFF94A3B8, false);
        } else {
            // Full 2:1 Sheet inspection
            int drawW = Math.min(previewW - 20, (previewH - 30) * 2);
            int drawH = drawW / 2;
            int sx = previewX + (previewW - drawW) / 2;
            int sy = previewY + (previewH - drawH) / 2 - 4;

            graphics.fill(sx - 1, sy - 1, sx + drawW + 1, sy + drawH + 1, 0xFF1E293B);
            graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                texId,
                sx, sy,
                0.0F, 0.0F,
                drawW, drawH,
                drawW, drawH
            );
            String caption = "Unified Sheet " + sheetW + "x" + sheetH;
            int cw = this.font.width(caption);
            graphics.text(this.font, caption, previewX + (previewW - cw) / 2, previewY + previewH - 13, 0xFF94A3B8, false);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        if (event.button() == 0 && mx >= listX && mx <= listX + listW && my >= listY && my <= listY + listH) {
            int row = (int) ((my - listY - 2) / ROW_H);
            int idx = row + scrollOffset;
            List<CapeManager.CapeEntry> entries = CapeManager.getEntries();
            if (idx >= 0 && idx < entries.size()) {
                selectedIndex = idx;
                loadPreviewForSelected();
                updateButtonStates();
                if (doubleClick) {
                    equipSelected();
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= listX && mouseX <= listX + listW && mouseY >= listY && mouseY <= listY + listH) {
            int visibleRows = Math.max(1, listH / ROW_H);
            int maxScroll = Math.max(0, CapeManager.getEntries().size() - visibleRows);
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.signum(scrollY)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        int imported = 0;
        CapeManager.CapeEntry last = null;
        for (Path p : paths) {
            CapeManager.CapeEntry entry = CapeManager.importCape(p);
            if (entry != null) {
                imported++;
                last = entry;
            }
        }
        if (last != null) {
            List<CapeManager.CapeEntry> all = CapeManager.getEntries();
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).fileName().equals(last.fileName())) {
                    selectedIndex = i;
                    break;
                }
            }
            loadPreviewForSelected();
            updateButtonStates();
            statusNote = "Added " + imported + " cape" + (imported > 1 ? "s" : "");
        } else {
            statusNote = "Drop a valid .png cape image";
        }
    }

    private void openNativeFilePicker() {
        Thread pickerThread = new Thread(() -> {
            String selectedPath;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(1);
                filters.put(stack.UTF8("*.png"));
                filters.flip();
                selectedPath = TinyFileDialogs.tinyfd_openFileDialog(
                    "Select Cape Texture (.png)",
                    CapeManager.getCapesDir().toAbsolutePath().toString() + "/",
                    filters,
                    "PNG Cape Images (*.png)",
                    false
                );
            }
            if (selectedPath != null && !selectedPath.isBlank()) {
                Minecraft.getInstance().execute(() -> onFilesDrop(List.of(Path.of(selectedPath))));
            }
        }, "SCape-FilePicker");
        pickerThread.setDaemon(true);
        pickerThread.start();
    }

    private void syncSelection() {
        List<CapeManager.CapeEntry> entries = CapeManager.getEntries();
        if (entries.isEmpty()) {
            selectedIndex = -1;
            clearPreview();
            updateButtonStates();
            return;
        }
        String active = CapeManager.getActiveCapeFileName();
        if (selectedIndex < 0 || selectedIndex >= entries.size()) {
            selectedIndex = 0;
            if (active != null) {
                for (int i = 0; i < entries.size(); i++) {
                    if (entries.get(i).fileName().equals(active)) {
                        selectedIndex = i;
                        break;
                    }
                }
            }
        }
        loadPreviewForSelected();
        updateButtonStates();
    }

    private void loadPreviewForSelected() {
        List<CapeManager.CapeEntry> entries = CapeManager.getEntries();
        if (selectedIndex < 0 || selectedIndex >= entries.size()) {
            clearPreview();
            return;
        }
        CapeManager.CapeEntry entry = entries.get(selectedIndex);
        if (entry.fileName().equals(previewedFileName) && previewTexture != null) {
            return;
        }
        clearPreview();
        previewTexture = CapeManager.uploadPreview(entry.filePath());
        previewedFileName = entry.fileName();
    }

    private void clearPreview() {
        if (previewTexture != null) {
            CapeManager.releaseTexture(previewTexture.textureId());
            previewTexture = null;
        }
        previewedFileName = null;
    }

    private void equipSelected() {
        List<CapeManager.CapeEntry> entries = CapeManager.getEntries();
        if (selectedIndex >= 0 && selectedIndex < entries.size()) {
            CapeManager.CapeEntry entry = entries.get(selectedIndex);
            if (CapeManager.equip(entry)) {
                statusNote = "Equipped " + entry.displayName();
            } else {
                statusNote = "Failed to load cape image";
            }
            updateButtonStates();
        }
    }

    private void removeSelected() {
        List<CapeManager.CapeEntry> entries = CapeManager.getEntries();
        if (selectedIndex >= 0 && selectedIndex < entries.size()) {
            CapeManager.CapeEntry entry = entries.get(selectedIndex);
            String removedName = entry.displayName();
            clearPreview();
            CapeManager.removeCape(entry);
            selectedIndex = Math.min(selectedIndex, CapeManager.getEntries().size() - 1);
            statusNote = "Removed " + removedName;
            syncSelection();
        }
    }

    private void updateButtonStates() {
        boolean hasSelection = selectedIndex >= 0 && selectedIndex < CapeManager.getEntries().size();
        equipButton.active = hasSelection;
        removeButton.active = hasSelection;
        unequipButton.active = CapeManager.hasActiveCape();
        modeCapeButton.active = previewMode != PreviewMode.CAPE;
        modeElytraButton.active = previewMode != PreviewMode.ELYTRA;
        modeSheetButton.active = previewMode != PreviewMode.SHEET;
    }

    @Override
    public void onClose() {
        clearPreview();
        Minecraft.getInstance().gui.setScreen(parent);
    }

    private static void drawBorder(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }
}
