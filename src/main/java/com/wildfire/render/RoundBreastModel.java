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
 * box, so it looks full and round on the chest. UVs are taken from the front (north) quad of
 * the player's breast UV layout using a flat front projection, so the skin pattern lines up
 * the same way as on the box model.
 */
@Environment(EnvType.CLIENT)
public final class RoundBreastModel {
    private static final int SEGMENTS = 20;
    private static final int RINGS = 12;

    // Soft pink tint for the nipple bump (multiplied with the skin texture).
    private static final int NIPPLE_TINT = 0xFFE2958E;

    private RoundBreastModel() {
        throw new UnsupportedOperationException();
    }

    public static CustomChestModel.Meshes build(UVLayout leftSkin, UVLayout rightSkin,
                                                UVLayout leftOverlay, UVLayout rightOverlay) {
        CustomChestModel.Mesh left = build(true, leftSkin, true);
        CustomChestModel.Mesh right = build(false, rightSkin, true);
        CustomChestModel.Mesh leftJacket = build(true, leftOverlay, false);
        CustomChestModel.Mesh rightJacket = build(false, rightOverlay, false);
        return new CustomChestModel.Meshes(left, right, leftJacket, rightJacket);
    }

    private static CustomChestModel.Mesh build(boolean left, UVLayout layout, boolean tintNipple) {
        UVQuad quad = layout.get(UVDirection.NORTH);
        if(quad == null) {
            quad = left ? new UVQuad(20, 21, 24, 26) : new UVQuad(24, 21, 28, 26);
        }

        // Center and radii in model space (before division by 16 in the renderer).
        float cx = left ? -2.05f : 2.05f;
        float cy = 2.45f;
        float cz = 0.55f;
        float rx = 2.15f;
        float ry = 2.75f;
        float rz = 2.6f;

        List<CustomChestModel.Vertex> vertices = new ArrayList<>();
        List<Vector3f> positions = new ArrayList<>();
        List<Vector3f> normals = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();

        addEllipsoid(vertices, positions, normals, indices, cx, cy, cz, rx, ry, rz, quad, left, 0, true);

        // Nipple bump on the front of the breast.
        float nx = cx;
        float ny = cy;
        float nz = cz + rz - 0.3f;
        float nippleRadius = 0.85f;
        addEllipsoid(vertices, positions, normals, indices, nx, ny, nz,
                nippleRadius, nippleRadius, nippleRadius, quad, left, tintNipple ? NIPPLE_TINT : 0, false);

        CustomChestModel.Vertex[] vertexArray = vertices.toArray(CustomChestModel.Vertex[]::new);
        return new CustomChestModel.Mesh(vertexArray, indices.stream().mapToInt(Integer::intValue).toArray());
    }

    /**
     * Adds an ellipsoid to the mesh lists.
     *
     * @param quad the UV quad to map to
     * @param left true if this is the left side (x range -4..0, else 0..4)
     * @param tint vertex tint color, or 0 for no tint
     * @param useProjection true for the main body shape, false for the nipple bump
     */
    private static void addEllipsoid(List<CustomChestModel.Vertex> vertices, List<Vector3f> positions,
                                     List<Vector3f> normals, List<Integer> indices,
                                     float cx, float cy, float cz, float rx, float ry, float rz,
                                     UVQuad quad, boolean left, int tint, boolean useProjection) {
        float minX = left ? -4f : 0f;
        float maxX = left ? 0f : 4f;
        float minY = 0f;
        float maxY = 5f;
        float centerU = (quad.x1() + quad.x2()) / 2f;
        float centerV = (quad.y1() + quad.y2()) / 2f;

        int[][] index = new int[RINGS + 1][SEGMENTS + 1];

        for(int i = 0; i <= RINGS; i++) {
            float lat = (float) (Math.PI / 2) - (float) (Math.PI * i / RINGS);
            float sinLat = (float) Math.sin(lat);
            float cosLat = (float) Math.cos(lat);
            float y = cy + ry * sinLat;

            for(int j = 0; j <= SEGMENTS; j++) {
                float a = (float) (-Math.PI + 2 * Math.PI * j / SEGMENTS);
                float x = cx + rx * cosLat * (float) Math.sin(a);
                float z = cz + rz * cosLat * (float) Math.cos(a);

                Vector3f normal = new Vector3f((x - cx) / (rx * rx), (y - cy) / (ry * ry), (z - cz) / (rz * rz));
                if(normal.lengthSquared() < 0.000001f) {
                    normal.set(0, 1, 0);
                } else {
                    normal.normalize();
                }

                float u;
                float v;
                if(useProjection) {
                    float x01 = clamp01((x - minX) / (maxX - minX));
                    float y01 = clamp01((y - minY) / (maxY - minY));
                    u = quad.x1() + x01 * (quad.x2() - quad.x1());
                    v = quad.y2() - y01 * (quad.y2() - quad.y1());
                } else {
                    u = centerU;
                    v = centerV;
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

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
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
