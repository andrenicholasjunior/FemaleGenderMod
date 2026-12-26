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

/**
 * Builds a smooth round breast mesh: a large ellipsoid with a small nipple bump on the front.
 * The ellipsoid fills and slightly exceeds the 4x5x3 model-space volume of the default breast
 * box, so it looks full and round on the chest.
 *
 * Instead of stretching the whole skin breast quad over the round surface (which shows the
 * skin's pixel pattern as stripes), the whole surface samples one skin tone pixel from the
 * front (north) quad of the player's breast UV layout. The nipple bump is tinted soft pink.
 */
@Environment(EnvType.CLIENT)
public final class RoundBreastModel {
    private static final int SEGMENTS = 20;
    private static final int RINGS = 12;

    // Soft pink tints (multiplied with the skin texture): pink areola and a lighter center.
    private static final int NIPPLE_TINT = 0xFFFFB0A8;
    private static final int NIPPLE_TIP_TINT = 0xFFFFC6BC;

    private RoundBreastModel() {
        throw new UnsupportedOperationException();
    }

    public static CustomChestModel.Meshes build(UVLayout leftSkin, UVLayout rightSkin,
                                                UVLayout leftOverlay, UVLayout rightOverlay) {
        CustomChestModel.Mesh left = build(true, leftSkin, false);
        CustomChestModel.Mesh right = build(false, rightSkin, false);
        CustomChestModel.Mesh leftJacket = build(true, leftOverlay, true);
        CustomChestModel.Mesh rightJacket = build(false, rightOverlay, true);
        return new CustomChestModel.Meshes(left, right, leftJacket, rightJacket);
    }

    private static CustomChestModel.Mesh build(boolean left, UVLayout layout, boolean jacket) {
        UVQuad quad = layout.get(UVDirection.NORTH);
        if(quad == null) {
            quad = left ? new UVQuad(20, 21, 24, 26) : new UVQuad(24, 21, 28, 26);
        }

        // One plain skin tone pixel from the front quad. Mapping the whole quad would show
        // the skin's pixel pattern as stripes on the round shape.
        float u = quad.x1() + 1.5f;
        float v = quad.y1() + 0.5f;

        // Center and radii in model space (before division by 16 in the renderer).
        // Large and close together so the breasts touch at the center like the reference.
        float cx = left ? -1.85f : 1.85f;
        float cy = 2.5f;
        float cz = 0.5f;
        float rx = 2.6f;
        float ry = 2.9f;
        float rz = 2.7f;

        List<CustomChestModel.Vertex> vertices = new ArrayList<>();
        List<Vector3f> positions = new ArrayList<>();
        List<Vector3f> normals = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();

        // Teardrop body: full at the bottom, narrower at the top, like the reference.
        addEllipsoid(vertices, positions, normals, indices, cx, cy, cz, rx, ry, rz, u, v, 0, true);

        // Flat pink areola on the front of the breast (the model front is -Z).
        // The reference shows a flat pink circle, so the discs sit on the surface and do not stick out.
        // Add them to the jacket mesh too, so they stay visible when the overlay layer is drawn.
        float front = cz - rz;
        addEllipsoid(vertices, positions, normals, indices, cx, cy - 0.2f, front + 0.34f,
                0.9f, 0.9f, 0.42f, u, v, NIPPLE_TINT, false);
        // Small, slightly lighter center inside the areola, flat with it.
        addEllipsoid(vertices, positions, normals, indices, cx, cy - 0.2f, front + 0.29f,
                0.38f, 0.38f, 0.42f, u, v, NIPPLE_TIP_TINT, false);

        CustomChestModel.Vertex[] vertexArray = vertices.toArray(CustomChestModel.Vertex[]::new);
        return new CustomChestModel.Mesh(vertexArray, indices.stream().mapToInt(Integer::intValue).toArray());
    }

    private static void addEllipsoid(List<CustomChestModel.Vertex> vertices, List<Vector3f> positions,
                                     List<Vector3f> normals, List<Integer> indices,
                                     float cx, float cy, float cz, float rx, float ry, float rz,
                                     float u, float v, int tint, boolean teardrop) {
        int[][] index = new int[RINGS + 1][SEGMENTS + 1];

        for(int i = 0; i <= RINGS; i++) {
            float lat = (float) (Math.PI / 2) - (float) (Math.PI * i / RINGS);
            float sinLat = (float) Math.sin(lat);
            float cosLat = (float) Math.cos(lat);
            float y = cy + ry * sinLat;

            // Teardrop: narrow the top and widen the bottom.
            float widen = 1f;
            if(teardrop) {
                widen = sinLat > 0 ? 1f - 0.2f * sinLat : 1f - 0.08f * sinLat;
            }

            for(int j = 0; j <= SEGMENTS; j++) {
                float a = (float) (-Math.PI + 2 * Math.PI * j / SEGMENTS);
                float x = cx + rx * widen * cosLat * (float) Math.sin(a);
                float z = cz + rz * widen * cosLat * (float) Math.cos(a);

                Vector3f normal = new Vector3f((x - cx) / (rx * rx), (y - cy) / (ry * ry), (z - cz) / (rz * rz));
                if(normal.lengthSquared() < 0.000001f) {
                    normal.set(0, 1, 0);
                } else {
                    normal.normalize();
                }

                index[i][j] = vertices.size();
                vertices.add(new CustomChestModel.Vertex(x, y, z, u, v, normal.x, normal.y, normal.z, tint));
                positions.add(new Vector3f(x, y, z));
                normals.add(normal);
            }
        }

        for(int i = 0; i < RINGS; i++) {
            for(int j = 0; j < SEGMENTS; j++) {
                int a = index[i][j];
                int b = index[i][j + 1];
                int c = index[i + 1][j + 1];
                int d = index[i + 1][j];
                addTriangle(indices, positions, normals, a, b, c);
                addTriangle(indices, positions, normals, a, c, d);
            }
        }
    }

    private static void addTriangle(List<Integer> indices, List<Vector3f> positions, List<Vector3f> normals,
                                    int a, int b, int c) {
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
