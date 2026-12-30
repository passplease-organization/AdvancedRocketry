package passplease.advancedRocketry.client.render.multiblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

public final class MachineMesh {
    private final Map<String, List<Vertex>> parts;

    public MachineMesh(ResourceLocation model, String... required) {
        try (var reader = Minecraft.getInstance().getResourceManager().openAsReader(model)) {
            parts = readParts(reader, required);
        } catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("Could not load " + model, exception);
        }
    }

    public void drawAll(PoseStack poses, VertexConsumer buffer, int light, int overlay) {
        for (String name : parts.keySet()) draw(name, poses, buffer, light, overlay);
    }

    void draw(String part, PoseStack poses, VertexConsumer buffer, int light, int overlay) {
        draw(part, poses, buffer, light, overlay, 0xffffffff);
    }

    void draw(String part, PoseStack poses, VertexConsumer buffer, int light, int overlay, int color) {
        var pose = poses.last();
        for (Vertex vertex : parts.get(part)) {
            Vector3f position = vertex.position();
            Vector3f normal = vertex.normal();
            buffer.addVertex(pose.pose(), position.x, position.y, position.z)
                    .setColor(color).setUv(vertex.u(), vertex.v())
                    .setOverlay(overlay).setLight(light).setNormal(pose, normal.x, normal.y, normal.z);
        }
    }

    /** The legacy mesh contains named parts and triangles and quads with positive OBJ indices. */
    static Map<String, List<Vertex>> readParts(BufferedReader reader, String... required) throws IOException {
        List<Vector3f> positions = new ArrayList<>();
        List<Vector3f> normals = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        Map<String, List<Vertex>> parts = new HashMap<>();
        List<Vertex> part = null;
        String line;
        while ((line = reader.readLine()) != null) {
            String[] fields = line.strip().split("\\s+");
            switch (fields[0]) {
                case "o" -> part = parts.computeIfAbsent(fields[1], key -> new ArrayList<>());
                case "v" -> positions.add(vector(fields));
                case "vn" -> normals.add(vector(fields));
                case "vt" -> uvs.add(new float[] { Float.parseFloat(fields[1]), 1f - Float.parseFloat(fields[2]) });
                case "f" -> {
                    if (part == null || (fields.length != 4 && fields.length != 5)) throw new IOException("Expected a triangle or quad in a named part");
                    Vertex a = vertex(fields[1], positions, uvs, normals);
                    Vertex b = vertex(fields[2], positions, uvs, normals);
                    Vertex c = vertex(fields[3], positions, uvs, normals);
                    // The entity render type submits quads. Repeat the third vertex for a triangle.
                    part.add(a);
                    part.add(b);
                    part.add(c);
                    part.add(fields.length == 5 ? vertex(fields[4], positions, uvs, normals) : c);
                }
                default -> {}
            }
        }
        for (String name : required) {
            if (!parts.containsKey(name) || parts.get(name).isEmpty()) throw new IOException("Missing machine part " + name);
        }
        return parts;
    }

    private static Vector3f vector(String[] fields) {
        return new Vector3f(Float.parseFloat(fields[1]), Float.parseFloat(fields[2]), Float.parseFloat(fields[3]));
    }

    private static Vertex vertex(String field, List<Vector3f> positions, List<float[]> uvs, List<Vector3f> normals) {
        String[] indices = field.split("/");
        Vector3f position = positions.get(Integer.parseInt(indices[0]) - 1);
        Vector3f normal = normals.get(Integer.parseInt(indices[2]) - 1);
        if (indices[1].isEmpty()) return new Vertex(position, normal, 0.5f + position.x, position.z / 1.5f);
        float[] uv = uvs.get(Integer.parseInt(indices[1]) - 1);
        return new Vertex(position, normal, uv[0], uv[1]);
    }

    record Vertex(Vector3f position, Vector3f normal, float u, float v) {}
}
