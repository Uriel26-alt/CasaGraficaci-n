package com.casa3d.engine;

import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL13.glActiveTexture;
import static org.lwjgl.opengl.GL30.glGenerateMipmap;
import static org.lwjgl.opengl.EXTTextureFilterAnisotropic.*;
import static org.lwjgl.stb.STBImage.*;

public class Texture {

    private final int id;

    /** Carga imagen desde disco (PNG, JPG, etc.) */
    public Texture(String filePath) {
        id = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, id);
        defaultParams();

        STBImage.stbi_set_flip_vertically_on_load(true);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1), h = stack.mallocInt(1), ch = stack.mallocInt(1);
            ByteBuffer data = stbi_load(filePath, w, h, ch, 4);
            if (data == null) {
                System.err.println("[Texture] No se cargó: " + filePath + " → " + stbi_failure_reason());
                fallbackMagenta();
            } else {
                glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w.get(0), h.get(0), 0, GL_RGBA, GL_UNSIGNED_BYTE, data);
                glGenerateMipmap(GL_TEXTURE_2D);
                stbi_image_free(data);
            }
        }
        glBindTexture(GL_TEXTURE_2D, 0);
    }

    /** Crea textura de color sólido (r,g,b en 0-1) */
    public Texture(float r, float g, float b) {
        id = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, id);
        defaultParams();
        ByteBuffer buf = MemoryUtil.memAlloc(4);
        buf.put((byte)(r*255)).put((byte)(g*255)).put((byte)(b*255)).put((byte)255).flip();
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, buf);
        MemoryUtil.memFree(buf);
        glBindTexture(GL_TEXTURE_2D, 0);
    }

    private void defaultParams() {
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_REPEAT);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        // Filtrado anisotrópico: elimina el borrosidad en superficies inclinadas
        if (GL.getCapabilities().GL_EXT_texture_filter_anisotropic) {
            float maxAF = glGetFloat(GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT);
            glTexParameterf(GL_TEXTURE_2D, GL_TEXTURE_MAX_ANISOTROPY_EXT, Math.min(maxAF, 16f));
        }
    }

    private void fallbackMagenta() {
        ByteBuffer buf = MemoryUtil.memAlloc(4);
        buf.put((byte)255).put((byte)0).put((byte)255).put((byte)255).flip();
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, buf);
        MemoryUtil.memFree(buf);
    }

    public void bind(int unit) {
        glActiveTexture(GL_TEXTURE0 + unit);
        glBindTexture(GL_TEXTURE_2D, id);
    }

    public int  getId()   { return id; }
    public void cleanup() { glDeleteTextures(id); }
}
