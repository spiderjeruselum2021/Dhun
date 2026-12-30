package com.sharad.dhun

/* The painted visuals: programs for the graphics chip, one for every scene or for the sky behind it. The figures in front are drawn in Painted.kt and Halls.kt. */

private const val PAINT = BASE + MUSIC + """
uniform float go;
uniform float hit;
uniform float hat;
float2 turn(float2 p, float a) { float c = cos(a); float s = sin(a); return float2(p.x * c - p.y * s, p.x * s + p.y * c); }
float vn(float2 p) { float2 i = floor(p); float2 f = p - i; f = f * f * (3.0 - 2.0 * f); return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), f.x), mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x), f.y); }
float fbm(float2 p) { float v = 0.0; float a = 0.5; for (int i = 0; i < 5; i++) { v += a * vn(p); p = float2(p.x * 1.62 + p.y * 1.18, p.y * 1.62 - p.x * 1.18) + 3.7; a *= 0.5; } return v / 0.96875; }
float fb3(float2 p) { float v = 0.0; float a = 0.5; for (int i = 0; i < 3; i++) { v += a * vn(p); p = float2(p.x * 1.62 + p.y * 1.18, p.y * 1.62 - p.x * 1.18) + 3.7; a *= 0.5; } return v / 0.875; }
float vein(float2 p) { float v = 0.0; float a = 0.5; for (int i = 0; i < 4; i++) { float n = 1.0 - abs(vn(p) * 2.0 - 1.0); v += a * n * n; p = float2(p.x * 1.62 + p.y * 1.18, p.y * 1.62 - p.x * 1.18) + 5.1; a *= 0.55; } return v / 1.0; }
float3 stars(float2 p, float many, float need) { float2 g = p * many; float2 i = floor(g); float h = hash(i + 11.0); float2 u = g - i - 0.5 - 0.7 * (float2(hash(i + 3.0), hash(i + 6.0)) - 0.5); float d = length(u); float big = fract(h * 57.0); float on = step(need, h) * (0.35 + 0.95 * level(fract(h * 13.0))); float3 ink = mix(float3(0.72, 0.84, 1.0), float3(1.0, 0.80, 0.58), step(0.72, fract(h * 91.0))); return ink * on * (exp(-d * d * (190.0 - 120.0 * big)) * 1.3 + step(0.90, big) * (0.030 / (d + 0.05) * smoothstep(0.5, 0.1, d) + 0.5 * exp(-abs(u.x) * 70.0) * exp(-abs(u.y) * 9.0) + 0.5 * exp(-abs(u.y) * 70.0) * exp(-abs(u.x) * 9.0))); }
float3 soft(float3 c) { return c * (1.0 + 0.12 * c) / (1.0 + 0.30 * c); }
"""

val GALLERY: Map<String, String> = mapOf(
    "symphony" to PAINT + """
uniform float part[5];
uniform float grow;
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float r = length(p) + 1e-4; float a = atan(p.y, p.x); float2 dir = p / r; float3 c = float3(0.0);
    if (part[0] > 0.01) {
        // The quiet beginning: a dark cloud whose edge is lit from one side
        float2 q = p * 1.15 + float2(go * 0.020, -go * 0.012); float2 warp = float2(fb3(q * 1.3 + 2.0), fb3(q * 1.3 + 9.0)); float n = fbm(q + warp * 1.25); float n2 = fbm(q + warp * 1.25 + float2(0.05, -0.04)); float body = smoothstep(0.44, 0.70, n); float edge = clamp((n - n2) * 7.0, 0.0, 1.0) * smoothstep(0.40, 0.56, n); float fine = vein(q * 3.2 + warp * 2.0);
        float3 k = mix(float3(0.006, 0.022, 0.045), float3(0.03, 0.13, 0.20), fbm(q * 0.8 + 5.0)); k = mix(k, float3(0.12, 0.40, 0.50), body * (0.35 + 0.65 * fine) * (0.7 + 0.7 * loud)); k += float3(0.45, 0.88, 0.92) * edge * (0.55 + 0.9 * level(clamp(0.5 + p.y * 0.5, 0.0, 1.0)) + 0.4 * kick); k += float3(0.35, 0.10, 0.12) * pow(fb3(q * 2.1 + 14.0), 5.0) * 0.9;
        k += (stars(p + go * 0.004, 19.0, 0.80) + stars(p + go * 0.007, 34.0, 0.86) * 0.6) * (1.0 - 0.75 * body); c += k * part[0];
    }
    if (part[1] > 0.01) {
        // It unfolds: violet and blue clouds round a golden light. The golden figure itself is drawn on top.
        float2 q = p * 1.0 + float2(-go * 0.016, go * 0.010); float2 warp = float2(fb3(q * 1.5), fb3(q * 1.5 + 7.0)); float n = fbm(q * 1.35 + warp * 1.1); float n2 = fbm(q * 1.35 + warp * 1.1 + normalize(-p + 0.001) * 0.07); float lit = clamp(0.35 + (n - n2) * 5.0, 0.0, 1.3); float puff = smoothstep(0.36, 0.68, n); float side = smoothstep(-0.5, 0.5, p.x + p.y * 0.35 + warp.x * 0.5 - 0.25);
        float3 gas = mix(float3(0.16, 0.36, 0.78), float3(0.64, 0.26, 0.68), side); float3 k = mix(float3(0.030, 0.030, 0.115), gas * (0.30 + 0.95 * lit), puff * 0.88); k += mix(float3(0.45, 0.70, 1.0), float3(1.0, 0.62, 0.95), side) * pow(clamp(n - n2 + 0.02, 0.0, 1.0) * 6.0, 1.6) * puff * (0.30 + 0.9 * level(side)); k += float3(1.0, 0.72, 0.35) * (exp(-r * 7.0) * (0.55 + 0.6 * kick) + 0.014 / (r + 0.03)); k += (stars(p, 15.0, 0.78) + stars(p + 3.0, 30.0, 0.88) * 0.6) * (1.0 - 0.6 * puff); c += k * part[1];
    }
    if (part[2] > 0.01) {
        // It gathers: streams of fire and ice wind into a ring
        float wind = 2.3 * log(r) + go * 0.55; float2 q = turn(p, wind); float z = pow(r, -0.62); float n = fbm(q * 2.5 * z + 3.0); float f = vein(q * 3.4 * z + n * 1.7); float f2 = vein(turn(p, wind * 0.92 + 1.0) * 6.8 * z + n * 2.2); float hot = smoothstep(0.42, 0.66, fbm(q * 1.4 * z + 11.0)); float3 ice = float3(0.16, 0.44, 0.92); float3 fire = float3(1.0, 0.36, 0.20);
        float3 k = mix(float3(0.012, 0.020, 0.070), mix(ice, fire, hot) * 0.55, smoothstep(0.25, 0.85, n) * 0.75); k += mix(float3(0.45, 0.82, 1.0), float3(1.0, 0.66, 0.52), hot) * (pow(f, 2.6) * 1.15 + pow(f2, 3.2) * 0.75) * (0.45 + 1.25 * level(clamp(r * 1.1, 0.0, 1.0)) + 0.35 * grow); float hole = 0.155 + 0.012 * kick; k *= smoothstep(hole * 0.92, hole * 1.12, r); k += float3(0.85, 0.94, 1.0) * (exp(-abs(r - hole) * 85.0) * 1.5 + exp(-abs(r - hole) * 14.0) * 0.55) * (0.8 + 0.7 * kick + 0.5 * grow);
        if (r < hole) { float2 v = turn(p, 5.5 * r / hole - go * 0.8); float arm = pow(0.5 + 0.5 * cos(2.0 * atan(v.y, v.x)), 3.0); k += mix(float3(0.10, 0.22, 0.60), float3(1.0, 0.72, 0.86), arm) * exp(-r / hole * 2.4) * (0.7 + bass) + stars(p * 2.0, 40.0, 0.80) * 0.7 + float3(0.02, 0.05, 0.16); }
        float2 g = float2(a / 6.2831853 * 60.0, log(r) * 14.0 + go * 2.4); float h = hash(floor(g)); k += float3(1.0, 0.55, 0.35) * step(0.955, h) * exp(-abs(fract(g.x) - 0.5) * 22.0) * smoothstep(0.0, 0.7, fract(g.y)) * (0.4 + 1.2 * hat + 0.6 * loud) * smoothstep(0.2, 0.5, r); c += k * part[2];
    }
    if (part[3] > 0.01) {
        // It breaks loose: a star bursts, with a shell of lightning running outwards
        float open = 0.30 + 0.34 * grow + 0.035 * kick; float edge = open * (1.0 + 0.34 * (fbm(dir * 2.6 + 4.0 + go * 0.05) - 0.5) + 0.16 * (vn(dir * 9.0 + go * 0.1) - 0.5)); float in1 = r / edge; float2 q = dir * 5.2 + dir * r * 2.2 - dir * go * 0.35; float fil = vein(q * 1.15 + fb3(p * 5.0) * 1.3); float fil2 = vein(dir * 11.0 + p * 3.0 - dir * go * 0.6 + 8.0); float smoke = fbm(p * 4.2 - dir * go * 0.16);
        float3 k = float3(0.010, 0.012, 0.040) + mix(float3(0.10, 0.14, 0.46), float3(0.50, 0.20, 0.42), fb3(dir * 2.0 + 6.0)) * pow(vein(dir * 7.0 + p * 1.2), 1.6) * exp(-max(in1 - 1.0, 0.0) * 1.7) * smoothstep(0.8, 1.15, in1) * 1.2; float core = smoothstep(1.06, 0.72, in1);
        k += core * mix(float3(0.42, 0.05, 0.05), float3(1.0, 0.42, 0.09), smoothstep(0.35, 0.75, smoke)) * (0.25 + 1.35 * pow(fil, 1.7)) * (0.70 + 0.9 * level(clamp(in1, 0.0, 1.0))); k += core * float3(1.0, 0.74, 0.32) * pow(fil2, 2.4) * exp(-in1 * 1.3) * 1.6; float skin = exp(-abs(in1 - 0.98) * 13.0); k += mix(float3(0.52, 0.60, 1.0), float3(1.0, 0.60, 0.74), fb3(dir * 3.0 + 1.0)) * skin * (0.18 + 1.7 * pow(vein(dir * 8.0 + p * 7.0 + go * 0.12), 3.0)) * (0.8 + 0.9 * kick); k += float3(1.0, 0.93, 0.78) * (exp(-r * r / (open * open) * 22.0) * 1.9 + 0.045 / (r + 0.03)) * (0.75 + 0.5 * bass + 0.4 * kick); k += (stars(p, 16.0, 0.76) + stars(p + 5.0, 33.0, 0.86) * 0.7) * (1.0 - core); c += k * part[3];
    }
    if (part[4] > 0.01) {
        // It settles: one far galaxy in a wide, dark sky
        float2 v = turn(p, -0.45); v.y *= 1.75; float d = length(v) + 1e-4; float2 w = turn(v, 2.6 * log(d + 0.02) - go * 0.10); float arm = pow(0.5 + 0.5 * cos(2.0 * atan(w.y, w.x)), 1.8); float n = fbm(w * 7.0 / (0.35 + d) * 0.8 + 2.0); float3 k = float3(0.008, 0.018, 0.042) + float3(0.03, 0.07, 0.13) * fbm(p * 1.8 + 3.0) * 0.8; k += mix(float3(1.0, 0.80, 0.52), float3(0.24, 0.42, 0.66), smoothstep(0.03, 0.34, d)) * arm * (0.30 + 1.0 * n) * exp(-d * 5.0) * (0.85 + 0.7 * level(clamp(d * 2.2, 0.0, 1.0))); k += float3(1.0, 0.86, 0.62) * (exp(-d * d * 420.0) * 1.0 + exp(-d * 17.0) * 0.6) * (0.85 + 0.25 * kick); k *= 1.0 - 0.45 * smoothstep(0.52, 0.72, fbm(w * 5.0 / (0.3 + d) + 21.0)) * exp(-d * 4.0); k += stars(p + 2.0, 13.0, 0.80) * 0.9 + stars(p, 27.0, 0.84) * 0.55; c += k * part[4];
    }
    return done(soft(c * 1.12), xy);
}
""",
    "golden" to PAINT + """
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float2 v = size.y > size.x ? turn(p, 0.62) : p; v = float2(v.x, v.y * (size.y > size.x ? 1.28 : 1.45)) * 0.92; float r = length(v) + 1e-4;
    // The arms open by the golden ratio with every quarter turn
    float wind = log(r) / 0.3063; float2 w = turn(v, -wind - go * 0.16); float a = atan(w.y, w.x); float arm = 0.5 + 0.5 * cos(a); float two = 0.5 + 0.5 * cos(a * 2.0 + 0.9); float n = fbm(w * 3.4 / pow(r, 0.55) + 4.0); float2 along = turn(v, -wind * 0.88 - go * 0.16); float fil = vein(along * 7.5 / pow(r, 0.60) + n * 1.4); float fil2 = vein(along * 17.0 / pow(r, 0.70) + n * 2.0);
    float ridge = pow(arm, 5.0); float body = pow(max(arm, two * 0.62), 1.5); float fadeout = exp(-r * 2.1) * 1.35; float l = level(clamp(r * 1.35, 0.0, 1.0));
    float3 gold = mix(float3(1.0, 0.72, 0.34), tone(0.5), 0.3); float3 blue = mix(float3(0.20, 0.50, 0.92), tone(0.0), 0.3); float3 c = float3(0.012, 0.012, 0.020) + float3(0.02, 0.05, 0.12) * exp(-r * 1.6) * 1.5;
    float3 gas = mix(gold, blue, smoothstep(0.10, 0.55, r + (0.5 - arm) * 0.55)); c += gas * body * fadeout * (0.10 + 1.5 * pow(fil, 1.9) + 0.9 * pow(fil2, 2.6)) * (0.65 + 1.15 * l); c += gold * ridge * fadeout * (0.35 + 1.1 * fil) * (0.7 + 1.2 * l + 0.4 * kick); c += float3(0.75, 0.92, 1.0) * pow(fil2, 5.0) * body * fadeout * 1.6 * (0.5 + l); float dust = smoothstep(0.50, 0.74, fbm(w * 5.5 / pow(r, 0.5) + 19.0)) * smoothstep(0.05, 0.22, r); c = mix(c, float3(0.10, 0.035, 0.022) * (0.4 + fil), dust * 0.55 * body);
    c += float3(1.0, 0.52, 0.30) * step(0.985, hash(floor(w * 60.0 / pow(r, 0.4)))) * body * fadeout * (0.6 + 1.5 * hat); c += float3(1.0, 0.92, 0.72) * (exp(-r * r * 380.0) * 1.5 + 0.020 / (r + 0.03) * exp(-r * 3.0)) * (0.8 + 0.5 * kick);
    c += (stars(p, 17.0, 0.80) + stars(p + 4.0, 36.0, 0.86) * 0.7) * (1.0 - 0.7 * clamp(body * fadeout, 0.0, 1.0)); return done(soft(c * 1.25), xy);
}
""",
    "bubbles" to PAINT + """
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float2 o = float2(0.02, 0.0); float2 v = p - o; float r = length(v) + 1e-4; float a = atan(v.y, v.x) + go * 0.07; float turns = a / 6.2831853 - log(r + 0.012) * 0.62; float x = abs(fract(turns) - 0.5) * 2.0; float cloudy = fbm(turn(v, log(r + 0.01) * 0.8 + go * 0.07) * 7.0 / (0.25 + r)); float fine = vein(turn(v, log(r + 0.01) * 1.2 + go * 0.07) * 14.0 / (0.25 + r) + cloudy);
    float3 blue = mix(float3(0.10, 0.27, 0.58), tone(0.0), 0.35); float3 gold = mix(float3(1.0, 0.72, 0.32), tone(1.0), 0.3); float lane = exp(-(1.0 - x) * (1.0 - x) * (38.0 / (0.5 + 1.6 * r))) ; float l = level(clamp(r * 1.25, 0.0, 1.0));
    float3 c = float3(0.004, 0.009, 0.030) + blue * 0.16 * exp(-r * 1.9) * (0.5 + cloudy); c += blue * lane * (0.30 + 1.15 * fine + 0.5 * cloudy) * exp(-r * 0.95) * (0.55 + 1.35 * l + 0.25 * kick); c += float3(0.55, 0.75, 1.0) * lane * pow(fine, 4.0) * exp(-r * 1.4) * (0.35 + 1.1 * l); c += blue * pow(fbm(v * 3.0 + 7.0), 3.0) * 0.35;
    // Grains of gold, thickest towards the middle
    float2 g = float2(a * 9.0, log(r + 0.012) * 9.0); float2 i = floor(g); float2 u = g - i - 0.5 - 0.6 * (float2(hash(i + 2.0), hash(i + 5.0)) - 0.5); float h = hash(i + 9.0); c += gold * step(0.42 + 0.35 * smoothstep(0.05, 0.6, r), h) * exp(-dot(u, u) * 34.0) * (0.25 + 1.4 * level(fract(h * 9.0))) * exp(-r * 1.6); c += gold * (exp(-r * 13.0) * 0.8 + 0.006 / (r + 0.012)) * (0.7 + 0.6 * kick); c += (stars(p, 15.0, 0.82) + stars(p + 7.0, 31.0, 0.87) * 0.6) * 0.8; return done(soft(c * 1.35), xy);
}
""",
    "stardust" to PAINT + """
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float2 q = p * 1.25 + float2(go * 0.035, -go * 0.02); float2 w1 = float2(fb3(q + go * 0.030), fb3(q + 5.2 - go * 0.026)); float2 w2 = float2(fb3(q + 3.2 * w1 + float2(1.7, 9.2) + go * 0.04), fb3(q + 3.2 * w1 + float2(8.3, 2.8) - go * 0.035)); float2 z = q + 2.3 * w2;
    // Where the flow folds over itself the dust piles up in sheets and threads
    float n1 = vn(z * 1.7); float n2 = vn(z * 3.6 + 4.0); float n3 = vn(z * 7.5 + 9.0); float f1 = 1.0 - abs(n1 * 2.0 - 1.0); float f2 = 1.0 - abs(n2 * 2.0 - 1.0); float f3 = 1.0 - abs(n3 * 2.0 - 1.0); float gate = smoothstep(0.42, 0.62, fb3(q * 1.3 + w1 * 1.5 + 20.0)); float lb = level(0.08); float lm = level(0.45); float lh = level(0.85);
    float sheet = pow(f1, 9.0) * gate; float thread = pow(f2, 16.0) * (0.25 + gate); float hair = pow(f3, 22.0) * gate; float strong = sheet * (0.55 + 1.3 * lb) + thread * (0.45 + 1.4 * lm) + hair * (0.3 + 1.6 * lh); float haze = fbm(z * 0.9 + 2.0); float density = 0.055 + 0.16 * pow(haze, 2.0) + 0.55 * strong + 0.30 * pow(f1, 3.0) * gate;
    float px = max(1.0, s / 900.0); float2 g1 = floor(xy / px / 1.5); float2 g2 = floor(xy / px / 2.6 + 0.5); float grain = step(1.0 - density * 0.85, hash(g1 + 0.37)) * (0.45 + 0.75 * hash(g1 + 5.0)) + step(1.0 - density * 0.30, hash(g2 + 3.3)) * 0.9;
    float3 cool = mix(float3(0.10, 0.72, 1.0), tone(0.0), 0.5); float3 hot = mix(float3(1.0, 0.16, 0.34), tone(1.0), 0.5); float side = clamp(0.25 + 1.5 * strong + 0.5 * (w2.x - 0.5), 0.0, 1.0); float3 ink = mix(hot, cool, side); float3 c = ink * grain * (0.50 + 0.7 * loud) + mix(cool, float3(0.85, 0.97, 1.0), clamp(strong * 0.8, 0.0, 1.0)) * strong * (0.75 + 0.5 * kick) + hot * pow(haze, 4.0) * 0.40 * (0.6 + lb) + mix(hot, cool, 0.5) * 0.35 * hit * exp(-abs(length(p) - (1.0 - hit) * 1.3) * 7.0) * (0.2 + grain); return done(soft(c * 1.2), xy);
}
""",
    "silk" to PAINT + """
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float up = size.y > size.x ? 1.0 : 0.0; float tall = size.y / s; p = turn(p, 0.10 - 0.30 * up); float3 c = float3(0.012, 0.014, 0.018) + tone(0.3) * 0.035 * fb3(p * 1.5 + 3.0); float wide = 0.13 * (1.0 + 0.5 * up);
    for (int i = 0; i < 9; i++) {
        float n = float(i); float l = level(n / 8.0); float blur = i == 0 || i == 7 ? 0.60 : (i == 3 || i == 5 ? 0.22 : 0.035); float way = i - (i / 2) * 2 == 0 ? 1.0 : -1.0; float base = (n - 4.0) / 4.0 * 0.36 * tall * (0.75 + 0.25 * up); float x = p.x * (1.0 + 0.25 * up);
        float mid1 = base + (0.10 + 0.13 * l) * sin(x * (2.2 + 0.23 * n) + n * 1.9 + go * 0.34 * way) + 0.055 * sin(x * 4.3 - n * 2.3 + go * 0.5) + 0.10 * way * x; float fold = sin(x * (1.5 + 0.17 * n) + n * 2.7 - go * 0.22 * way); float half1 = wide * (0.10 + 0.90 * abs(fold)) * (0.60 + 0.75 * l); float u = (p.y - mid1) / half1; float d = abs(u); float edge = 1.0 - smoothstep(1.0 - blur * 0.8, 1.0 + blur, d);
        float3 ink = tone(fract(n * 0.382 + 0.06) ); ink = mix(ink, tone(fract(n * 0.382 + 0.36)), smoothstep(-0.5, 0.6, p.x + 0.2 * sin(n)));
        // Fine threads run along the cloth, and grains of light sit on them
        float weave = 0.5 + 0.5 * cos(u * (24.0 + 3.0 * n)); weave = mix(weave, 0.5, clamp(blur * 2.2, 0.0, 1.0)); float2 g = float2(x * 78.0 + go * (2.0 + 0.3 * n) * way, u * 13.0); float2 id = floor(g); float h = hash(id + n * 17.0); float2 k = g - id - 0.5; float bead = step(0.80 - 0.10 * hat, h) * exp(-dot(k, k) * (10.0 / (1.0 + blur * 5.0))) * (0.3 + 1.3 * level(fract(h * 7.0)));
        float shine = 0.20 + 0.55 * pow(abs(fold), 0.7) * (0.35 + 0.65 * weave); c += ink * edge * shine * (0.34 + 0.95 * l + 0.22 * kick) * (1.0 - 0.35 * blur); c += mix(ink, float3(1.0), 0.45) * bead * edge * (0.95 - blur) * (0.5 + 0.8 * l); c += mix(ink, float3(1.0), 0.35) * exp(-abs(d - 1.0) * half1 * (210.0 - 170.0 * clamp(blur * 1.6, 0.0, 1.0))) * (0.20 + 0.6 * l) * (1.0 - blur);
        // Loose grains drift away from the edges
        float2 g2 = float2(x * 26.0 + go * way, (p.y - mid1) * 30.0 - go * 0.8); float2 i2 = floor(g2); float h2 = hash(i2 + n * 31.0); float2 k2 = g2 - i2 - 0.5 - 0.5 * (float2(hash(i2 + 1.0), hash(i2 + 2.0)) - 0.5); c += ink * step(0.93, h2) * exp(-dot(k2, k2) * (26.0 - 18.0 * clamp(blur * 1.5, 0.0, 1.0))) * smoothstep(3.2, 1.0, d) * step(0.85, d) * (0.35 + 1.2 * l);
    }
    return done(soft(c * 1.15), xy);
}
""",
    "lake" to PAINT + """
float hill(float x, float seed, float rough) { return fb3(float2(x * rough + seed, seed)) ; }
float3 heaven(float2 p, float hz, float mir) {
    float up = clamp((hz - p.y) / (hz + 1.05), 0.0, 1.0); float3 c = mix(float3(0.98, 0.60, 0.52), float3(0.42, 0.28, 0.56), smoothstep(0.0, 0.16, up)); c = mix(c, float3(0.085, 0.130, 0.34), smoothstep(0.10, 0.42, up)); c = mix(c, float3(0.018, 0.035, 0.105), smoothstep(0.38, 1.0, up)); c = mix(c, tone(0.5) * 0.45, 0.14); c *= mix(0.55, 1.0, smoothstep(0.55, -0.35, p.x)) * 0.35 + 0.65;
    // Thin clouds over the last light
    float cl = fbm(float2(p.x * 1.6 + go * 0.010, p.y * 7.0 + 2.0)); c = mix(c, float3(0.30, 0.22, 0.42), smoothstep(0.52, 0.70, cl) * smoothstep(0.24, 0.04, up) * 0.75);
    // The Milky Way leans across the sky
    float2 v = turn(p - float2(0.06, hz - 0.62), 0.86 + 0.02 * sin(go * 0.02)); float2 w = v * 2.6 + go * 0.004; float wob = 0.10 * (fb3(v * 2.2 + 3.0) - 0.5); float band = exp(-pow(abs(v.y + wob) / 0.20, 2.0)); float cloud = fbm(w * 1.5 + 4.0); float dust = smoothstep(0.46, 0.66, fbm(w * 1.9 + 17.0)) * exp(-pow(abs(v.y + wob + 0.02) / 0.10, 2.0)); float l = level(clamp(0.5 + v.x * 0.55, 0.0, 1.0));
    c += (mix(float3(0.34, 0.32, 0.86), float3(0.86, 0.50, 0.92), smoothstep(0.4, 0.75, cloud)) * pow(cloud, 1.7) * band * (0.75 + 1.5 * l) + float3(0.95, 0.72, 0.95) * pow(cloud, 5.0) * band * (1.0 + 2.2 * l)) * smoothstep(0.02, 0.22, up); c *= 1.0 - 0.62 * dust;
    c += (stars(p, 21.0, 0.74) + stars(p + 3.0, 42.0, 0.66 - 0.25 * band) * 0.75 + stars(p + 8.0, 78.0, 0.62 - 0.3 * band) * 0.45) * smoothstep(0.03, 0.30, up); return c;
}
half4 main(float2 xy) {
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float hz = 0.215 * tall; float water = step(hz, p.y); float deep = p.y - hz; float2 q = p; if (water > 0.5) { float rip = (vn(float2(p.x * 9.0, deep * 90.0 / (0.25 + deep * 3.0) + go * 0.9)) - 0.5); q = float2(p.x + rip * 0.020 * (0.3 + deep * 3.0) * (0.6 + 1.2 * bass), hz - deep * 0.92 - rip * 0.020 * (0.4 + deep * 3.0)); }
    float3 c = heaven(q, hz, water); float y = hz - q.y; float x = q.x;
    // Three ranges, the peak in the middle, and mist between them
    float peak = 0.150 * exp(-abs(x - 0.03) * 5.5); float h1 = 0.045 + peak + 0.050 * hill(x, 3.0, 3.0) + 0.012 * hill(x, 8.0, 17.0); float h2 = 0.030 + 0.13 * smoothstep(0.10, 0.62, abs(x - 0.02)) * (0.6 + 0.7 * hill(x, 12.0, 2.6)) + 0.010 * hill(x, 5.0, 21.0); float h3 = 0.012 + 0.055 * smoothstep(0.18, 0.60, abs(x + 0.02)) + 0.020 * hill(x, 20.0, 9.0) + 0.022 * abs(fract(x * 34.0 + 3.0 * hill(x, 2.0, 6.0)) - 0.5) * step(0.0, 1.0);
    float snow = smoothstep(0.50, 0.68, fbm(float2(x * 13.0, y * 20.0))) * smoothstep(0.08, 0.17, y); c = mix(c, mix(float3(0.11, 0.23, 0.42), float3(0.45, 0.58, 0.80), snow * 0.8) + float3(0.25, 0.14, 0.16) * smoothstep(0.10, 0.0, y), smoothstep(0.002, -0.002, y - h1)); c = mix(c, float3(0.055, 0.115, 0.23) + float3(0.06, 0.06, 0.10) * smoothstep(0.06, 0.0, y), smoothstep(0.002, -0.002, y - h2)); c = mix(c, float3(0.012, 0.026, 0.055), smoothstep(0.002, -0.001, y - h3));
    float2 lg = float2(x * 46.0, y * 60.0); float2 li = floor(lg); float lamp = step(0.90, hash(li + 41.0)) * step(y, h3 * 0.8) * step(0.002, y); float2 lu = lg - li - 0.5; c += float3(1.0, 0.62, 0.22) * lamp * exp(-dot(lu, lu) * 16.0) * (0.6 + 1.8 * level(fract(hash(li + 7.0) * 5.0)));
    c += mix(float3(0.45, 0.80, 1.0), tone(0.5), 0.25) * (exp(-abs(deep) * 190.0) * (0.55 + 0.9 * kick) + exp(-abs(deep) * 26.0) * (0.10 + 0.35 * bass)) * (0.6 + 0.4 * vn(float2(p.x * 6.0 + go * 0.2, 1.0)));
    if (water > 0.5) { c *= float3(0.72, 0.76, 0.90) * (1.0 - 0.28 * smoothstep(0.0, 0.7 * tall, deep)); float2 g = float2(p.x * 40.0, deep * 120.0 / (0.4 + deep * 2.0)); float2 i = floor(g); float2 u = g - i - 0.5; float h = hash(i + floor(go * 1.2)); c += float3(0.85, 0.88, 1.0) * step(0.985, h) * exp(-dot(u, u) * 12.0) * (0.4 + 1.6 * hat + loud); }
    return done(soft(c * 1.12), xy);
}
""",
    "skyline" to PAINT + """
float3 town(float2 p, float base) {
    float up = base - p.y; float3 c = mix(float3(0.050, 0.040, 0.075), float3(0.010, 0.012, 0.030), smoothstep(0.0, 0.9, up)); c += mix(float3(0.24, 0.12, 0.17), tone(0.5) * 0.35, 0.3) * exp(-up * 3.4) * (0.5 + 0.8 * fbm(p * 1.8 + go * 0.02)) * (0.7 + 0.8 * bass);
    for (int k = 0; k < 4; k++) {
        float n = float(k); float many = 4.2 + 2.7 * (3.0 - n); float shift = p.x * many + n * 13.7 + go * 0.010 * (n + 1.0); float id = floor(shift); float f = fract(shift); float h0 = hash(float2(id, n + 1.0)); float h1 = hash(float2(id, n + 5.0)); float gap = 0.03 + 0.10 * h1; float l = level(fract(h0 * 3.7 + n * 0.21));
        float high = (0.30 + 0.62 * h0 * h0 + 0.12 * h1) * (1.06 - 0.20 * n) * (0.80 + 0.20 * smoothstep(0.9, 0.0, abs(p.x))); float crown = high + 0.07 * step(0.35, f) * step(f, 0.62) * step(0.5, h1); float in1 = step(gap, f) * step(f, 1.0 - gap) * step(up, crown) * step(0.0, up); if (in1 > 0.5) {
            float3 wall = mix(float3(0.012, 0.018, 0.034), float3(0.030, 0.050, 0.085), 0.25 * (3.0 - n)) * (0.7 + 0.6 * smoothstep(gap, 1.0 - gap, f)); float rows = 74.0 + 30.0 * h1; float cols = floor(4.0 + 8.0 * h0); float2 g = float2((f - gap) / (1.0 - 2.0 * gap) * cols, up * rows); float2 i = floor(g); float2 u = fract(g); float hh = hash(i + id * 7.3 + n * 31.0); float pane = smoothstep(0.08, 0.20, u.x) * smoothstep(0.92, 0.80, u.x) * smoothstep(0.16, 0.30, u.y) * smoothstep(0.92, 0.76, u.y);
            // Each tower is a meter: its floors light up as high as its part of the music reaches
            float reach = smoothstep(0.10, -0.02, up / high - (0.18 + 1.05 * l)); float lit = step(0.80 - 0.42 * reach, hh) * (0.22 + 0.95 * reach); float3 glass = mix(mix(float3(0.42, 0.78, 0.98), float3(1.0, 0.78, 0.50), step(0.62, fract(hh * 17.0))), tone(fract(h0 * 5.0)), 0.40); wall += glass * pane * lit * (0.55 + 0.45 * fract(hh * 5.0));
            // Tubes of light up the corners, bands round the crown, and moving screens
            float kind = fract(h1 * 9.0); float3 ink = tone(fract(h0 * 11.0)); float tube = exp(-abs(f - gap - 0.02) * 90.0) + exp(-abs(f - 1.0 + gap + 0.02) * 90.0); if (kind < 0.42) wall += ink * tube * (0.35 + 1.5 * l) * smoothstep(0.0, 0.1, up) ; if (kind > 0.35 && kind < 0.75) wall += ink * step(high * 0.80, up) * (0.5 + 0.5 * cos(up * 420.0)) * (0.30 + 1.1 * l);
            if (kind > 0.70 && k > 0) { float2 q = float2((f - 0.24) / 0.52, (up / high - 0.40) / 0.36); if (q.x > 0.0 && q.x < 1.0 && q.y > 0.0 && q.y < 1.0) { float2 z = (q - 0.5) * float2(1.0, 2.0); float ring = 0.5 + 0.5 * cos(length(z) * 26.0 - go * 3.0 - h0 * 9.0); float wave = 0.5 + 0.5 * sin(q.y * 38.0 + 5.0 * sin(q.x * 6.0 + go) + go * 2.0); float pic = mix(ring, wave, step(0.5, fract(h0 * 23.0))); wall = mix(tone(fract(h0 * 7.0 + 0.4)), tone(fract(h0 * 7.0 + 0.9)), pic) * (0.35 + 1.1 * l) * (0.82 + 0.18 * cos(xyfine(q.y))); } }
            c = mix(wall, c, 0.10 * (3.0 - n)); } }
    return c;
}
half4 main(float2 xy) {
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float shore = 0.27 * tall; float2 q = p; float deep = p.y - shore; float dim = 1.0; if (deep > 0.0) { float rip = vn(float2(p.x * 7.0, deep * 70.0 + go * 1.1)) - 0.5; float rip2 = vn(float2(p.x * 26.0, deep * 170.0 - go * 1.6)) - 0.5; q = float2(p.x + (rip * 0.045 + rip2 * 0.016) * (0.3 + 2.0 * deep) , shore - deep * 1.25 - rip * 0.05); dim = 0.62 * exp(-deep * 1.6); } float zoom = 1.0 / (0.70 + 0.30 * tall); float3 c = town(float2(q.x, (q.y - shore) * zoom), 0.0) * dim; if (deep > 0.0) c += float3(0.010, 0.016, 0.030) + tone(0.4) * 0.05 * bass * exp(-deep * 5.0);
    c += float3(0.9, 0.75, 0.55) * exp(-abs(deep) * 260.0) * (0.35 + 0.5 * vn(float2(p.x * 90.0, 3.0))) + tone(0.5) * exp(-abs(deep) * 22.0) * (0.05 + 0.22 * kick);
    // Searchlights and a little haze
    float2 o = float2(-0.18, shore); float2 v = p - o; float a = atan(v.x, -v.y); float beam = exp(-pow(abs(a - 0.55 * sin(go * 0.11)) * 26.0, 2.0)) + exp(-pow(abs(a + 0.40 * sin(go * 0.09 + 2.0) - 0.2) * 26.0, 2.0)); c += tone(0.2) * beam * step(p.y, shore) * exp(-length(v) * 1.3) * (0.08 + 0.35 * level(0.6)); return done(soft(c * 1.45), xy);
}
""".replace("cos(xyfine(q.y))", "cos(q.y * 260.0)"),
    "street" to PAINT + """
uniform float drive;
float3 walls(float2 v, float dark) {
    // v is measured from the point where the street disappears. Up is negative.
    float side = v.x < 0.0 ? 0.0 : 1.0; float ax = abs(v.x) + 1e-3; float up = -v.y; float3 fog = mix(float3(0.36, 0.36, 0.82), float3(0.92, 0.36, 0.78), smoothstep(0.42, 0.0, length(v * float2(1.0, 0.7)))); float3 sky = mix(float3(0.22, 0.24, 0.56), float3(0.055, 0.060, 0.18), smoothstep(0.0, 0.95, up)); sky += fog * (0.55 * exp(-length(v) * 4.2) + 0.10); float3 c = sky;
    // Far towers in the mist
    float fx = v.x * 13.0; float fi = floor(fx); float fh = 0.10 + 0.36 * hash(float2(fi, 3.0)) * exp(-ax * 1.1); if (up < fh && up > 0.0) { float2 g = float2(fract(fx) * 7.0, up * 80.0); float hh = hash(floor(g) + fi * 3.0); c = mix(float3(0.10, 0.11, 0.30), fog * 0.6, 0.42) + mix(float3(0.7, 0.8, 1.0), tone(0.9), step(0.7, fract(hh * 7.0))) * step(0.80, hh) * 0.55 * (0.4 + level(fract(hh * 3.0))); }
    // The houses on both sides, seen along the street
    for (int k = 1; k >= 0; k--) { float n = float(k); float lane = 0.19 + 0.115 * n; float z = lane / ax; float block = floor(z * (0.85 + 0.2 * n) + side * 37.0 + n * 9.0); float bh = 0.55 + 1.9 * hash(float2(block, 4.0 + n)) + 0.8 * n; float y = up * z / lane * 0.30; float near1 = lane + 0.02; if (z < 7.5 && y < bh && up > -0.5 * ax && z > 0.05) {
            float fogged = clamp(z / 7.0, 0.0, 1.0); float f = fract(z * (0.85 + 0.2 * n) + side * 37.0 + n * 9.0); float2 g = float2(z * 9.0, y * 11.0); float2 i = floor(g); float2 u = fract(g); float hh = hash(i + block * 5.0 + side * 11.0); float pane = step(0.18, u.x) * step(u.x, 0.82) * step(0.22, u.y) * step(u.y, 0.80); float3 w = float3(0.020, 0.018, 0.050) + float3(0.055, 0.030, 0.085) * hash(float2(block, 2.0)); w *= 0.6 + 0.6 * vn(float2(z * 30.0, y * 22.0)); w += mix(float3(0.45, 0.55, 1.0), float3(1.0, 0.45, 0.40), step(0.6, fract(hh * 9.0))) * pane * step(0.86 - 0.22 * level(fract(hh * 5.0)), hh) * 0.55; w += tone(0.85) * 0.18 * exp(-abs(y - 0.18) * 5.0) * (0.6 + bass);
            // Upright signs with letters that belong to no language
            float sid = floor(z * 3.2 + side * 5.0); float sf = fract(z * 3.2 + side * 5.0); float sh = hash(float2(sid, 8.0 + side + n * 3.0)); float y0 = 0.35 + 0.75 * fract(sh * 5.0); float long = 0.45 + 0.65 * fract(sh * 11.0); float sy = (y - y0) / long; if (sh > 0.36 && sf > 0.30 && sf < 0.68 && sy > 0.0 && sy < 1.0) { float l = level(fract(sh * 7.0)); float3 ink = mix(tone(fract(sh * 3.0)), float3(1.0, 0.16, 0.36), 0.35); float2 cell = float2((sf - 0.30) / 0.38, sy * long * 9.0); float2 gl = float2(cell.x * 5.0, fract(cell.y) * 5.6); float2 gi = floor(gl); float gh = hash(gi + floor(cell.y) * 9.0 + sid * 3.0); float on = step(0.46, gh) * step(0.5, gi.x) * step(gi.x, 3.5) * step(0.5, gi.y) * step(gi.y, 4.5); float frame = step(cell.x, 0.09) + step(0.91, cell.x); w = ink * (0.10 + 0.25 * l) + mix(ink, float3(1.0), 0.40) * (on + 0.6 * frame) * (0.35 + 1.35 * l + 0.3 * kick) * (0.88 + 0.12 * step(0.1, fract(sin(floor(go * 9.0) + sid) * 91.0))); }
            float shop = step(y, 0.16) * step(0.02, y); w += mix(tone(fract(hash(float2(block, 6.0)) * 3.0)), float3(1.0, 0.75, 0.75), 0.4) * shop * step(0.25, hash(float2(floor(z * 5.0), 7.0 + side))) * (0.30 + 0.7 * level(0.35)); c = mix(w, fog * (0.55 + 0.3 * loud), fogged * fogged * 0.92 + 0.05); } }
    return c * dark;
}
half4 main(float2 xy) {
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float2 v = (p - float2(-0.02 + 0.02 * sin(go * 0.07), 0.10 * tall)) * (0.60 / (0.45 + 0.15 * tall)); float road = v.y; float3 c;
    if (road < 0.0) c = walls(v, 1.0); else {
        // Wet asphalt: the street upside down, broken up by the water on it
        float z = 1.0 / (road + 0.02); float2 g = float2(v.x * z, z + drive * 1.5); float bump = vn(g * float2(5.0, 1.7)) - 0.5; float fine = vn(g * float2(26.0, 6.0)) - 0.5; float pool = smoothstep(0.42, 0.62, fb3(g * float2(1.1, 0.40) + 4.0)); float2 q = float2(v.x + (bump * 0.10 + fine * 0.030) * (0.35 + road) * (1.4 - pool), -road * 0.92 - (bump * 0.20 + fine * 0.10) * road * (1.5 - pool)); float3 mir = walls(q, 1.0); float3 smear = walls(float2(q.x, q.y * 1.6 - 0.03), 1.0); c = float3(0.016, 0.014, 0.036) * (0.7 + 0.8 * vn(g * 30.0)) + (mir * 0.55 + smear * 0.45) * mix(0.42, 0.95, pool) * (0.80 + 0.4 * bass); c += float3(1.0, 0.45, 0.75) * exp(-abs(v.x) * 9.0) * exp(-road * 3.5) * 0.35 * (0.6 + 0.8 * kick);
        float lane = step(abs(abs(g.x) - 0.24), 0.010) * step(0.5, fract(g.y * 0.5)); c += float3(0.6, 0.6, 0.75) * lane * 0.22 * exp(-z * 0.05); }
    // Rain, in three depths
    for (int i = 0; i < 3; i++) { float n = float(i); float many = 26.0 + 22.0 * n; float2 g = float2(p.x * many + p.y * 2.2, p.y * (2.6 + n) - go * (5.5 + n * 1.5)); float id = floor(g.x); float h = hash(float2(id, floor(g.y + hash(float2(id, n)) * 9.0) + n * 7.0)); float f = fract(g.y + hash(float2(id, n)) * 9.0); c += float3(0.62, 0.66, 1.0) * step(0.62 - 0.2 * loud, h) * exp(-abs(fract(g.x) - 0.5) * 16.0) * smoothstep(0.0, 0.75, f) * step(f, 0.8) * (0.20 - 0.045 * n) * (0.7 + 0.8 * level(0.9)); }
    return done(soft(c * 1.35), xy);
}
""",
    "cathedral" to PAINT + """
half4 main(float2 xy) {
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float hz = 0.02 * tall; float y = p.y - hz; float3 c = float3(0.0);
    // Above: arms of coloured gas that lean towards the towers. Below: a whirlpool of stars seen from its edge.
    float2 q; float depth; if (y < 0.0) { q = float2(p.x, y * 0.85); depth = 1.0; } else { q = float2(p.x, y * 2.6); depth = 0.9; } float r = length(q) + 0.03; float2 w = turn(q, 1.35 * log(r) - go * 0.12 * (y < 0.0 ? 0.35 : 1.0)); float n = fbm(w * 2.6 / pow(r, 0.5) + 2.0); float f = vein(w * 4.6 / pow(r, 0.55) + n * 1.4); float f2 = vein(w * 11.0 / pow(r, 0.6) + n * 1.8 + 7.0); float hue1 = fb3(w * 1.6 / pow(r, 0.4) + 12.0); float side = smoothstep(-0.55, 0.55, p.x + (hue1 - 0.5) * 1.3);
    float3 teal = float3(0.10, 0.62, 0.70); float3 rose = float3(0.80, 0.26, 0.62); float3 gold = float3(1.0, 0.60, 0.22); float3 ink = mix(mix(teal, rose, smoothstep(0.30, 0.55, hue1 + 0.25 * side)), gold, smoothstep(0.50, 0.75, hue1 * 0.6 + side * 0.45)); ink = mix(ink, tone(hue1), 0.22); float l = level(clamp(abs(atan(q.x, -q.y)) / 3.1416, 0.0, 1.0)); c = mix(float3(0.020, 0.020, 0.050), ink * 0.42, smoothstep(0.30, 0.75, n)); c += ink * pow(f, 2.2) * (0.35 + 1.4 * l) + mix(ink, float3(1.0), 0.5) * pow(f2, 4.0) * (0.30 + 1.0 * l); c *= 0.50 + 0.70 * exp(-r * 0.9);
    c += mix(rose, gold, smoothstep(-0.3, 0.3, p.x)) * exp(-length(float2(p.x, y * 0.7 + 0.18)) * 3.2) * (0.55 + 0.45 * kick); c += (stars(p, 14.0, 0.70) * 1.2 + stars(p + 4.0, 30.0, 0.78) * 0.8);
    // Small galaxies like lamps
    float2 g = q * 3.6 + 0.5; float2 i = floor(g); float h = hash(i + 3.0); float2 u = g - i - 0.5 - 0.5 * (float2(hash(i + 1.0), hash(i + 2.0)) - 0.5); u = turn(u, h * 6.0); u.y *= 2.0; float d = length(u); float a2 = atan(u.y, u.x) + 6.0 * d - go * 0.3; c += step(0.62, h) * mix(tone(fract(h * 9.0)), float3(1.0), 0.35) * (exp(-d * 11.0) * (0.6 + 0.4 * cos(a2 * 2.0)) + 0.6 * exp(-d * d * 260.0)) * (0.30 + 1.3 * level(fract(h * 5.0)));
    c += teal * smoothstep(0.05, 0.9, y) * 0.10; return done(soft(c * 1.25), xy);
}
""",
    "blossom" to PAINT + """
half4 main(float2 xy) {
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float2 q = p * 1.5 + float2(go * 0.006, 0.0); float2 warp = float2(fb3(q * 1.4 + 1.0), fb3(q * 1.4 + 8.0)) - 0.5; float n = fbm(q * 1.2 + warp * 1.6); float n2 = fbm(q * 2.6 + warp * 2.6 + 11.0);
    // Wet washes of blue, rose and lilac that run into each other, with darker rims where the paint dried
    float3 c = mix(float3(0.56, 0.72, 0.90), float3(0.88, 0.89, 0.95), smoothstep(0.35, 0.65, n)); c = mix(c, float3(0.86, 0.80, 0.90), smoothstep(0.50, 0.72, n2) * 0.75); float rose = smoothstep(0.52, 0.70, fbm(q * 1.1 + 21.0 + warp)); c = mix(c, float3(0.93, 0.70, 0.79), rose * 0.55); float lilac = smoothstep(0.46, 0.66, fbm(q * 1.6 + 33.0 + warp) + 0.30 * smoothstep(0.35, 0.62, y)); c = mix(c, float3(0.58, 0.47, 0.72), lilac * 0.62 * smoothstep(0.22, 0.60, y)); c = mix(c, tone(n) , 0.12);
    // Far woods, soft with mist
    float wood = 0.46 - 0.10 * smoothstep(-0.1, -0.55, p.x) - 0.07 * smoothstep(0.2, 0.6, p.x) - 0.05 * fbm(float2(p.x * 7.0, 3.0)); float in1 = smoothstep(wood, wood + 0.10, y + 0.05 * (n2 - 0.5)); c = mix(c, mix(float3(0.42, 0.54, 0.74), float3(0.50, 0.42, 0.66), n), in1 * 0.60 * (0.6 + 0.4 * vn(p * 60.0))); float low = smoothstep(0.52, 0.76, y + 0.05 * (n2 - 0.5)); c = mix(c, mix(float3(0.24, 0.33, 0.42), float3(0.46, 0.38, 0.56), n2), low * 0.62);
    float dab = vn(p * 95.0) * 0.5 + vn(p * 42.0 + 7.0) * 0.5; float leaf = smoothstep(0.62, 0.70, dab + 0.22 * (fbm(p * 5.0 + 40.0) - 0.5)); c = mix(c, mix(float3(0.80, 0.45, 0.66), float3(0.42, 0.30, 0.62), step(0.5, vn(p * 11.0))), leaf * 0.55 * smoothstep(0.50, 0.70, y) * (0.6 + 0.8 * level(clamp(0.5 + p.x * 0.6, 0.0, 1.0))));
    float water = smoothstep(0.80, 0.86, y); c = mix(c, mix(float3(0.50, 0.62, 0.82), float3(0.80, 0.84, 0.94), smoothstep(0.40, 0.66, fbm(float2(p.x * 3.0, p.y * 26.0 + go * 0.12)))), water * 0.72); c = mix(c, float3(0.97, 0.95, 0.97), exp(-length(p - float2(-0.05, -0.12 * tall)) * 3.6) * (0.45 + 0.35 * loud));
    // The grain of the paper, and paint that settled in it
    float fibre = vn(xy / s * float2(360.0, 420.0)) * 0.6 + vn(xy / s * float2(900.0, 700.0)) * 0.4; float wave = vn(xy / s * float2(60.0, 240.0)); c *= 0.90 + 0.17 * fibre; c *= 0.965 + 0.07 * wave; c -= 0.07 * exp(-abs(n - 0.5) * 60.0); return done(c, xy);
}
""",
    "petals" to PAINT + """
half4 main(float2 xy) {
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float3 c = mix(float3(1.0, 0.93, 0.92), float3(0.96, 0.74, 0.82), smoothstep(0.0, 0.75, length(p * float2(0.9, 0.75)))); float low = smoothstep(0.62, 0.95, y); c = mix(c, float3(0.74, 0.72, 0.80), low * 0.45); c = mix(c, float3(0.56, 0.62, 0.52), smoothstep(0.80, 1.0, y) * 0.55);
    // Trees out of focus, row behind row
    for (int k = 0; k < 3; k++) { float n = float(k); float many = 2.6 - 0.65 * n; float x = p.x * many + n * 0.41 + go * 0.008 * (n + 1.0); float id = floor(x); float f = fract(x) - 0.5 - 0.22 * (hash(float2(id, n)) - 0.5); float bend = 0.10 * sin(p.y * 5.0 + id * 2.0 + n); float wide = (0.050 + 0.035 * n) * (1.0 + 1.6 * smoothstep(0.62, 0.95, y)); float trunk = smoothstep(wide * 1.5, wide * 0.6, abs(f + bend)) * smoothstep(0.30 - 0.04 * n, 0.52, y) * smoothstep(1.02 - 0.03 * n, 0.90, y); float limb = smoothstep(0.045, 0.010, abs(abs(f + bend) - (0.62 - y) * 0.85 - 0.02)) * smoothstep(0.24, 0.40, y) * smoothstep(0.62, 0.55, y); float3 bark = mix(float3(0.66, 0.52, 0.60), float3(0.34, 0.24, 0.30), n * 0.42); c = mix(c, bark, max(trunk, limb * 0.8) * (0.45 + 0.20 * n));
        float2 q = p * (3.0 - 0.5 * n) + n * 7.0 + go * 0.010; float puff = fbm(q); float puff2 = fbm(q + float2(-0.09, -0.12)); float crown = smoothstep(0.40, 0.58, puff + 0.42 * (0.42 + 0.04 * n - y)); float lit = clamp(0.55 + (puff - puff2) * 4.0, 0.0, 1.2); float3 bloom = mix(float3(0.86, 0.50, 0.65), float3(1.0, 0.86, 0.90), lit); bloom = mix(bloom, tone(lit), 0.15); c = mix(c, bloom, crown * (0.62 + 0.10 * n)); }
    // Light through the leaves
    for (int k = 0; k < 3; k++) { float n = float(k); float2 g = p * (5.0 + 3.0 * n) + float2(n * 3.0, go * (0.10 + 0.05 * n)); float2 i = floor(g); float2 u = g - i - 0.5 - 0.5 * (float2(hash(i + 1.0), hash(i + 2.0)) - 0.5); float h = hash(i + n * 9.0); float d = length(u); c += float3(1.0, 0.93, 0.95) * step(0.66, h) * smoothstep(0.30, 0.24, d) * (0.65 + 0.7 * smoothstep(0.18, 0.28, d)) * (0.05 + 0.30 * level(fract(h * 7.0))); }
    c += float3(1.0, 0.96, 0.90) * exp(-length(p - float2(0.0, -0.10)) * 3.4) * (0.24 + 0.30 * kick + 0.15 * loud); return done(min(c, float3(1.0)), xy);
}
""",
    "apsaras" to PAINT + """
half4 main(float2 xy) {
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float2 o = float2(0.0, -0.10); float2 v = p - o; float r = length(v); float2 dir = v / max(r, 1e-4); float a = atan(v.x, -v.y); float3 gold = mix(float3(1.0, 0.76, 0.34), tone(0.5), 0.2);
    float3 c = mix(float3(0.030, 0.060, 0.190), float3(0.20, 0.22, 0.36), smoothstep(0.0, 0.55, y)); c = mix(c, float3(0.72, 0.55, 0.42), smoothstep(0.35, 0.75, y) * 0.65); c += stars(p, 22.0, 0.78) * smoothstep(0.55, 0.15, y) + stars(p + 4.0, 44.0, 0.82) * 0.6 * smoothstep(0.5, 0.1, y);
    // Clouds that glow where they face the light
    for (int k = 0; k < 3; k++) { float n = float(k); float2 q = float2(p.x * (1.7 - 0.25 * n) + n * 5.0 + go * (0.012 + 0.008 * n), p.y * (2.1 - 0.2 * n) + n * 3.0); float puff = fbm(q + 0.5 * fb3(q * 1.6)); float puff2 = fbm(q + 0.5 * fb3(q * 1.6) - dir * 0.10); float in1 = smoothstep(0.44, 0.64, puff + 0.36 * (abs(p.x) - 0.32) + 0.26 * smoothstep(0.35, 0.75, y) - 0.12 * n * (1.0 - y)); float lit = clamp(0.45 + (puff2 - puff) * -4.0 + 0.45 * exp(-r * 2.2), 0.0, 1.2); c = mix(c, mix(float3(0.30, 0.29, 0.42), float3(1.0, 0.86, 0.62), lit), in1 * 0.80); }
    // The halo: rays for every part of the music, a wheel of petals and a lace of gold
    float l = level(abs(a) / 3.1416); float ray = pow(vn(dir * 9.0 + go * 0.05 + 20.0), 2.0) + 0.7 * pow(vn(dir * 22.0 - go * 0.04 + 5.0), 3.0); c += gold * (exp(-r * 3.6) * (0.95 + 0.45 * kick) + ray * exp(-r * 1.9) * (0.10 + 1.0 * l)); float R = 0.285; float wheel = exp(-abs(r - R) * 260.0) + 0.6 * exp(-abs(r - R * 1.07) * 330.0) + 0.5 * exp(-abs(r - R * 0.80) * 330.0); float pet = abs(sin(a * 12.0)); wheel += 0.8 * exp(-abs(r - R * (0.80 + 0.20 * pet)) * 200.0) + 0.5 * exp(-abs(r - R * (1.07 + 0.13 * abs(sin(a * 18.0 + 0.6)) * (0.5 + l))) * 220.0); c += float3(1.0, 0.86, 0.52) * wheel * (0.40 + 0.7 * l); float2 g = float2(a * 26.0, r * 60.0 - go * 1.2); float2 i = floor(g); float2 u = g - i - 0.5; float h = hash(i); c += gold * step(0.86, h) * exp(-dot(u, u) * 14.0) * smoothstep(R, R * 1.1, r) * exp(-(r - R) * 6.0) * (0.4 + 1.6 * l + hat);
    // Water in front, with the light laid out on it
    float shore = 0.27 * tall; float deep = p.y - shore; if (deep > 0.0) { float wave = vn(float2(p.x * 9.0 / (0.4 + deep * 2.0), deep * 60.0 / (0.3 + deep * 2.0) + go * 0.8)); float3 w = mix(float3(0.10, 0.13, 0.26), float3(0.36, 0.31, 0.36), wave); w += gold * exp(-abs(p.x + (wave - 0.5) * 0.16) * (9.0 - 5.0 * deep)) * (0.30 + 0.9 * smoothstep(0.45, 0.8, wave)) * (0.6 + 0.7 * bass) * exp(-deep * 1.8); w += float3(1.0, 0.9, 0.7) * step(0.80, wave) * 0.12; c = mix(c, w, smoothstep(0.0, 0.05, deep)); } float mist = fbm(float2(p.x * 2.6 + go * 0.03, p.y * 6.0)); c = mix(c, float3(0.94, 0.80, 0.62), exp(-abs(deep) * 11.0) * mist * 0.85); return done(soft(c * 1.12), xy);
}
""",
    "moons" to PAINT + """
uniform float ground;
float3 moon(float3 c, float2 p, float2 o, float r, float3 ink, float2 sun, float glow1) { float2 v = (p - o) / r; float d = length(v); c += ink * exp(-max(d - 1.0, 0.0) * 4.0) * glow1; if (d < 1.02) { float z = sqrt(max(0.0, 1.0 - d * d)); float3 nrm = float3(v, z); float day = clamp(dot(nrm, normalize(float3(sun, 0.55))), 0.0, 1.0); float2 q = v / (1.0 + z) * 2.6 + o * 9.0; float seas = smoothstep(0.46, 0.60, fbm(q * 0.9 + 3.0)); float pits = vein(q * 2.6 + 6.0); float3 rock = ink * (0.80 - 0.30 * seas + 0.22 * (pits - 0.5) + 0.10 * (vn(q * 14.0) - 0.5)); c = mix(c, rock * (0.10 + 1.15 * pow(day, 0.7)), smoothstep(1.02, 0.985, d)); } return c; }
half4 main(float2 xy) {
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float g0 = ground; float up = clamp((g0 - p.y) / (g0 + 0.5 * tall), 0.0, 1.0); float2 sun = float2(-0.36, g0 - 0.075 * tall); float3 c = mix(float3(1.0, 0.56, 0.18), float3(0.24, 0.30, 0.42), smoothstep(0.0, 0.30, up + 0.16 * smoothstep(-0.35, 0.5, p.x))); c = mix(c, float3(0.030, 0.095, 0.22), smoothstep(0.18, 0.55, up)); c = mix(c, float3(0.010, 0.030, 0.085), smoothstep(0.50, 1.0, up)); float cloud = fbm(p * float2(1.9, 2.4) + 2.0); c += (float3(0.10, 0.32, 0.58) * pow(cloud, 3.0) * 1.5 + float3(0.7, 0.8, 1.0) * pow(vein(p * 2.4 + 9.0), 5.0) * 0.25) * smoothstep(0.25, 0.6, up) * (0.7 + 0.8 * loud); c += (stars(p, 17.0, 0.74) + stars(p + 4.0, 36.0, 0.80) * 0.7) * smoothstep(0.22, 0.45, up);
    c = moon(c, p, float2(-0.20, -0.20 * tall), 0.150, float3(0.70, 0.90, 0.96), float2(0.35, 0.15), 0.18 + 0.40 * bass + 0.15 * kick); c = moon(c, p, float2(0.16, -0.345 * tall), 0.090, float3(0.92, 0.80, 0.64), float2(-0.95, 0.55), 0.05 + 0.22 * level(0.5)); c = moon(c, p, float2(-0.405, -0.085 * tall), 0.047, float3(0.66, 0.44, 0.34), float2(0.7, 0.6), 0.04 + 0.30 * level(0.85));
    // Dark clouds that part over the sunset
    float2 q = float2(p.x * 1.5 + go * 0.010, p.y * 3.2); float n = fbm(q + 0.5 * fb3(q * 2.0)); float n2 = fbm(q + 0.5 * fb3(q * 2.0) + float2(0.05, -0.12)); float in1 = smoothstep(0.42, 0.62, n - 0.25 * smoothstep(0.1, 0.5, p.x)) * smoothstep(0.08, 0.20, up) * smoothstep(0.62, 0.36, up); c = mix(c, mix(float3(0.075, 0.095, 0.17), float3(1.0, 0.62, 0.28), clamp((n2 - n) * -5.0 + 0.12, 0.0, 1.0) * smoothstep(0.40, 0.10, up)), in1 * 0.85); c += float3(1.0, 0.72, 0.30) * (0.030 / (length(p - sun) + 0.028) + exp(-length((p - sun) * float2(0.8, 1.7)) * 4.5) * 0.45) * (0.75 + 0.35 * kick); c = mix(c, float3(1.0, 0.90, 0.62), smoothstep(0.034, 0.030, length(p - sun)));
    // Mountains, then sand with wind over it
    float h1 = 0.10 * exp(-abs(p.x + 0.46) * 13.0) + 0.115 * exp(-abs(p.x + 0.24) * 15.0) + 0.05 * exp(-abs(p.x - 0.06) * 9.0) + 0.018 * fb3(float2(p.x * 16.0, 2.0)); c = mix(c, mix(float3(0.36, 0.30, 0.36), float3(0.85, 0.52, 0.30), 0.45 * smoothstep(0.10, 0.0, g0 - p.y)), smoothstep(0.003, -0.003, g0 - p.y - h1 * (0.6 + 0.4 * tall / 2.0))); if (p.y > g0) { float d = p.y - g0; float2 v = float2(p.x / (0.10 + d) * 0.6, 1.0 / (0.06 + d)); float dune = fbm(v * float2(1.2, 0.5) + 3.0); float wave = 0.5 + 0.5 * sin(v.y * 9.0 + 6.0 * dune + v.x * 2.0); float3 sand = mix(float3(0.34, 0.20, 0.13), float3(0.98, 0.68, 0.38), clamp(dune * 1.1 - 0.05 + 0.10 * wave, 0.0, 1.0)); sand *= 0.62 + 0.55 * exp(-length((p - float2(0.0, g0 + 0.10)) * float2(1.0, 1.6)) * 1.6); c = sand; }
    float dust = fbm(float2(p.x * 2.2 - go * 0.09, p.y * 5.0)); c = mix(c, float3(1.0, 0.74, 0.46), exp(-abs(p.y - g0 - 0.01) * 13.0) * dust * (0.45 + 0.5 * level(0.25))); return done(soft(c * 1.12), xy);
}
""",
    "worldtree" to PAINT + """
uniform float ground;
half4 main(float2 xy) {
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float2 o = float2(0.05, -0.27 * tall); float2 v = p - o; float r = length(v); float2 dir = v / max(r, 1e-4); float3 light = mix(float3(0.62, 0.95, 0.98), tone(1.0), 0.45);
    float3 c = mix(float3(0.035, 0.060, 0.135), float3(0.10, 0.22, 0.34), smoothstep(0.0, 0.5, y)); c = mix(c, float3(0.42, 0.52, 0.60), smoothstep(0.30, 0.72, y) * 0.60);
    // Heavy clouds, torn open round the crown
    for (int k = 0; k < 3; k++) { float n = float(k); float2 q = float2(p.x * (1.25 + 0.3 * n) + n * 6.0 - go * (0.012 + 0.006 * n), p.y * (1.9 + 0.4 * n) + n * 2.0); q += 0.6 * (float2(fb3(q * 1.3), fb3(q * 1.3 + 5.0)) - 0.5); float a = fbm(q); float b = fbm(q - dir * 0.10); float in1 = smoothstep(0.40, 0.66, a + 0.10 * r); float lit = clamp(0.35 + (a - b) * 4.2 + 0.55 * exp(-r * 2.0), 0.0, 1.25); c = mix(c, mix(float3(0.050, 0.085, 0.130), light * 0.95, lit * 0.85), in1 * 0.72); }
    // Curtains of northern light, one for each part of the sound
    for (int k = 0; k < 3; k++) { float n = float(k); float x = p.x * 1.6 + n * 2.0; float edge = -0.36 * tall + 0.09 * n * tall + 0.09 * sin(x * 2.1 + go * 0.12 + n) + 0.05 * sin(x * 5.3 - go * 0.17); float d = p.y - edge; float fold = 0.45 + 0.55 * vn(float2(x * 15.0 + 2.0 * sin(p.y * 3.0), go * 0.25 + n * 5.0)); c += mix(tone(0.0), tone(0.55), clamp(-d * 2.4, 0.0, 1.0)) * fold * smoothstep(0.03, 0.0, d) * exp(min(d, 0.0) * 4.0) * (0.10 + 0.75 * level(0.15 + 0.35 * n)); }
    // Shafts of light fall from the crown
    float a1 = atan(v.x, v.y); float ray = pow(vn(float2(a1 * 9.0 + 3.0, go * 0.07)), 2.5) + 0.8 * pow(vn(float2(a1 * 21.0 + 9.0, go * 0.05 + 4.0)), 3.5); c += light * ray * smoothstep(0.05, 0.35, r) * exp(-r * 1.05) * step(0.0, v.y + 0.1) * (0.22 + 1.15 * level(clamp(0.5 + a1 * 0.55, 0.0, 1.0)) + 0.25 * kick); c += light * (exp(-r * 3.1) * (0.70 + 0.45 * kick) + 0.03 / (r + 0.08));
    // Mist over the valley, ridge behind ridge
    for (int k = 0; k < 5; k++) { float n = float(k); float base = ground - 0.115 * tall + 0.055 * n * tall * (0.7 + 0.2 * n); float h = 0.12 * (fbm(float2(p.x * (1.7 + 0.5 * n) + n * 9.0, n)) - 0.45) + 0.014 * vn(float2(p.x * 38.0, n * 3.0)) * (1.0 + n * 0.4); float in1 = smoothstep(0.003, -0.003, base - h - p.y); float3 rock = mix(float3(0.34, 0.46, 0.54), float3(0.020, 0.038, 0.055), 0.20 + 0.20 * n); rock *= 0.75 + 0.5 * vn(p * (30.0 + 20.0 * n)); float mist = smoothstep(0.16, 0.0, p.y - base + h) ; c = mix(c, rock, in1); c = mix(c, float3(0.50, 0.66, 0.72), in1 * (1.0 - mist) * 0.0 + in1 * smoothstep(0.02, 0.20, p.y - base + h) * fbm(float2(p.x * 3.0 + go * 0.03 * (n + 1.0), p.y * 9.0 + n)) * (0.55 - 0.09 * n)); }
    return done(soft(c * 1.10), xy);
}
""",
    "lab" to PAINT + """
uniform float ground;
half4 main(float2 xy) {
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float3 cool = tone(0.0); float3 c = float3(0.008, 0.016, 0.026); float2 o = float2(0.0, -0.02); float r = length(p - o);
    if (p.y < ground) {
        // Dark glass walls that meet in a corner, with panels and faint writing
        float side = p.x < 0.0 ? -1.0 : 1.0; float ax = abs(p.x) + 0.08; float lean = p.y / (0.55 + ax); float2 g = float2(log(ax) * 3.4, lean * 4.0 / tall * 1.6); float2 i = floor(g); float2 u = fract(g); float h = hash(i + side * 5.0); float seam = exp(-min(u.x, 1.0 - u.x) * 90.0) + exp(-min(u.y, 1.0 - u.y) * 90.0); c += float3(0.016, 0.030, 0.045) * (0.4 + 1.6 * h); float shine = smoothstep(0.35, 0.0, abs(u.x + u.y * 0.7 - 0.9)) * step(0.62, h); c += float3(0.10, 0.15, 0.20) * shine * 0.7; c += mix(float3(0.25, 0.40, 0.50), cool, 0.4) * seam * (0.10 + 0.25 * level(h)); float2 k = floor(float2(u.x * 46.0, u.y * 40.0)); float word = step(0.55, hash(k + i * 9.0)) * step(0.5, fract(u.y * 20.0)) * step(0.10, u.x) * step(u.x, 0.10 + 0.42 * hash(float2(floor(u.y * 20.0), h * 90.0))) * step(0.55, fract(h * 7.0)) * step(0.2, u.y) * step(u.y, 0.75); c += mix(float3(0.5, 0.7, 0.8), cool, 0.5) * word * (0.10 + 0.40 * level(fract(h * 3.0)));
    } else { float d = p.y - ground; float z = 1.0 / (d + 0.10); float2 g = turn(float2(p.x * z, z) , 0.785) * 0.55; float2 f = abs(fract(g) - 0.5); float line = exp(-min(f.x, f.y) * 60.0 / (0.6 + 0.12 * z)); c = float3(0.008, 0.013, 0.020) + mix(float3(0.10, 0.25, 0.32), cool, 0.5) * line * (0.12 + 0.35 * level(clamp(0.5 + p.x, 0.0, 1.0))); float2 q = float2(p.x, ground - d * 1.4 + 0.012 * (vn(float2(p.x * 20.0, d * 60.0)) - 0.5)); c += mix(tone(0.2), tone(0.8), vn(q * 4.0 + go * 0.1)) * exp(-abs(length(q - o) - 0.27) * 9.0) * exp(-d * 3.2) * (0.16 + 0.55 * loud + 0.25 * kick); }
    c += mix(tone(0.15), tone(0.85), 0.5 + 0.5 * sin(atan(p.y - o.y, p.x) + go * 0.2)) * exp(-r * 3.4) * (0.12 + 0.25 * loud + 0.18 * kick); return done(soft(c * 1.3), xy);
}
""",
)
