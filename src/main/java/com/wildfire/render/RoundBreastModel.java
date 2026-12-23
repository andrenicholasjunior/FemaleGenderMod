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

package com.wildfire.render;

import com.wildfire.main.uvs.UVDirection;
import com.wildfire.main.uvs.UVLayout;
import com.wildfire.main.uvs.UVQuad;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Builds a smooth round (ellipsoid) breast mesh that fills the same 4x5x3 model-space
 * volume as the default breast boxes. UVs are taken from the front (north) quad of the
 * player's breast UV layout and wrapped around the shape.
 */
@Environment(EnvType.CLIENT)
public final class RoundBreastModel {
    private static final int SEGMENTS = 16;
    private static final int RINGS = 10;

    private RoundBreastModel() {
        throw new UnsupportedOperationException();
    }

    public static CustomChestModel.Meshes build(UVLayout leftSkin, UVLayout rightSkin,
                                                UVLayout leftOverlay, UVLayout rightOverlay) {
        CustomChestModel.Mesh left = build(true, leftSkin);
        CustomChestModel.Mesh right = build(false, rightSkin);
        CustomChestModel.Mesh leftJacket = build(true, leftOverlay);
        CustomChestModel.Mesh rightJacket = build(false, rightOverlay);
        return new CustomChestModel.Meshes(left, right, leftJacket, rightJacket);
    }

    private static CustomChestModel.Mesh build(boolean left, UVLayout layout) {
        UVQuad quad = layout.get(UVDirection.NORTH);
        if(quad == null) {
            quad = left ? new UVQuad(20, 21, 24, 26) : new UVQuad(24, 21, 28, 26);
        }

        float cx = left ? -2f : 2f;
        float cy = 2.5f;
        float cz = 1.5f;
        float rx = 2f;
        float ry = 2.5f;
        float rz = 1.5f;

        List<CustomChestModel.Vertex> vertices = new ArrayList<>();
        List<Vector3f> positions = new ArrayList<>();
        List<Vector3f> normals = new ArrayList<>();

        int[][] index = new int[RINGS + 1][SEGMENTS + 1];
        for(int i = 0; i <= RINGS; i++) {
            float lat = (float) (Math.PI / 2) - (float) (Math.PI * i / RINGS);
            float sinLat = (float) Math.sin(lat);
            float cosLat = (float) Math.cos(lat);
            float y = cy + ry * sinLat;
            float y01 = 1f - (float) i / RINGS;

            for(int j = 0; j <= SEGMENTS; j++) {
                float a = (float) (-Math.PI + 2 * Math.PI * j / SEGMENTS);
                float x = cx + rx * cosLat * (float) Math.sin(a);
                float z = cz + rz * cosLat * (float) Math.cos(a);
                float u01 = (float) j / SEGMENTS;

                Vector3f normal = new Vector3f((x - cx) / (rx * rx), (y - cy) / (ry * ry), (z - cz) / (rz * rz));
                if(normal.lengthSquared() < 0.000001f) {
                    normal.set(0, 1, 0);
                } else {
                    normal.normalize();
                }

                float u = quad.x1() + u01 * (quad.x2() - quad.x1());
                float v = quad.y2() - y01 * (quad.y2() - quad.y1());

                index[i][j] = vertices.size();
                vertices.add(new CustomChestModel.Vertex(x, y, z, u, v, normal.x, normal.y, normal.z));
                positions.add(new Vector3f(x, y, z));
                normals.add(normal);
            }
        }

        List<Integer> indices = new ArrayList<>();
        for(int i = 0; i < RINGS; i++) {
            for(int j = 0; j < SEGMENTS; j++) {
                int a = index[i][j];
                int b = index[i][j + 1];
                int c = index[i + 1][j + 1];
                int d = index[i + 1][j];
                addTriangle(indices, vertices, positions, normals, a, b, c);
                addTriangle(indices, vertices, positions, normals, a, c, d);
            }
        }

        CustomChestModel.Vertex[] vertexArray = vertices.toArray(CustomChestModel.Vertex[]::new);
        return new CustomChestModel.Mesh(vertexArray, indices.stream().mapToInt(Integer::intValue).toArray());
    }

    private static void addTriangle(List<Integer> indices, List<CustomChestModel.Vertex> vertices,
                                    List<Vector3f> positions, List<Vector3f> normals, int a, int b, int c) {
        Vector3f geometric = new Vector3f(positions.get(b)).sub(positions.get(a))
                .cross(new Vector3f(positions.get(c)).sub(positions.get(a)));
        if(geometric.lengthSquared() < 0.000000001f) return; // skip triangles at the poles
        Vector3f normal = new Vector3f(normals.get(a)).add(normals.get(b)).add(normals.get(c));
        if(geometric.dot(normal) < 0) {
            int tmp = b;
            b = c;
            c = tmp;
        }
        indices.add(a);
        indices.add(b);
        indices.add(c);
    }
}
