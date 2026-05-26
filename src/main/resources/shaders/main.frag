#version 330 core
out vec4 FragColor;

in vec3  FragPos;
in vec3  Normal;
in vec2  TexCoords;
in vec4  FragPosLightSpace;

// Uniforms de material
uniform sampler2D diffuseTexture;
uniform sampler2D shadowMap;

uniform bool  useTexture;
uniform bool  useGradient;
uniform vec3  objectColor;
uniform vec3  colorTop;
uniform vec3  colorBottom;
uniform float houseHeight;
uniform float alpha;

// Uniforms de luz
uniform vec3  lightPos;
uniform vec3  lightColor;
uniform vec3  viewPos;

// ─── Shadow PCF 3×3 ───────────────────────────────────────────────────────
float shadowCalc(vec4 fragPosLS, vec3 n, vec3 lightDir) {
    vec3 proj = fragPosLS.xyz / fragPosLS.w;
    proj = proj * 0.5 + 0.5;
    if (proj.z > 1.0) return 0.0;

    float bias   = max(0.005 * (1.0 - dot(n, lightDir)), 0.001);
    float shadow = 0.0;
    vec2  texel  = 1.0 / textureSize(shadowMap, 0);

    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            float pcfDepth = texture(shadowMap, proj.xy + vec2(x, y) * texel).r;
            shadow += (proj.z - bias > pcfDepth) ? 1.0 : 0.0;
        }
    }
    return shadow / 9.0;
}

void main() {
    // ── Color base ────────────────────────────────────────────────────────
    vec3 color;
    if (useTexture) {
        color = texture(diffuseTexture, TexCoords).rgb;
    } else if (useGradient) {
        float t = clamp(FragPos.y / max(houseHeight, 0.01), 0.0, 1.0);
        color = mix(colorBottom, colorTop, t);
    } else {
        color = objectColor;
    }

    // Normales de dos caras (gl_FrontFacing corrije el sentido)
    vec3 n = normalize(Normal);
    if (!gl_FrontFacing) n = -n;

    // ── Iluminación Phong ─────────────────────────────────────────────────
    vec3  lightDir  = normalize(lightPos - FragPos);
    vec3  viewDir   = normalize(viewPos  - FragPos);
    vec3  halfDir   = normalize(lightDir + viewDir);

    float diff   = max(dot(n, lightDir), 0.0);
    float spec   = pow(max(dot(n, halfDir), 0.0), 64.0);
    float shadow = shadowCalc(FragPosLightSpace, n, lightDir);

    vec3 ambient  = 0.30 * color;
    vec3 diffuse  = diff * lightColor * color;
    vec3 specular = 0.25 * spec * lightColor;

    vec3 result = ambient + (1.0 - shadow * 0.75) * (diffuse + specular);

    // Pequeña corrección gamma (evita paredes demasiado oscuras)
    result = pow(clamp(result, 0.0, 1.0), vec3(1.0 / 2.2));

    FragColor = vec4(result, alpha);
}
