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

package com.wildfire.mixins.accessors;

//~ if >=26.3 'import com.mojang.authlib.yggdrasil.YggdrasilMinecraftSessionService;' -> 'import com.mojang.authlib.services.MinecraftServicesSessionService;'
import com.mojang.authlib.services.MinecraftServicesSessionService;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
//? if >=26.3 {
@Mixin(MinecraftServicesSessionService.class)
public interface YggdrasilMinecraftSessionServiceAccessor {
    @Accessor("client") com.mojang.authlib.minecraft.client.MinecraftClient getClient();
}
//?} else {
/*@Mixin(YggdrasilMinecraftSessionService.class)
public interface YggdrasilMinecraftSessionServiceAccessor {
    @Accessor String getBaseUrl();
}
*///?}