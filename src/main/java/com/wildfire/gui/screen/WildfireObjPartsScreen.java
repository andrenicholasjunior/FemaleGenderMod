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

import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Lets the user choose which parts (OBJ groups/objects) of an imported model are used,
 * for files that contain more than the breast geometry.
 */
@Environment(EnvType.CLIENT)
public class WildfireObjPartsScreen extends BaseWildfireScreen {

    private static final int WIDTH = 220;
    private static final int ROW_HEIGHT = 16;
    private static final int PAGE_SIZE = 7;

    private final Path file;
    private final List<CustomChestModel.Part> parts;
    private final Set<String> selected = new LinkedHashSet<>();
    private int page;
    private @Nullable Component status;

    public WildfireObjPartsScreen(@Nullable Screen parent, UUID uuid, Path file, List<CustomChestModel.Part> parts) {
        super(Component.translatable("wildfire_gender.custom_model.parts_title"), parent, uuid);
        this.file = file;
        this.parts = parts;
    }

    @Override
    public void init() {
        super.init();

        int left = this.width / 2 - WIDTH / 2;
        int top = this.height / 2 - 56;
        int footerY = this.height / 2 + 60;

        int total = parts.size();
        int maxPage = Math.max(0, (total - 1) / PAGE_SIZE);
        if(page > maxPage) page = maxPage;

        int start = page * PAGE_SIZE;
        for(int i = 0; i < PAGE_SIZE; i++) {
            int index = start + i;
            if(index >= total) break;
            CustomChestModel.Part part = parts.get(index);
            int rowY = top + i * ROW_HEIGHT;
            addButton(builder -> builder
                    .message(() -> {
                        String prefix = selected.contains(part.name()) ? "[x] " : "[ ] ";
                        return Component.literal(prefix + part.name() + " (" + part.faceCount() + ")");
                    })
                    .position(left, rowY)
                    .size(WIDTH, ROW_HEIGHT - 2)
                    .onPress(_ -> {
                        if(!selected.remove(part.name())) {
                            selected.add(part.name());
                        }
                        rebuildWidgets();
                    }));
        }

        addButton(builder -> builder
                .message(() -> Component.translatable("wildfire_gender.custom_model.prev_page"))
                .position(left, footerY)
                .size(48, 14)
                .active(page > 0)
                .onPress(_ -> {
                    page--;
                    rebuildWidgets();
                }));

        addButton(builder -> builder
                .message(() -> Component.translatable("wildfire_gender.custom_model.next_page"))
                .position(left + 52, footerY)
                .size(48, 14)
                .active(page < maxPage)
                .onPress(_ -> {
                    page++;
                    rebuildWidgets();
                }));

        addButton(builder -> builder
                .message(() -> Component.translatable("wildfire_gender.custom_model.load"))
                .position(left + 104, footerY)
                .size(56, 14)
                .active(!selected.isEmpty())
                .onPress(_ -> this.importModel()));

        addButton(builder -> builder
                .message(() -> Component.translatable("wildfire_gender.custom_model.back"))
                .position(left + 164, footerY)
                .size(56, 14)
                .onPress(_ -> onClose()));
    }

    private void importModel() {
        try {
            String name = CustomChestModel.importModel(file, selected);
            if(minecraft.player != null) {
                minecraft.player.sendSystemMessage(Component.translatable("wildfire_gender.custom_model.loaded", name));
            }
            Screen customizationParent = this.parent instanceof BaseWildfireScreen base ? base.parent : this.parent;
            //~ if >=26.2 'minecraft.setScreen' -> 'minecraft.gui.setScreen'
            minecraft.gui.setScreen(new WildfireBreastCustomizationScreen(customizationParent, playerUUID));
        } catch(Exception e) {
            WildfireGender.LOGGER.error("Failed to import custom breast model from {}", file, e);
            status = Component.translatable("wildfire_gender.custom_model.failed");
            rebuildWidgets();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        extractTransparentBackground(graphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int left = this.width / 2 - WIDTH / 2;
        drawScrollingString(graphics, getTitle(), left, this.height / 2 - 84, TextAlignment.CENTER, CommonColors.WHITE, WIDTH, 0, false);
        drawScrollingString(graphics, Component.literal(file.getFileName().toString()), left, this.height / 2 - 72, TextAlignment.CENTER, 0xFFAAAAAA, WIDTH, 0, false);
        drawCenteredTextWrapped(graphics, Component.translatable("wildfire_gender.custom_model.parts_hint"), this.width / 2, this.height / 2 + 78, WIDTH, 0xFF888888);

        if(status != null) {
            drawScrollingString(graphics, status, left, this.height / 2 + 90, TextAlignment.CENTER, 0xFFFF5555, WIDTH, 0, false);
        }

        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }
}
