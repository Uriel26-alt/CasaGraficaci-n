package com.casa3d.engine;

import org.joml.Vector3f;

/**
 * Material que puede ser:
 *  - Textura de imagen
 *  - Color sólido
 *  - Degradado vertical (colorBottom → colorTop según altura Y)
 */
public class Material {

    public Texture diffuse;
    public Vector3f color;
    public Vector3f colorTop, colorBottom;
    public boolean useTexture  = false;
    public boolean useGradient = false;
    public float   houseHeight = 2.8f;
    public float   alpha       = 1.0f;

    // Textura desde archivo
    public static Material fromTexture(String path) {
        Material m = new Material();
        m.diffuse    = new Texture(path);
        m.useTexture = true;
        return m;
    }

    // Color sólido opaco
    public static Material fromColor(float r, float g, float b) {
        return fromColor(r, g, b, 1.0f);
    }

    // Color sólido con transparencia (alpha: 0=invisible, 1=opaco)
    public static Material fromColor(float r, float g, float b, float a) {
        Material m = new Material();
        m.color      = new Vector3f(r, g, b);
        m.alpha      = a;
        m.useTexture = false;
        return m;
    }

    // Degradado vertical
    public static Material fromGradient(Vector3f bottom, Vector3f top) {
        Material m = new Material();
        m.colorBottom = new Vector3f(bottom);
        m.colorTop    = new Vector3f(top);
        m.useGradient = true;
        m.useTexture  = false;
        return m;
    }

    public void apply(Shader shader) {
        shader.setBool("useTexture",  useTexture);
        shader.setBool("useGradient", useGradient);
        shader.setFloat("houseHeight", houseHeight);
        shader.setFloat("alpha", alpha);

        if (useTexture && diffuse != null) {
            diffuse.bind(0);
            shader.setInt("diffuseTexture", 0);
        } else if (useGradient) {
            shader.setVec3("colorTop",    colorTop);
            shader.setVec3("colorBottom", colorBottom);
        } else {
            shader.setVec3("objectColor", color != null ? color : new Vector3f(1));
        }
    }

    public void cleanup() {
        if (useTexture && diffuse != null) diffuse.cleanup();
    }
}
