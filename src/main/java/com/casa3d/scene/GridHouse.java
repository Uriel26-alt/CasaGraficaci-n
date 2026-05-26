package com.casa3d.scene;

import com.casa3d.engine.Material;
import com.casa3d.engine.Mesh;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

/**
 * Casa de tres pisos definida por tres arreglos 33×17.
 *
 * Códigos de celda:
 *   0 = pasillo / piso abierto
 *   1 = pared
 *   3 = ventana (vidrio desde piso hasta WY2)
 *   4 = puerta
 *   5 = escalera  (piso de madera, con techo)
 *   6 = entrada garage  (piso concreto, sin techo — solo piso 1)
 *   7 = terraza  (piso loseta, sin techo — piso 2 y 3)
 *   2 = exterior / sin geometría (reservado, no usado en los PISO_*)
 *
 * Coordenadas del mundo  (celdas de 1.0 m):
 *   X: -8.5 (oeste) → +8.5 (este)   = 17 m
 *   Z: -21  (sur)   → +21 (norte)   = 42 m
 *   Fila 0 = norte (Z=+21),  fila 41 = sur (Z=-21)
 *   Col  0 = oeste (X=-8.5),  col 16 = este (X=+8.5)
 */
public class GridHouse {

    // ── Códigos de celda ──────────────────────────────────────────────────
    public static final int OPEN          = 0;
    public static final int WALL          = 1;
    public static final int EXT           = 2;
    public static final int WINDOW        = 3;
    public static final int DOOR          = 4;
    public static final int STAIR         = 5;   // escalera (piso madera + techo)
    public static final int GARAGE_ENTRY  = 6;   // entrada garage (piso concreto, sin techo)
    public static final int TERRACE       = 7;   // terraza (piso loseta, sin techo)
    public static final int WINDOW2       = 8;   // ventana clásica (muro + vidrio + muro)
    public static final int VOID          = 9;   // hueco / sin piso ni techo
    public static final int LOW_WALL      = 10;  // pared baja (estética — altura LOW_H)
    public static final int LOW_OPEN      = 11;  // interior de sala baja (piso + techo a LOW_H)
    /** @deprecated usa STAIR */
    public static final int WOOD_FLOOR    = STAIR;

    private static final float LOW_H = 2.2f;    // altura de la sala baja

    // ── Límites del mundo ─────────────────────────────────────────────────
    public static final float X1   = -8.5f,  X2   =  8.5f;   // 17 m ancho  (1 m/celda)
    public static final float Z1   = -23.0f, Z2   =  23.0f;  // 46 m fondo  (1 m/celda)
    public static final float CEIL = 3.5f;
    private static final float WY2 = 2.1f;   // alto máximo de ventana sobre el piso

    // ── Constantes multi-piso ─────────────────────────────────────────────
    public static final float FLOOR_HEIGHT = CEIL;
    public static final float PARAPET_H    = 1.2f;
    public static final int   NUM_FLOORS   = 2;

    // ── Dimensiones del grid ──────────────────────────────────────────────
    public static final int   ROWS   = 46,  COLS   = 17;
    public static final float CELL_X = (X2 - X1) / COLS;  // 1.0 m
    public static final float CELL_Z = (Z2 - Z1) / ROWS;  // 1.0 m

    // ── Capa de renderizado ───────────────────────────────────────────────
    public enum Layer { GROUND, EXTERIOR_WALL, INTERIOR_WALL, FLOOR, CEILING, ROOF, GLASS, DOOR }
    public record DrawItem(Mesh mesh, Material material, Layer layer) {}

    // ══════════════════════════════════════════════════════════════════════
    //  PISO 1  —  Edita para cambiar la planta baja
    //  33 filas × 17 columnas
    //  0=piso 1=pared 3=ventana 4=puerta 5=escalera 6=garage 7=terraza
    // ══════════════════════════════════════════════════════════════════════
    public static final int[][] PISO_1 = {
        {1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,1,3,1,1,1,4,4,1,1,1,1,1,1,1,1,1},
        {1,0,0,0,0,1,0,0,1,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,1,0,0,1,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,4,0,0,1,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,4,0,0,1,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,4,0,0,1,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,1,0,0,1,0,0,0,0,0,0,0,1},
        {1,1,1,1,1,1,0,0,4,0,0,0,0,0,0,0,1},
        {1,0,0,0,1,0,0,0,4,0,0,0,0,0,0,0,1},
        {1,0,0,0,4,0,0,0,1,0,0,0,0,0,0,0,1},
        {1,0,0,0,4,0,0,0,1,0,0,0,0,0,0,0,1},
        {1,0,0,0,1,0,0,0,1,0,0,0,0,0,0,0,1},
        {1,1,1,1,1,1,0,0,1,1,1,1,3,3,3,1,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,1,0,0,5,5,5,5,5,5,5,5,1},
        {1,0,0,0,0,1,0,0,5,5,5,5,5,5,5,5,1},
        {1,0,0,0,0,1,0,0,1,1,1,1,1,1,1,1,1},
        {1,0,0,0,0,1,0,0,1,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,1,0,0,4,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,1,0,0,1,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,1,0,0,1,1,1,1,1,1,1,1,1},
        {1,1,1,1,1,1,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,1,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,1,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,1,1,1,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,4,0,1,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,4,0,1,0,0,0,0,0,0,0,0,1},
        {1,1,1,1,1,1,0,0,1,1,1,4,4,4,4,1,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,1,4,4,10,10,10,10,10},
        {1,0,0,0,0,0,0,0,0,1,0,0,10,11,11,11,10},
        {1,0,0,0,0,0,0,0,0,1,0,0,10,11,11,11,10},
        {1,0,0,0,0,0,0,0,0,1,0,0,10,11,11,11,10},
        {1,6,6,6,6,6,6,6,6,1,0,0,10,10,10,10,10}
    };
    public static final int[][] PISO_2 = {
        {2,2,2,2,2,2,2,1,1,1,1,1,1,1,1,7,7},
        {2,2,2,2,2,2,2,1,0,0,0,0,0,0,0,7,7},
        {2,2,2,2,2,2,2,1,0,0,0,0,0,0,0,7,7},
        {2,2,2,2,2,2,2,1,0,0,0,0,0,0,0,7,7},
        {1,1,1,3,3,1,1,1,0,0,0,0,0,0,0,7,7},
        {1,0,0,0,0,0,0,1,0,0,0,0,0,0,0,7,7},
        {1,0,0,0,0,0,0,1,0,0,0,0,0,0,0,7,7},
        {1,0,0,0,0,0,0,1,0,0,0,0,0,0,0,7,7},
        {1,0,0,0,0,0,0,1,4,4,1,1,1,1,1,1,1},
        {1,0,0,0,0,0,0,4,0,0,4,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,4,0,0,4,0,0,0,0,0,1},
        {1,1,1,1,1,1,1,1,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,0,1},
        {1,0,0,0,0,4,0,0,0,0,1,0,0,0,0,0,1},
        {1,0,0,0,0,4,0,0,0,0,1,0,0,0,0,0,1},
        {1,1,1,1,1,1,1,1,0,0,1,1,1,3,3,1,1},
        {1,0,0,0,0,0,0,0,0,0,9,9,9,9,9,9,1},
        {1,0,0,0,0,0,0,0,0,0,9,9,9,9,9,9,1},
        {1,0,0,0,0,0,0,0,0,0,9,9,9,9,9,9,1},
        {1,0,0,0,0,0,0,0,0,0,9,9,9,9,9,9,1},
        {1,0,0,0,0,0,0,0,0,0,9,9,9,9,9,9,1},
        {1,0,0,0,0,0,0,0,0,0,9,9,9,9,9,9,1},
        {1,1,1,1,1,1,0,0,0,0,5,5,5,5,5,5,1},
        {7,0,0,0,0,0,0,0,0,0,5,5,5,5,5,5,1},
        {7,0,0,0,0,0,0,0,0,0,1,1,1,1,1,1,1},
        {1,1,1,1,1,1,1,1,0,0,1,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,1,0,0,1,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,1,0,0,1,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,4,0,0,4,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,4,0,0,4,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,4,0,0,1,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,1,0,0,1,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,1,0,0,1,1,1,1,1,1,1},
        {1,0,0,0,0,0,0,1,0,0,1,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,1,0,0,4,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,1,0,0,4,0,0,0,0,0,1},
        {1,1,1,1,1,1,1,1,0,0,1,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,1,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,1,1,1,1,1,1,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
        {1,3,3,3,3,3,3,1,3,1,1,1,0,0,0,0,0},
        {7,7,7,7,7,7,7,7,7,7,9,9,10,10,10,10,10},
        {7,7,7,7,7,7,7,7,7,7,9,9,10,11,11,11,10},
        {7,7,7,7,7,7,7,7,7,7,9,9,10,11,11,11,10},
        {7,7,7,7,7,7,7,7,7,7,9,9,10,11,11,11,10},
        {7,7,7,7,7,7,7,7,7,7,9,9,10,10,10,10,10}
    };
    
    public static final int[][] PISO_3 = {
        {9,9,9,9,9,9,9,1,1,1,1,1,1,1,1,1,1},
        {9,9,9,9,9,9,9,1,0,0,0,0,0,0,0,0,1},
        {9,9,9,9,9,9,9,1,0,0,0,0,0,0,0,0,1},
        {9,9,9,9,9,9,9,1,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,2,2,2,2,2,2,1},
        {1,0,0,0,0,0,0,0,0,0,2,2,2,2,2,2,1},
        {1,0,0,0,0,0,0,0,0,0,2,2,2,2,2,2,1},
        {1,0,0,0,0,0,0,0,0,0,2,2,2,2,2,2,1},
        {1,0,0,0,0,0,0,0,0,0,5,5,5,5,5,5,1},
        {9,9,9,9,9,9,0,0,0,0,5,5,5,5,5,5,1},
        {9,9,9,9,9,9,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,4,0,0,4,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,4,0,0,4,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,4,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,4,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,4,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
        {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
        {9,9,9,9,9,9,9,9,9,9,9,9,1,1,1,1,1},
        {9,9,9,9,9,9,9,9,9,9,9,9,1,0,0,0,1},
        {9,9,9,9,9,9,9,9,9,9,9,9,1,0,0,0,1},
        {9,9,9,9,9,9,9,9,9,9,9,9,1,0,0,0,1},
        {9,9,9,9,9,9,9,9,9,9,9,9,1,1,1,1,1}
    };
    /** Alias de compatibilidad — apunta a PISO_1 */
    public static final int[][] GRID        = PISO_1;
    public static final int[][] GRID_FLOOR1 = PISO_1;
    public static final int[][] GRID_FLOOR2 = PISO_2;
    public static final int[][] GRID_ROOF   = PISO_3;

    // ── Estado de la instancia ────────────────────────────────────────────
    private final List<DrawItem> items         = new ArrayList<>();
    private final Set<Long>      openDoorCells = new HashSet<>();
    private Material doorMat, frameMat, knobMat;

    // Constructores temporales — se usan solo durante build()
    private MeshBuilder bExtWall, bIntWall, bExtGlass, bIntGlass;
    private MeshBuilder bFloor, bStair, bGarage, bCeil;

    public GridHouse()               { build(); }
    public List<DrawItem> getItems() { return items; }

    // ══════════════════════════════════════════════════════════════════════
    //  Construcción
    // ══════════════════════════════════════════════════════════════════════
    private void build() {
        bExtWall  = new MeshBuilder(); bIntWall  = new MeshBuilder();
        bExtGlass = new MeshBuilder(); bIntGlass = new MeshBuilder();
        bFloor    = new MeshBuilder(); bStair    = new MeshBuilder();
        bGarage   = new MeshBuilder(); bCeil     = new MeshBuilder();

        buildGround();
        buildFloorLevel(PISO_1, PISO_2, 0,    CEIL, true);
        buildFloorLevel(PISO_2, null,   CEIL, CEIL, true);

        buildDoors(PISO_1, 0,    true, 0);
        buildDoors(PISO_2, CEIL, true, 1);

        buildWindowFrames(PISO_1, 0);
        buildWindowFrames(PISO_2, CEIL);

        buildMarquesina();
        buildGarageDoor();
        buildBarandales();

        generateTileTexture();

        Material extMat   = Material.fromTexture("models/ParedExterior/painted_plaster_wall_diff_4k.jpg");
        Material glassMat = Material.fromColor(0.55f, 0.78f, 0.92f, 0.20f);
        Material floorMat = Material.fromTexture(TILE_TEX_PATH);
        Material stairMat = Material.fromTexture(WOOD_TEX_PATH);
        Material ceilMat  = Material.fromColor(0.97f, 0.97f, 0.97f);
        Material concMat  = Material.fromTexture(GRASS_TEX_PATH);  // concreto/garage

        add(bExtWall,  extMat,   Layer.EXTERIOR_WALL);
        add(bIntWall,  extMat,   Layer.INTERIOR_WALL);
        add(bExtGlass, glassMat, Layer.GLASS);
        add(bIntGlass, glassMat, Layer.GLASS);
        add(bFloor,    floorMat, Layer.FLOOR);
        add(bStair,    stairMat, Layer.FLOOR);
        add(bGarage,   concMat,  Layer.FLOOR);
        add(bCeil,     ceilMat,  Layer.CEILING);

        bExtWall = bIntWall = bExtGlass = bIntGlass = null;
        bFloor   = bStair   = bGarage   = bCeil     = null;
    }

    private void buildFloorLevel(int[][] grid, float yOff, float floorH, boolean hasCeiling) {
        buildFloorLevel(grid, null, yOff, floorH, hasCeiling);
    }

    /**
     * Construye muros, suelos y techos de UN nivel.
     * nextGrid: grid del piso superior; si tiene VOID en la misma celda, no se añade techo.
     */
    private void buildFloorLevel(int[][] grid, int[][] nextGrid, float yOff, float floorH, boolean hasCeiling) {
        int rows = grid.length, cols = grid[0].length;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int cell = grid[r][c];
                float[] b   = cellBounds(r, c);
                float cx1   = b[0], cz1 = b[1], cx2 = b[2], cz2 = b[3];
                float yTop  = yOff + floorH;
                float yWin2 = yOff + WY2;
                float yW2b  = yOff + 0.9f;

                // Omitir techo si el piso superior tiene VOID en esta posición
                boolean addCeil = hasCeiling && !(nextGrid != null
                    && r < nextGrid.length && c < nextGrid[0].length
                    && nextGrid[r][c] == VOID);

                switch (cell) {
                    case OPEN, DOOR -> {
                        bFloor.addFloorWorldUV(cx1, cz1, cx2, cz2, yOff + 0.003f, TILE_SIZE);
                        if (addCeil) bCeil.addCeiling(cx1, cz1, cx2, cz2, yTop);
                    }
                    case STAIR -> {
                        bStair.addFloorWorldUV(cx1, cz1, cx2, cz2, yOff + 0.003f, 1.0f);
                        if (addCeil) bCeil.addCeiling(cx1, cz1, cx2, cz2, yTop);
                    }
                    case GARAGE_ENTRY -> {
                        bGarage.addFloorWorldUV(cx1, cz1, cx2, cz2, yOff + 0.003f, 2.0f);
                        // Sin techo — entrada abierta
                    }
                    case TERRACE -> {
                        bFloor.addFloorWorldUV(cx1, cz1, cx2, cz2, yOff + 0.003f, TILE_SIZE);
                        // Sin techo — terraza exterior
                    }
                    case VOID -> {
                        // Sin piso ni techo — hueco abierto
                    }
                    case LOW_WALL -> {
                        MeshBuilder wb = isExteriorGrid(grid, r, c) ? bExtWall : bIntWall;
                        boolean topFloor = (nextGrid == null);
                        float lowTop = yOff + (topFloor ? LOW_H : floorH);
                        renderSolid(grid, r, c, wb, cx1, cz1, cx2, cz2, yOff, lowTop);
                        if (topFloor) bCeil.addCeiling(cx1, cz1, cx2, cz2, lowTop);
                    }
                    case LOW_OPEN -> {
                        bFloor.addFloorWorldUV(cx1, cz1, cx2, cz2, yOff + 0.003f, TILE_SIZE);
                        bCeil.addCeiling(cx1, cz1, cx2, cz2, yOff + LOW_H);
                    }
                    case WALL -> {
                        MeshBuilder wb = isExteriorGrid(grid, r, c) ? bExtWall : bIntWall;
                        renderSolid(grid, r, c, wb, cx1, cz1, cx2, cz2, yOff, yTop);
                    }
                    case WINDOW -> {
                        boolean ext = isExteriorGrid(grid, r, c);
                        MeshBuilder wb = ext ? bExtWall  : bIntWall;
                        MeshBuilder gb = ext ? bExtGlass : bIntGlass;
                        renderSolid(grid, r, c, gb, cx1, cz1, cx2, cz2, yOff,  yWin2);
                        renderSolid(grid, r, c, wb, cx1, cz1, cx2, cz2, yWin2, yTop);
                    }
                    case WINDOW2 -> {
                        boolean ext = isExteriorGrid(grid, r, c);
                        MeshBuilder wb = ext ? bExtWall  : bIntWall;
                        MeshBuilder gb = ext ? bExtGlass : bIntGlass;
                        renderSolid(grid, r, c, wb, cx1, cz1, cx2, cz2, yOff,  yW2b);
                        renderSolid(grid, r, c, gb, cx1, cz1, cx2, cz2, yW2b,  yWin2);
                        renderSolid(grid, r, c, wb, cx1, cz1, cx2, cz2, yWin2, yTop);
                    }
                }
            }
        }
    }

    private static final String GRASS_TEX_PATH = "models/pasto/textures/concrete_moss_diff_4k.jpg";

    private void buildGround() {
        MeshBuilder g = new MeshBuilder();
        g.addFloorWorldUV(X1 - 5, Z1 - 5, X2 + 5, Z2 + 5, 0, 2.0f);
        add(g, Material.fromTexture(GRASS_TEX_PATH), Layer.GROUND);
    }

    private void renderSolid(int[][] grid, int r, int c, MeshBuilder b,
                              float cx1, float cz1, float cx2, float cz2,
                              float yBot, float yTop) {
        if (isExposed(grid, r - 1, c)) b.addWallZ(cz2, cx1, cx2, yBot, yTop, true);
        if (isExposed(grid, r + 1, c)) b.addWallZ(cz1, cx1, cx2, yBot, yTop, false);
        if (isExposed(grid, r, c - 1)) b.addWallX(cx1, cz1, cz2, yBot, yTop, false);
        if (isExposed(grid, r, c + 1)) b.addWallX(cx2, cz1, cz2, yBot, yTop, true);
    }

    private static boolean isExposed(int[][] grid, int r, int c) {
        if (r < 0 || r >= grid.length || c < 0 || c >= grid[0].length) return true;
        int v = grid[r][c];
        return v == OPEN || v == DOOR || v == EXT
            || v == STAIR || v == GARAGE_ENTRY || v == TERRACE || v == VOID || v == LOW_OPEN;
    }

    private static boolean isExteriorGrid(int[][] grid, int r, int c) {
        int[] dr = {-1, 1, 0, 0};
        int[] dc = { 0, 0,-1, 1};
        for (int i = 0; i < 4; i++) {
            int nr = r + dr[i], nc = c + dc[i];
            if (nr < 0 || nr >= grid.length || nc < 0 || nc >= grid[0].length) return true;
            if (grid[nr][nc] == EXT) return true;
        }
        return false;
    }

    public static float[] cellBounds(int r, int c) {
        float cx2 = X2 - c * CELL_X;
        float cx1 = X2 - (c + 1) * CELL_X;
        float cz2 = Z2 - r * CELL_Z;
        float cz1 = Z2 - (r + 1) * CELL_Z;
        return new float[]{cx1, cz1, cx2, cz2};
    }

    public static float[] cellCenter(int r, int c) {
        return new float[]{
            X2 - (c + 0.5f) * CELL_X,
            Z2 - (r + 0.5f) * CELL_Z
        };
    }

    // ── Marquesina lateral (corre N-S junto a la cara este del muro LOW_WALL) ──
    private void buildMarquesina() {
        // Pegada a la cara este de col 12, termina en col 10 (dirección X).
        // Corre de la cara norte de la fila 41 a la cara sur de la fila 45 (dirección Z).
        float xBack  = X2 - 12f * CELL_X + 0.02f;  // cara este col-12  ≈ -3.48 m
        float xFront = X2 - 10f * CELL_X - 0.02f;  // cara este col-10  ≈ -1.52 m
        float zS     = Z1;                           // extremo sur (fila 45) = -23.0 m
        float zN     = Z2 - 41f * CELL_Z;           // extremo norte (fila 41) = -18.0 m
        float sY     = CEIL * 1.5f;                  // mitad piso 2 = 5.25 m
        float th     = 0.18f;                        // grosor losa / paneles

        // Dos aperturas en Z, simétricas sobre los 5 m de longitud
        float mrgZ  = 0.50f;
        float opZ   = 1.50f;
        float bmZ   = 1.00f;
        float o1zS  = zS + mrgZ;          // -22.5
        float o1zN  = o1zS + opZ;         // -21.0
        float o2zS  = o1zN + bmZ;         // -20.0
        float o2zN  = o2zS + opZ;         // -18.5

        MeshBuilder b = new MeshBuilder();

        // Losa: 3 tiras sólidas (margen sur, viga central, margen norte)
        b.addBox(xBack, sY, zS,    xFront, sY + th, o1zS);  // margen sur
        b.addBox(xBack, sY, o1zN,  xFront, sY + th, o2zS);  // viga central
        b.addBox(xBack, sY, o2zN,  xFront, sY + th, zN);    // margen norte

        // Fin frontal (cara este, cuelga bajo la losa)
        float fH = 0.48f;
        b.addBox(xFront - th, sY - fH, zS, xFront, sY, zN);

        // Tapas sur y norte
        b.addBox(xBack, sY - fH, zS,        xFront, sY, zS + th);
        b.addBox(xBack, sY - fH, zN - th,   xFront, sY, zN);

        add(b, Material.fromColor(0.87f, 0.86f, 0.83f), Layer.EXTERIOR_WALL);
    }

    // ── Puerta de garage: detecta celdas GARAGE_ENTRY (6) en PISO_1 ──────
    private void buildGarageDoor() {
        // Buscar la fila más al sur que tenga celdas 6, y sus columnas extremas
        int doorRow = -1, minCol = Integer.MAX_VALUE, maxCol = Integer.MIN_VALUE;
        for (int r = 0; r < PISO_1.length; r++) {
            for (int c = 0; c < PISO_1[r].length; c++) {
                if (PISO_1[r][c] == GARAGE_ENTRY) {
                    if (r > doorRow) { doorRow = r; minCol = c; maxCol = c; }
                    else if (r == doorRow) {
                        minCol = Math.min(minCol, c);
                        maxCol = Math.max(maxCol, c);
                    }
                }
            }
        }
        if (doorRow < 0) return;

        float xL    = X2 - (maxCol + 1) * CELL_X;
        float xR    = X2 - minCol * CELL_X;
        float yB    = 0f;
        float yT    = CEIL - 0.6f;  // deja 0.6 m de muro visible arriba
        // Cara sur de la fila doorRow
        float zWall  = Z2 - (doorRow + 1) * CELL_Z;
        float zBack  = zWall - 0.001f;  // cara interior (norte)
        float zFrame = zWall - 0.04f;   // cara del marco negro (poca profundidad)
        float zPanel = zWall - 0.08f;   // cara de los paneles grises (sobresalen más hacia el sur)

        float W = xR - xL;
        float H = yT - yB;
        int   nCols = 4, nRows = 4;
        float mg    = 0.07f;
        float cW    = (W - mg * (nCols + 1)) / nCols;
        float cH    = (H - mg * (nRows + 1)) / nRows;

        MeshBuilder bFrame  = new MeshBuilder();
        MeshBuilder bPanels = new MeshBuilder();

        bFrame.addBox(xL, yB, zFrame, xR, yT, zBack);

        // Banda de muro sobre la puerta — misma textura que el resto de la fachada
        bExtWall.addBox(xL, yT, zWall, xR, CEIL, zWall + 0.20f);

        for (int r = 0; r < nRows; r++) {
            for (int c = 0; c < nCols; c++) {
                float x1 = xL + mg + c * (cW + mg);
                float x2 = x1 + cW;
                float y1 = yB + mg + r * (cH + mg);
                float y2 = y1 + cH;
                bPanels.addBox(x1, y1, zPanel, x2, y2, zBack);
            }
        }

        add(bFrame,  Material.fromColor(0.08f, 0.08f, 0.08f), Layer.EXTERIOR_WALL);
        add(bPanels, Material.fromColor(0.72f, 0.72f, 0.72f), Layer.EXTERIOR_WALL);
    }

    // ── Barandales negros en terraza PISO_2 ──────────────────────────────
    private void buildBarandales() {
        float y0   = CEIL;          // nivel del piso 2 (3.5 m)
        float yTop = CEIL + 1.05f;  // parte alta del barandal
        float yMid = CEIL + 0.52f;  // riel intermedio
        float pw   = 0.06f;         // lado del poste
        float rh   = 0.04f;         // grosor del riel

        // Borde ESTE — col 0 (X=X2), filas 41-45 (0-indexed), dirección N-S
        float xRail = X2 - pw;                    // cara oeste del poste pegada al borde este
        float zFrom = Z2 - 46 * CELL_Z;           // = -23 (cara sur fila 45)
        float zTo   = Z2 - 41 * CELL_Z;           // = -18 (cara norte fila 41)

        // Borde SUR — fila 45 (0-indexed), cols 0-9, dirección E-O
        float zRail = Z2 - 46 * CELL_Z;           // = -23 (cara sur fila 45)
        float xFrom = X2 - 10 * CELL_X;           // = -1.5 (cara oeste col 9)
        float xTo   = X2;                          // = +8.5 (cara este col 0)

        MeshBuilder b = new MeshBuilder();

        // ── Postes borde este (cada 1 m en Z) ────────────────────────
        for (float z = zFrom; z <= zTo + 0.001f; z += CELL_Z)
            b.addBox(xRail, y0, z - pw/2, xRail + pw, yTop, z + pw/2);
        // Rails borde este
        b.addBox(xRail, yTop - rh,     zFrom, xRail + pw, yTop,        zTo);
        b.addBox(xRail, yMid - rh/2,   zFrom, xRail + pw, yMid + rh/2, zTo);
        b.addBox(xRail, y0,            zFrom, xRail + pw, y0 + rh,     zTo);

        // ── Postes borde sur (cada 1 m en X) ─────────────────────────
        for (float x = xFrom; x <= xTo + 0.001f; x += CELL_X)
            b.addBox(x - pw/2, y0, zRail - pw, x + pw/2, yTop, zRail);
        // Rails borde sur
        b.addBox(xFrom, yTop - rh,     zRail - pw, xTo, yTop,        zRail);
        b.addBox(xFrom, yMid - rh/2,   zRail - pw, xTo, yMid + rh/2, zRail);
        b.addBox(xFrom, y0,            zRail - pw, xTo, y0 + rh,     zRail);

        add(b, Material.fromColor(0.05f, 0.05f, 0.05f), Layer.EXTERIOR_WALL);
    }

    // ── Tejado en pirámide ────────────────────────────────────────────────
    private static final String ROOF_TEX_PATH = "models/Tejas2/textures/clay_roof_tiles_02_diff_4k.jpg";

    private void buildRoof() {
        float OVH    = 0.60f;
        float PEAK_H = 3.5f;
        float TILE   = 1.5f;

        float rx1 = X1 - OVH, rx2 = X2 + OVH;
        float rz1 = Z1 - OVH, rz2 = Z2 + OVH;
        float yBase = CEIL * NUM_FLOORS;   // sobre el tercer piso
        float yPeak = yBase + PEAK_H;

        float W = rx2 - rx1, D = rz2 - rz1;
        float slopeNS = (float) Math.sqrt(PEAK_H * PEAK_H + (D * 0.5f) * (D * 0.5f));
        float slopeEW = (float) Math.sqrt(PEAK_H * PEAK_H + (W * 0.5f) * (W * 0.5f));

        MeshBuilder rb = new MeshBuilder();
        rb.addTriangle3D(
            MeshBuilder.v(rx2, yBase, rz1), MeshBuilder.v(rx1, yBase, rz1), MeshBuilder.v(0f, yPeak, 0f),
            0, 0, W/TILE, 0, W*0.5f/TILE, slopeNS/TILE);
        rb.addTriangle3D(
            MeshBuilder.v(rx1, yBase, rz2), MeshBuilder.v(rx2, yBase, rz2), MeshBuilder.v(0f, yPeak, 0f),
            0, 0, W/TILE, 0, W*0.5f/TILE, slopeNS/TILE);
        rb.addTriangle3D(
            MeshBuilder.v(rx1, yBase, rz1), MeshBuilder.v(rx1, yBase, rz2), MeshBuilder.v(0f, yPeak, 0f),
            0, 0, D/TILE, 0, D*0.5f/TILE, slopeEW/TILE);
        rb.addTriangle3D(
            MeshBuilder.v(rx2, yBase, rz2), MeshBuilder.v(rx2, yBase, rz1), MeshBuilder.v(0f, yPeak, 0f),
            0, 0, D/TILE, 0, D*0.5f/TILE, slopeEW/TILE);

        add(rb, Material.fromTexture(ROOF_TEX_PATH), Layer.ROOF);
    }

    // ── Texturas ──────────────────────────────────────────────────────────
    private static final String TILE_TEX_PATH = "models/Loseta/Tiles012_1K-PNG_Color.png";
    private static final float  TILE_SIZE     = 1.5f;
    private static final String WOOD_TEX_PATH = "models/TexturaPuerta/textures/stained_pine_diff_4k.jpg";

    private static void generateTileTexture() {
        File f = new File(TILE_TEX_PATH);
        if (f.exists()) return;
        f.getParentFile().mkdirs();
        int S = 256;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(220, 210, 190)); g.fillRect(0,0,S,S);
        java.util.Random rng = new java.util.Random(7);
        for (int i=0;i<800;i++){int px=rng.nextInt(S),py=rng.nextInt(S),v=rng.nextInt(18)-9,cl=Math.max(0,Math.min(255,215+v));g.setColor(new Color(cl,cl-5,cl-15));g.fillRect(px,py,2,2);}
        int gr=5;g.setColor(new Color(130,125,118));g.fillRect(0,0,S,gr);g.fillRect(0,S-gr,S,gr);g.fillRect(0,0,gr,S);g.fillRect(S-gr,0,gr,S);
        g.setColor(new Color(235,228,210));g.fillRect(gr,gr,S-gr*2,S-gr*2);
        g.dispose();
        try{ImageIO.write(img,"png",f);}catch(IOException e){System.err.println("[Floor] "+e.getMessage());}
    }

    private static void generateWoodTexture() {
        File f = new File(WOOD_TEX_PATH);
        if (f.exists()) return;
        f.getParentFile().mkdirs();
        int W=256,H=512;
        BufferedImage img=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=img.createGraphics();
        g.setColor(new Color(160,100,45));g.fillRect(0,0,W,H);
        java.util.Random rng=new java.util.Random(42);
        for(int i=0;i<70;i++){int y=rng.nextInt(H),dark=rng.nextInt(35);g.setColor(new Color(125-dark,72-dark/2,22));g.fillRect(0,y,W,1+rng.nextInt(3));}
        g.dispose();
        try{ImageIO.write(img,"png",f);}catch(IOException e){System.err.println("[Door] "+e.getMessage());}
    }

    // ── Marcos de ventanas ────────────────────────────────────────────────
    private void buildWindowFrames(int[][] grid, float yOff) {
        int rows = grid.length, cols = grid[0].length;
        float fw = 0.05f;
        MeshBuilder fb = new MeshBuilder();
        boolean[][] visitedH = new boolean[rows][cols];
        boolean[][] visitedV = new boolean[rows][cols];

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] != WINDOW) continue;

                if (!visitedH[r][c]) {
                    int cEnd = c;
                    while (cEnd+1 < cols && grid[r][cEnd+1] == WINDOW) cEnd++;
                    if (isExposed(grid, r-1, c) || isExposed(grid, r+1, c)) {
                        float x1=X2-(cEnd+1)*CELL_X, x2=X2-c*CELL_X;
                        float zS=Z2-(r+1)*CELL_Z,    zN=Z2-r*CELL_Z;
                        float yT=yOff+WY2;
                        fb.addBox(x1,      yOff,   zS, x1+fw,    yT,    zN);
                        fb.addBox(x2-fw,   yOff,   zS, x2,       yT,    zN);
                        fb.addBox(x1,      yOff,   zS, x2,       yOff+fw, zN);
                        fb.addBox(x1,      yT-fw,  zS, x2,       yT,    zN);
                        float mid=(x1+x2)/2f;
                        fb.addBox(mid-fw/2,yOff,   zS, mid+fw/2, yT,    zN);
                    }
                    for (int cc=c; cc<=cEnd; cc++) visitedH[r][cc]=true;
                }

                if (!visitedV[r][c]) {
                    int rEnd = r;
                    while (rEnd+1 < rows && grid[rEnd+1][c] == WINDOW) rEnd++;
                    if (isExposed(grid, r, c-1) || isExposed(grid, r, c+1)) {
                        float z1=Z2-(rEnd+1)*CELL_Z, z2=Z2-r*CELL_Z;
                        float xW=X2-(c+1)*CELL_X,    xE=X2-c*CELL_X;
                        float yT=yOff+WY2;
                        fb.addBox(xW, yOff,  z1,      xE, yT,      z1+fw);
                        fb.addBox(xW, yOff,  z2-fw,   xE, yT,      z2);
                        fb.addBox(xW, yOff,  z1,      xE, yOff+fw, z2);
                        fb.addBox(xW, yT-fw, z1,      xE, yT,      z2);
                        float mid=(z1+z2)/2f;
                        fb.addBox(xW, yOff,  mid-fw/2, xE, yT,     mid+fw/2);
                    }
                    for (int rr=r; rr<=rEnd; rr++) visitedV[rr][c]=true;
                }
            }
        }
        add(fb, Material.fromColor(0.05f, 0.05f, 0.05f), Layer.INTERIOR_WALL);
    }

    // ── Puertas ───────────────────────────────────────────────────────────
    private void buildDoors(int[][] grid, float yOff, boolean interactive, int floor) {
        if (doorMat == null) {
            generateWoodTexture();
            doorMat  = Material.fromTexture(WOOD_TEX_PATH);
            frameMat = Material.fromColor(0.35f, 0.20f, 0.07f);
            knobMat  = Material.fromColor(0.78f, 0.62f, 0.18f);
        }
        int rows=grid.length, cols=grid[0].length;
        MeshBuilder doorB=new MeshBuilder(), frameB=new MeshBuilder(), knobB=new MeshBuilder();
        boolean[][] visitedH=new boolean[rows][cols], visitedV=new boolean[rows][cols];
        float fw=0.04f, doorH=yOff+2.6f;

        for (int r=0; r<rows; r++) {
            for (int c=0; c<cols; c++) {
                if (grid[r][c] != DOOR) continue;

                if (!visitedH[r][c]) {
                    int cEnd=c;
                    while (cEnd+1<cols && grid[r][cEnd+1]==DOOR) cEnd++;
                    boolean wL=(c>0 && grid[r][c-1]==WALL), wR=(cEnd+1<cols && grid[r][cEnd+1]==WALL);
                    for (int cc=c; cc<=cEnd; cc++) visitedH[r][cc]=true;
                    if ((wL||wR) && (!interactive || !isOpenDoor(floor,r,c))) {
                        float x1=X2-(cEnd+1)*CELL_X, x2=X2-c*CELL_X;
                        float z=Z2-(r+0.5f)*CELL_Z;
                        doorB.addWallZ(z,x1,x2,yOff,doorH,true);
                        doorB.addWallZ(z,x1,x2,yOff,doorH,false);
                        frameB.addBox(x1,      yOff,z-fw,x1+fw,yOff+CEIL,z+fw);
                        frameB.addBox(x2-fw,   yOff,z-fw,x2,   yOff+CEIL,z+fw);
                        frameB.addBox(x1,doorH,z-fw,x2,  doorH+fw,z+fw);
                        float kx=x2-(x2-x1)*0.12f;
                        addKnob(knobB,kx,yOff+1.0f,z+fw,false);
                        addKnob(knobB,kx,yOff+1.0f,z-fw,true);
                    }
                }

                if (!visitedV[r][c]) {
                    int rEnd=r;
                    while (rEnd+1<rows && grid[rEnd+1][c]==DOOR) rEnd++;
                    boolean wA=(r>0 && grid[r-1][c]==WALL), wB=(rEnd+1<rows && grid[rEnd+1][c]==WALL);
                    for (int rr=r; rr<=rEnd; rr++) visitedV[rr][c]=true;
                    if ((wA||wB) && (!interactive || !isOpenDoor(floor,r,c))) {
                        float z1=Z2-(rEnd+1)*CELL_Z, z2=Z2-r*CELL_Z;
                        float x=X2-(c+0.5f)*CELL_X;
                        doorB.addWallX(x,z1,z2,yOff,doorH,true);
                        doorB.addWallX(x,z1,z2,yOff,doorH,false);
                        frameB.addBox(x-fw,yOff,z1,     x+fw,yOff+CEIL,z1+fw);
                        frameB.addBox(x-fw,yOff,z2-fw,  x+fw,yOff+CEIL,z2);
                        frameB.addBox(x-fw,doorH,z1,    x+fw,doorH+fw, z2);
                        float kz=z1+(z2-z1)*0.12f;
                        addKnob(knobB,x+fw,yOff+1.0f,kz,false);
                        addKnob(knobB,x-fw,yOff+1.0f,kz,true);
                    }
                }
            }
        }
        add(doorB,doorMat,Layer.DOOR); add(frameB,frameMat,Layer.DOOR); add(knobB,knobMat,Layer.DOOR);
    }

    private void addKnob(MeshBuilder b, float cx, float cy, float cz, boolean extendPosX) {
        float r=0.030f, d=0.035f;
        if (extendPosX) b.addBox(cx,cy-r,cz-r,cx+d,cy+r,cz+r);
        else            b.addBox(cx-d,cy-r,cz-r,cx,cy+r,cz+r);
    }

    private void add(MeshBuilder b, Material mat, Layer layer) {
        items.add(new DrawItem(b.build(), mat, layer));
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Colisiones y puertas
    // ══════════════════════════════════════════════════════════════════════
    public boolean isSolid(float wx, float wz) { return isSolid(wx, wz, 0); }
    public boolean isSolid(float wx, float wz, int floor) {
        int c=(int)((X2-wx)/CELL_X), r=(int)((Z2-wz)/CELL_Z);
        if (c<0||c>=COLS||r<0||r>=ROWS) return false;
        int[][] grid = floor == 1 ? PISO_2 : (floor == 2 ? PISO_3 : PISO_1);
        if (r >= grid.length) return false;
        int v=grid[r][c];
        if (v==OPEN||v==EXT||v==STAIR||v==GARAGE_ENTRY||v==TERRACE||v==VOID||v==LOW_OPEN) return false;
        if (v==DOOR) return !isOpenDoor(floor,r,c);
        return true;
    }

    public boolean isOpenDoor(int floor, int r, int c) { return openDoorCells.contains(cellKey(floor,r,c)); }
    private static long cellKey(int floor, int r, int c) { return (long)floor<<40|(long)r<<20|c; }

    public void toggleNearDoor(float wx, float wz, int floor) {
        int[][] grid = floor == 1 ? PISO_2 : PISO_1;
        int rows = grid.length, cols = grid[0].length;
        int col=(int)((X2-wx)/CELL_X), row=(int)((Z2-wz)/CELL_Z);
        for (int dr=-3; dr<=3; dr++) for (int dc=-3; dc<=3; dc++) {
            int nr=row+dr, nc=col+dc;
            if (nr<0||nr>=rows||nc<0||nc>=cols) continue;
            if (grid[nr][nc]==DOOR) { toggleConnectedDoors(floor, grid, nr, nc); rebuildDoors(); return; }
        }
    }

    private void toggleConnectedDoors(int floor, int[][] grid, int startR, int startC) {
        int rows=grid.length, cols=grid[0].length;
        long key0=cellKey(floor,startR,startC);
        boolean willOpen=!openDoorCells.contains(key0);
        Queue<int[]> queue=new ArrayDeque<>(); Set<Long> seen=new HashSet<>();
        queue.add(new int[]{startR,startC}); seen.add(key0);
        while (!queue.isEmpty()) {
            int[] cur=queue.poll(); long k=cellKey(floor,cur[0],cur[1]);
            if (willOpen) openDoorCells.add(k); else openDoorCells.remove(k);
            int[][] nb={{cur[0]-1,cur[1]},{cur[0]+1,cur[1]},{cur[0],cur[1]-1},{cur[0],cur[1]+1}};
            for (int[] n:nb) {
                if (n[0]<0||n[0]>=rows||n[1]<0||n[1]>=cols) continue;
                if (grid[n[0]][n[1]]==DOOR && seen.add(cellKey(floor,n[0],n[1]))) queue.add(n);
            }
        }
    }

    public void rebuildDoors() {
        items.removeIf(item -> { if(item.layer()==Layer.DOOR){item.mesh().cleanup();return true;} return false; });
        buildDoors(PISO_1, 0,    true, 0);
        buildDoors(PISO_2, CEIL, true, 1);
    }
}
