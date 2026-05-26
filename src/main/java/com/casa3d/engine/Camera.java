package com.casa3d.engine;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.BiConsumer;
import java.util.function.BiPredicate;

import static org.lwjgl.glfw.GLFW.*;

public class Camera {

    private final Vector3f position;
    private final Vector3f front   = new Vector3f();
    private final Vector3f up      = new Vector3f();
    private final Vector3f right   = new Vector3f();
    private final Vector3f worldUp = new Vector3f(0, 1, 0);

    private float yaw;
    private float pitch;
    private boolean eLastFrame = false;

    // ── Tercera persona ───────────────────────────────────────────────────
    private boolean    thirdPerson = false;
    private final Vector3f charPos = new Vector3f(); // posición del pie del personaje
    private float      charYaw     = 90f;            // ángulo de cara del personaje

    private static final float SPEED             = 6.0f;
    private static final float SENSITIVITY       = 0.10f;
    public  static final float EYE_HEIGHT        = 1.7f;
    private static final float PLAYER_R          = 0.25f;

    public float   floorBaseY    = 0f;
    public int     currentFloor  = 0;
    public boolean inStairZone   = false;
    private static final float SPRINT_MULT       = 2.0f;
    private static final float CAM_DIST          = 2.8f;  // distancia cámara ↔ personaje
    private static final float CAM_HEIGHT_OFFSET = 1.2f;  // altura extra sobre el pie
    private static final float ROT_SPEED         = 12f;   // grados/s de rotación suave

    public Camera(Vector3f startPos, float yaw, float pitch) {
        this.position = new Vector3f(startPos);
        this.charPos.set(startPos.x, 0f, startPos.z);
        this.charYaw  = yaw;
        this.yaw      = yaw;
        this.pitch    = pitch;
        updateVectors();
    }

    private void updateVectors() {
        float ry = (float) Math.toRadians(yaw);
        float rp = (float) Math.toRadians(pitch);
        front.set(
            (float)(Math.cos(ry) * Math.cos(rp)),
            (float) Math.sin(rp),
            (float)(Math.sin(ry) * Math.cos(rp))
        ).normalize();
        right.set(front).cross(worldUp).normalize();
        up.set(right).cross(front).normalize();
    }

    /** Sin colisiones — útil antes de que el mundo esté listo. */
    public void processInput(Window window, float dt) {
        processInput(window, dt, (x, z) -> false, (x, z) -> {});
    }

    public void processInput(Window window, float dt,
                             BiPredicate<Float, Float> solid,
                             BiConsumer<Float, Float> interact) {
        if (thirdPerson) processThirdPerson(window, dt, solid, interact);
        else             processFirstPerson(window, dt, solid, interact);
    }

    // ── Primera persona ───────────────────────────────────────────────────
    private void processFirstPerson(Window window, float dt,
                                    BiPredicate<Float, Float> solid,
                                    BiConsumer<Float, Float> interact) {
        boolean sprint = window.isKeyPressed(GLFW_KEY_LEFT_SHIFT);
        float vel = SPEED * dt * (sprint ? SPRINT_MULT : 1f);

        Vector3f ff = new Vector3f(front.x, 0, front.z).normalize();
        Vector3f fr = new Vector3f(right.x, 0, right.z).normalize();

        float dx = 0, dz = 0;
        if (window.isKeyPressed(GLFW_KEY_W)) { dx += ff.x * vel; dz += ff.z * vel; }
        if (window.isKeyPressed(GLFW_KEY_S)) { dx -= ff.x * vel; dz -= ff.z * vel; }
        if (window.isKeyPressed(GLFW_KEY_A)) { dx -= fr.x * vel; dz -= fr.z * vel; }
        if (window.isKeyPressed(GLFW_KEY_D)) { dx += fr.x * vel; dz += fr.z * vel; }

        if (!collidesAt(solid, position.x + dx, position.z)) position.x += dx;
        if (!collidesAt(solid, position.x, position.z + dz)) position.z += dz;

        boolean eNow = window.isKeyPressed(GLFW_KEY_E);
        if (eNow && !eLastFrame) interact.accept(position.x, position.z);
        eLastFrame = eNow;

        yaw   += window.getDeltaMouseX() * SENSITIVITY;
        pitch  = Math.max(-89f, Math.min(89f, pitch + window.getDeltaMouseY() * SENSITIVITY));
        updateVectors();
        position.y = floorBaseY + EYE_HEIGHT;
    }

    // ── Tercera persona ───────────────────────────────────────────────────
    private void processThirdPerson(Window window, float dt,
                                    BiPredicate<Float, Float> solid,
                                    BiConsumer<Float, Float> interact) {
        boolean sprint = window.isKeyPressed(GLFW_KEY_LEFT_SHIFT);
        float vel = SPEED * dt * (sprint ? SPRINT_MULT : 1f);

        float rad = (float) Math.toRadians(yaw);
        float fx = (float) Math.cos(rad), fz = (float) Math.sin(rad);
        float rx = fz, rz = -fx;

        // Acumular vector de movimiento
        float dx = 0, dz = 0;
        if (window.isKeyPressed(GLFW_KEY_W)) { dx += fx*vel; dz += fz*vel; }
        if (window.isKeyPressed(GLFW_KEY_S)) { dx -= fx*vel; dz -= fz*vel; }
        if (window.isKeyPressed(GLFW_KEY_A)) { dx -= rx*vel; dz -= rz*vel; }
        if (window.isKeyPressed(GLFW_KEY_D)) { dx += rx*vel; dz += rz*vel; }

        if (!collidesAt(solid, charPos.x + dx, charPos.z)) charPos.x += dx;
        if (!collidesAt(solid, charPos.x, charPos.z + dz)) charPos.z += dz;

        // Rotar personaje suavemente hacia la dirección real de movimiento
        if (dx != 0 || dz != 0) {
            float targetYaw = (float) Math.toDegrees(Math.atan2(dz, dx));
            float diff = targetYaw - charYaw;
            while (diff >  180f) diff -= 360f;
            while (diff < -180f) diff += 360f;
            charYaw += diff * Math.min(1f, ROT_SPEED * dt);
        }

        boolean eNow = window.isKeyPressed(GLFW_KEY_E);
        if (eNow && !eLastFrame) interact.accept(charPos.x, charPos.z);
        eLastFrame = eNow;

        // Ratón orbita la cámara — independiente de la dirección del personaje
        yaw   += window.getDeltaMouseX() * SENSITIVITY;
        pitch  = Math.max(-20f, Math.min(60f, pitch + window.getDeltaMouseY() * SENSITIVITY));

        // Posición de la cámara detrás del personaje
        float camRad   = (float) Math.toRadians(yaw + 180f);
        float pitchRad = (float) Math.toRadians(pitch);
        float cosPitch = (float) Math.cos(pitchRad);
        position.set(
            charPos.x + CAM_DIST * (float) Math.cos(camRad) * cosPitch,
            charPos.y + CAM_HEIGHT_OFFSET + CAM_DIST * (float) Math.sin(pitchRad),
            charPos.z + CAM_DIST * (float) Math.sin(camRad) * cosPitch
        );
    }

    private boolean collidesAt(BiPredicate<Float, Float> solid, float x, float z) {
        float R = PLAYER_R;
        return solid.test(x+R, z) || solid.test(x-R, z)
            || solid.test(x, z+R) || solid.test(x, z-R);
    }

    public Matrix4f getViewMatrix() {
        if (thirdPerson) {
            // Mira hacia la cabeza del personaje
            Vector3f target = new Vector3f(charPos.x, charPos.y + 1.0f, charPos.z);
            return new Matrix4f().lookAt(position, target, worldUp);
        }
        return new Matrix4f().lookAt(position, new Vector3f(position).add(front), up);
    }

    public void     toggleMode()      { thirdPerson = !thirdPerson; }
    public boolean  isThirdPerson()   { return thirdPerson; }
    public Vector3f getCharPosition() { return charPos; }
    public float    getCharYaw()      { return charYaw; }
    public Vector3f getPosition()     { return position; }
}
