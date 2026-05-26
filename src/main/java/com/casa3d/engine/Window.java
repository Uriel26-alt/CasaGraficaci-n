package com.casa3d.engine;

import org.lwjgl.glfw.*;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryUtil;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL13.GL_MULTISAMPLE;

public class Window {

    private long handle;
    private int width, height;

    private final boolean[] keys   = new boolean[GLFW_KEY_LAST + 1];
    private float deltaMouseX, deltaMouseY;
    private double lastMouseX, lastMouseY;
    private boolean firstMouse = true;

    private float lastTime   = 0f;
    private float deltaTime  = 0f;

    public Window(int width, int height, String title) {
        this.width  = width;
        this.height = height;
        init(title);
    }

    private void init(String title) {
        GLFWErrorCallback.createPrint(System.err).set();
        if (!glfwInit()) throw new RuntimeException("GLFW no pudo inicializar");

        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
        glfwWindowHint(GLFW_SAMPLES, 4);

        handle = glfwCreateWindow(width, height, title, MemoryUtil.NULL, MemoryUtil.NULL);
        if (handle == MemoryUtil.NULL) throw new RuntimeException("No se pudo crear la ventana");

        glfwSetKeyCallback(handle, (win, key, sc, action, mods) -> {
            if (key == GLFW_KEY_ESCAPE && action == GLFW_PRESS) glfwSetWindowShouldClose(win, true);
            if (key >= 0 && key <= GLFW_KEY_LAST) {
                if (action == GLFW_PRESS)   keys[key] = true;
                if (action == GLFW_RELEASE) keys[key] = false;
            }
        });

        glfwSetCursorPosCallback(handle, (win, xpos, ypos) -> {
            if (firstMouse) { lastMouseX = xpos; lastMouseY = ypos; firstMouse = false; }
            deltaMouseX = (float)(xpos - lastMouseX);
            deltaMouseY = (float)(lastMouseY - ypos);
            lastMouseX = xpos; lastMouseY = ypos;
        });

        glfwSetFramebufferSizeCallback(handle, (win, w, h) -> {
            this.width = w; this.height = h;
            glViewport(0, 0, w, h);
        });

        glfwSetInputMode(handle, GLFW_CURSOR, GLFW_CURSOR_DISABLED);
        glfwMakeContextCurrent(handle);
        glfwSwapInterval(1);
        glfwShowWindow(handle);

        GL.createCapabilities();
        glEnable(GL_DEPTH_TEST);
        glDisable(GL_CULL_FACE);   // paredes visibles desde ambos lados
        glEnable(GL_MULTISAMPLE);
        glClearColor(0.53f, 0.81f, 0.98f, 1f); // cielo azul
    }

    public void update() {
        deltaMouseX = 0; deltaMouseY = 0;
        float now = (float) glfwGetTime();
        deltaTime = now - lastTime;
        lastTime  = now;
        glfwSwapBuffers(handle);
        glfwPollEvents();
    }

    public boolean shouldClose()          { return glfwWindowShouldClose(handle); }
    public boolean isKeyPressed(int key)  { return keys[key]; }
    public float getDeltaTime()           { return deltaTime; }
    public float getDeltaMouseX()         { return deltaMouseX; }
    public float getDeltaMouseY()         { return deltaMouseY; }
    public int   getWidth()               { return width; }
    public int   getHeight()              { return height; }
    public long  getHandle()              { return handle; }

    public void cleanup() {
        glfwDestroyWindow(handle);
        glfwTerminate();
        glfwSetErrorCallback(null).free();
    }
}
