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

import com.wildfire.main.config.ClientConfig;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import org.joml.Vector3f;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Loads a user imported OBJ file and fits it into the same 4x5x3 model-space volume as the
 * default breast boxes, so the existing positioning and physics code in {@link GenderLayer}
 * keeps working unchanged.
 *
 * The imported model is scaled to the same size as the default boxes and mapped onto the
 * player skin's default breast UV area. If the OBJ file has several parts (groups or objects),
 * only the selected parts are used; by default parts with breast related names are chosen.
 */
@Environment(EnvType.CLIENT)
public final class CustomChestModel {
    public static final Path MODEL_DIR = FabricLoader.getInstance().getConfigDir().resolve("female_gender_mod").resolve("models");

    private static @Nullable String loadedKey;
    private static @Nullable Meshes loaded;

    private CustomChestModel() {
        throw new UnsupportedOperationException();
    }

    public record Part(String name, int faceCount) {
    }

    public record Mesh(Vertex[] vertices, int[] indices) {
    }

    public record Vertex(float x, float y, float z, float u, float v, float nx, float ny, float nz) {
        public Vertex withV(float newV) {
            return new Vertex(x, y, z, u, newV, nx, ny, nz);
        }
    }

    public record Meshes(Mesh left, Mesh right, Mesh leftJacket, Mesh rightJacket) {
    }

    private record ParsedObj(List<Vector3f> positions, List<Vector3f> normals, List<Face> faces, List<Part> parts) {
    }

    private record Corner(int vertex, int uv, int normal) {
    }

    private record Tri(Corner a, Corner b, Corner c) {
    }

    private record Face(String part, List<Corner> corners) {
    }

    public static boolean isCustom() {
        String name = ClientConfig.INSTANCE.get(ClientConfig.CUSTOM_BREAST_MODEL);
        return name != null && !name.isEmpty();
    }

    /// Returns the active custom meshes, or `null` if no custom model is set (or it failed to load).
    public static @Nullable Meshes get() {
        String name = ClientConfig.INSTANCE.get(ClientConfig.CUSTOM_BREAST_MODEL);
        if(name == null || name.isEmpty()) name = "";
        String partsConfig = ClientConfig.INSTANCE.get(ClientConfig.CUSTOM_BREAST_MODEL_PARTS);
        if(partsConfig == null) partsConfig = "";
        String key = name + "\n" + partsConfig;
        if(!key.equals(loadedKey)) {
            loadedKey = key;
            loaded = null;
            if(!name.isEmpty()) {
                try {
                    ParsedObj parsed = parseFile(MODEL_DIR.resolve(name));
                    loaded = buildMeshes(parsed, parsePartsConfig(partsConfig));
                } catch(Exception e) {
                    com.wildfire.main.WildfireGender.LOGGER.error("Failed to load custom breast model '{}'", name, e);
                }
            }
        }
        return loaded;
    }

    public static void invalidate() {
        loadedKey = null;
        loaded = null;
    }

    /// Lists the parts (OBJ groups/objects) in the file, in file order.
    public static List<Part> listParts(Path source) throws IOException {
        return parseFile(source).parts();
    }

    /// Returns the names of parts that look like breast geometry, or an empty list if none match.
    public static List<String> autoSelectParts(List<Part> parts) {
        List<String> matches = new ArrayList<>();
        for(Part part : parts) {
            String lower = part.name().toLowerCase(Locale.ROOT);
            if(lower.contains("chest") || lower.contains("breast") || lower.contains("boob") || lower.contains("bust")) {
                matches.add(part.name());
            }
        }
        return matches;
    }

    /// Copies the selected OBJ into the mod's model folder, saves it as the active model and
    /// returns the stored file name. `parts` limits the used OBJ groups/objects; `null` or empty
    /// uses all faces in the file.
    public static String importModel(Path source, @Nullable Set<String> parts) throws IOException {
        ParsedObj parsed = parseFile(source);
        Meshes parsedMeshes = buildMeshes(parsed, parts);

        Files.createDirectories(MODEL_DIR);
        String name = sanitizeFileName(source.getFileName().toString());
        Path target = MODEL_DIR.resolve(name);
        if(!Files.exists(target) || !Files.isSameFile(source, target)) {
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        }

        String partsValue = parts == null || parts.isEmpty() ? "" : String.join("\n", parts);
        ClientConfig.INSTANCE.set(ClientConfig.CUSTOM_BREAST_MODEL, name);
        ClientConfig.INSTANCE.set(ClientConfig.CUSTOM_BREAST_MODEL_PARTS, partsValue);
        ClientConfig.INSTANCE.save();

        loadedKey = name + "\n" + partsValue;
        loaded = parsedMeshes;
        return name;
    }

    public static void reset() {
        ClientConfig.INSTANCE.set(ClientConfig.CUSTOM_BREAST_MODEL, "");
        ClientConfig.INSTANCE.set(ClientConfig.CUSTOM_BREAST_MODEL_PARTS, "");
        ClientConfig.INSTANCE.save();
        invalidate();
    }

    private static @Nullable Set<String> parsePartsConfig(String value) {
        if(value.isEmpty()) return null;
        Set<String> parts = new LinkedHashSet<>();
        for(String line : value.split("\n")) {
            if(!line.isEmpty()) parts.add(line);
        }
        return parts.isEmpty() ? null : parts;
    }

    private static String sanitizeFileName(String raw) {
        String name = raw.replaceAll("[^A-Za-z0-9._-]", "_");
        if(name.isEmpty()) name = "model.obj";
        if(!name.toLowerCase(Locale.ROOT).endsWith(".obj")) name += ".obj";
        return name;
    }

    private static String partName(String object, String group) {
        if(!group.isEmpty()) {
            return object.isEmpty() ? group : object + "/" + group;
        }
        return object.isEmpty() ? "default" : object;
    }

    private static ParsedObj parseFile(Path path) throws IOException {
        List<Vector3f> positions = new ArrayList<>();
        List<Vector3f> normals = new ArrayList<>();
        List<Face> faces = new ArrayList<>();
        Map<String, Integer> partCounts = new LinkedHashMap<>();

        String currentObject = "";
        String currentGroup = "";

        try(BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            int lineNumber = 0;
            while((line = reader.readLine()) != null) {
                lineNumber++;
                line = line.trim();
                if(line.isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\\s+");
                switch(p[0]) {
                    case "v" -> {
                        requireArgs(p, 4, lineNumber);
                        try {
                            positions.add(new Vector3f(parseFloat(p[1]), parseFloat(p[2]), parseFloat(p[3])));
                        } catch(RuntimeException e) {
                            throw new IOException("Invalid vertex on line " + lineNumber, e);
                        }
                    }
                    case "vn" -> {
                        requireArgs(p, 4, lineNumber);
                        try {
                            normals.add(new Vector3f(parseFloat(p[1]), parseFloat(p[2]), parseFloat(p[3])));
                        } catch(RuntimeException e) {
                            throw new IOException("Invalid normal on line " + lineNumber, e);
                        }
                    }
                    case "o" -> currentObject = p.length > 1 ? p[1] : "";
                    case "g" -> currentGroup = p.length > 1 ? p[1] : "";
                    case "f" -> {
                        if(p.length < 4) {
                            throw new IOException("Face with fewer than 3 vertices on line " + lineNumber);
                        }
                        List<Corner> corners = new ArrayList<>();
                        for(int i = 1; i < p.length; i++) {
                            String[] refs = p[i].split("/", -1);
                            try {
                                int vertex = objIndex(refs[0], positions.size());
                                int uv = refs.length > 1 && !refs[1].isEmpty() ? Integer.parseInt(refs[1]) : -1;
                                int normal = refs.length > 2 && !refs[2].isEmpty() ? objIndex(refs[2], normals.size()) : -1;
                                corners.add(new Corner(vertex, uv, normal));
                            } catch(RuntimeException e) {
                                throw new IOException("Invalid face index on line " + lineNumber, e);
                            }
                        }
                        String part = partName(currentObject, currentGroup);
                        faces.add(new Face(part, corners));
                        partCounts.merge(part, 1, Integer::sum);
                    }
                    default -> {
                        // vt/mtllib/usemtl/s and other OBJ statements are not needed for runtime rendering.
                    }
                }
            }
        }

        if(faces.isEmpty()) {
            throw new IOException("OBJ file contains no faces");
        }

        List<Part> parts = new ArrayList<>();
        partCounts.forEach((partName, count) -> parts.add(new Part(partName, count)));
        return new ParsedObj(positions, normals, faces, parts);
    }

    private static Meshes buildMeshes(ParsedObj parsed, @Nullable Set<String> selectedParts) throws IOException {
        List<Vector3f> positions = parsed.positions();
        List<Vector3f> normals = parsed.normals();

        List<Face> faces = new ArrayList<>();
        for(Face face : parsed.faces()) {
            if(selectedParts == null || selectedParts.isEmpty() || selectedParts.contains(face.part())) {
                faces.add(face);
            }
        }
        if(faces.isEmpty()) {
            throw new IOException("OBJ file contains no faces in the selected parts");
        }

        List<Tri> triangles = new ArrayList<>();
        for(Face face : faces) {
            for(int i = 1; i < face.corners.size() - 1; i++) {
                triangles.add(new Tri(face.corners.get(0), face.corners.get(i), face.corners.get(i + 1)));
            }
        }
        if(triangles.isEmpty()) {
            throw new IOException("OBJ file contains no triangles");
        }

        Set<Integer> used = new HashSet<>();
        float minX = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY;
        for(Tri tri : triangles) {
            for(Corner corner : new Corner[]{tri.a(), tri.b(), tri.c()}) {
                if(used.add(corner.vertex)) {
                    Vector3f p = positions.get(corner.vertex);
                    minX = Math.min(minX, p.x);
                    maxX = Math.max(maxX, p.x);
                }
            }
        }

        float centerX = (minX + maxX) / 2f;
        List<Tri> leftTris = new ArrayList<>();
        List<Tri> rightTris = new ArrayList<>();
        for(Tri tri : triangles) {
            float cx = (positions.get(tri.a().vertex).x + positions.get(tri.b().vertex).x + positions.get(tri.c().vertex).x) / 3f;
            if(cx < centerX) {
                leftTris.add(tri);
            } else {
                rightTris.add(tri);
            }
        }

        if(leftTris.isEmpty() || rightTris.isEmpty()) {
            // Single sided model: use the same geometry for both sides.
            List<Tri> only = leftTris.isEmpty() ? rightTris : leftTris;
            leftTris = only;
            rightTris = only;
        }

        Mesh left = buildMesh(leftTris, positions, normals, true);
        Mesh right = buildMesh(rightTris, positions, normals, false);
        return new Meshes(left, right, withJacketUV(left), withJacketUV(right));
    }

    private static Mesh buildMesh(List<Tri> triangles, List<Vector3f> positions, List<Vector3f> normals, boolean left) {
        Set<Integer> used = new HashSet<>();
        for(Tri tri : triangles) {
            used.add(tri.a().vertex);
            used.add(tri.b().vertex);
            used.add(tri.c().vertex);
        }

        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
        for(int index : used) {
            Vector3f p = positions.get(index);
            minX = Math.min(minX, p.x);
            maxX = Math.max(maxX, p.x);
            minY = Math.min(minY, p.y);
            maxY = Math.max(maxY, p.y);
            minZ = Math.min(minZ, p.z);
            maxZ = Math.max(maxZ, p.z);
        }

        float dx = Math.max(maxX - minX, 0.000001f);
        float dy = Math.max(maxY - minY, 0.000001f);
        float dz = Math.max(maxZ - minZ, 0.000001f);
        // Keep the imported model's proportions instead of stretching it into a cube.
        float modelScale = 4f / Math.max(dx, dy);

        List<Vertex> vertices = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();

        for(Tri tri : triangles) {
            Corner[] corners = {tri.a(), tri.b(), tri.c()};
            Vector3f[] modelPositions = new Vector3f[3];
            for(int i = 0; i < 3; i++) {
                modelPositions[i] = toModelSpace(positions.get(corners[i].vertex()), minX, minY, minZ, dx, dy, dz, modelScale, left);
            }

            Vector3f faceNormal = new Vector3f(modelPositions[1]).sub(modelPositions[0])
                    .cross(new Vector3f(modelPositions[2]).sub(modelPositions[0]));
            if(faceNormal.lengthSquared() > 0.000001f) {
                faceNormal.normalize();
            } else {
                faceNormal.set(0, 0, 1);
            }

            int base = vertices.size();
            for(int i = 0; i < 3; i++) {
                Corner corner = corners[i];
                Vector3f src = positions.get(corner.vertex);
                Vector3f modelPosition = modelPositions[i];

                Vector3f normal = faceNormal;
                if(corner.normal >= 0) {
                    Vector3f objNormal = new Vector3f(normals.get(corner.normal));
                    if(objNormal.lengthSquared() > 0.000001f) {
                        normal = objNormal.normalize();
                    }
                }

                float x01 = (src.x - minX) / dx;
                float y01 = (src.y - minY) / dy;
                float u = (left ? 20f : 24f) + x01 * 4f;
                float v = 26f - y01 * 5f;

                vertices.add(new Vertex(modelPosition.x, modelPosition.y, modelPosition.z, u, v, normal.x, normal.y, normal.z));
                indices.add(base + i);
            }
        }

        Vertex[] vertexArray = vertices.toArray(Vertex[]::new);
        int[] indexArray = new int[indices.size()];
        for(int i = 0; i < indices.size(); i++) {
            indexArray[i] = indices.get(i);
        }
        return new Mesh(vertexArray, indexArray);
    }

    private static Vector3f toModelSpace(Vector3f source, float minX, float minY, float minZ,
                                         float dx, float dy, float dz, float modelScale, boolean left) {
        float x01 = (source.x - minX) / dx;
        float y01 = (source.y - minY) / dy;
        float z01 = (source.z - minZ) / dz;
        return new Vector3f(
                (left ? -4f : 0f) + x01 * 4f,
                y01 * dy * modelScale,
                z01 * dz * modelScale);
    }

    private static Mesh withJacketUV(Mesh original) {
        Vertex[] vertices = new Vertex[original.vertices.length];
        for(int i = 0; i < vertices.length; i++) {
            Vertex v = original.vertices[i];
            vertices[i] = v.withV(v.v() + 16f);
        }
        return new Mesh(vertices, original.indices.clone());
    }

    private static void requireArgs(String[] parts, int count, int lineNumber) throws IOException {
        if(parts.length < count) {
            throw new IOException("Malformed OBJ statement on line " + lineNumber);
        }
    }

    private static float parseFloat(String value) {
        return Float.parseFloat(value);
    }

    private static int objIndex(String value, int count) {
        int parsed = Integer.parseInt(value);
        int index = parsed < 0 ? count + parsed : parsed - 1;
        if(index < 0 || index >= count) {
            throw new IllegalArgumentException("Index out of range: " + value);
        }
        return index;
    }
}
