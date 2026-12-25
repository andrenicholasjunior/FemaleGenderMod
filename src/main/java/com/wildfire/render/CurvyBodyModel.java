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

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds smooth curvy body parts (hips, butt and thighs) that sit around the default player
 * model boxes. The parts sample one skin pixel each from the default skin layout, so they
 * take the player's own skin tone without showing the skin's pixel pattern.
 *
 * The torso and butt mesh are in body-local units (body box x -4..4, y 0..12, z -2..2);
 * the thigh mesh is in leg-local units (leg box x -2..2, y -12..0, z -2..2).
 */
@Environment(EnvType.CLIENT)
public final class CurvyBodyModel {
    private static final int SEGMENTS = 24;
    private static final int BLOB_RINGS = 12;
    private static final int BLOB_SEGMENTS = 20;

    // Skin pixels from the default player skin layout: torso front and leg front.
    private static final float TORSO_U = 23.5f, TORSO_V = 20.5f;
    private static final float LEG_U = 5.5f, LEG_V = 22.5f;

    public record Parts(CustomChestModel.Mesh torso, CustomChestModel.Mesh butt, CustomChestModel.Mesh thigh) {
    }

    private record Ring(float y, float rx, float rz) {
    }

    // Torso profile from the waist down to the hips (rounded square cross sections).
    private static final Ring[] TORSO = {
            new Ring(6.0f, 4.5f, 2.6f),
            new Ring(4.0f, 4.7f, 2.8f),
            new Ring(2.0f, 5.3f, 3.2f),
            new Ring(0.0f, 5.9f, 3.6f),
            new Ring(-1.5f, 5.6f, 3.5f),
            new Ring(-2.7f, 4.7f, 3.1f),
            new Ring(-3.3f, 3.3f, 2.3f),
    };

    // Thigh profile from the hip down to the ankle.
    private static final Ring[] THIGH = {
            new Ring(0.5f, 2.45f, 2.5f),
            new Ring(-1.0f, 2.75f, 3.0f),
            new Ring(-3.5f, 2.85f, 3.1f),
            new Ring(-6.0f, 2.6f, 2.8f),
            new Ring(-8.5f, 2.45f, 2.55f),
            new Ring(-10.8f, 2.4f, 2.45f),
    };

    private CurvyBodyModel() {
        throw new UnsupportedOperationException();
    }

    public static Parts build() {
        return new Parts(
                solid(TORSO, TORSO_U, TORSO_V, 4f),
                butt(),
                solid(THIGH, LEG_U, LEG_V, 4f)
        );
    }

    private static CustomChestModel.Mesh butt() {
        Builder b = new Builder();
        blob(b, 2.5f, 0.2f, 2.5f, 3.0f, 3.0f, 2.8f, TORSO_U, TORSO_V);
        blob(b, -2.5f, 0.2f, 2.5f, 3.0f, 3.0f, 2.8f, TORSO_U, TORSO_V);
        return b.mesh();
    }

    private static float squircle(float c, float exponent) {
        float p = 2f / exponent;
        return Math.copySign((float) Math.pow(Math.abs(c), p), c);
    }

    private static CustomChestModel.Mesh solid(Ring[] rings, float u, float v, float exponent) {
        int rows = rings.length;
        int segs = SEGMENTS;
        Vector3f[][] grid = new Vector3f[rows][segs + 1];
        for (int i = 0; i < rows; i++) {
            Ring r = rings[i];
            for (int j = 0; j <= segs; j++) {
                float a = (float) (-Math.PI + 2 * Math.PI * j / segs);
                grid[i][j] = new Vector3f(
                        r.rx() * squircle((float) Math.cos(a), exponent),
                        r.y(),
                        r.rz() * squircle((float) Math.sin(a), exponent));
            }
        }

        Builder b = new Builder();
        int[][] id = new int[rows][segs + 1];
        Vector3f[][] normals = new Vector3f[rows][segs + 1];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j <= segs; j++) {
                int jm = j == 0 ? segs - 1 : j - 1;
                int jp = j == segs ? 1 : j + 1;
                Vector3f along = new Vector3f(grid[i][jp]).sub(grid[i][jm]);
                Vector3f around = new Vector3f(grid[Math.min(i + 1, rows - 1)][j]).sub(grid[Math.max(i - 1, 0)][j]);
                Vector3f n = along.cross(around);
                if (n.lengthSquared() < 1e-8f) {
                    n.set(0, i == 0 ? 1 : -1, 0);
                }
                // Point the normal away from the shape.
                Vector3f outward = (i == 0 || i == rows - 1)
                        ? new Vector3f(0, i == 0 ? 1 : -1, 0)
                        : new Vector3f(grid[i][j].x, 0, grid[i][j].z);
                if (n.dot(outward) < 0) {
                    n.negate();
                }
                n.normalize();
                normals[i][j] = n;
                id[i][j] = b.add(grid[i][j], n, u, v);
            }
        }
        for (int i = 0; i < rows - 1; i++) {
            for (int j = 0; j < segs; j++) {
                int a = id[i][j];
                int b1 = id[i][j + 1];
                int c = id[i + 1][j + 1];
                int d = id[i + 1][j];
                b.tri(a, b1, c);
                b.tri(a, c, d);
            }
        }

        // Flat caps so the open ends are closed.
        addCap(b, grid[0], new Vector3f(0, 1, 0), u, v);
        addCap(b, grid[rows - 1], new Vector3f(0, -1, 0), u, v);
        return b.mesh();
    }

    private static void addCap(Builder b, Vector3f[] rim, Vector3f normal, float u, float v) {
        int segs = rim.length - 1;
        Vector3f center = new Vector3f(0, rim[0].y, 0);
        int cid = b.add(center, normal, u, v);
        int[] rimIds = new int[segs];
        for (int j = 0; j < segs; j++) {
            rimIds[j] = b.add(rim[j], normal, u, v);
        }
        for (int j = 0; j < segs; j++) {
            b.tri(cid, rimIds[j], rimIds[(j + 1) % segs]);
        }
    }

    private static void blob(Builder b, float cx, float cy, float cz, float rx, float ry, float rz, float u, float v) {
        int[][] index = new int[BLOB_RINGS + 1][BLOB_SEGMENTS + 1];
        Vector3f[][] pos = new Vector3f[BLOB_RINGS + 1][BLOB_SEGMENTS + 1];
        Vector3f[][] nrm = new Vector3f[BLOB_RINGS + 1][BLOB_SEGMENTS + 1];
        for (int i = 0; i <= BLOB_RINGS; i++) {
            float lat = (float) (Math.PI / 2) - (float) (Math.PI * i / BLOB_RINGS);
            float sinLat = (float) Math.sin(lat);
            float cosLat = (float) Math.cos(lat);
            float y = cy + ry * sinLat;
            for (int j = 0; j <= BLOB_SEGMENTS; j++) {
                float a = (float) (-Math.PI + 2 * Math.PI * j / BLOB_SEGMENTS);
                float x = cx + rx * cosLat * (float) Math.sin(a);
                float z = cz + rz * cosLat * (float) Math.cos(a);
                Vector3f normal = new Vector3f((x - cx) / (rx * rx), (y - cy) / (ry * ry), (z - cz) / (rz * rz));
                if (normal.lengthSquared() < 1e-6f) {
                    normal.set(0, i == 0 ? 1 : -1, 0);
                } else {
                    normal.normalize();
                }
                pos[i][j] = new Vector3f(x, y, z);
                nrm[i][j] = normal;
                index[i][j] = b.add(pos[i][j], normal, u, v);
            }
        }
        for (int i = 0; i < BLOB_RINGS; i++) {
            for (int j = 0; j < BLOB_SEGMENTS; j++) {
                int p0 = index[i][j];
                int p1 = index[i][j + 1];
                int p2 = index[i + 1][j + 1];
                int p3 = index[i + 1][j];
                b.tri(p0, p1, p2);
                b.tri(p0, p2, p3);
            }
        }
    }

    private static final class Builder {
        private final List<CustomChestModel.Vertex> vertices = new ArrayList<>();
        private final List<Integer> indices = new ArrayList<>();
        private final List<Vector3f> positions = new ArrayList<>();
        private final List<Vector3f> normals = new ArrayList<>();

        int add(Vector3f p, Vector3f n, float u, float v) {
            int id = vertices.size();
            vertices.add(new CustomChestModel.Vertex(p.x, p.y, p.z, u, v, n.x, n.y, n.z, 0));
            positions.add(p);
            normals.add(n);
            return id;
        }

        void tri(int a, int b, int c) {
            Vector3f geometric = new Vector3f(positions.get(b)).sub(positions.get(a))
                    .cross(new Vector3f(positions.get(c)).sub(positions.get(a)));
            if (geometric.lengthSquared() < 1e-9f) return; // skip triangles at the poles
            Vector3f normal = new Vector3f(normals.get(a)).add(normals.get(b)).add(normals.get(c));
            if (geometric.dot(normal) < 0) {
                int tmp = b;
                b = c;
                c = tmp;
            }
            indices.add(a);
            indices.add(b);
            indices.add(c);
        }

        CustomChestModel.Mesh mesh() {
            return new CustomChestModel.Mesh(
                    vertices.toArray(CustomChestModel.Vertex[]::new),
                    indices.stream().mapToInt(Integer::intValue).toArray());
        }
    }
}
