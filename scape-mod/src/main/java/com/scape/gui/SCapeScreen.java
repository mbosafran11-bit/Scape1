package com.scape.gui;

import com.scape.cape.CapeManager;
import com.scape.net.CapeClientNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;
import java.util.List;

/**
 * In-game SCape Manager styled cleanly with authentic Minecraft UI chrome,
 * vanilla button widgets, classic darkened list boxes, live Cape/Elytra preview,
 * and one-click Paper server upload.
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
    private Button uploadServerButton;
    private Button modeCapeButton;
    private Button modeElytraButton;
    private Button modeSheetButton;

    // Layout geometry computed in init()
    private int contentX, contentW;
    private int listX, listY, listW, listH;
    private int previewX, previewY, previewW, previewH;
    private static final int ROW_H = 28;
    private static final int HEADER_H = 34;
    private static final int FOOTER_H = 34;

    public SCapeScreen(Screen parent) {
        super(Component.translatable("gui.scape.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        CapeManager.refreshList();

        this.contentW = Math.min(520, this.width - 24);
        this.contentX = (this.width - contentW) / 2;
        int bodyTop = HEADER_H + 6;
        int bodyBottom = this.height - FOOTER_H - 6;
        int bodyH = Math.max(120, bodyBottom - bodyTop);

        this.listX = contentX;
        this.listY = bodyTop;
        this.listW = (contentW - 12) / 2;
        this.listH = bodyH - 26;

        this.previewX = listX + listW + 12;
        this.previewY = bodyTop;
        this.previewW = contentX + contentW - previewX;
        this.previewH = bodyH - 74;

        // Left footer buttons: Add Cape, Folder, Refresh
        int leftBtnY = listY + listH + 6;
        int addW = Math.max(70, listW - 84);
        this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.add"), b -> openNativeFilePicker())
                .bounds(listX, leftBtnY, addW, 20)
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.folder"), b -> Util.getPlatform().openFile(CapeManager.getCapesDir().toFile()))
                .bounds(listX + addW + 4, leftBtnY, 48, 20)
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.literal("↻"), b -> {
                CapeManager.refreshList();
                syncSelection();
                statusNote = "Refreshed cape list";
            }).bounds(listX + addW + 56, leftBtnY, 28, 20).build()
        );

        // Preview mode selector row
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

        // Local equip / unequip / remove row
        int actionY = tabY + 24;
        int equipW = Math.max(58, (previewW - 8) / 3);
        int unequipW = Math.max(58, (previewW - 8) / 3);
        this.equipButton = this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.equip"), b -> equipSelected())
                .bounds(previewX, actionY, equipW, 20)
                .build()
        );
        this.unequipButton = this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.unequip"), b -> {
                CapeManager.unequip();
                statusNote = "Local cape unequipped";
                updateButtonStates();
            }).bounds(previewX + equipW + 4, actionY, unequipW, 20).build()
        );
        this.removeButton = this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.remove"), b -> removeSelected())
                .bounds(previewX + equipW + unequipW + 8, actionY, previewW - equipW - unequipW - 8, 20)
                .build()
        );

        // Multiplayer upload row (respects Paper server's 1-upload limit)
        int uploadY = actionY + 24;
        this.uploadServerButton = this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.upload_server"), b -> uploadSelectedToServer())
                .bounds(previewX, uploadY, previewW, 20)
                .build()
        );

        // Vanilla footer Done button centered at the bottom
        this.addRenderableWidget(
            Button.builder(Component.translatable("gui.scape.back"), b -> this.onClose())
                .bounds(this.width / 2 - 100, this.height - 27, 200, 20)
                .build()
        );

        syncSelection();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);

        // Vanilla header & footer separator lines (Skin Customization / Resource Packs layout)
        graphics.fill(0, HEADER_H, this.width, HEADER_H + 1, 0x90000000);
        graphics.fill(0, HEADER_H + 1, this.width, HEADER_H + 2, 0x33FFFFFF);
        graphics.fill(0, this.height - FOOTER_H - 1, this.width, this.height - FOOTER_H, 0x90000000);
        graphics.fill(0, this.height - FOOTER_H, this.width, this.height - FOOTER_H + 1, 0x33FFFFFF);

        // Classic darkened translucent list & preview boxes
        graphics.fill(listX, listY, listX + listW, listY + listH, 0x80000000);
        drawBorder(graphics, listX, listY, listW, listH, 0xFF808080);

        graphics.fill(previewX, previewY, previewX + previewW, previewY + previewH, 0x80000000);
        drawBorder(graphics, previewX, previewY, previewW, previewH, 0xFF808080);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        // Centered vanilla screen title
        int titleW = this.font.width(this.title);
        graphics.text(this.font, this.title, (this.width - titleW) / 2, 10, 0xFFFFFFFF, true);

        Component sub = (statusNote != null && !statusNote.isEmpty())
            ? Component.literal(statusNote)
            : Component.translatable("gui.scape.drop_hint");
        int subColor = (statusNote != null && !statusNote.isEmpty()) ? 0xFFFFFF55 : 0xFFA0A0A0;
        String subText = this.font.plainSubstrByWidth(sub.getString(), this.width - 24);
        int subW = this.font.width(subText);
        graphics.text(this.font, subText, (this.width - subW) / 2, 22, subColor, false);

        // Left cape list rows
        List<CapeManager.CapeEntry> entries = CapeManager.getEntries();
        if (entries.isEmpty()) {
            graphics.text(this.font, "No capes added yet.", listX + 8, listY + 12, 0xFFA0A0A0, false);
            graphics.text(this.font, "Click Add (.png) or drop file", listX + 8, listY + 25, 0xFF707070, false);
        } else {
            int visibleRows = Math.max(1, (listH - 4) / ROW_H);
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

                if (selected) {
                    graphics.fill(listX + 2, ry, listX + listW - 2, ry + ROW_H - 2, 0x99000000);
                    drawBorder(graphics, listX + 2, ry, listW - 4, ROW_H - 2, 0xFFFFFFFF);
                } else if (rowHover) {
                    graphics.fill(listX + 2, ry, listX + listW - 2, ry + ROW_H - 2, 0x33FFFFFF);
                }

                String name = this.font.plainSubstrByWidth(entry.displayName(), listW - 46);
                graphics.text(this.font, name, listX + 7, ry + 4, 0xFFFFFFFF, true);

                String meta = entry.format().displayName() + " · " + entry.sourceWidth() + "x" + entry.sourceHeight();
                String trimmedMeta = this.font.plainSubstrByWidth(meta, listW - 46);
                graphics.text(this.font, trimmedMeta, listX + 7, ry + 15, 0xFFA0A0A0, false);

                if (equipped) {
                    graphics.text(this.font, "[ON]", listX + listW - 30, ry + 9, 0xFF55FF55, true);
                }
            }
        }

        renderCapePreview(graphics);
    }

    private void renderCapePreview(GuiGraphicsExtractor graphics) {
        if (previewTexture == null) {
            String msg = "Select a cape to preview";
            int tw = this.font.width(msg);
            graphics.text(this.font, msg, previewX + (previewW - tw) / 2, previewY + previewH / 2 - 4, 0xFFA0A0A0, false);
            return;
        }

        Identifier texId = previewTexture.textureId();
        int sheetW = previewTexture.width();
        int sheetH = previewTexture.height();
        int scale = Math.max(1, sheetW / 64);

        if (previewMode == PreviewMode.CAPE) {
            int capeH = Math.min(previewH - 24, 112);
            int capeW = (int) (capeH * (10.0f / 16.0f));
            double t = (System.currentTimeMillis() % 4000L) / 4000.0 * Math.PI * 2.0;
            int swayX = (int) Math.round(Math.sin(t) * 2.0);
            int swayH = (int) Math.round(Math.cos(t * 2.0) * 1.5);

            int cx = previewX + (previewW - capeW) / 2 + swayX;
            int cy = previewY + (previewH - capeH) / 2 - 5;

            graphics.fill(cx + 3, cy + 3, cx + capeW + 3, cy + capeH + swayH + 3, 0x66000000);
            graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                texId,
                cx, cy,
                (float) (1 * scale), (float) (1 * scale),
                capeW, capeH + swayH,
                10 * scale, 16 * scale,
                sheetW, sheetH
            );
            String caption = this.font.plainSubstrByWidth(previewTexture.format().displayName(), previewW - 10);
            int cw = this.font.width(caption);
            graphics.text(this.font, caption, previewX + (previewW - cw) / 2, previewY + previewH - 12, 0xFFA0A0A0, false);
        } else if (previewMode == PreviewMode.ELYTRA) {
            int wingH = Math.min(previewH - 24, 110);
            int wingW = (int) (wingH * (10.0f / 20.0f));
            int gap = 8;
            int totalW = wingW * 2 + gap;
            int startX = previewX + (previewW - totalW) / 2;
            int startY = previewY + (previewH - wingH) / 2 - 5;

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
                ? "Auto Elytra (" + sheetW + "x" + sheetH + ")"
                : "Native Elytra (" + sheetW + "x" + sheetH + ")";
            String trimmed = this.font.plainSubstrByWidth(caption, previewW - 10);
            int cw = this.font.width(trimmed);
            graphics.text(this.font, trimmed, previewX + (previewW - cw) / 2, previewY + previewH - 12, 0xFFA0A0A0, false);
        } else {
            int drawW = Math.min(previewW - 18, (previewH - 24) * 2);
            int drawH = drawW / 2;
            int sx = previewX + (previewW - drawW) / 2;
            int sy = previewY + (previewH - drawH) / 2 - 5;

            graphics.fill(sx - 1, sy - 1, sx + drawW + 1, sy + drawH + 1, 0xFF555555);
            graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                texId,
                sx, sy,
                0.0F, 0.0F,
                drawW, drawH,
                drawW, drawH
            );
            String caption = "Sheet " + sheetW + "x" + sheetH;
            int cw = this.font.width(caption);
            graphics.text(this.font, caption, previewX + (previewW - cw) / 2, previewY + previewH - 12, 0xFFA0A0A0, false);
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
            int visibleRows = Math.max(1, (listH - 4) / ROW_H);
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

    private void uploadSelectedToServer() {
        List<CapeManager.CapeEntry> entries = CapeManager.getEntries();
        if (selectedIndex >= 0 && selectedIndex < entries.size()) {
            CapeManager.CapeEntry entry = entries.get(selectedIndex);
            statusNote = CapeClientNetworking.uploadCapeToServer(entry);
        }
    }

    private void updateButtonStates() {
        boolean hasSelection = selectedIndex >= 0 && selectedIndex < CapeManager.getEntries().size();
        boolean serverReady = CapeClientNetworking.canUploadToServer();

        equipButton.active = hasSelection;
        removeButton.active = hasSelection;
        unequipButton.active = CapeManager.hasActiveCape();
        uploadServerButton.active = hasSelection && serverReady;
        uploadServerButton.setTooltip(Tooltip.create(Component.translatable(
            serverReady ? "gui.scape.upload_server.tooltip" : "gui.scape.upload_server.offline"
        )));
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
