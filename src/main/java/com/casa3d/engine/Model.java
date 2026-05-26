package com.casa3d.engine;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.PointerBuffer;
import org.lwjgl.assimp.*;
import org.lwjgl.system.MemoryStack;

import java.io.File;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;

import static org.lwjgl.assimp.Assimp.*;

/**
 * Carga modelos OBJ y GLB mediante Assimp.
 * Coloca los archivos en la carpeta models/ del proyecto.
 */
public class Model {

    private record Part(Mesh mesh, Material material) {}
    private final List<Part> parts = new ArrayList<>();

    // Bounding box del modelo en coordenadas locales: [xMin, yMin, zMin, xMax, yMax, zMax]
    private final float[] bbox = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE,
                                  -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};

    public Model(String filePath) {
        File f = new File(filePath);
        if (!f.exists()) {
            System.err.println("[Model] Archivo no encontrado: " + filePath);
            return;
        }
        String dir = f.getAbsoluteFile().getParent();

        AIScene scene = aiImportFile(filePath,
            aiProcess_Triangulate | aiProcess_FlipUVs |
            aiProcess_GenSmoothNormals | aiProcess_JoinIdenticalVertices |
            aiProcess_CalcTangentSpace);

        if (scene == null || (scene.mFlags() & AI_SCENE_FLAGS_INCOMPLETE) != 0) {
            System.err.println("[Model] Error Assimp: " + aiGetErrorString());
            return;
        }

        List<Material> mats = loadMaterials(scene, dir);
        processNode(scene.mRootNode(), scene, mats);
        aiReleaseImport(scene);
    }

    private List<Material> loadMaterials(AIScene scene, String dir) {
        List<Material> list = new ArrayList<>();
        PointerBuffer pMats = scene.mMaterials();
        if (pMats == null) return list;

        for (int i = 0; i < scene.mNumMaterials(); i++) {
            AIMaterial aiMat = AIMaterial.create(pMats.get(i));
            list.add(toMaterial(aiMat, dir));
        }
        return list;
    }

    private Material toMaterial(AIMaterial aiMat, String dir) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            AIString path = AIString.calloc(stack);
            if (aiGetMaterialTexture(aiMat, aiTextureType_DIFFUSE, 0, path,
                    (IntBuffer) null, null, null, null, null, null) == aiReturn_SUCCESS) {
                String raw = path.dataString().replace("\\", "/");
                String texPath = dir + "/" + raw;
                if (!new File(texPath).exists()) {
                    // Fallback: rutas absolutas de Windows u otros SO → usar solo el nombre
                    texPath = dir + "/" + new File(raw).getName();
                }
                if (new File(texPath).exists())
                    return Material.fromTexture(texPath);
            }
            // Intentar color difuso
            AIColor4D c = AIColor4D.create();
            if (aiGetMaterialColor(aiMat, AI_MATKEY_COLOR_DIFFUSE,
                    aiTextureType_NONE, 0, c) == aiReturn_SUCCESS) {
                return Material.fromColor(c.r(), c.g(), c.b());
            }
        }
        return Material.fromColor(0.75f, 0.75f, 0.75f);
    }

    private void processNode(AINode node, AIScene scene, List<Material> mats) {
        if (node.mMeshes() != null) {
            IntBuffer meshIdx  = node.mMeshes();
            PointerBuffer pMesh = scene.mMeshes();
            for (int i = 0; i < node.mNumMeshes(); i++) {
                AIMesh aiMesh = AIMesh.create(pMesh.get(meshIdx.get(i)));
                int matIdx = aiMesh.mMaterialIndex();
                Material mat = matIdx < mats.size() ? mats.get(matIdx) : Material.fromColor(0.8f, 0.8f, 0.8f);
                parts.add(new Part(buildMesh(aiMesh), mat));
            }
        }
        if (node.mChildren() != null) {
            PointerBuffer children = node.mChildren();
            for (int i = 0; i < node.mNumChildren(); i++)
                processNode(AINode.create(children.get(i)), scene, mats);
        }
    }

    private Mesh buildMesh(AIMesh m) {
        int n = m.mNumVertices();
        float[] verts = new float[n * 8];
        AIVector3D.Buffer pos  = m.mVertices();
        AIVector3D.Buffer norm = m.mNormals();
        AIVector3D.Buffer uv   = m.mTextureCoords(0);

        for (int i = 0; i < n; i++) {
            AIVector3D p = pos.get(i);
            bbox[0] = Math.min(bbox[0], p.x()); bbox[3] = Math.max(bbox[3], p.x());
            bbox[1] = Math.min(bbox[1], p.y()); bbox[4] = Math.max(bbox[4], p.y());
            bbox[2] = Math.min(bbox[2], p.z()); bbox[5] = Math.max(bbox[5], p.z());
            verts[i*8]   = p.x(); verts[i*8+1] = p.y(); verts[i*8+2] = p.z();
            if (norm != null) {
                AIVector3D nn = norm.get(i);
                verts[i*8+3] = nn.x(); verts[i*8+4] = nn.y(); verts[i*8+5] = nn.z();
            }
            if (uv != null) {
                AIVector3D t = uv.get(i);
                verts[i*8+6] = t.x(); verts[i*8+7] = t.y();
            }
        }

        AIFace.Buffer faces = m.mFaces();
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < m.mNumFaces(); i++) {
            AIFace face = faces.get(i);
            IntBuffer fi = face.mIndices();
            for (int j = 0; j < face.mNumIndices(); j++) idx.add(fi.get(j));
        }
        return new Mesh(verts, idx.stream().mapToInt(Integer::intValue).toArray());
    }

    /** [xMin, yMin, zMin, xMax, yMax, zMax] en coordenadas locales del OBJ. */
    public float[] getBBox() { return bbox; }

    public void draw(Shader shader, Matrix4f modelMatrix) {
        shader.setMat4("model", modelMatrix);
        for (Part p : parts) {
            p.material().apply(shader);
            p.mesh().draw();
        }
    }

    public void drawShadow(Shader shader, Matrix4f modelMatrix) {
        shader.setMat4("model", modelMatrix);
        for (Part p : parts) p.mesh().draw();
    }

    public void cleanup() {
        for (Part p : parts) { p.mesh().cleanup(); p.material().cleanup(); }
    }
}
