package com.casa3d.engine;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.lwjgl.opengl.GL20.*;
import static org.lwjgl.opengl.GL11.GL_FALSE;

public class Shader {

    private final int programId;

    public Shader(String vertPath, String fragPath) {
        int vert = compile(load(vertPath), GL_VERTEX_SHADER,   vertPath);
        int frag = compile(load(fragPath), GL_FRAGMENT_SHADER, fragPath);

        programId = glCreateProgram();
        glAttachShader(programId, vert);
        glAttachShader(programId, frag);
        glLinkProgram(programId);

        if (glGetProgrami(programId, GL_LINK_STATUS) == GL_FALSE)
            throw new RuntimeException("Link error:\n" + glGetProgramInfoLog(programId));

        glDeleteShader(vert);
        glDeleteShader(frag);
    }

    private int compile(String src, int type, String name) {
        int id = glCreateShader(type);
        glShaderSource(id, src);
        glCompileShader(id);
        if (glGetShaderi(id, GL_COMPILE_STATUS) == GL_FALSE)
            throw new RuntimeException("Compile error en " + name + ":\n" + glGetShaderInfoLog(id));
        return id;
    }

    private String load(String path) {
        try (InputStream is = Shader.class.getResourceAsStream(path)) {
            if (is == null) throw new RuntimeException("Shader no encontrado: " + path);
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("Error leyendo shader: " + path, e);
        }
    }

    public void use()    { glUseProgram(programId); }
    public void unbind() { glUseProgram(0); }
    public void cleanup(){ glDeleteProgram(programId); }

    public void setInt  (String n, int v)   { glUniform1i(loc(n), v); }
    public void setFloat(String n, float v) { glUniform1f(loc(n), v); }
    public void setBool (String n, boolean v){ glUniform1i(loc(n), v ? 1 : 0); }

    public void setVec3(String n, Vector3f v) { glUniform3f(loc(n), v.x, v.y, v.z); }
    public void setVec3(String n, float x, float y, float z) { glUniform3f(loc(n), x, y, z); }

    public void setMat4(String n, Matrix4f m) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            glUniformMatrix4fv(loc(n), false, m.get(stack.mallocFloat(16)));
        }
    }

    private int loc(String name) { return glGetUniformLocation(programId, name); }
}
