package com.casa3d.scene;

import com.casa3d.engine.Mesh;

import java.util.ArrayList;
import java.util.List;

/**
 * Constructor de geometría procedural.
 * Layout de vértice: pos(3) + normal(3) + uv(2) = 8 floats
 */
public class MeshBuilder {

    private final List<Float>   verts   = new ArrayList<>();
    private final List<Integer> indices = new ArrayList<>();

    // ─────────────────────────────────────────────────
    //  Primitivas base
    // ─────────────────────────────────────────────────

    /** Quad con 4 esquinas explícitas. uScale/vScale repiten la textura. */
    public void addQuad(float[] bl, float[] br, float[] tr, float[] tl,
                        float[] n, float uScale, float vScale) {
        int base = verts.size() / 8;
        addVert(bl, n, 0,      0);
        addVert(br, n, uScale, 0);
        addVert(tr, n, uScale, vScale);
        addVert(tl, n, 0,      vScale);
        indices.add(base);     indices.add(base+1); indices.add(base+2);
        indices.add(base);     indices.add(base+2); indices.add(base+3);
    }

    // ─────────────────────────────────────────────────
    //  Suelos y techos (plano horizontal)
    // ─────────────────────────────────────────────────

    public void addFloor(float x1, float z1, float x2, float z2, float y) {
        float w = Math.abs(x2-x1), d = Math.abs(z2-z1);
        addQuad(v(x1,y,z2), v(x2,y,z2), v(x2,y,z1), v(x1,y,z1),
                new float[]{0,1,0}, w/2f, d/2f);
    }

    public void addCeiling(float x1, float z1, float x2, float z2, float y) {
        float w = Math.abs(x2-x1), d = Math.abs(z2-z1);
        addQuad(v(x1,y,z1), v(x2,y,z1), v(x2,y,z2), v(x1,y,z2),
                new float[]{0,-1,0}, w/2f, d/2f);
    }

    // ─────────────────────────────────────────────────
    //  Muros (paredes)
    // ─────────────────────────────────────────────────

    /**
     * Muro paralelo al eje Z (muro norte/sur), en posición X fija.
     * facingPos=true → normal apunta hacia +X (visible desde el este).
     */
    public void addWallX(float x, float z1, float z2,
                         float yBot, float yTop, boolean facingPos) {
        float w = Math.abs(z2-z1), h = yTop-yBot;
        float[] n = facingPos ? new float[]{1,0,0} : new float[]{-1,0,0};
        if (facingPos)
            addQuad(v(x,yBot,z1), v(x,yBot,z2), v(x,yTop,z2), v(x,yTop,z1), n, w/20f, h/20f);
        else
            addQuad(v(x,yBot,z2), v(x,yBot,z1), v(x,yTop,z1), v(x,yTop,z2), n, w/20f, h/20f);
    }

    /**
     * Muro paralelo al eje X (muro este/oeste), en posición Z fija.
     * facingPos=true → normal apunta hacia +Z (visible desde el sur).
     */
    public void addWallZ(float z, float x1, float x2,
                         float yBot, float yTop, boolean facingPos) {
        float w = Math.abs(x2-x1), h = yTop-yBot;
        float[] n = facingPos ? new float[]{0,0,1} : new float[]{0,0,-1};
        if (facingPos)
            addQuad(v(x2,yBot,z), v(x1,yBot,z), v(x1,yTop,z), v(x2,yTop,z), n, w/20f, h/20f);
        else
            addQuad(v(x1,yBot,z), v(x2,yBot,z), v(x2,yTop,z), v(x1,yTop,z), n, w/20f, h/20f);
    }

    // ─────────────────────────────────────────────────
    //  Muros con abertura de puerta (hueco rectangular)
    // ─────────────────────────────────────────────────

    /** Muro X con hueco de puerta entre (doorZ1, doorZ2) hasta altura doorH. */
    public void addWallXWithDoor(float x, float z1, float z2,
                                 float yBot, float yTop, boolean facingPos,
                                 float doorZ1, float doorZ2, float doorH) {
        addWallX(x, z1, doorZ1, yBot, yTop,  facingPos);
        addWallX(x, doorZ2, z2, yBot, yTop,  facingPos);
        addWallX(x, doorZ1, doorZ2, doorH, yTop, facingPos); // sobre la puerta
    }

    /** Muro Z con hueco de puerta entre (doorX1, doorX2) hasta altura doorH. */
    public void addWallZWithDoor(float z, float x1, float x2,
                                 float yBot, float yTop, boolean facingPos,
                                 float doorX1, float doorX2, float doorH) {
        addWallZ(z, x1, doorX1, yBot, yTop, facingPos);
        addWallZ(z, doorX2, x2, yBot, yTop, facingPos);
        addWallZ(z, doorX1, doorX2, doorH, yTop, facingPos);
    }

    // ─────────────────────────────────────────────────
    //  Muros con ventana (hueco rectangular a media altura)
    // ─────────────────────────────────────────────────

    public void addWallXWithWindow(float x, float z1, float z2,
                                   float yBot, float yTop, boolean facingPos,
                                   float winZ1, float winZ2, float winYBot, float winYTop) {
        // Secciones alrededor de la ventana
        addWallX(x, z1, winZ1, yBot, yTop, facingPos);            // izq
        addWallX(x, winZ2, z2, yBot, yTop, facingPos);            // der
        addWallX(x, winZ1, winZ2, yBot, winYBot, facingPos);      // bajo ventana
        addWallX(x, winZ1, winZ2, winYTop, yTop, facingPos);      // sobre ventana
    }

    public void addWallZWithWindow(float z, float x1, float x2,
                                   float yBot, float yTop, boolean facingPos,
                                   float winX1, float winX2, float winYBot, float winYTop) {
        addWallZ(z, x1, winX1, yBot, yTop, facingPos);
        addWallZ(z, winX2, x2, yBot, yTop, facingPos);
        addWallZ(z, winX1, winX2, yBot, winYBot, facingPos);
        addWallZ(z, winX1, winX2, winYTop, yTop, facingPos);
    }

    // ─────────────────────────────────────────────────
    //  Tejado (triángulo isósceles extruido)
    // ─────────────────────────────────────────────────

    /** Triángulo frontal del hastial del tejado. */
    public void addGableTriangle(float zPos, float x1, float x2, float yBase, float yPeak, boolean facingPos) {
        float cx = (x1+x2)/2f;
        float[] n = facingPos ? new float[]{0,0,1} : new float[]{0,0,-1};
        int base = verts.size()/8;
        addVert(v(x1,yBase,zPos), n, 0, 0);
        addVert(v(x2,yBase,zPos), n, 1, 0);
        addVert(v(cx,yPeak,zPos), n, 0.5f, 1);
        if (facingPos) { indices.add(base+2); indices.add(base+1); indices.add(base); }
        else           { indices.add(base);   indices.add(base+1); indices.add(base+2); }
    }

    /** Plano inclinado del tejado (cara derecha o izquierda). */
    public void addRoofSlope(float x1, float z1, float x2, float z2,
                              float yEdge, float xPeak, float yPeak) {
        // El borde del alero está en (x1..x2, z1..z2, yEdge)
        // La cumbrera está en (xPeak, yPeak, z1..z2)
        float[] nL = computeNormal(v(x1,yEdge,z1), v(xPeak,yPeak,z1), v(xPeak,yPeak,z2));
        addQuad(v(x1,yEdge,z1), v(x1,yEdge,z2), v(xPeak,yPeak,z2), v(xPeak,yPeak,z1),
                nL, Math.abs(z2-z1)/2f, 2f);
    }

    // ─────────────────────────────────────────────────
    //  Finalizar
    // ─────────────────────────────────────────────────

    /** Caja sólida (6 caras) con coordenadas de textura correctas. */
    public void addBox(float x1, float y1, float z1, float x2, float y2, float z2) {
        addWallZ(z2, x1, x2, y1, y2, true);   // norte
        addWallZ(z1, x1, x2, y1, y2, false);  // sur
        addWallX(x2, z1, z2, y1, y2, true);   // este
        addWallX(x1, z1, z2, y1, y2, false);  // oeste
        addFloor  (x1, z1, x2, z2, y2);       // techo de la caja
        addCeiling(x1, z1, x2, z2, y1);       // suelo de la caja
    }

    public Mesh build() {
        float[] va = new float[verts.size()];
        for (int i = 0; i < va.length; i++) va[i] = verts.get(i);
        int[]   ia = new int[indices.size()];
        for (int i = 0; i < ia.length; i++) ia[i] = indices.get(i);
        return new Mesh(va, ia);
    }

    /**
     * Piso con UV en coordenadas de mundo: 1 UV = tileSize metros.
     * Las locetas quedan perfectamente alineadas entre celdas adyacentes.
     */
    public void addFloorWorldUV(float x1, float z1, float x2, float z2, float y, float tileSize) {
        float[] n = {0, 1, 0};
        float u1 = x1 / tileSize, u2 = x2 / tileSize;
        float v1 = z1 / tileSize, v2 = z2 / tileSize;
        int base = verts.size() / 8;
        addVert(new float[]{x1, y, z2}, n, u1, v2);
        addVert(new float[]{x2, y, z2}, n, u2, v2);
        addVert(new float[]{x2, y, z1}, n, u2, v1);
        addVert(new float[]{x1, y, z1}, n, u1, v1);
        indices.add(base);   indices.add(base+1); indices.add(base+2);
        indices.add(base);   indices.add(base+2); indices.add(base+3);
    }

    /**
     * Panel plano inclinado (techo lámina). El borde norte (zN, yN) puede ser
     * más alto o más bajo que el borde sur (zS, yS). La cara exterior apunta
     * hacia arriba. tileSize = metros por repetición de textura.
     */
    public void addFlatPanel(float xL, float xR,
                              float zS, float yS,
                              float zN, float yN, float tileSize) {
        float dz = zN - zS, dy = yN - yS;
        float len = (float) Math.sqrt(dz * dz + dy * dy);
        float[] n = {0f, dz / len, -dy / len};
        addQuad(
            v(xL, yS, zS),   // SW
            v(xL, yN, zN),   // NW
            v(xR, yN, zN),   // NE
            v(xR, yS, zS),   // SE
            n, len / tileSize, (xR - xL) / tileSize
        );
    }

    /**
     * Triángulo arbitrario 3D con UVs explícitas por vértice.
     * Normal calculada por producto cruzado (a→b)×(a→c).
     * Orden antihorario visto desde el exterior para que la normal apunte hacia fuera.
     */
    public void addTriangle3D(float[] a, float[] b, float[] c,
                               float ua, float va2,
                               float ub, float vb2,
                               float uc, float vc2) {
        float[] n = computeNormal(a, b, c);
        int base = verts.size() / 8;
        addVert(a, n, ua, va2);
        addVert(b, n, ub, vb2);
        addVert(c, n, uc, vc2);
        indices.add(base); indices.add(base + 1); indices.add(base + 2);
    }

    /** Reinicia para reutilizar el builder */
    public void reset() { verts.clear(); indices.clear(); }

    // ─────────────────────────────────────────────────
    //  Helpers internos
    // ─────────────────────────────────────────────────

    private void addVert(float[] pos, float[] n, float u, float v) {
        verts.add(pos[0]); verts.add(pos[1]); verts.add(pos[2]);
        verts.add(n[0]);   verts.add(n[1]);   verts.add(n[2]);
        verts.add(u);      verts.add(v);
    }

    public static float[] v(float x, float y, float z) { return new float[]{x,y,z}; }

    private static float[] computeNormal(float[] a, float[] b, float[] c) {
        float[] ab = {b[0]-a[0], b[1]-a[1], b[2]-a[2]};
        float[] ac = {c[0]-a[0], c[1]-a[1], c[2]-a[2]};
        float nx = ab[1]*ac[2] - ab[2]*ac[1];
        float ny = ab[2]*ac[0] - ab[0]*ac[2];
        float nz = ab[0]*ac[1] - ab[1]*ac[0];
        float len = (float)Math.sqrt(nx*nx+ny*ny+nz*nz);
        if (len > 0) { nx/=len; ny/=len; nz/=len; }
        return new float[]{nx,ny,nz};
    }
}
