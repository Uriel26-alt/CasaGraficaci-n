package com.casa3d;

import com.casa3d.engine.Camera;
import com.casa3d.engine.Window;
import com.casa3d.scene.SceneRenderer;
import org.joml.Vector3f;

public class Application {

    private Window window;
    private Camera camera;
    private SceneRenderer renderer;

    public void run() {
        init();
        loop();
        cleanup();
    }

    private void init() {
        window   = new Window(1280, 720, "Casa 3D - Recorrido");
        // Spawn fuera de la fachada sur (Z=-26), mirando al norte (yaw=90°)
        camera   = new Camera(new Vector3f(0f, 1.7f, -26f), 90f, 0f);
        renderer = new SceneRenderer(window, camera);
        renderer.init();
    }

    private void loop() {
        while (!window.shouldClose()) {
            float dt = window.getDeltaTime();
            camera.processInput(window, dt,
                (x, z) -> renderer.isSolid(x, z),
                (x, z) -> renderer.interact(x, z));
            renderer.updateFloor(camera);
            renderer.render();
            window.update();
        }
    }

    private void cleanup() {
        renderer.cleanup();
        window.cleanup();
    }
}
