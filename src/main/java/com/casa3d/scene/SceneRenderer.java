package com.casa3d.scene;

import com.casa3d.engine.*;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;

import static org.lwjgl.glfw.GLFW.GLFW_KEY_P;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_T;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL13.glActiveTexture;
import static org.lwjgl.opengl.GL15.*;
import static org.lwjgl.opengl.GL20.*;
import static org.lwjgl.opengl.GL30.*;

/**
 * Gestiona dos pasadas de renderizado:
 *   1. Shadow map desde el sol (ortogonal)
 *   2. Escena final con iluminación Phong + PCF shadows
 *
 * Tecla P → alterna entre vista FPS y vista cenital con plano al lado.
 */
public class SceneRenderer {

    private final Window window;
    private final Camera camera;

    // Shaders
    private Shader mainShader;
    private Shader shadowShader;
    private Shader flatShader;

    // Geometría de la casa (grid-based)
    private GridHouse house;

    // Sombras
    private ShadowMap shadowMap;

    // Muebles (modelos OBJ/GLB)
    private record Furniture(Model model, Matrix4f transform) {}
    private final List<Furniture>  furniture      = new ArrayList<>();
    // AABBs en mundo [xMin,zMin,xMax,zMax,yMin,yMax] para colisión — solo objetos con altura > 0.2 m
    private final List<float[]>    furnitureAABBs = new ArrayList<>();

    // 2D quad para el plano
    private int quadVAO, quadVBO;
    private int floorPlanTexId = -1;

    // Control de piso con teclas 1/2/3
    private boolean k1Last, k2Last, k3Last;

    // Modo de vista  (P alterna FPS ↔ cenital, T alterna FPS ↔ 3ª persona)
    private boolean inTopDown  = true;
    private boolean pLastFrame = false;
    private boolean tLastFrame = false;

    // Personaje 3D (tercera persona)
    private Mesh     charMesh;
    private Material charMat;

    // Luz solar
    private static final Vector3f LIGHT_POS   = new Vector3f(18f, 40f, -18f);
    private static final Vector3f LIGHT_COLOR = new Vector3f(1f, 0.95f, 0.88f);

    public SceneRenderer(Window win, Camera cam) {
        this.window = win; this.camera = cam;
    }

    // ═════════════════════════════════════════════════════════════════════
    public void init() {
        mainShader   = new Shader("/shaders/main.vert",   "/shaders/main.frag");
        shadowShader = new Shader("/shaders/shadow.vert", "/shaders/shadow.frag");
        flatShader   = new Shader("/shaders/flat.vert",   "/shaders/flat.frag");
        shadowMap    = new ShadowMap();
        house        = new GridHouse();

        initQuad2D();
        floorPlanTexId = loadOrGenerateFloorPlan();
        loadFurniture();
        charMesh = buildCharMesh();
        charMat  = Material.fromColor(0.25f, 0.45f, 0.85f); // azul
    }

    // ─────────────────────────────────────────────────────────────────────
    //  Bucle de renderizado
    // ─────────────────────────────────────────────────────────────────────
    public void render() {
        // P — alterna vista cenital
        boolean pNow = window.isKeyPressed(GLFW_KEY_P);
        if (pNow && !pLastFrame) {
            inTopDown = !inTopDown;
            System.out.println("[Vista] " + (inTopDown ? "CENITAL" : (camera.isThirdPerson() ? "3ª PERSONA" : "1ª PERSONA")));
        }
        pLastFrame = pNow;

        // T — alterna 1ª persona ↔ 3ª persona
        boolean tNow = window.isKeyPressed(GLFW_KEY_T);
        if (tNow && !tLastFrame) {
            camera.toggleMode();
            System.out.println("[Modo] " + (camera.isThirdPerson() ? "TERCERA PERSONA" : "PRIMERA PERSONA"));
        }
        tLastFrame = tNow;

        if (inTopDown) renderTopDown();
        else           renderFirstPerson();
    }

    // ─── Vista de primera persona (FPS) ───────────────────────────────────
    private void renderFirstPerson() {
        Matrix4f lsm = computeLightSpaceMatrix();

        // Pasada 1 – shadow map
        shadowMap.bindWrite();
        glEnable(GL_DEPTH_TEST);
        shadowShader.use();
        shadowShader.setMat4("lightSpaceMatrix", lsm);
        drawScene(shadowShader, true, false);
        shadowShader.unbind();
        glBindFramebuffer(GL_FRAMEBUFFER, 0);

        // Pasada 2 – render final
        glViewport(0, 0, window.getWidth(), window.getHeight());
        glClearColor(0.53f, 0.81f, 0.98f, 1f);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);

        Matrix4f proj = projection(window.getWidth(), window.getHeight(), 70f);
        Matrix4f view = camera.getViewMatrix();

        mainShader.use();
        setMainUniforms(mainShader, proj, view, lsm, LIGHT_POS, camera.getPosition());
        shadowMap.bindRead(1);
        mainShader.setInt("shadowMap", 1);

        drawScene(mainShader, false, false);
        mainShader.unbind();
    }

    // ─── Vista cenital completa (pantalla entera) ─────────────────────────
    private void renderTopDown() {
        int W = window.getWidth(), H = window.getHeight();
        Matrix4f lsm = computeLightSpaceMatrix();

        // Shadow pass
        shadowMap.bindWrite();
        glEnable(GL_DEPTH_TEST);
        shadowShader.use();
        shadowShader.setMat4("lightSpaceMatrix", lsm);
        drawScene(shadowShader, true, true);
        shadowShader.unbind();
        glBindFramebuffer(GL_FRAMEBUFFER, 0);

        glViewport(0, 0, W, H);
        glClearColor(0.12f, 0.12f, 0.12f, 1f);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        glEnable(GL_DEPTH_TEST);

        float margin = 2.5f;
        float houseH = (GridHouse.Z2 - GridHouse.Z1) + 2 * margin;
        float houseV = (GridHouse.X2 - GridHouse.X1) + 2 * margin;
        float vpAsp  = (float) W / H;
        float halfH, halfV;
        if (vpAsp >= houseH / houseV) { halfV = houseV / 2f; halfH = halfV * vpAsp; }
        else                          { halfH = houseH / 2f; halfV = halfH / vpAsp; }

        Matrix4f topProj = new Matrix4f().ortho(-halfH, halfH, -halfV, halfV, 0.1f, 50f);
        Matrix4f topView = new Matrix4f().lookAt(
            new Vector3f(0f, 40f, 0f),
            new Vector3f(0f,  0f, 0f),
            new Vector3f(0f, 0f, 1f)
        );
        Vector3f topLight = new Vector3f(0f, 40f, 5f);

        mainShader.use();
        setMainUniforms(mainShader, topProj, topView, lsm, topLight, topLight);
        shadowMap.bindRead(1);
        mainShader.setInt("shadowMap", 1);
        drawScene(mainShader, false, true);
        mainShader.unbind();
    }

    // ─────────────────────────────────────────────────────────────────────
    //  Dibujar toda la escena
    //  skipRoofCeil = true en vista cenital para ver el interior
    // ─────────────────────────────────────────────────────────────────────
    private void drawScene(Shader shader, boolean shadowPass, boolean skipRoofCeil) {
        Matrix4f id = new Matrix4f();

        // Personaje (solo en modo tercera persona)
        if (camera.isThirdPerson() && charMesh != null) {
            Matrix4f ct = new Matrix4f()
                .translate(camera.getCharPosition())
                .rotateY((float) Math.toRadians(camera.getCharYaw()));
            shader.setMat4("model", ct);
            if (!shadowPass) charMat.apply(shader);
            charMesh.draw();
            shader.setMat4("model", id);
        }

        // Pasada opaca — todo excepto vidrio
        for (GridHouse.DrawItem item : house.getItems()) {
            if (item.layer() == GridHouse.Layer.GLASS) continue;
            if (skipRoofCeil &&
                (item.layer() == GridHouse.Layer.ROOF || item.layer() == GridHouse.Layer.CEILING))
                continue;
            shader.setMat4("model", id);
            if (!shadowPass) item.material().apply(shader);
            item.mesh().draw();
        }
        for (Furniture f : furniture) {
            if (!shadowPass) f.model().draw(shader, f.transform());
            else             f.model().drawShadow(shader, f.transform());
        }

        // Pasada transparente — solo vidrio, al final para que el blending sea correcto
        if (!shadowPass) {
            glEnable(GL_BLEND);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
            glDepthMask(false);
            for (GridHouse.DrawItem item : house.getItems()) {
                if (item.layer() != GridHouse.Layer.GLASS) continue;
                shader.setMat4("model", id);
                item.material().apply(shader);
                item.mesh().draw();
            }
            glDepthMask(true);
            glDisable(GL_BLEND);
        }
    }

    // ─── Uniforms comunes del shader principal ────────────────────────────
    private void setMainUniforms(Shader s, Matrix4f proj, Matrix4f view, Matrix4f lsm,
                                  Vector3f lightPos, Vector3f viewPos) {
        s.setMat4("projection", proj);
        s.setMat4("view",       view);
        s.setMat4("lightSpaceMatrix", lsm);
        s.setVec3("lightPos",   lightPos);
        s.setVec3("lightColor", LIGHT_COLOR);
        s.setVec3("viewPos",    viewPos);
        s.setFloat("houseHeight", GridHouse.CEIL * GridHouse.NUM_FLOORS);
    }

    // ─── Matriz luz-espacio ───────────────────────────────────────────────
    private Matrix4f computeLightSpaceMatrix() {
        Matrix4f lv = new Matrix4f().lookAt(LIGHT_POS, new Vector3f(0), new Vector3f(0,1,0));
        Matrix4f lp = new Matrix4f().ortho(-22, 22, -28, 28, 0.5f, 100f);
        return lp.mul(lv);
    }

    private static Matrix4f projection(int w, int h, float fovDeg) {
        return new Matrix4f().perspective((float)Math.toRadians(fovDeg), (float)w/h, 0.05f, 200f);
    }

    // ═════════════════════════════════════════════════════════════════════
    //  Quad 2D para el panel del plano
    // ═════════════════════════════════════════════════════════════════════
    private void initQuad2D() {
        float[] v = {
            -1f,-1f, 0f,0f,
             1f,-1f, 1f,0f,
             1f, 1f, 1f,1f,
            -1f,-1f, 0f,0f,
             1f, 1f, 1f,1f,
            -1f, 1f, 0f,1f
        };
        quadVAO = glGenVertexArrays();
        quadVBO = glGenBuffers();
        glBindVertexArray(quadVAO);
        glBindBuffer(GL_ARRAY_BUFFER, quadVBO);
        glBufferData(GL_ARRAY_BUFFER, v, GL_STATIC_DRAW);
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 4*Float.BYTES, 0L);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 2, GL_FLOAT, false, 4*Float.BYTES, 2L*Float.BYTES);
        glEnableVertexAttribArray(1);
        glBindVertexArray(0);
    }

    // ═════════════════════════════════════════════════════════════════════
    //  Carga / generación del plano de la casa
    // ═════════════════════════════════════════════════════════════════════
    private int loadOrGenerateFloorPlan() {
        // 1. Intentar cargar imagen real
        String[] paths = {
            "plano.jpg", "plano.jpeg", "plano.png",
            System.getProperty("user.home") + "/Descargas/plano.jpg",
            System.getProperty("user.home") + "/Descargas/plano.png",
            // imagen compartida en la conversación
            System.getProperty("user.home") + "/Descargas/WhatsApp Image 2026-05-12 at 1.31.31 AM (1).jpeg"
        };
        for (String path : paths) {
            if (!new File(path).exists()) continue;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer w = stack.mallocInt(1), h = stack.mallocInt(1), ch = stack.mallocInt(1);
                STBImage.stbi_set_flip_vertically_on_load(false);
                ByteBuffer data = STBImage.stbi_load(path, w, h, ch, 4);
                if (data != null) {
                    int id = uploadTex(data, w.get(0), h.get(0));
                    STBImage.stbi_image_free(data);
                    System.out.println("[Plano] Cargado desde: " + path);
                    return id;
                }
            }
        }
        // 2. Generar esquema procedural
        System.out.println("[Plano] Generando esquema procedural. Para usar tu imagen coloca 'plano.jpg' en la raíz del proyecto.");
        return generateFloorPlanTex();
    }

    private int uploadTex(ByteBuffer data, int w, int h) {
        int id = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, id);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, data);
        glBindTexture(GL_TEXTURE_2D, 0);
        return id;
    }

    // ─── Generador de plano basado en GridHouse.GRID ─────────────────────
    private int generateFloorPlanTex() {
        final int CELL = 18;
        // Rotación 90°: filas=horizontal (norte=izq, sur=der), cols=vertical (oeste=arriba, este=abajo)
        final int TW   = GridHouse.ROWS * CELL;  // 35*18=630
        final int TH   = GridHouse.COLS * CELL;  // 58*18=1044

        byte[] p = new byte[TW * TH * 4];

        for (int r = 0; r < GridHouse.ROWS; r++) {
            for (int c = 0; c < GridHouse.COLS; c++) {
                int cell = GridHouse.GRID[r][c];
                // Fila r → columna de píxeles (r=0/norte=izq, r=34/sur=der)
                int px1 = r * CELL, px2 = (r + 1) * CELL;
                // Col c → fila de píxeles (c=0/oeste=arriba; OpenGL y=0=abajo → invertir)
                int py1 = (GridHouse.COLS - 1 - c) * CELL;
                int py2 = (GridHouse.COLS     - c) * CELL;
                int R, G, B;
                switch (cell) {
                    case GridHouse.WALL          -> { R =  50; G =  45; B =  40; }
                    case GridHouse.OPEN          -> { R = 245; G = 230; B = 200; }
                    case GridHouse.DOOR          -> { R = 220; G =  80; B =  60; }
                    case GridHouse.WINDOW        -> { R =  80; G = 190; B = 220; }
                    case GridHouse.STAIR         -> { R =  80; G = 130; B = 220; }  // azul
                    case GridHouse.GARAGE_ENTRY  -> { R = 120; G = 130; B = 140; }  // azul/gris
                    case GridHouse.TERRACE       -> { R = 160; G =  80; B = 180; }  // morado
                    default                      -> { R = 165; G = 165; B = 165; }
                }
                for (int y = py1; y < py2; y++)
                    for (int x = px1; x < px2; x++)
                        setpx(p, TW, x, y, R, G, B);
            }
        }

        ByteBuffer buf = MemoryUtil.memAlloc(p.length);
        buf.put(p).flip();
        int id = uploadTex(buf, TW, TH);
        MemoryUtil.memFree(buf);
        return id;
    }

    private static void setpx(byte[] p, int W, int x, int y, int r, int g, int b) {
        int i = (y * W + x) * 4;
        p[i] = (byte) r; p[i+1] = (byte) g; p[i+2] = (byte) b; p[i+3] = (byte) 255;
    }

    // ═════════════════════════════════════════════════════════════════════
    //  Muebles OBJ desde la carpeta models/
    // ═════════════════════════════════════════════════════════════════════

    /**
     * Coloca un modelo OBJ en el centro de una celda del grid.
     * Auto-centra el modelo en XZ y alinea su base al piso (Y=0).
     *
     * @param objPath  Ruta exacta al .obj  (ej. "models/cama/2.obj")
     * @param row      Fila del GRID  (0 = norte)
     * @param col      Columna del GRID  (0 = oeste)
     * @param rotY     Rotación en grados sobre el eje Y (0 = sin rotar)
     * @param scale    Factor de escala uniforme — prueba con 0.025 para modelos de Poly Pizza
     */
    public void placeModel(String objPath, int row, int col, float rotY, float scale) {
        placeModel(objPath, row, col, rotY, scale, 0f);
    }

    /**
     * Coloca un modelo en una celda del grid especificando el piso.
     *
     * @param floor  0 = planta baja, 1 = segundo piso (GRID_FLOOR2), etc.
     *               El offset vertical se calcula como floor * GridHouse.FLOOR_HEIGHT.
     */
    public void placeModel(String objPath, int row, int col, float rotY, float scale, int floor) {
        placeModel(objPath, row, col, rotY, scale, floor * GridHouse.FLOOR_HEIGHT);
    }

    public void placeModel(String objPath, int row, int col, float rotY, float scale, float offsetY) {
        File f = new File(objPath);
        if (!f.exists()) {
            System.out.println("[Mueble] Archivo no encontrado: " + objPath);
            return;
        }
        float[] wc = GridHouse.cellCenter(row, col);  // {centerX, centerZ} en el mundo
        Model m = new Model(objPath);
        float[] bb = m.getBBox();  // [xMin, yMin, zMin, xMax, yMax, zMax] en coords OBJ

        // Centro local del modelo en X y Z; en Y usamos el mínimo para apoyar en el piso
        float cx = (bb[0] + bb[3]) / 2f;
        float cy = bb[1];                  // base inferior del modelo
        float cz = (bb[2] + bb[5]) / 2f;

        // Orden de aplicación (de derecha a izquierda sobre el vértice):
        //   1. translate(-cx,-cy,-cz): lleva el pivote del OBJ al origen con base en Y=0
        //   2. scale(scale):           ajusta el tamaño
        //   3. rotateY(rotY):          orienta el mueble
        //   4. translate(wc[0],offsetY,wc[1]): mueve al centro de la celda en el mundo
        Matrix4f t = new Matrix4f()
            .translate(wc[0], offsetY, wc[1])
            .rotateY((float) Math.toRadians(rotY))
            .scale(scale)
            .translate(-cx, -cy, -cz);

        furniture.add(new Furniture(m, t));

        // Calcular AABB en coordenadas del mundo para colisión
        float wxMin= Float.MAX_VALUE, wxMax=-Float.MAX_VALUE;
        float wyMin= Float.MAX_VALUE, wyMax=-Float.MAX_VALUE;
        float wzMin= Float.MAX_VALUE, wzMax=-Float.MAX_VALUE;
        float[] lxs = {bb[0], bb[3]}, lys = {bb[1], bb[4]}, lzs = {bb[2], bb[5]};
        for (float lx : lxs) for (float ly : lys) for (float lz : lzs) {
            Vector3f w = new Vector3f(lx, ly, lz);
            t.transformPosition(w);
            wxMin=Math.min(wxMin,w.x); wxMax=Math.max(wxMax,w.x);
            wyMin=Math.min(wyMin,w.y); wyMax=Math.max(wyMax,w.y);
            wzMin=Math.min(wzMin,w.z); wzMax=Math.max(wzMax,w.z);
        }
        // Solo objetos con altura > 0.2 m bloquean al jugador (descarta alfombras)
        if (wyMax - wyMin > 0.2f)
            furnitureAABBs.add(new float[]{wxMin, wzMin, wxMax, wzMax, wyMin, wyMax});

        System.out.printf("[Mueble] '%s' celda(%d,%d) mundo(%.2f,%.2f,%.2f) " +
                          "escala=%.4f bbox=[%.1f..%.1f, %.1f..%.1f, %.1f..%.1f]%n",
            f.getName(), row, col, wc[0], offsetY, wc[1], scale,
            bb[0], bb[3], bb[1], bb[4], bb[2], bb[5]);
    }

    private void loadFurniture() {
        // ── Garage / exterior ────────────────────────────────────────────
        placeModel("models2/Convertible/Convertible.obj", 41,  5,   0f, 0.7f,  0);
        placeModel("models2/Masetas/model.obj",           36,  3, -50f, 6.0f,  0);

        // ── Recámara (filas 5-10, cols 1-4) ─────────────────────────────
        placeModel("models2/Cama/2.obj",                   7,  2,   0f, 0.01f, 0);
        placeModel("models2/Ropero/SM_Closet_02.obj",      5,  3,   0f, 0.01f, 0);
        placeModel("models2/Mesita/130.obj",               6,  4,   0f, 0.01f, 0);

        // ── GYM (filas 5-15, cols 9-15) ─────────────────────────────────
        placeModel("models2/Caminadora/130.obj",           7, 10,   0f, 0.01f, 0);
        placeModel("models2/Banca/model.obj",             12, 13,   0f, 0.01f, 0);

        // ── Comedor (filas 17-21, cols 1-4) ─────────────────────────────
        placeModel("models2/MesaComedor/128.obj",         19,  3,   0f, 0.04f, 0);
        placeModel("models2/Silla/Chair.obj",             18,  1,   0f, 0.01f, 0);
        placeModel("models2/Silla/Chair.obj",             20,  3, 180f, 0.01f, 0);

        // ── Cocina (filas 22-28, cols 1-4) ──────────────────────────────
        placeModel("models2/Estufa/kitchenStove.obj",     24,  1,   0f, 0.01f, 0);
        placeModel("models2/Refri/model.obj",             22,  2,   0f, 0.01f, 0);

        // ── Oficina (filas 30-34, cols 1-4) ─────────────────────────────
        placeModel("models2/Escritorio/Mac Desk.fbx",     33,  4,   0f, 0.01f, 0);
        placeModel("models2/Sofa/Sofa3.fbx",              33,  2,   0f, 1.0f,  0);
        placeModel("models2/Librero/model.obj",           30,  1,   0f, 0.01f, 0);

        // ── Sala (filas 29-34, cols 8-15) ───────────────────────────────
        placeModel("models2/MesaCentro/120.obj",          32, 13,   0f, 0.1f, 0);
        
        // ── Escalera (filas 22-23, cols 8-15) ───────────────────────────
        placeModel("models2/Escalera/StairCase_170.obj",  22, 12,   -90f, 0.05f,  0);

        // ── PISO_3 — fila 36 col 9 ───────────────────────────────────────
        placeModel("models2/Cabana/Cabana 1.obj",         34, 11,   0f, 0.007f, 2);
    }

    // ─────────────────────────────────────────────────────────────────────
    //  Malla procedural del personaje (humanoid simple con cajas)
    // ─────────────────────────────────────────────────────────────────────
    private Mesh buildCharMesh() {
        MeshBuilder mb = new MeshBuilder();
        // Torso
        mb.addBox(-0.15f, 0.50f, -0.12f,  0.15f, 1.10f,  0.12f);
        // Cabeza
        mb.addBox(-0.11f, 1.10f, -0.11f,  0.11f, 1.38f,  0.11f);
        // Pierna izquierda
        mb.addBox(-0.13f, 0.00f, -0.10f, -0.02f, 0.50f,  0.10f);
        // Pierna derecha
        mb.addBox( 0.02f, 0.00f, -0.10f,  0.13f, 0.50f,  0.10f);
        // Brazo izquierdo
        mb.addBox(-0.25f, 0.55f, -0.08f, -0.15f, 1.05f,  0.08f);
        // Brazo derecho
        mb.addBox( 0.15f, 0.55f, -0.08f,  0.25f, 1.05f,  0.08f);
        return mb.build();
    }

    // ── Cambio de piso con teclas 1 / 2 / 3 ─────────────────────────────
    public void updateFloor(Camera cam) {
        boolean k1 = window.isKeyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_1);
        boolean k2 = window.isKeyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_2);
        boolean k3 = window.isKeyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_3);

        if (k1 && !k1Last) cam.currentFloor = 0;
        if (k2 && !k2Last) cam.currentFloor = 1;
        if (k3 && !k3Last) cam.currentFloor = 2;

        k1Last = k1; k2Last = k2; k3Last = k3;

        float target = cam.currentFloor * GridHouse.CEIL;
        cam.floorBaseY += (target - cam.floorBaseY) * 0.18f;
        cam.getPosition().y = cam.floorBaseY + Camera.EYE_HEIGHT;
    }

    // ── Callbacks de colisión/interacción expuestos para Application ─────
    public boolean isSolid(float x, float z) {
        if (house != null && house.isSolid(x, z, camera.currentFloor)) return true;
        float floorY0 = camera.currentFloor * GridHouse.FLOOR_HEIGHT;
        float floorY1 = floorY0 + GridHouse.FLOOR_HEIGHT;
        for (float[] aabb : furnitureAABBs)
            if (x >= aabb[0] && x <= aabb[2] && z >= aabb[1] && z <= aabb[3]
                    && aabb[5] > floorY0 && aabb[4] < floorY1) return true;
        return false;
    }
    public void    interact(float x, float z) { if (house != null) house.toggleNearDoor(x, z, camera.currentFloor); }

    // ═════════════════════════════════════════════════════════════════════
    public void cleanup() {
        mainShader.cleanup(); shadowShader.cleanup(); flatShader.cleanup();
        shadowMap.cleanup();
        house.getItems().forEach(i -> { i.mesh().cleanup(); i.material().cleanup(); });
        furniture.forEach(f -> f.model().cleanup());
        if (charMesh != null) charMesh.cleanup();
        if (charMat  != null) charMat.cleanup();
        glDeleteVertexArrays(quadVAO);
        glDeleteBuffers(quadVBO);
        if (floorPlanTexId != -1) glDeleteTextures(floorPlanTexId);
    }
}
