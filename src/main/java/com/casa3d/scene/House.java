package com.casa3d.scene;

import com.casa3d.engine.Material;
import com.casa3d.engine.Mesh;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Casa según el plano provisto (ASCII + imagen).
 *
 * Coordenadas (Y arriba):
 *   X: -9 (oeste)  → +9 (este)       18 m de ancho
 *   Z: -6 (sur)    → +6 (norte)      12 m de profundidad
 *   Y:  0 (suelo)  →  CEIL (techo)
 *
 * ZONA TRASERA (norte, Z: ZDIV2 → 6):
 *   Dorm1(3.5m) | Baño1(2.5m) | Baño2(2m) | Dorm2(4m) | Dorm3(6m)
 *
 * ZONA DELANTERA (sur, Z: -6 → ZDIV):
 *   Sala de estar + Comedor (espacio abierto) | Cocina (abierta) | Cocina Sucia
 *
 * MURO DIVISORIO: Z = ZDIV con 2 puertas
 */
public class House {

    // ── Límites exteriores ────────────────────────────────────────────────
    public static final float X1   = -9f,  X2   = 9f;
    public static final float Z1   = -6f,  Z2   = 6f;
    public static final float FLOOR =  0f, CEIL = 2.8f;

    // ── Muro divisorio (entre zona trasera y delantera) ───────────────────
    public static final float ZDIV  = 1.0f;   // cara sur
    public static final float ZDIV2 = 1.25f;  // cara norte (espesor 0.25m)

    // ── Muros verticales zona trasera (actualizados con el ASCII) ─────────
    public static final float WA = -5.5f;  // Dorm1 | Baño1
    public static final float WB = -3.0f;  // Baño1 | Baño2
    public static final float WC = -1.0f;  // Baño2 | Dorm2
    public static final float WD =  3.0f;  // Dorm2 | Dorm3

    // ── Muro vertical zona delantera ──────────────────────────────────────
    public static final float WE =  5.0f;  // Cocina/Comedor | Cocina Sucia

    // ── Dimensiones de puertas ────────────────────────────────────────────
    public static final float DW =  1.0f;   // ancho libre
    public static final float DH =  2.2f;   // alto libre

    // ── Puertas en muro divisorio (X centro) ─────────────────────────────
    public static final float D1_CX = -4.0f;  // acceso Baños/Dorm1
    public static final float D2_CX =  1.0f;  // acceso Dorm2

    // ── Puertas exteriores / interiores ───────────────────────────────────
    public static final float DOOR_Z_CENTER  = -2.0f;  // entrada oeste
    public static final float DOOR_CS_Z      = -4.0f;  // puerta Cocina→Cocina Sucia (sur del muro WE)

    // ── Ventanas ──────────────────────────────────────────────────────────
    private static final float WY1 = 0.9f, WY2 = 2.1f;

    // ── Tejado ────────────────────────────────────────────────────────────
    private static final float ROOF_PEAK = 4.8f;
    private static final float ROOF_OVH  = 0.5f;

    // ─────────────────────────────────────────────────────────────────────
    //  Layer para filtrar por tipo en la vista cenital
    // ─────────────────────────────────────────────────────────────────────
    public enum Layer { GROUND, EXTERIOR_WALL, INTERIOR_WALL, FLOOR, CEILING, ROOF, GLASS }

    public record DrawItem(Mesh mesh, Material material, Layer layer) {}

    private final List<DrawItem> items = new ArrayList<>();

    public House()         { build(); }
    public List<DrawItem> getItems() { return items; }

    // ═════════════════════════════════════════════════════════════════════
    private void build() {
        buildGround();
        buildExteriorWalls();
        buildRoof();
        buildInteriorWalls();
        buildFloors();
        buildCeilings();
        buildGlassPanes();
    }

    // ─── Suelo exterior ───────────────────────────────────────────────────
    private void buildGround() {
        MeshBuilder b = new MeshBuilder();
        b.addFloor(X1-5, Z1-5, X2+5, Z2+5, 0);
        add(b, Material.fromColor(0.22f, 0.50f, 0.16f), Layer.GROUND);
    }

    // ─── Paredes exteriores ───────────────────────────────────────────────
    private void buildExteriorWalls() {
        Material ext = Material.fromGradient(
            new Vector3f(0.82f, 0.73f, 0.60f),
            new Vector3f(0.96f, 0.92f, 0.84f)
        );

        // ── Fachada sur (Z1=-6) ─ gran ventana central [X:-5 a X:+1] ──
        MeshBuilder bS = new MeshBuilder();
        // Segmentos alrededor de la gran ventana [X1 → -5] y [1 → WE] y [WE → X2]
        bS.addWallZ(Z1, X1, -5.0f, FLOOR, CEIL, false);
        // Sección sobre la gran ventana (panel sobre cristal):
        bS.addWallZ(Z1, -5.0f, 1.0f, WY2, CEIL, false);
        bS.addWallZ(Z1, -5.0f, 1.0f, FLOOR, WY1, false);  // dintel bajo
        bS.addWallZ(Z1, 1.0f, WE,   FLOOR, CEIL, false);
        bS.addWallZ(Z1, WE,   X2,   FLOOR, CEIL, false);
        add(bS, ext, Layer.EXTERIOR_WALL);

        // ── Pared norte (Z2=+6) ─ ventanas sobre cada habitación trasera ──
        MeshBuilder bN = new MeshBuilder();
        float[] rx = {X1, WA, WB, WC, WD, X2};
        for (int i = 0; i < rx.length-1; i++) {
            float cx = (rx[i]+rx[i+1])/2f;
            float hw = Math.min(0.65f, (rx[i+1]-rx[i])*0.28f);
            bN.addWallZWithWindow(Z2, rx[i], rx[i+1], FLOOR, CEIL, true, cx-hw, cx+hw, WY1, WY2);
        }
        add(bN, ext, Layer.EXTERIOR_WALL);

        // ── Pared oeste (X1=-9) ─ FACHADA PRINCIPAL ──────────────────────
        // Entrada principal en Z=DOOR_Z_CENTER ± DW/2
        // Ventana en Sala [Z:-5,-2.5] y en Dorm1 [Z:2,4.5]
        MeshBuilder bW = new MeshBuilder();
        float dz1 = DOOR_Z_CENTER - DW/2f, dz2 = DOOR_Z_CENTER + DW/2f;
        // Zona delantera (sala) con puerta + ventana
        bW.addWallX(X1, Z1,  dz1, FLOOR, CEIL, true);
        bW.addWallX(X1, dz1, dz2, DH,   CEIL, true);      // sobre la puerta
        bW.addWallXWithWindow(X1, dz2, ZDIV, FLOOR, CEIL, true, dz2+0.3f, ZDIV-0.3f, WY1, WY2);
        // Zona trasera (Dorm1) con ventana
        bW.addWallXWithWindow(X1, ZDIV2, Z2,  FLOOR, CEIL, true, 1.5f, 4.0f, WY1, WY2);
        add(bW, ext, Layer.EXTERIOR_WALL);

        // ── Pared este (X2=+9) ─ solo ventanas, sin puerta exterior ─────
        // Ventana Dorm3 [Z:1.5,4.5], ventana Cocina Sucia [Z:-5,-2]
        MeshBuilder bE = new MeshBuilder();
        bE.addWallXWithWindow(X2, ZDIV2, Z2,   FLOOR, CEIL, false, 1.5f, 4.5f, WY1, WY2);
        bE.addWallXWithWindow(X2, Z1,   ZDIV,  FLOOR, CEIL, false, -4.5f, -1.5f, WY1, WY2);
        add(bE, ext, Layer.EXTERIOR_WALL);
    }

    // ─── Tejado a dos aguas ───────────────────────────────────────────────
    private void buildRoof() {
        Material tejas = Material.fromColor(0.65f, 0.22f, 0.12f);
        Material caras = Material.fromColor(0.55f, 0.18f, 0.10f);
        float cx = (X1+X2)/2f, ov = ROOF_OVH;

        MeshBuilder hast = new MeshBuilder();
        hast.addGableTriangle(Z1-ov, X1-ov, X2+ov, CEIL, ROOF_PEAK, false);
        hast.addGableTriangle(Z2+ov, X1-ov, X2+ov, CEIL, ROOF_PEAK, true);
        add(hast, tejas, Layer.ROOF);

        MeshBuilder pend = new MeshBuilder();
        pend.addRoofSlope(X1-ov, Z1-ov, cx,     Z2+ov, CEIL, cx, ROOF_PEAK);
        pend.addRoofSlope(cx,    Z1-ov, X2+ov,  Z2+ov, CEIL, cx, ROOF_PEAK);
        add(pend, caras, Layer.ROOF);
    }

    // ─── Muros interiores ─────────────────────────────────────────────────
    private void buildInteriorWalls() {
        Material intMat = Material.fromColor(0.96f, 0.94f, 0.90f);
        MeshBuilder b = new MeshBuilder();

        // ── Muro divisorio (Z=ZDIV) con 2 puertas ────────────────────────
        float p1x1 = D1_CX - DW/2f, p1x2 = D1_CX + DW/2f;
        float p2x1 = D2_CX - DW/2f, p2x2 = D2_CX + DW/2f;

        for (boolean facingPos : new boolean[]{false, true}) {
            float z = facingPos ? ZDIV2 : ZDIV;
            b.addWallZ(z, X1,   p1x1, FLOOR, CEIL, facingPos);
            b.addWallZ(z, p1x2, p2x1, FLOOR, CEIL, facingPos);
            b.addWallZ(z, p2x2, X2,   FLOOR, CEIL, facingPos);
            b.addWallZ(z, p1x1, p1x2, DH,   CEIL, facingPos); // dintel puerta 1
            b.addWallZ(z, p2x1, p2x2, DH,   CEIL, facingPos); // dintel puerta 2
        }
        // Suelo de los umbrales
        b.addFloor(p1x1, ZDIV, p1x2, ZDIV2, DH);
        b.addFloor(p2x1, ZDIV, p2x2, ZDIV2, DH);

        // ── Muros verticales zona trasera (2 caras + 1 puerta cada uno) ──
        addBiWallX(b, WA, ZDIV2, Z2, 1.5f);   // Dorm1 ↔ Baño1
        // Baño1 | Baño2: sin puerta (baños separados, solo acceso desde corredor)
        b.addWallX(WB, ZDIV2, Z2, FLOOR, CEIL, true);
        b.addWallX(WB, ZDIV2, Z2, FLOOR, CEIL, false);
        addBiWallX(b, WC, ZDIV2, Z2, 1.5f);   // Baño2 ↔ Dorm2
        addBiWallX(b, WD, ZDIV2, Z2, 1.5f);   // Dorm2 ↔ Dorm3

        // ── Muro WE (Cocina | Cocina Sucia) con puerta al sur ─────────────
        float cz1 = DOOR_CS_Z - DW/2f, cz2 = DOOR_CS_Z + DW/2f;
        b.addWallXWithDoor(WE, Z1, ZDIV, FLOOR, CEIL, true,  cz1, cz2, DH);
        b.addWallXWithDoor(WE, Z1, ZDIV, FLOOR, CEIL, false, cz1, cz2, DH);

        add(b, intMat, Layer.INTERIOR_WALL);
    }

    /** Muro interior doble cara con puerta centrada en Z = (z1+z2)/2 + offset. */
    private void addBiWallX(MeshBuilder b, float x, float z1, float z2, float doorZFromNorth) {
        float cz = z1 + doorZFromNorth;
        float dz1 = cz - DW/2f, dz2 = cz + DW/2f;
        b.addWallXWithDoor(x, z1, z2, FLOOR, CEIL, true,  dz1, dz2, DH);
        b.addWallXWithDoor(x, z1, z2, FLOOR, CEIL, false, dz1, dz2, DH);
    }

    // ─── Suelos por habitación ────────────────────────────────────────────
    private void buildFloors() {
        // Zona delantera: madera cálida (sala + comedor + cocina abierta)
        fl(X1, Z1, WE,   ZDIV, 0.70f, 0.50f, 0.28f);
        // Cocina sucia: azulejo gris
        fl(WE, Z1, X2,   ZDIV, 0.48f, 0.48f, 0.48f);
        // Dormitorios y baños (zona trasera)
        fl(X1, ZDIV2, WA,  Z2, 0.84f, 0.76f, 0.62f); // Dorm1 – alfombra beige
        fl(WA, ZDIV2, WB,  Z2, 0.91f, 0.91f, 0.94f); // Baño1 – azulejo blanco
        fl(WB, ZDIV2, WC,  Z2, 0.91f, 0.91f, 0.94f); // Baño2 – azulejo blanco
        fl(WC, ZDIV2, WD,  Z2, 0.72f, 0.84f, 0.68f); // Dorm2 – alfombra verde
        fl(WD, ZDIV2, X2,  Z2, 0.64f, 0.72f, 0.90f); // Dorm3 – alfombra azul
    }

    private void fl(float x1, float z1, float x2, float z2, float r, float g, float b) {
        MeshBuilder mb = new MeshBuilder();
        mb.addFloor(x1, z1, x2, z2, FLOOR);
        add(mb, Material.fromColor(r, g, b), Layer.FLOOR);
    }

    // ─── Techos ───────────────────────────────────────────────────────────
    private void buildCeilings() {
        Material c = Material.fromColor(0.97f, 0.97f, 0.97f);
        MeshBuilder bF = new MeshBuilder();
        bF.addCeiling(X1, Z1, WE, ZDIV, CEIL);
        bF.addCeiling(WE, Z1, X2, ZDIV, CEIL);
        add(bF, c, Layer.CEILING);

        MeshBuilder bT = new MeshBuilder();
        bT.addCeiling(X1, ZDIV2, X2, Z2, CEIL);
        add(bT, c, Layer.CEILING);
    }

    // ─── Cristales ────────────────────────────────────────────────────────
    private void buildGlassPanes() {
        Material glass = Material.fromColor(0.55f, 0.78f, 0.92f);
        MeshBuilder g  = new MeshBuilder();
        float d = 0.05f;

        // Gran ventana sur (Sala/Comedor)
        g.addWallZ(Z1+d, -5.0f, 1.0f, WY1, WY2, false);

        // Ventanas norte (centradas en cada hab. trasera)
        float[] rx = {X1, WA, WB, WC, WD, X2};
        for (int i = 0; i < rx.length-1; i++) {
            float cx = (rx[i]+rx[i+1])/2f;
            float hw = Math.min(0.65f, (rx[i+1]-rx[i])*0.28f);
            g.addWallZ(Z2-d, cx-hw, cx+hw, WY1, WY2, true);
        }
        // Ventana oeste (sala)
        float dz1 = DOOR_Z_CENTER - DW/2f;
        g.addWallX(X1+d, dz1+0.3f, ZDIV-0.3f, WY1, WY2, true);
        // Ventana oeste (Dorm1)
        g.addWallX(X1+d, 1.5f, 4.0f, WY1, WY2, true);
        // Ventana este (Dorm3)
        g.addWallX(X2-d, 1.5f, 4.5f, WY1, WY2, false);
        // Ventana este (Cocina sucia)
        g.addWallX(X2-d, -4.5f, -1.5f, WY1, WY2, false);

        add(g, glass, Layer.GLASS);
    }

    // ─── Helper ───────────────────────────────────────────────────────────
    private void add(MeshBuilder b, Material mat, Layer layer) {
        items.add(new DrawItem(b.build(), mat, layer));
    }
}
