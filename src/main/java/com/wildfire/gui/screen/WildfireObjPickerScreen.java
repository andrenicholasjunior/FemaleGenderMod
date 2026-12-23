/*
 * Wildfire's Female Gender Mod is a female gender mod created for Minecraft.
 * Copyright (C) 2023-present WildfireRomeo
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.wildfire.gui.screen;

import com.wildfire.main.WildfireGender;
import com.wildfire.render.CustomChestModel;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonColors;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * In-game file browser for picking an OBJ model. Only shows folders and .obj files,
 * so the file dialog of the operating system is not needed.
 */
@Environment(EnvType.CLIENT)
public class WildfireObjPickerScreen extends BaseWildfireScreen {

    private static final int WIDTH = 220;
    private static final int ROW_HEIGHT = 16;
    private static final int PAGE_SIZE = 7;

    private static @Nullable Path lastDirectory;

    private Path directory;
    private final List<Path> folders = new ArrayList<>();
    private final List<Path> files = new ArrayList<>();
    private int page;
    private @Nullable Component status;

    public WildfireObjPickerScreen(@Nullable Screen parent, UUID uuid) {
        super(Component.translatable("wildfire_gender.custom_model.picker_title"), parent, uuid);
        this.directory = startDirectory();
    }

    private static Path startDirectory() {
        Path last = lastDirectory;
        if(last != null && Files.isDirectory(last)) return last;
        Path home = Paths.get(System.getProperty("user.home", "."));
        if(Files.isDirectory(home)) return home;
        return CustomChestModel.MODEL_DIR;
    }

    @Override
    public void init() {
        super.init();
        loadDirectory();

        int left = this.width / 2 - WIDTH / 2;
        int top = this.height / 2 - 56;
        int footerY = this.height / 2 + 60;

        int total = folders.size() + files.size();
        int maxPage = Math.max(0, (total - 1) / PAGE_SIZE);
        if(page > maxPage) page = maxPage;

        int start = page * PAGE_SIZE;
        for(int i = 0; i < PAGE_SIZE; i++) {
            int index = start + i;
            if(index >= total) break;
            boolean isFolder = index < folders.size();
            Path entry = isFolder ? folders.get(index) : files.get(index - folders.size());
            String label = entry.getFileName().toString() + (isFolder ? "/" : "");
            int rowY = top + i * ROW_HEIGHT;
            addButton(builder -> builder
                    .message(() -> Component.literal(label))
                    .position(left, rowY)
                    .size(WIDTH, ROW_HEIGHT - 2)
                    .onPress(_ -> {
                        if(isFolder) {
                            directory = entry;
                            page = 0;
                            status = null;
                            rebuildWidgets();
                        } else {
                            importModel(entry);
                        }
                    }));
        }

        addButton(builder -> builder
                .message(() -> Component.translatable("wildfire_gender.custom_model.up"))
                .position(left, footerY)
                .size(52, 14)
                .active(directory.getParent() != null)
                .onPress(_ -> {
                    Path parentDir = directory.getParent();
                    if(parentDir != null) {
                        directory = parentDir;
                        page = 0;
                        status = null;
                        rebuildWidgets();
                    }
                }));

        addButton(builder -> builder
                .message(() -> Component.translatable("wildfire_gender.custom_model.prev_page"))
                .position(left + 56, footerY)
                .size(48, 14)
                .active(page > 0)
                .onPress(_ -> {
                    page--;
                    rebuildWidgets();
                }));

        addButton(builder -> builder
                .message(() -> Component.translatable("wildfire_gender.custom_model.next_page"))
                .position(left + 108, footerY)
                .size(48, 14)
                .active(page < maxPage)
                .onPress(_ -> {
                    page++;
                    rebuildWidgets();
                }));

        addButton(builder -> builder
                .message(() -> Component.translatable("wildfire_gender.custom_model.back"))
                .position(left + 160, footerY)
                .size(56, 14)
                .onPress(_ -> onClose()));
    }

    private void loadDirectory() {
        folders.clear();
        files.clear();
        try(Stream<Path> stream = Files.list(directory)) {
            stream.forEach(path -> {
                String name = path.getFileName().toString();
                if(name.startsWith(".")) return;
                if(Files.isDirectory(path)) {
                    folders.add(path);
                } else if(name.toLowerCase(Locale.ROOT).endsWith(".obj")) {
                    files.add(path);
                }
            });
        } catch(IOException | SecurityException e) {
            WildfireGender.LOGGER.warn("Could not list directory {}", directory, e);
        }
        Comparator<Path> byName = Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT));
        folders.sort(byName);
        files.sort(byName);
    }

    private void importModel(Path file) {
        List<CustomChestModel.Part> parts;
        try {
            parts = CustomChestModel.listParts(file);
        } catch(Exception e) {
            reportFailure(file, e);
            return;
        }

        List<String> auto = CustomChestModel.autoSelectParts(parts);
        if(parts.size() <= 1 || !auto.isEmpty()) {
            finishImport(file, auto.isEmpty() ? null : new LinkedHashSet<>(auto));
        } else {
            // The file has several parts: let the user pick the right ones.
            //~ if >=26.2 'minecraft.setScreen' -> 'minecraft.gui.setScreen'
            minecraft.gui.setScreen(new WildfireObjPartsScreen(this.parent, playerUUID, file, parts));
        }
    }

    private void finishImport(Path file, @Nullable Set<String> parts) {
        try {
            String name = CustomChestModel.importModel(file, parts);
            lastDirectory = file.getParent();
            if(minecraft.player != null) {
                minecraft.player.sendSystemMessage(Component.translatable("wildfire_gender.custom_model.loaded", name));
            }
            Screen customizationParent = this.parent instanceof BaseWildfireScreen base ? base.parent : this.parent;
            //~ if >=26.2 'minecraft.setScreen' -> 'minecraft.gui.setScreen'
            minecraft.gui.setScreen(new WildfireBreastCustomizationScreen(customizationParent, playerUUID));
        } catch(Exception e) {
            reportFailure(file, e);
        }
    }

    private void reportFailure(Path file, Exception e) {
        WildfireGender.LOGGER.error("Failed to import custom breast model from {}", file, e);
        status = Component.translatable("wildfire_gender.custom_model.failed");
        rebuildWidgets();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        extractTransparentBackground(graphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int left = this.width / 2 - WIDTH / 2;
        drawScrollingString(graphics, getTitle(), left, this.height / 2 - 84, TextAlignment.CENTER, CommonColors.WHITE, WIDTH, 0, false);
        drawScrollingString(graphics, Component.literal(directory.toString()), left, this.height / 2 - 72, TextAlignment.CENTER, 0xFFAAAAAA, WIDTH, 0, false);

        if(folders.isEmpty() && files.isEmpty()) {
            drawCenteredTextWrapped(graphics, Component.translatable("wildfire_gender.custom_model.empty"), this.width / 2, this.height / 2 - 20, WIDTH, 0xFF888888);
        }

        if(status != null) {
            drawScrollingString(graphics, status, left, this.height / 2 + 78, TextAlignment.CENTER, 0xFFFF5555, WIDTH, 0, false);
        }

        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }
}
