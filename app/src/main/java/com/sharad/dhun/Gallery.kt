package com.sharad.dhun

/* The painted visuals: programs for the graphics chip, one for every scene or for the sky behind it. The figures in front are drawn in Painted.kt and Halls.kt. */

private const val PAINT = BASE + MUSIC + """
uniform float go;
uniform float hit;
uniform float hat;
uniform float3 cam;
float2 turn(float2 p, float a) { float c = cos(a); float s = sin(a); return float2(p.x * c - p.y * s, p.x * s + p.y * c); }
float sq2(float a) { return a * a; }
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
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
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
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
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
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float2 o = float2(0.02, 0.0); float2 v = p - o; float r = length(v) + 1e-4; float a = atan(v.y, v.x) + go * 0.07; float turns = a / 6.2831853 - log(r + 0.012) * 1.02; float x = abs(fract(turns) - 0.5) * 2.0; float cloudy = fbm(turn(v, log(r + 0.01) * 0.8 + go * 0.07) * 7.0 / (0.25 + r)); float fine = vein(turn(v, log(r + 0.01) * 1.2 + go * 0.07) * 14.0 / (0.25 + r) + cloudy);
    float3 blue = mix(float3(0.10, 0.27, 0.58), tone(0.0), 0.35); float3 gold = mix(float3(1.0, 0.72, 0.32), tone(1.0), 0.3); float lane = exp(-(1.0 - x) * (1.0 - x) * (95.0 / (0.7 + 1.2 * r))) ; float l = level(clamp(r * 1.25, 0.0, 1.0));
    float3 c = float3(0.004, 0.009, 0.030) + blue * 0.16 * exp(-r * 1.9) * (0.5 + cloudy); c += blue * lane * (0.12 + 1.35 * fine + 0.5 * cloudy) * exp(-r * 0.95) * (0.55 + 1.35 * l + 0.25 * kick); c += float3(0.55, 0.75, 1.0) * lane * pow(fine, 4.0) * exp(-r * 1.4) * (0.35 + 1.1 * l); c += blue * pow(fbm(v * 3.0 + 7.0), 3.0) * 0.35;
    // Grains of gold, thickest towards the middle
    float2 g = float2(a * 9.0, log(r + 0.012) * 9.0); float2 i = floor(g); float2 u = g - i - 0.5 - 0.6 * (float2(hash(i + 2.0), hash(i + 5.0)) - 0.5); float h = hash(i + 9.0); c += gold * step(0.42 + 0.35 * smoothstep(0.05, 0.6, r), h) * exp(-dot(u, u) * 34.0) * (0.25 + 1.4 * level(fract(h * 9.0))) * exp(-r * 1.6); c += gold * (exp(-r * 13.0) * 0.8 + 0.006 / (r + 0.012)) * (0.7 + 0.6 * kick); c += (stars(p, 15.0, 0.82) + stars(p + 7.0, 31.0, 0.87) * 0.6) * 0.8; return done(soft(c * 1.35), xy);
}
""",
    "stardust" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float2 q = p * 1.25 + float2(go * 0.035, -go * 0.02); float2 w1 = float2(fb3(q + go * 0.030), fb3(q + 5.2 - go * 0.026)); float2 w2 = float2(fb3(q + 3.2 * w1 + float2(1.7, 9.2) + go * 0.04), fb3(q + 3.2 * w1 + float2(8.3, 2.8) - go * 0.035)); float2 z = q + 2.3 * w2;
    // Where the flow folds over itself the dust piles up in sheets and threads
    float n1 = vn(z * 1.7); float n2 = vn(z * 3.6 + 4.0); float n3 = vn(z * 7.5 + 9.0); float f1 = 1.0 - abs(n1 * 2.0 - 1.0); float f2 = 1.0 - abs(n2 * 2.0 - 1.0); float f3 = 1.0 - abs(n3 * 2.0 - 1.0); float gate = smoothstep(0.42, 0.62, fb3(q * 1.3 + w1 * 1.5 + 20.0)); float lb = level(0.08); float lm = level(0.45); float lh = level(0.85);
    float torn = 0.25 + 1.1 * vn(z * 5.0 + 17.0); float sheet = pow(f1, 8.0) * gate * torn; float thread = pow(f2, 18.0) * gate * torn * 1.3; float hair = pow(f3, 22.0) * gate; float strong = sheet * (0.55 + 1.3 * lb) + thread * (0.45 + 1.4 * lm) + hair * (0.3 + 1.6 * lh); float haze = fbm(z * 0.9 + 2.0); float density = 0.045 + 0.18 * pow(haze, 2.0) + 0.62 * clamp(strong, 0.0, 1.0) + 0.24 * pow(f1, 3.0) * gate;
    float px = max(1.0, s / 900.0); float2 g1 = floor(xy / px / 1.5); float2 g2 = floor(xy / px / 2.6 + 0.5); float grain = step(1.0 - density * 0.85, hash(g1 + 0.37)) * (0.45 + 0.75 * hash(g1 + 5.0)) + step(1.0 - density * 0.30, hash(g2 + 3.3)) * 0.9;
    float3 cool = mix(float3(0.10, 0.72, 1.0), tone(0.0), 0.5); float3 hot = mix(float3(1.0, 0.16, 0.34), tone(1.0), 0.5); float side = clamp(0.25 + 1.5 * strong + 0.5 * (w2.x - 0.5), 0.0, 1.0); float3 ink = mix(hot, cool, side); float3 c = ink * grain * (0.50 + 0.7 * loud) + mix(cool, float3(0.85, 0.97, 1.0), clamp(strong * 0.8, 0.0, 1.0)) * strong * (0.24 + 0.30 * kick) + hot * pow(haze, 4.0) * 0.40 * (0.6 + lb) + mix(hot, cool, 0.5) * 0.35 * hit * exp(-abs(length(p) - (1.0 - hit) * 1.3) * 7.0) * (0.2 + grain); return done(soft(c * 1.2), xy);
}
""",
    "silk" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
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
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float hz = 0.215 * tall; float water = step(hz, p.y); float deep = p.y - hz; float2 q = p; if (water > 0.5) { float rip = (vn(float2(p.x * 9.0, deep * 90.0 / (0.25 + deep * 3.0) + go * 0.9)) - 0.5); q = float2(p.x + rip * 0.020 * (0.3 + deep * 3.0) * (0.6 + 1.2 * bass), hz - deep * 0.92 - rip * 0.020 * (0.4 + deep * 3.0)); }
    float3 c = heaven(q, hz, water); float y = hz - q.y; float x = q.x;
    // Three ranges, the peak in the middle, and mist between them
    float peak = 0.150 * exp(-abs(x - 0.03) * 5.5); float h1 = 0.045 + peak + 0.050 * hill(x, 3.0, 3.0) + 0.012 * hill(x, 8.0, 17.0); float h2 = 0.030 + 0.13 * smoothstep(0.10, 0.62, abs(x - 0.02)) * (0.6 + 0.7 * hill(x, 12.0, 2.6)) + 0.010 * hill(x, 5.0, 21.0); float h3 = 0.012 + 0.055 * smoothstep(0.18, 0.60, abs(x + 0.02)) + 0.020 * hill(x, 20.0, 9.0) + 0.022 * abs(fract(x * 34.0 + 3.0 * hill(x, 2.0, 6.0)) - 0.5) * step(0.0, 1.0);
    float snow = smoothstep(0.50, 0.68, fbm(float2(x * 13.0, y * 20.0))) * smoothstep(0.08, 0.17, y); c = mix(c, mix(float3(0.11, 0.23, 0.42), float3(0.45, 0.58, 0.80), snow * 0.8) + float3(0.25, 0.14, 0.16) * smoothstep(0.10, 0.0, y), smoothstep(0.002, -0.002, y - h1)); c = mix(c, float3(0.055, 0.115, 0.23) + float3(0.06, 0.06, 0.10) * smoothstep(0.06, 0.0, y), smoothstep(0.002, -0.002, y - h2)); c = mix(c, float3(0.012, 0.026, 0.055), smoothstep(0.002, -0.001, y - h3));
    // Old trees lean in from both banks
    for (int k = 0; k < 2; k++) { float sd = k == 0 ? -1.0 : 1.0; float2 t0 = float2((x * sd - 0.50 + 0.03 * (1.0 + sd)), y); float trunk = abs(t0.x + 0.10 * y - 0.35 * y * y * 3.0 + 0.012 * sin(y * 40.0)) - 0.020 * (1.0 - y * 1.4) - 0.020 * exp(-y * 40.0); float arm1 = abs(t0.x + 0.75 * (y - 0.13) + 0.02) - 0.007 * step(0.13, y) * step(y, 0.27); float2 cr = (t0 - float2(-0.02, 0.255 + 0.02 * sd)) / float2(0.185, 0.115); float puff = fbm(float2(x * 15.0 + 3.0 * float(k), y * 18.0) + 0.05 * sin(go * 0.5)); float leaf = dot(cr, cr) + (puff - 0.5) * 2.5 + (vn(float2(x, y) * 210.0) - 0.5) * 0.55; float in2 = max(smoothstep(0.90, 0.80, leaf), max(smoothstep(0.002, -0.002, trunk) * step(0.0, y) * step(y, 0.24), smoothstep(0.002, -0.002, arm1) * step(0.12, y) * step(y, 0.28))); float3 wood = mix(float3(0.012, 0.010, 0.030), mix(float3(0.34, 0.15, 0.46), tone(0.5) * 0.6, 0.3), smoothstep(0.30, 0.75, vn(float2(x, y) * 120.0)) * smoothstep(-0.4, 0.8, leaf) * (0.35 + 0.8 * level(0.3 + 0.4 * float(k)))); c = mix(c, wood, in2); }
    float2 lg = float2(x * 46.0, y * 60.0); float2 li = floor(lg); float lamp = step(0.90, hash(li + 41.0)) * step(y, h3 * 0.8) * step(0.002, y); float2 lu = lg - li - 0.5; c += float3(1.0, 0.62, 0.22) * lamp * exp(-dot(lu, lu) * 16.0) * (0.6 + 1.8 * level(fract(hash(li + 7.0) * 5.0)));
    c += mix(float3(0.45, 0.80, 1.0), tone(0.5), 0.25) * (exp(-abs(deep) * 190.0) * (0.55 + 0.9 * kick) + exp(-abs(deep) * 26.0) * (0.10 + 0.35 * bass)) * (0.6 + 0.4 * vn(float2(p.x * 6.0 + go * 0.2, 1.0)));
    if (water > 0.5) { c *= float3(0.72, 0.76, 0.90) * (1.0 - 0.28 * smoothstep(0.0, 0.7 * tall, deep)); float2 g = float2(p.x * 40.0, deep * 120.0 / (0.4 + deep * 2.0)); float2 i = floor(g); float2 u = g - i - 0.5; float own = go * 0.9 + hash(i + 3.0) * 9.0; float h = hash(i + floor(own)); c += float3(0.85, 0.88, 1.0) * sin(3.1416 * fract(own)) * step(0.978, h) * exp(-dot(u, u) * 12.0) * (0.4 + 1.6 * hat + loud); }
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
            if (kind > 0.70 && k > 0) { float2 q = float2((f - 0.24) / 0.52, (up / high - 0.40) / 0.36); if (q.x > 0.0 && q.x < 1.0 && q.y > 0.0 && q.y < 1.0) { float2 z = (q - 0.5) * float2(1.0, 2.0); float ring = 0.5 + 0.5 * cos(length(z) * 26.0 - go * 3.0 - h0 * 9.0); float wave = 0.5 + 0.5 * sin(q.y * 38.0 + 5.0 * sin(q.x * 6.0 + go) + go * 2.0); float pic = mix(ring, wave, step(0.5, fract(h0 * 23.0))); wall = mix(tone(fract(h0 * 7.0 + 0.4)), tone(fract(h0 * 7.0 + 0.9)), pic) * (0.35 + 1.1 * l) * (0.82 + 0.18 * cos(q.y * 260.0)); } }
            c = mix(wall, c, 0.10 * (3.0 - n)); } }
    return c;
}
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float shore = 0.27 * tall; float2 q = p; float deep = p.y - shore; float dim = 1.0; if (deep > 0.0) { float rip = vn(float2(p.x * 7.0, deep * 70.0 + go * 1.1)) - 0.5; float rip2 = vn(float2(p.x * 26.0, deep * 170.0 - go * 1.6)) - 0.5; q = float2(p.x + (rip * 0.045 + rip2 * 0.016) * (0.3 + 2.0 * deep) , shore - deep * 1.25 - rip * 0.05); dim = 0.62 * exp(-deep * 1.6); } float zoom = 1.0 / (0.70 + 0.30 * tall); float3 c = town(float2(q.x, (q.y - shore) * zoom), 0.0) * dim; if (deep > 0.0) c += float3(0.010, 0.016, 0.030) + tone(0.4) * 0.05 * bass * exp(-deep * 5.0);
    c += float3(0.9, 0.75, 0.55) * exp(-abs(deep) * 260.0) * (0.35 + 0.5 * vn(float2(p.x * 90.0, 3.0))) + tone(0.5) * exp(-abs(deep) * 22.0) * (0.05 + 0.22 * kick);
    // Searchlights and a little haze
    float2 o = float2(-0.18, shore); float2 v = p - o; float a = atan(v.x, -v.y); float beam = exp(-sq2(abs(a - 0.55 * sin(go * 0.11)) * 26.0)) + exp(-sq2(abs(a + 0.40 * sin(go * 0.09 + 2.0) - 0.2) * 26.0)); c += tone(0.2) * beam * step(p.y, shore) * exp(-length(v) * 1.3) * (0.08 + 0.35 * level(0.6)); return done(soft(c * 1.45), xy);
}
""",
    "street" to PAINT + """
uniform float drive;
float3 walls(float2 v, float base) {
    // v is measured from the point where the street disappears. Up is negative.
    float side = v.x < 0.0 ? 0.0 : 1.0; float ax = abs(v.x) + 1e-3; float up = -v.y; float3 fog = mix(float3(0.36, 0.36, 0.82), float3(0.92, 0.36, 0.78), smoothstep(0.42, 0.0, length(v * float2(1.0, 0.7)))); float3 sky = mix(float3(0.22, 0.24, 0.56), float3(0.055, 0.060, 0.18), smoothstep(0.0, 0.95, up)); sky += fog * (0.55 * exp(-length(v) * 4.2) + 0.10); float3 c = sky;
    // Far towers in the mist
    float fx = v.x * 13.0; float fi = floor(fx); float fh = 0.10 + 0.36 * hash(float2(fi, 3.0)) * exp(-ax * 1.1); if (up < fh && up > 0.0) { float2 g = float2(fract(fx) * 7.0, up * 80.0); float hh = hash(floor(g) + fi * 3.0); c = mix(float3(0.10, 0.11, 0.30), fog * 0.6, 0.42) + mix(float3(0.7, 0.8, 1.0), tone(0.9), step(0.7, fract(hh * 7.0))) * step(0.80, hh) * 0.55 * (0.4 + level(fract(hh * 3.0))); }
    // The houses on both sides, seen along the street
    for (int k = 1; k >= 0; k--) { float n = float(k); float lane = 0.19 + 0.115 * n; float z = lane / ax; float block = floor(z * (2.4 + 0.4 * n) + side * 37.0 + n * 9.0); float bh = 0.55 + 1.9 * hash(float2(block, 4.0 + n)) + 0.8 * n; float y = up / ax * 0.30 + base * 0.135; float near1 = lane + 0.02; if (z < 7.5 && y < bh && y > 0.0 && z > 0.05) {
            float fogged = clamp(z / 5.0, 0.0, 1.0); float f = fract(z * (2.4 + 0.4 * n) + side * 37.0 + n * 9.0); float2 g = float2(z * 24.0, y * 17.0); float2 i = floor(g); float2 u = fract(g); float hh = hash(i + block * 5.0 + side * 11.0); float pane = step(0.18, u.x) * step(u.x, 0.82) * step(0.22, u.y) * step(u.y, 0.80); float3 w = float3(0.020, 0.018, 0.050) + float3(0.055, 0.030, 0.085) * hash(float2(block, 2.0)); w *= 0.6 + 0.6 * vn(float2(z * 30.0, y * 22.0)); w += mix(float3(0.45, 0.55, 1.0), float3(1.0, 0.45, 0.40), step(0.6, fract(hh * 9.0))) * pane * step(0.86 - 0.22 * level(fract(hh * 5.0)), hh) * 0.55; w += tone(0.85) * 0.18 * exp(-abs(y - 0.18) * 5.0) * (0.6 + bass);
            // Upright signs with letters that belong to no language
            float sid = floor(z * 3.2 + side * 5.0); float sf = fract(z * 3.2 + side * 5.0); float sh = hash(float2(sid, 8.0 + side + n * 3.0)); float y0 = 0.35 + 0.75 * fract(sh * 5.0); float reach1 = 0.45 + 0.65 * fract(sh * 11.0); float sy = (y - y0) / reach1; if (sh > 0.36 && sf > 0.30 && sf < 0.68 && sy > 0.0 && sy < 1.0) { float l = level(fract(sh * 7.0)); float3 ink = mix(tone(fract(sh * 3.0)), float3(1.0, 0.16, 0.36), 0.35); float2 cell = float2((sf - 0.30) / 0.38, sy * reach1 * 9.0); float2 gl = float2(cell.x * 5.0, fract(cell.y) * 5.6); float2 gi = floor(gl); float gh = hash(gi + floor(cell.y) * 9.0 + sid * 3.0); float on = step(0.46, gh) * step(0.5, gi.x) * step(gi.x, 3.5) * step(0.5, gi.y) * step(gi.y, 4.5); float frame = step(cell.x, 0.09) + step(0.91, cell.x); w = ink * (0.10 + 0.25 * l) + mix(ink, float3(1.0), 0.40) * (on + 0.6 * frame) * (0.35 + 1.35 * l + 0.3 * kick) * (0.88 + 0.12 * step(0.1, fract(sin(floor(go * 9.0) + sid) * 91.0))); }
            float shop = step(y, 0.16) * step(0.02, y); w += mix(tone(fract(hash(float2(block, 6.0)) * 3.0)), float3(1.0, 0.75, 0.75), 0.4) * shop * step(0.25, hash(float2(floor(z * 9.0), 7.0 + side))) * (0.35 + 0.65 * step(0.12, fract(z * 14.0)) * (0.6 + 0.4 * smoothstep(0.02, 0.14, y))) * (0.25 + 0.6 * level(0.35)); c = mix(w, fog * (0.55 + 0.3 * loud), fogged * fogged * 0.92 + 0.05); } }
    for (int i = 0; i < 10; i++) { float n = 10.0 - float(i); float z = 0.12 + n * 0.23 + 0.13 * hash(float2(n, 2.0)); float sd = hash(float2(n, 5.0)) < 0.5 ? -1.0 : 1.0; float k = 0.19 / z; float2 q = float2(v.x * sd / k, up / k + base * 0.45); float w1 = 0.20 + 0.12 * hash(float2(n, 7.0)); float y0 = 0.9 + 1.9 * hash(float2(n, 9.0)); float hi = 0.7 + 1.5 * hash(float2(n, 11.0)); float2 e = float2((q.x - 0.98 + w1) / w1, (q.y - y0) / hi); if (e.x > 0.0 && e.x < 1.0 && e.y > 0.0 && e.y < 1.0) { float l = level(fract(n * 0.17)); float3 ink = mix(tone(fract(n * 0.37)), float3(1.0, 0.14, 0.34), 0.30); float many = floor(hi / w1 * 0.9 + 0.5); float2 gl = float2(e.x * 6.0, fract(e.y * many) * 6.4); float2 gi = floor(gl); float2 gu = abs(fract(gl) - 0.5); float gh = hash(gi + floor(e.y * many) * 13.0 + n * 5.0); float on = step(0.44, gh) * step(0.5, gi.x) * step(gi.x, 4.5) * step(0.5, gi.y) * step(gi.y, 5.5) * step(min(gu.x, gu.y), 0.33); float frame = smoothstep(0.10, 0.03, min(e.x, 1.0 - e.x)) + smoothstep(0.04, 0.01, min(e.y, 1.0 - e.y)); float blink = 0.86 + 0.14 * step(0.12, fract(sin(floor(go * 7.0) + n * 3.0) * 91.0)); c = mix(ink * (0.10 + 0.22 * l) + mix(ink, float3(1.0), 0.45) * (on + 0.75 * frame) * (0.45 + 1.35 * l + 0.3 * kick) * blink, fog * 0.6, clamp(z / 4.5, 0.0, 0.70)); } float2 far2 = float2(max(abs(e.x - 0.5) - 0.5, 0.0) * w1, max(abs(e.y - 0.5) - 0.5, 0.0) * hi); c += mix(tone(fract(n * 0.37)), float3(1.0, 0.14, 0.34), 0.30) * exp(-length(far2) * 4.0) * 0.10 * (0.3 + level(fract(n * 0.17))) * step(0.0, e.x * e.x); }
    return c;
}
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float2 v = (p - float2(-0.02 + 0.02 * sin(go * 0.07), 0.10 * tall)) * (0.60 / (0.45 + 0.15 * tall)); float road = v.y - 0.45 * abs(v.x); float3 c;
    if (road < 0.0) c = walls(v, 1.0); else {
        // Wet asphalt: the street upside down, broken up by the water on it
        road = v.y; float z = 0.45 / (road + 0.012); float2 g = float2(v.x * z, z + drive * 1.5); float bump = vn(g * float2(5.0, 1.7)) - 0.5; float fine = vn(g * float2(26.0, 6.0)) - 0.5; float pool = smoothstep(0.42, 0.62, fb3(g * float2(1.1, 0.40) + 4.0)); float2 q = float2(v.x + (bump * 0.16 + fine * 0.045) * road * (1.5 - pool), -road * (1.0 + (bump * 0.34 + fine * 0.16) * (1.5 - pool))); float3 mir = walls(q, -1.0); float3 smear = walls(float2(v.x + bump * 0.05 * road, q.y * 1.5), -1.0); c = float3(0.016, 0.014, 0.036) * (0.7 + 0.8 * vn(g * 30.0)) + (mir * 0.55 + smear * 0.45) * mix(0.42, 0.95, pool) * (0.80 + 0.4 * bass); c += float3(1.0, 0.45, 0.75) * exp(-abs(v.x) * 9.0) * exp(-road * 3.5) * 0.35 * (0.6 + 0.8 * kick);
        float lane = step(abs(abs(v.x / (road + 0.001)) - 0.75), 0.05) * step(0.5, fract(g.y * 0.8)); c += float3(0.6, 0.6, 0.75) * lane * 0.22 * exp(-z * 0.05); }
    // Rain, in three depths
    for (int i = 0; i < 3; i++) { float n = float(i); float many = 26.0 + 22.0 * n; float2 g = float2(p.x * many + p.y * 2.2, p.y * (2.6 + n) - go * (5.5 + n * 1.5)); float id = floor(g.x); float h = hash(float2(id, floor(g.y + hash(float2(id, n)) * 9.0) + n * 7.0)); float f = fract(g.y + hash(float2(id, n)) * 9.0); c += float3(0.62, 0.66, 1.0) * step(0.62 - 0.2 * loud, h) * exp(-abs(fract(g.x) - 0.5) * 16.0) * smoothstep(0.0, 0.75, f) * step(f, 0.8) * (0.20 - 0.045 * n) * (0.7 + 0.8 * level(0.9)); }
    return done(soft(c * 1.35), xy);
}
""",
    "cathedral" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float hz = 0.02 * tall; float y = p.y - hz; float3 c = float3(0.0);
    // Above: arms of coloured gas that lean towards the towers. Below: a whirlpool of stars seen from its edge.
    float2 q; float depth; if (y < 0.0) { q = float2(p.x, y * 0.85); depth = 1.0; } else { q = float2(p.x, y * 2.6); depth = 0.9; } float r = length(q) + 0.03; float2 w = turn(q, 1.35 * log(r) - go * 0.12 * (y < 0.0 ? 0.35 : 1.0)); float n = fbm(w * 2.6 / pow(r, 0.5) + 2.0); float f = vein(w * 4.6 / pow(r, 0.55) + n * 1.4); float f2 = vein(w * 11.0 / pow(r, 0.6) + n * 1.8 + 7.0); float hue1 = fb3(w * 1.6 / pow(r, 0.4) + 12.0); float side = smoothstep(-0.55, 0.55, p.x + (hue1 - 0.5) * 1.3);
    float3 teal = float3(0.10, 0.62, 0.70); float3 rose = float3(0.80, 0.26, 0.62); float3 gold = float3(1.0, 0.60, 0.22); float3 ink = mix(mix(teal, rose, smoothstep(0.30, 0.55, hue1 + 0.25 * side)), gold, smoothstep(0.50, 0.75, hue1 * 0.6 + side * 0.45)); ink = mix(ink, tone(hue1), 0.22); float l = level(clamp(abs(atan(q.x, -q.y)) / 3.1416, 0.0, 1.0)); c = mix(float3(0.020, 0.020, 0.050), ink * 0.42, smoothstep(0.30, 0.75, n)); c += ink * pow(f, 2.2) * (0.35 + 1.4 * l) + mix(ink, float3(1.0), 0.5) * pow(f2, 4.0) * (0.30 + 1.0 * l); c *= 0.50 + 0.70 * exp(-r * 0.9);
    c += mix(rose, gold, smoothstep(-0.3, 0.3, p.x)) * exp(-length(float2(p.x, y * 0.7 + 0.18)) * 3.2) * (0.55 + 0.45 * kick); c += (stars(p, 14.0, 0.70) * 1.2 + stars(p + 4.0, 30.0, 0.78) * 0.8);
    // Small galaxies like lamps
    float2 g = q * 3.6 + 0.5; float2 i = floor(g); float h = hash(i + 3.0); float2 u = g - i - 0.5 - 0.5 * (float2(hash(i + 1.0), hash(i + 2.0)) - 0.5); u = turn(u, h * 6.0); u.y *= 2.0; float d = length(u); float a2 = atan(u.y, u.x) + 6.0 * d - go * 0.3; c += step(0.62, h) * mix(tone(fract(h * 9.0)), float3(1.0), 0.35) * (exp(-d * 11.0) * (0.6 + 0.4 * cos(a2 * 2.0)) + 0.6 * exp(-d * d * 260.0)) * (0.30 + 1.3 * level(fract(h * 5.0)));
    c += teal * smoothstep(0.05, 0.9, y) * 0.10; c = mix(c, mix(rose, gold, smoothstep(-0.3, 0.3, p.x)) * (0.55 + 0.35 * loud), exp(-abs(y) * 16.0) * 0.75); return done(soft(c * 1.25), xy);
}
""",
    "blossom" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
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
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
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
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float2 o = float2(0.0, -0.10); float2 v = p - o; float r = length(v); float2 dir = v / max(r, 1e-4); float a = atan(v.x, -v.y); float3 gold = mix(float3(1.0, 0.76, 0.34), tone(0.5), 0.2);
    float3 c = mix(float3(0.030, 0.060, 0.190), float3(0.20, 0.22, 0.36), smoothstep(0.0, 0.55, y)); c = mix(c, float3(0.72, 0.55, 0.42), smoothstep(0.35, 0.75, y) * 0.65); c += stars(p, 22.0, 0.78) * smoothstep(0.55, 0.15, y) + stars(p + 4.0, 44.0, 0.82) * 0.6 * smoothstep(0.5, 0.1, y);
    // Clouds that glow where they face the light
    for (int k = 0; k < 3; k++) { float n = float(k); float2 q = float2(p.x * (1.7 - 0.25 * n) + n * 5.0 + go * (0.012 + 0.008 * n), p.y * (2.1 - 0.2 * n) + n * 3.0); float puff = fbm(q + 0.5 * fb3(q * 1.6)); float puff2 = fbm(q + 0.5 * fb3(q * 1.6) - dir * 0.10); float in1 = smoothstep(0.44, 0.64, puff + 0.36 * (abs(p.x) - 0.32) + 0.26 * smoothstep(0.35, 0.75, y) - 0.12 * n * (1.0 - y)); float lit = clamp(0.45 + (puff2 - puff) * -4.0 + 0.45 * exp(-r * 2.2), 0.0, 1.2); c = mix(c, mix(float3(0.30, 0.29, 0.42), float3(1.0, 0.86, 0.62), lit), in1 * 0.80); }
    // The halo: rays for every part of the music, a wheel of petals and a lace of gold
    float l = level(abs(a) / 3.1416); float ray = pow(vn(dir * 9.0 + go * 0.05 + 20.0), 2.0) + 0.7 * pow(vn(dir * 22.0 - go * 0.04 + 5.0), 3.0); c += gold * (exp(-r * 3.6) * (0.60 + 0.22 * kick) + ray * exp(-r * 1.9) * (0.10 + 1.0 * l)); float R = 0.285; float wheel = exp(-abs(r - R) * 260.0) + 0.6 * exp(-abs(r - R * 1.07) * 330.0) + 0.5 * exp(-abs(r - R * 0.80) * 330.0); float pet = abs(sin(a * 12.0)); wheel += 0.8 * exp(-abs(r - R * (0.80 + 0.20 * pet)) * 200.0) + 0.5 * exp(-abs(r - R * (1.07 + 0.13 * abs(sin(a * 18.0 + 0.6)) * (0.5 + l))) * 220.0); c += float3(1.0, 0.86, 0.52) * wheel * (0.40 + 0.7 * l); float2 g = float2(a * 26.0, r * 60.0 - go * 1.2); float2 i = floor(g); float2 u = g - i - 0.5; float h = hash(i); c += gold * step(0.86, h) * exp(-dot(u, u) * 14.0) * smoothstep(R, R * 1.1, r) * exp(-(r - R) * 6.0) * (0.4 + 1.6 * l + hat);
    // Water in front, with the light laid out on it
    float shore = 0.27 * tall; float deep = p.y - shore; if (deep > 0.0) { float wave = vn(float2(p.x * 9.0 / (0.4 + deep * 2.0), deep * 60.0 / (0.3 + deep * 2.0) + go * 0.8)); float3 w = mix(float3(0.10, 0.13, 0.26), float3(0.36, 0.31, 0.36), wave); w += gold * exp(-abs(p.x + (wave - 0.5) * 0.16) * (9.0 - 5.0 * deep)) * (0.30 + 0.9 * smoothstep(0.45, 0.8, wave)) * (0.6 + 0.7 * bass) * exp(-deep * 1.8); w += float3(1.0, 0.9, 0.7) * step(0.80, wave) * 0.12; c = mix(c, w, smoothstep(0.0, 0.05, deep)); } float mist = fbm(float2(p.x * 2.6 + go * 0.03, p.y * 6.0)); c = mix(c, float3(0.94, 0.80, 0.62), exp(-abs(deep) * 11.0) * mist * 0.85); return done(soft(c * 1.12), xy);
}
""",
    "moons" to PAINT + """
uniform float ground;
float3 moon(float3 c, float2 p, float2 o, float r, float3 ink, float2 sun, float glow1) { float2 v = (p - o) / r; float d = length(v); c += ink * exp(-max(d - 1.0, 0.0) * 4.0) * glow1; if (d < 1.02) { float z = sqrt(max(0.0, 1.0 - d * d)); float3 nrm = float3(v, z); float day = clamp(dot(nrm, normalize(float3(sun, 0.55))), 0.0, 1.0); float2 q = v / (1.0 + z) * 2.6 + o * 9.0; float seas = smoothstep(0.46, 0.60, fbm(q * 0.9 + 3.0)); float pits = vein(q * 2.6 + 6.0); float3 rock = ink * (0.80 - 0.30 * seas + 0.22 * (pits - 0.5) + 0.10 * (vn(q * 14.0) - 0.5)); c = mix(c, rock * (0.10 + 1.15 * pow(day, 0.7)), smoothstep(1.02, 0.985, d)); } return c; }
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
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
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float2 o = float2(0.05, -0.27 * tall); float2 v = p - o; float r = length(v); float2 dir = v / max(r, 1e-4); float3 light = mix(float3(1.0, 0.86, 0.48), tone(0.8), 0.35) * 0.80;
    float3 c = mix(float3(0.030, 0.050, 0.045), float3(0.12, 0.17, 0.11), smoothstep(0.0, 0.5, y)); c = mix(c, float3(0.40, 0.45, 0.28), smoothstep(0.30, 0.72, y) * 0.60);
    // Heavy clouds, torn open round the crown
    for (int k = 0; k < 3; k++) { float n = float(k); float2 q = float2(p.x * (1.25 + 0.3 * n) + n * 6.0 - go * (0.012 + 0.006 * n), p.y * (1.9 + 0.4 * n) + n * 2.0); q += 0.6 * (float2(fb3(q * 1.3), fb3(q * 1.3 + 5.0)) - 0.5); float a = fbm(q); float b = fbm(q - dir * 0.10); float in1 = smoothstep(0.40, 0.66, a + 0.10 * r); float lit = clamp(0.35 + (a - b) * 4.2 + 0.55 * exp(-r * 2.0), 0.0, 1.25); c = mix(c, mix(float3(0.055, 0.075, 0.055), light * 0.95, lit * 0.62), in1 * 0.72); }
    // Curtains of northern light, one for each part of the sound
    for (int k = 0; k < 3; k++) { float n = float(k); float x = p.x * 1.6 + n * 2.0; float edge = -0.36 * tall + 0.09 * n * tall + 0.09 * sin(x * 2.1 + go * 0.12 + n) + 0.05 * sin(x * 5.3 - go * 0.17); float d = p.y - edge; float fold = 0.45 + 0.55 * vn(float2(x * 15.0 + 2.0 * sin(p.y * 3.0), go * 0.25 + n * 5.0)); c += mix(tone(0.0), tone(0.55), clamp(-d * 2.4, 0.0, 1.0)) * fold * 0.35 * smoothstep(0.03, 0.0, d) * exp(min(d, 0.0) * 4.0) * (0.10 + 0.75 * level(0.15 + 0.35 * n)); }
    // Shafts of light fall from the crown
    float a1 = atan(v.x, v.y); float ray = pow(vn(float2(a1 * 9.0 + 3.0, go * 0.07)), 2.5) + 0.8 * pow(vn(float2(a1 * 21.0 + 9.0, go * 0.05 + 4.0)), 3.5); c += light * ray * smoothstep(0.05, 0.35, r) * exp(-r * 1.05) * smoothstep(-0.12, 0.10, v.y) * (0.14 + 0.85 * level(clamp(0.5 + a1 * 0.55, 0.0, 1.0)) + 0.25 * kick); c += light * (exp(-r * 3.1) * (0.24 + 0.16 * kick) + 0.012 / (r + 0.08));
    // Mist over the valley, ridge behind ridge
    for (int k = 0; k < 5; k++) { float n = float(k); float base = ground - 0.115 * tall + 0.055 * n * tall * (0.7 + 0.2 * n); float h = 0.12 * (fbm(float2(p.x * (1.7 + 0.5 * n) + n * 9.0, n)) - 0.45) + 0.014 * vn(float2(p.x * 38.0, n * 3.0)) * (1.0 + n * 0.4); float in1 = smoothstep(0.003, -0.003, base - h - p.y); float3 rock = mix(float3(0.30, 0.37, 0.27), float3(0.018, 0.028, 0.022), 0.20 + 0.20 * n); rock *= 0.75 + 0.5 * fbm(p * (16.0 + 9.0 * n)); float mist = smoothstep(0.16, 0.0, p.y - base + h) ; c = mix(c, rock, in1); c = mix(c, float3(0.52, 0.58, 0.40), in1 * (1.0 - mist) * 0.0 + in1 * smoothstep(0.02, 0.20, p.y - base + h) * fbm(float2(p.x * 3.0 + go * 0.03 * (n + 1.0), p.y * 9.0 + n)) * (0.55 - 0.09 * n)); }
    return done(soft(c * 1.10), xy);
}
""",
    "reactor" to PAINT + """
uniform float ground;
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float3 cool = tone(0.0); float3 c = float3(0.008, 0.016, 0.026); float2 o = float2(0.0, -0.02); float r = length(p - o);
    if (p.y < ground) {
        // Dark glass walls that meet in a corner, with panels and faint writing
        float side = p.x < 0.0 ? -1.0 : 1.0; float ax = abs(p.x) + 0.08; float lean = p.y / (0.55 + ax); float2 g = float2(log(ax) * 3.4, lean * 4.0 / tall * 1.6); float2 i = floor(g); float2 u = fract(g); float h = hash(i + side * 5.0); float seam = exp(-min(u.x, 1.0 - u.x) * 90.0) + exp(-min(u.y, 1.0 - u.y) * 90.0); c += float3(0.016, 0.030, 0.045) * (0.4 + 1.6 * h); float shine = smoothstep(0.35, 0.0, abs(u.x + u.y * 0.7 - 0.9)) * step(0.62, h); c += float3(0.10, 0.15, 0.20) * shine * 0.7; c += mix(float3(0.25, 0.40, 0.50), cool, 0.4) * seam * (0.10 + 0.25 * level(h)); float2 k = floor(float2(u.x * 46.0, u.y * 40.0)); float word = step(0.55, hash(k + i * 9.0)) * step(0.5, fract(u.y * 20.0)) * step(0.10, u.x) * step(u.x, 0.10 + 0.42 * hash(float2(floor(u.y * 20.0), h * 90.0))) * step(0.55, fract(h * 7.0)) * step(0.2, u.y) * step(u.y, 0.75); c += mix(float3(0.5, 0.7, 0.8), cool, 0.5) * word * (0.10 + 0.40 * level(fract(h * 3.0)));
    } else { float d = p.y - ground; float z = 1.0 / (d + 0.10); float2 g = turn(float2(p.x * z, z) , 0.785) * 0.55; float2 f = abs(fract(g) - 0.5); float line = exp(-min(f.x, f.y) * 60.0 / (0.6 + 0.12 * z)); c = float3(0.008, 0.013, 0.020) + mix(float3(0.10, 0.25, 0.32), cool, 0.5) * line * (0.12 + 0.35 * level(clamp(0.5 + p.x, 0.0, 1.0))); float2 q = float2(p.x, ground - d * 1.4 + 0.012 * (vn(float2(p.x * 20.0, d * 60.0)) - 0.5)); c += mix(tone(0.2), tone(0.8), vn(q * 4.0 + go * 0.1)) * exp(-abs(length(q - o) - 0.27) * 9.0) * exp(-d * 3.2) * (0.16 + 0.55 * loud + 0.25 * kick); }
    c += mix(tone(0.15), tone(0.85), 0.5 + 0.5 * sin(atan(p.y - o.y, p.x) + go * 0.2)) * exp(-r * 3.4) * (0.12 + 0.25 * loud + 0.18 * kick); return done(soft(c * 1.3), xy);
}
""",
    "backdrop" to PAINT + """
uniform float calmness;
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float2 q = p * 1.5 + float2(go * 0.016, -go * 0.010); float n = fbm(q + 0.8 * (float2(fb3(q * 1.3), fb3(q * 1.3 + 6.0)) - 0.5)); float n2 = fbm(q * 2.3 + n * 1.6 + 9.0); float r = length(p * float2(1.0, 0.85));
    // Two clouds of the palette's own colours, a haze of stars at three depths, and light on a floor
    float3 c = mix(float3(0.010, 0.012, 0.030), float3(0.022, 0.022, 0.050), y); c += tone(clamp(n * 1.5 - 0.25, 0.0, 1.0)) * pow(n, 2.4) * (0.24 + 0.26 * loud) * calmness * (0.45 + 0.75 * exp(-r * 1.1)); c += tone(clamp(1.1 - n2 * 1.3, 0.0, 1.0)) * pow(n2, 4.0) * (0.42 + 0.7 * bass) * calmness; c *= 0.72 + 0.35 * smoothstep(0.75, 0.25, abs(n - 0.5) * 2.0);
    c += stars(p + cam.xy * 0.4, 10.0, 0.88) * 0.40 + stars(p + 4.0 + cam.xy * 0.2, 22.0, 0.86) * 0.30 + stars(p + 9.0, 46.0, 0.88) * 0.24; c += tone(0.5) * exp(-r * 3.2) * (0.05 + 0.08 * kick) * calmness; return done(soft(c * 1.25), xy);
}
""",
    "city" to PAINT + """
uniform float3 eyeAt;
uniform float3 aim;
uniform float wow;
uniform float wave;
// A letter that belongs to no language: a small grid, the same on both sides
float glyph(float2 p, float id) { float2 g = floor(float2(abs(p.x - 0.5) * 7.0, p.y * 7.0)); float on = step(0.46, hash(g + id * 3.7)); float bar1 = step(0.80, hash(float2(g.y, id + 9.0))); float edge = step(0.06, p.x) * step(p.x, 0.94) * step(0.08, p.y) * step(p.y, 0.92); return max(on, bar1) * edge; }
// What the big screens show: the equaliser itself, an eye that looks about, rings, or running signs
float3 sign1(float2 p, float h) {
    float kind = floor(fract(h * 31.0) * 4.0); float3 ink = tone(fract(h * 7.0)); float3 ink2 = tone(fract(h * 7.0 + 0.45)); float3 c = ink * 0.05; float line1 = 0.80 + 0.20 * sin(p.y * 260.0);
    if (kind < 1.0) { float n = floor(p.x * 14.0); float l = level(n / 13.0); float f = abs(fract(p.x * 14.0) - 0.5); float seg = abs(fract(p.y * 18.0) - 0.5); c += mix(ink, ink2, p.y) * step(f, 0.36) * step(seg, 0.36) * (0.06 + 1.5 * step(p.y, 0.08 + 0.90 * l)); }
    else if (kind < 2.0) { float2 v = (p - 0.5) * float2(2.2, 2.6); float blink = smoothstep(0.0, 0.06, abs(fract(t * 0.13 + h) - 0.5)); float lid = (1.0 - v.x * v.x) * 0.62 * blink; float in1 = smoothstep(0.03, 0.0, abs(v.y) - lid); float2 o = v - float2(0.30 * sin(t * 0.7 + h * 9.0), 0.08 * sin(t * 0.9)); float r = length(o); float iris = smoothstep(0.44, 0.40, r) * smoothstep(0.15 + 0.07 * kick, 0.19 + 0.07 * kick, r); float ray = 0.55 + 0.45 * sin(atan(o.y, o.x) * 24.0); c += in1 * (ink * 0.35 + ink2 * iris * (0.7 + 1.1 * ray)) + ink * exp(-abs(abs(v.y) - lid) * 26.0) * step(abs(v.x), 1.0) * 1.1; }
    else if (kind < 3.0) { float2 v = p - 0.5; float r = length(v); float ring = 0.5 + 0.5 * cos(r * 60.0 - go * 5.0); c += mix(ink, ink2, r * 2.0) * pow(ring, 3.0) * (0.25 + 1.4 * level(clamp(r * 2.0, 0.0, 1.0))); }
    else { float row = floor(p.y * 4.0); float x = p.x * 5.0 + (mod(row, 2.0) < 1.0 ? 1.0 : -1.0) * t * (0.5 + 0.3 * row); float l = level(row / 3.0); c += mix(ink, ink2, row / 3.0) * glyph(float2(fract(x), fract(p.y * 4.0)), floor(x) + row * 7.0 + h * 90.0) * (0.35 + 1.1 * l); }
    float2 e = min(p, 1.0 - p); return c * line1 + ink * exp(-min(e.x, e.y) * 70.0) * 0.8;
}
// One wall. [u] runs along it, [v] is the height. The lit part climbs with the note that belongs to this tower.
float3 wall(float u, float v, float hw, float tall, float h, float l, float far, float street) {
    float kind = floor(fract(h * 17.0) * 4.0); float3 neon = tone(fract(h * 5.3)); float px = 1.1 * far / min(size.x, size.y); float tube = 1.0 / (1.0 + 95.0 * px); float2 cell = kind < 1.0 ? float2(0.052, 0.050) : (kind < 2.0 ? float2(0.200, 0.040) : (kind < 3.0 ? float2(0.034, 0.165) : float2(0.074, 0.084)));
    float2 g = float2(u + hw, v) / cell; float2 id = floor(g); float2 f = abs(g - id - 0.5); float2 blur = clamp(px / cell * 1.4, 0.01, 0.5); float pane = smoothstep(0.38 + blur.x, 0.38 - blur.x, f.x) * smoothstep(0.34 + blur.y, 0.34 - blur.y, f.y); pane = mix(pane, 0.46, smoothstep(0.35, 0.9, px / cell.y * 2.0));
    float who = hash(id + floor(h * 97.0)); float lit = smoothstep(0.38, 0.44, who) * (0.55 + 0.45 * hash(id + 5.0)); lit = mix(lit, 0.48, smoothstep(0.5, 1.2, px / cell.y * 2.0)); float meter = smoothstep(0.10, -0.02, v - tall * (0.10 + 0.95 * l)); float3 lampC = mix(mix(float3(1.0, 0.74, 0.42), float3(0.62, 0.80, 1.0), step(0.55, fract(who * 19.0))), neon, 0.35 + 0.40 * step(0.5, fract(h * 23.0)));
    float3 c = float3(0.012, 0.014, 0.030) * (0.7 + 0.6 * vn(float2(u * 30.0, v * 22.0))) + neon * 0.012; c *= 0.75 + 0.25 * smoothstep(0.02, 0.05, abs(fract(v * 2.6) - 0.5)); c += lampC * lit * pane * (0.13 + 0.95 * meter * (0.35 + 0.85 * l) + 0.9 * wave * exp(-abs(far - (1.0 - wow) * 26.0) * 0.45));
    // Tubes along the corners, belts of light, and the edge of the roof
    float side = 0.010 + max(0.0, hw - abs(u)); float eave = 0.010 + max(0.0, tall - v); float have = step(0.42, fract(h * 41.0)); c += neon * have * (exp(-side * 95.0 * tube) * 1.5 * tube + exp(-side * 16.0) * 0.16) * (0.20 + 1.15 * l); float belt = abs(fract(v / 1.15 + h) - 0.5) * 1.15; c += tone(fract(h * 9.1)) * step(0.60, fract(h * 53.0)) * (exp(-belt * 120.0 * tube) * 1.2 * tube + exp(-belt * 18.0) * 0.10) * (0.20 + 1.1 * level(fract(h * 3.0))); c += neon * (exp(-eave * 80.0 * tube) * 1.3 * tube + exp(-eave * 12.0) * 0.12) * (0.30 + 0.9 * l);
    if (street > 0.5) {
        // Shops at street level, a tall narrow sign, and on some towers a screen as wide as the house
        float shop = smoothstep(0.27, 0.25, v); float n = floor((u + hw) / 0.17); float3 sc = mix(tone(hash(float2(n, h * 31.0))), float3(1.0, 0.82, 0.60), 0.35); float fx = abs(fract((u + hw) / 0.17) - 0.5); c = mix(c, sc * (0.14 + 0.75 * smoothstep(0.46, 0.40, fx) * smoothstep(0.02, 0.05, v) * (0.35 + 0.6 * fract(hash(float2(n, 4.0)) * 7.0)) + 0.9 * smoothstep(0.030, 0.010, abs(v - 0.225)) * (0.4 + l)), shop);
        float sx = (u - (hw - 0.21)) / 0.13; float sy = (v - 0.55) / 0.155; float rows = floor((tall * 0.62) / 0.155); if (fract(h * 61.0) > 0.40 && sx > 0.0 && sx < 1.0 && sy > 0.0 && sy < rows) { float l1 = level(floor(sy) / max(1.0, rows - 1.0)); float3 ink = tone(fract(h * 11.0)); c = ink * 0.06 + ink * glyph(float2(sx, fract(sy)), floor(sy) + floor(h * 300.0)) * (0.45 + 1.5 * l1) + ink * (exp(-min(sx, 1.0 - sx) * 22.0)) * 0.7; }
        float2 b = float2((u + 0.10) / (hw * 1.24) + 0.5, (v - 0.95) / (hw * 1.75)); if (fract(h * 71.0) > 0.48 && tall > 2.0 && b.x > 0.0 && b.x < 1.0 && b.y > 0.0 && b.y < 1.0) c = sign1(b, h) * (1.0 + 0.35 * kick);
    }
    return c;
}
// How wide and how high the house on this plot is
float2 block(float2 id) { float h = hash(id + 17.0); float h2 = hash(id + 41.0); return float2(0.40 + 0.05 * h2, (1.15 + 4.1 * h * h + 1.1 * step(abs(id.x), 1.5) * h2) * 0.99); }
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tallS = size.y / s; float2 p = turn((xy - size / 2.0) / s, aim.z); float3 rd = normalize(float3(p.x, -p.y, 0.92)); float cp = cos(aim.y); float sp = sin(aim.y); rd = float3(rd.x, rd.y * cp + rd.z * sp, rd.z * cp - rd.y * sp); float cy = cos(aim.x); float sy = sin(aim.x); rd = float3(rd.x * cy + rd.z * sy, rd.y, rd.z * cy - rd.x * sy); rd += float3(0.00013, 0.00017, 0.0); float3 ro = eyeAt;
    float3 fogC = mix(tone(0.62), tone(0.12), smoothstep(-0.25, 0.75, rd.y + 0.15 * sin(rd.x * 3.0))) * (0.085 + 0.075 * loud + 0.05 * kick);
    // Sky: low cloud lit from underneath, search lights, and the great tower at the end of the avenue
    float2 a = float2(rd.x, abs(rd.y)) / max(0.12, rd.z); float cl = fbm(float2(rd.x, rd.z) / (abs(rd.y) + 0.16) * 0.9 + float2(0.0, go * 0.05)); float3 sky = mix(fogC * 1.7, float3(0.012, 0.010, 0.040), smoothstep(0.0, 0.85, abs(rd.y))) + mix(tone(0.04), tone(0.52), smoothstep(0.35, 0.75, cl)) * pow(cl, 2.2) * (0.22 + 0.42 * bass) * exp(-abs(rd.y) * 1.3);
    for (int k = 0; k < 4; k++) { float n = float(k); float d = (a.x - (n - 1.5) * 0.42) * cos(0.3 * sin(t * (0.21 + 0.05 * n) + n * 2.0)) - a.y * sin(0.55 * sin(t * (0.21 + 0.05 * n) + n * 2.0)); sky += mix(float3(1.0), tone(n / 3.0), 0.55) * (exp(-abs(d) * 46.0) * 0.30 + exp(-abs(d) * 9.0) * 0.05) * exp(-a.y * 0.9) * (0.15 + 1.0 * level(n / 3.0)); }
    float hi = 0.44 * tallS; float ty = a.y / hi; float tx = abs(a.x); float body = 0.040 * (1.15 - 0.80 * smoothstep(0.0, 1.15, ty)) + 0.010 * step(ty, 0.52) + 0.008 * step(ty, 0.24); float tower = smoothstep(0.003, -0.003, tx - body) * step(ty, 1.22); float fl = floor(ty * 44.0); float fy = abs(fract(ty * 44.0) - 0.5); float up1 = step(ty, 0.04 + 1.15 * (0.65 * bass + 0.45 * kick)); float3 spire = float3(0.016, 0.016, 0.036) + mix(tone(0.95), tone(0.35), ty) * smoothstep(0.34, 0.26, fy) * (0.10 + 0.75 * up1) * (0.45 + 0.55 * step(0.35, hash(float2(floor(a.x * 160.0), fl)))) + tone(0.9) * exp(-max(0.0, body - tx) * 260.0) * (0.3 + 0.9 * bass); sky = mix(sky, spire, tower * (0.25 + 0.75 * smoothstep(0.0, 0.45, ty)) * (rd.y < 0.0 ? 0.55 : 1.0)); float ringR = 0.12 + 0.045 * kick; float halo = abs(length(float2(a.x, (ty - 1.0) * hi * 2.8)) - ringR); float front = 1.0 - tower * step(1.0, ty); sky += tone(0.92) * (exp(-halo * 110.0) * 1.2 + exp(-halo * 16.0) * 0.20) * (0.35 + 1.1 * kick) * front + tone(0.92) * exp(-length(a - float2(0.0, hi)) * 4.0) * (0.10 + 0.25 * kick);
    // From cell to cell through the streets. Below the road the same city hangs upside down, so one walk finds both the towers and what the wet street shows of them.
    float2 cell = floor(ro.xz + 0.5); float2 way = sign(rd.xz); float2 inv = 1.0 / max(abs(rd.xz), float2(0.00001)); float2 next = (0.5 + (cell - ro.xz) * way) * inv; float dist = -1.0; float4 got = float4(0.0); float open1 = 1.0; float slope = 1.0 / min(rd.y, -0.00001); float falls = step(rd.y, 0.0);
    // No branches in here: some graphics drivers mix neighbouring pixels up when these leave a loop by different ways
    for (int i = 0; i < 34; i++) {
        float2 b = block(cell); float2 lo = (cell - ro.xz) * way * inv; float2 n1 = lo - b.x * inv; float2 f1 = lo + b.x * inv; float2 n2 = lo - 0.6 * b.x * inv; float2 f2 = lo + 0.6 * b.x * inv;
        float2 dn = float2(max(n1.x, n1.y), max(n2.x, n2.y)); float2 df = float2(min(f1.x, f1.y), min(f2.x, f2.y)); float2 up = float2(0.72, 1.12) * b.y; float2 y = ro.y + rd.y * dn; float2 over = step(up, y) * falls;
        float2 dd = mix(dn, (up - ro.y) * slope, over); float2 ok = step(0.001, dn) * step(dn, df) * step(dd, df) * step(abs(ro.y + rd.y * dd), up + 0.0002); dd = mix(float2(1000.0), clamp(dd, 0.0, 1000.0), ok); float m = min(dd.x, dd.y); float sec = step(dd.y, dd.x);
        float2 nn = mix(n1, n2, sec); float roofed = mix(over.x, over.y, sec); float face = mix(2.0 - step(nn.y, nn.x), 3.0, roofed);
        float now = open1 * step(0.5, abs(cell.x)) * step(0.5, mod(cell.y + 400.0, 8.0)) * step(m, 999.0);
        dist = mix(dist, m, now); got = mix(got, float4(cell, sec, face), now); open1 *= (1.0 - now) * step(abs(ro.y + rd.y * min(next.x, next.y)), 7.4);
        float k = step(next.x, next.y); float2 st = float2(k, 1.0 - k); next += inv * st; cell += way * st;
    }
    float dg = rd.y < -0.00001 ? -ro.y / rd.y : 1000.0; float mir = dist > 0.0 ? step(dg, dist) : step(rd.y, -0.00001); float2 gd = ro.xz + rd.xz * min(dg, 60.0); float bend = mir * (vn(gd * float2(16.0, 24.0) + float2(0.0, t * 1.6)) - 0.5) * 0.045;
    float3 c = sky;
    if (dist > 0.0) {
        float2 b = block(got.xy); float h = hash(got.xy + 17.0); float hw1 = b.x * mix(1.0, 0.6, got.z); float top = b.y * mix(0.72, 1.12, got.z); float l = level(fract(h * 13.0)); float3 at = ro + rd * dist; float3 col; float2 v = at.xz - got.xy;
        if (got.w > 2.5) { float rim = 0.010 + max(0.0, hw1 - max(abs(v.x), abs(v.y))); float2 fan = abs(abs(v) - 0.19); col = float3(0.012, 0.013, 0.026) + tone(fract(h * 5.3)) * (exp(-rim * 70.0) * 1.2 + exp(-rim * 12.0) * 0.12) * (0.35 + 0.9 * l) + float3(1.0, 0.12, 0.10) * exp(-length(v) * 30.0) * step(0.5, fract(t * 0.6 + h)) + tone(h) * smoothstep(0.075, 0.065, length(fan)) * (0.05 + 0.10 * step(0.5, fract(atan(fan.y, fan.x) * 0.95 + t * 2.0))); }
        else { float u = got.w < 1.5 ? v.y : v.x; col = wall(clamp(u + bend, -hw1 * 0.98, hw1 * 0.98), clamp(abs(at.y) + bend, 0.001, top * 0.995), hw1, top, h, l, dist, got.w < 1.5 && abs(got.x) < 1.5 && got.z < 0.5 ? 1.0 : 0.0) * (got.w < 1.5 ? 1.0 : 0.70); }
        c = mix(fogC * (1.0 + 0.8 * exp(-abs(at.y) * 0.8)), clamp(sound1(col) * (1.0 - 0.45 * mir), 0.0, 1.5 - 0.7 * mir), exp(-dist * 0.060));
    }
    if (mir > 0.5) {
        // The road: asphalt, paint, puddles, and the light of the shops lying on it
        float road = step(abs(gd.x), 0.5); float rowz = floor(gd.y + 0.5); float pud = smoothstep(0.42, 0.62, fb3(gd * 1.9 + 3.0)); float3 r = float3(0.010, 0.011, 0.020) * (0.6 + 0.8 * vn(gd * 60.0));
        float lane = smoothstep(0.012, 0.006, abs(abs(gd.x) - 0.17)) * step(0.45, fract(gd.y * 1.6)) + smoothstep(0.012, 0.006, abs(abs(gd.x) - 0.455)); float zebra = step(abs(abs(mod(gd.y + 4.0, 8.0) - 4.0) - 0.62), 0.09) * step(0.5, fract(gd.x * 9.0)); r += float3(0.42, 0.42, 0.46) * max(lane, zebra) * road * 0.30;
        float pool = hash(float2(rowz, step(0.0, gd.x) + 3.0)); r += tone(pool) * (1.0 - sq2(2.0 * fract(gd.y + 0.5) - 1.0)) * exp(-abs(0.58 - abs(gd.x)) * 6.5) * (0.06 + 0.34 * level(pool)); r += tone(pong(gd.y * 0.11 - go * 0.1)) * exp(-abs(abs(gd.x) - 0.50) * 60.0) * (0.15 + 0.95 * level(pong(gd.y * 0.35 - go * 0.6)));
        float down = clamp(-rd.y, 0.0, 1.0); c = c * mix(0.45, 1.05, pud) * mix(1.0, 0.45, down) + mix(fogC, r, exp(-dg * 0.060)) * mix(0.9, 0.35, pud);
    }
    // Rain, near and far, lit by whatever is behind it
    for (int k = 0; k < 2; k++) { float n = float(k); float2 g = float2(p.x * (26.0 + 22.0 * n) + p.y * (1.6 + n), p.y * (2.0 + 1.2 * n) - t * (3.4 + 1.2 * n) - go * 0.5); float col1 = floor(g.x); float yy = g.y + hash(float2(col1, n)) * 17.0; float h = hash(float2(col1, floor(yy) + n * 9.0)); float drop1 = smoothstep(0.5, 0.0, abs(fract(g.x) - 0.5) * 5.0) * smoothstep(0.0, 0.25, fract(yy)) * smoothstep(0.42, 0.30, fract(yy)) * step(0.66, h); c += (float3(0.10, 0.12, 0.16) + c * 0.55) * drop1 * (0.55 - 0.2 * n) * (0.4 + 0.8 * hat + 0.5 * loud); }
    c += tone(0.6) * exp(-length(p * float2(1.4, 1.0)) * 3.0) * (0.02 + 0.05 * kick); c *= 1.0 - 0.32 * smoothstep(0.35, 1.05, length(p * float2(1.0, 0.8 / max(1.0, tallS * 0.6)))); return done(soft(c * 1.75), xy);
}
""",
    "mirrorball" to PAINT + """
uniform float spin;
uniform float wow;
// The small mirrors: which one a direction belongs to, and where its middle looks. x and y: place inside it, z: its own number
float4 tile1(float3 n, float many) { float la = asin(clamp(n.y, -1.0, 1.0)); float row = floor((la / 3.14159265 + 0.5) * many); float mid = ((row + 0.5) / many - 0.5) * 3.14159265; float round1 = max(3.0, floor(6.2831853 * cos(mid) / (3.14159265 / many))); float lo = atan(n.z, n.x) / 6.2831853 + 0.5; float col = floor(lo * round1); return float4(fract(lo * round1) - 0.5, fract((la / 3.14159265 + 0.5) * many) - 0.5, row + col * 61.0, mid); }
float3 middle(float3 n, float many, float4 q) { float round1 = max(3.0, floor(6.2831853 * cos(q.w) / (3.14159265 / many))); float lo = (floor((atan(n.z, n.x) / 6.2831853 + 0.5) * round1) + 0.5) / round1 * 6.2831853 - 3.14159265; return float3(cos(q.w) * cos(lo), sin(q.w), cos(q.w) * sin(lo)); }
float3 lampAt(float k) { float a = 0.9 + k * 2.1 + 0.25 * sin(t * 0.13 + k * 2.0); return normalize(float3(cos(a) * 0.9, 0.35 + 0.2 * k, -0.75 - 0.3 * sin(a))); }
float3 spinOf(float3 n) { float2 u = turn(n.xz, spin); return float3(u.x, n.y, u.y); }
// Spots on the walls: every mirror throws a picture of every lamp, and it lands where the law of reflection sends it
float3 spots(float3 d) { float3 c = float3(0.0); for (int i = 0; i < 3; i++) { float k = float(i); float3 l = spinOf(lampAt(k)); float3 e = spinOf(d); float3 n = normalize(e + l + float3(0.0001)); float4 q = tile1(n, 17.0); float3 m = middle(n, 17.0, q); float3 to = 2.0 * dot(m, l) * m - l; float h = hash(float2(q.z, k + 3.0)); float far = length(e - to); float on = smoothstep(0.35, 0.75, length(e + l)); on *= 0.25 + 1.5 * level(fract(h * 7.0)); c += tone(fract(k * 0.41 + 0.08 + 0.15 * h)) * smoothstep(0.052, 0.034, far) * on * step(0.22, h) + tone(fract(k * 0.41 + 0.08)) * exp(-far * far * 260.0) * on * 0.16; } return c; }
// What a mirror sees: lamps, a warm bar on one side, a cool one on the other, and a dark floor
float3 seen(float3 d) { float3 c = mix(float3(0.010, 0.010, 0.018), float3(0.05, 0.05, 0.085), smoothstep(-0.5, 0.9, d.y)); for (int i = 0; i < 3; i++) { float k = float(i); float a = max(0.0, dot(d, lampAt(k))); float l = level(k * 0.45 + 0.05); c += tone(fract(k * 0.41 + 0.08)) * (pow(a, 7.0) * 0.55 + pow(a, 60.0) * 2.6) * (0.35 + 1.0 * l) + float3(1.0) * pow(a, 420.0) * 7.0; } c += tone(0.15) * exp(-sq2((d.x + 0.85) * 5.0)) * 0.55 * (0.4 + level(0.3)) + tone(0.85) * exp(-sq2((d.x - 0.80) * 5.0)) * 0.50 * (0.4 + level(0.7)); return c + float3(0.75, 0.80, 1.0) * smoothstep(0.86, 0.95, d.y) * 0.35; }
float3 room(float3 ro, float3 rd, float back) {
    float3 way = (step(0.0, rd) * 2.0 - 1.0); float3 wide = float3(2.3, 2.75, 3.0); float3 k = (way * wide - ro) / (rd + way * 0.00001); float m = min(k.x, min(k.y, k.z)); float3 q = ro + rd * m; float3 c = float3(0.0); float dim = exp(-m * 0.10);
    float3 base; float slat; if (m == k.y) { float2 g = q.xz * 1.6; base = float3(0.020, 0.018, 0.026) * (0.7 + 0.5 * vn(g * 7.0)); base += float3(0.03) * smoothstep(0.49, 0.5, max(abs(fract(g.x) - 0.5), abs(fract(g.y) - 0.5))) * step(0.0, q.y); }
    else { float u = m == k.z ? q.x : q.z; float f = u * 5.2; float fold = 0.5 + 0.5 * cos(f * 6.2831853 + 1.3 * sin(q.y * 1.1 + f)); base = mix(tone(0.5), float3(0.5, 0.4, 0.6), 0.5) * (0.018 + 0.060 * fold * fold) * (0.5 + 0.5 * smoothstep(-2.7, 1.5, q.y));
        // Bars of light at the foot of the back wall
        if (m == k.z && q.z > 0.0) { float n = q.x / 2.3 * 11.0; float id = floor(n) + 0.5; float l = level(abs(id) / 11.0); float top = -2.75 + 0.15 + 2.9 * l * back; float x = abs(n - id); float3 ink = tone(abs(id) / 11.0); base += ink * smoothstep(0.17, 0.11, x) * smoothstep(top + 0.03, top - 0.03, q.y) * (0.65 + 0.9 * smoothstep(top - 0.5, top, q.y)) + ink * exp(-x * 5.0) * exp(-max(0.0, q.y - top) * 3.5) * 0.17; } }
    return (base + spots(normalize(q)) * (m == k.y ? 0.42 : 0.80)) * dim + tone(0.55) * 0.012 * (1.0 + loud);
}
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y); float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; 
    p.y += 0.075 * (tall - 1.0) * 0.6; float3 ro = float3(0.16 * sin(t * 0.11), -0.12 + 0.06 * sin(t * 0.17), -3.1); float3 rd = normalize(float3(p.x - ro.x * 0.42, -p.y + 0.04, 1.32)); float3 c = room(ro, rd, 1.0);
    // The floor is polished: it gives the room back, and the ball in it
    float kf = (-2.75 - ro.y) / min(rd.y, -0.0001); float3 q = ro + rd * kf; if (rd.y < 0.0 && abs(q.x) < 2.3 && q.z < 3.0) { float3 r2 = float3(rd.x, -rd.y, rd.z) + 0.018 * float3(vn(q.xz * 26.0) - 0.5, 0.0, vn(q.xz * 26.0 + 7.0) - 0.5); c = c * 0.75 + room(q, normalize(r2), 1.0) * 0.38 * (0.4 + 0.6 * pow(1.0 - abs(rd.y), 2.0)); }
    float R = 0.62 * (1.0 + 0.012 * hit); float b = dot(ro, rd); float h = b * b - dot(ro, ro) + R * R; float2 o = p - float2(-ro.x * 0.0, 0.0); float2 mid = float2(ro.x * 0.42 - ro.x / 3.1 * 1.32, 0.04 + ro.y / 3.1 * 1.32); float2 v = p - mid; float r = length(v); float rim = 0.62 / 3.1 * 1.32;
    // Shafts of light in the haze
    float a = atan(v.y, v.x); float shaft = 0.0; float3 sc = float3(0.0); for (int i = 0; i < 3; i++) { float n = float(i); float many = 13.0 + 6.0 * n; float u = (a + (n - 1.0) * 0.4 * spin + 0.35 * sin(spin * 0.7 + n * 2.0)) / 6.2831853 * many; float id = floor(u); float f = fract(u) - 0.5; float hh = hash(float2(mod(id, many), n + 2.0)); float l = level(fract(hh * 5.0)); float wide = 0.05 + 0.16 * fract(hh * 9.0); sc += tone(fract(hh * 3.0)) * exp(-sq2((f + 0.3 * (fract(hh * 17.0) - 0.5)) / wide)) * step(0.30, hh) * (0.04 + 0.85 * l * l); } c += sc * exp(-max(0.0, r - rim) * (2.3 / max(1.0, tall * 0.7))) * smoothstep(rim * 0.9, rim * 1.15, r) * (0.40 + 0.30 * fb3(v * 5.0 + go * 0.2)) * (0.8 + 0.5 * kick + wow);
    c += tone(0.5) * exp(-max(0.0, r - rim) * 7.0) * (0.03 + 0.10 * kick); float cord = smoothstep(0.0035, 0.0015, abs(p.x - mid.x)) * step(p.y, mid.y - rim); c = mix(c, float3(0.10, 0.10, 0.13) * (0.6 + 0.8 * abs(fract(p.y * 60.0) - 0.5)), cord); float2 cap1 = v - float2(0.0, -rim - 0.010); c = mix(c, float3(0.16, 0.16, 0.20) * (1.0 - 14.0 * abs(cap1.x + 0.012)), step(abs(cap1.x), 0.030) * step(abs(cap1.y), 0.016));
    if (h > 0.0) { float3 at = ro + rd * (-b - sqrt(h)); float3 n = at / R; float3 e = spinOf(n); float4 g = tile1(e, 31.0); float3 m = middle(e, 31.0, g); float2 u = turn(m.xz, -spin); m = float3(u.x, m.y, u.y); float id = hash(float2(g.z, 5.0)); m = normalize(m + 0.055 * (float3(id, fract(id * 7.0), fract(id * 31.0)) - 0.5)); float3 to = reflect(rd, m); float3 look = seen(to) + spots(to) * 0.55 + room(at, to, 1.0) * 0.6; float px = 31.0 / (3.1416 * rim * s) * 1.4 / max(0.15, -dot(n, rd)); float2 gap = smoothstep(float2(0.47 + 0.0 * px), float2(0.47 - max(0.05, px * 0.5)), abs(g.xy)); float edge = gap.x * gap.y; look *= 0.72 + 0.5 * fract(id * 13.0); look += float3(1.0, 0.98, 0.94) * smoothstep(0.965, 1.0, fract(id * 3.0 + t * 0.35)) * smoothstep(0.35, 0.6, dot(n, normalize(float3(-0.4, 0.5, -0.8)))) * (0.8 + 2.2 * hat); c = mix(float3(0.006, 0.006, 0.010), look, edge); c *= 0.35 + 0.65 * smoothstep(0.0, 0.35, -dot(n, rd)); c += tone(0.3) * pow(1.0 - max(0.0, -dot(n, rd)), 5.0) * 0.35; }
    // Three of the mirrors catch a lamp full on
    for (int i = 0; i < 4; i++) { float n = float(i); float life = fract(t * (0.31 + 0.07 * n) + n * 0.37); float2 z = v - rim * 0.74 * float2(cos(floor(t * (0.31 + 0.07 * n) + n * 0.37) * 2.4 + n * 1.7), -0.25 + 0.8 * sin(floor(t * (0.31 + 0.07 * n) + n * 0.37) * 1.9 + n)); float on = sin(life * 3.14159265) * (0.35 + 0.9 * kick); c += float3(1.0, 0.96, 0.90) * on * (exp(-abs(z.x) * 420.0) * exp(-abs(z.y) * 26.0) + exp(-abs(z.y) * 420.0) * exp(-abs(z.x) * 26.0) + 0.0007 / (length(z) + 0.004)); }
    return done(soft(c * (1.55 + 0.7 * wow)) * (1.0 - 0.20 * smoothstep(0.5, 1.2, length(p))), xy);
}
""",
    "tesla" to PAINT + """
uniform float2 wave[8];
uniform float wow;
float wob(float u, float n) { return (vn(float2(u * 5.0 - t * 1.3, n * 7.3)) - 0.5) * 0.30 + (vn(float2(u * 13.0 - t * 2.9, n * 5.1 + 3.0)) - 0.5) * 0.11 + (vn(float2(u * 34.0 + t * 5.0, n * 3.7 + 9.0)) - 0.5) * 0.040; }
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y); float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; 
    float2 o = p + float2(0.0, 0.045 * (tall - 1.0)); float R = 0.315; float r = length(o) + 0.00001; float a = atan(o.y, o.x); float px = 1.0 / s;
    float3 c = mix(float3(0.010, 0.008, 0.026), tone(0.1) * 0.05, 0.4) * (1.2 - 0.6 * r) + tone(0.35) * 0.040 * pow(fbm(p * 1.8 + float2(go * 0.03, 0.0)), 2.0) * (1.0 + 2.0 * bass);
    // Outside: ribbons of fine threads wind outwards, and every beat runs along them as a brighter ring
    float beat = 0.0; for (int i = 0; i < 8; i++) { float v = (r - R - wave[i].x * 0.42) / (0.07 + 0.06 * wave[i].x); beat += wave[i].y * exp(-wave[i].x * 0.7) * exp(-v * v * (v > 0.0 ? 2.4 : 0.7)); } beat = min(beat, 1.5); float q = clamp((r - R) / 0.80, 0.0, 1.0); float out1 = smoothstep(R, R + 0.05, r);
    float lr = log(max(r, 0.02) / R); for (int i = 0; i < 3; i++) { float n = float(i); float way = 2.3 + 0.55 * n; float f = a - lr * way + t * (0.10 + 0.05 * n) + 0.22 * sin(lr * 3.1 - t * 0.35 + n * 2.0) + 0.10 * (vn(float2(lr * 2.2 - t * 0.15, n * 9.0)) - 0.5) * 6.0 * q; float arms = 3.0 + n; float u = f * arms / 6.2831853; float id = floor(u); float x = fract(u); float l = level(fract(mod(id, arms) / arms + n * 0.31)); float body = pow(max(0.0001, sin(x * 3.14159265)), 2.2); float th = x * 11.0 + 0.8 * sin(lr * 5.0 + mod(id, arms) * 2.0 + t * 0.5); float thin = abs(fract(th) - 0.5) * 6.2831853 * r / arms / 11.0; float w = px * 0.9 + 0.0007 + 0.0009 * beat; float line1 = w / (thin + w) * 0.35 + exp(-sq2(thin / w)) * 0.9; float3 ink = tone(pong(mod(id, arms) * 0.41 + n * 0.27 + 0.25 * x + 0.3 * q)); c += out1 * ink * body * (line1 * (0.10 + 0.55 * l * (1.0 - q) + 0.95 * beat + 0.4 * wow) + 0.05 * l + 0.10 * beat) * (1.0 - 0.60 * q); }
    // The stand and the table it is on
    float foot = o.y - R * 0.90; float half1 = R * (0.50 + 0.17 * smoothstep(0.0, 0.10, foot) + 0.05 * smoothstep(0.10, 0.125, foot)); float in2 = smoothstep(half1 + px, half1 - px, abs(o.x)) * smoothstep(-px, px, foot) * smoothstep(0.150 + px, 0.150 - px, foot + 0.012 * sq2(o.x / R)); float nx = o.x / half1; float3 wood = float3(0.020, 0.018, 0.026) + float3(0.30, 0.30, 0.36) * (exp(-sq2((nx + 0.55) * 7.0)) * 0.55 + exp(-sq2((nx - 0.70) * 12.0)) * 0.35) * (0.35 + 0.65 * fract(foot * 9.0)) + tone(0.4) * exp(-foot * 26.0) * (0.35 + 0.9 * loud); float seg = (asin(clamp(nx, -1.0, 1.0)) / 3.14159265 + 0.5) * 24.0; float lv = level(abs(floor(seg) - 11.5) / 11.5); wood += tone(abs(floor(seg) - 11.5) / 11.5) * smoothstep(0.42, 0.30, abs(fract(seg) - 0.5)) * smoothstep(0.012, 0.009, abs(foot - 0.108)) * (0.10 + 1.6 * lv); c = mix(c, wood, in2);
    // The globe
    if (r < R + 0.01) {
        float k = min(1.0, r / R); float z = sqrt(max(0.0, 1.0 - k * k)); float3 g = float3(0.012, 0.008, 0.030) + tone(0.25) * 0.05 * k * k + tone(0.6) * 0.030 * (1.0 + 2.0 * loud) * exp(-r * 9.0); float core = R * 0.155 * (1.0 + 0.03 * hit);
        for (int i = 0; i < 13; i++) {
            float n = float(i); float slot = floor(t * 0.55 + n * 0.37); float l = level(n / 12.0); float an = n * 2.399963 + 0.7 * sin(t * 0.23 + n * 1.3) + 0.9 * (hash(float2(slot, n)) - 0.5) * smoothstep(0.0, 0.15, fract(t * 0.55 + n * 0.37)) + 0.9 * (hash(float2(slot - 1.0, n)) - 0.5) * (1.0 - smoothstep(0.0, 0.15, fract(t * 0.55 + n * 0.37))); float el = 0.55 + 0.45 * sin(n * 2.1 + t * 0.17); float2 d = float2(cos(an), sin(an)); float reach = R * mix(0.55, 0.985, el); float x = dot(o, d); float y = dot(o, float2(-d.y, d.x)); float u = clamp(x / reach, 0.0, 1.0); float env = smoothstep(0.0, 0.35, u) * (1.0 - 0.55 * u) * reach; float bend = 0.20 * sin(n * 5.0 + t * 0.3) * u * (1.0 - u) * 4.0 * reach * 0.6; float dy = abs(y - bend - wob(u, n) * env); float gone = max(0.0, x - reach) + max(0.0, -x); float dd = sqrt(dy * dy + gone * gone); float on = (0.16 + 1.25 * l) * (0.75 + 0.25 * sin(t * 23.0 + n * 9.0)); float wd = (0.0010 + 0.0012 * l + px * 0.5) * (1.3 - 0.6 * u);
            float3 hot = mix(float3(0.72, 0.62, 1.0), tone(fract(n * 0.27)), 0.30 + 0.55 * u); float past = step(core * 0.8, r); g += past * on * (hot * (wd / (dd + wd) * 0.42 + exp(-dd * 60.0) * 0.20) + float3(1.0, 0.95, 1.0) * exp(-sq2(dd / wd)) * 0.9);
            // Near the glass it splits into finer ends
            float s1 = smoothstep(0.42, 0.55, u); float fork = (u - 0.45) * reach * (0.45 + 0.3 * hash(float2(n, 2.0))); float d2 = abs(y - bend - wob(u, n + 20.0) * env - fork * s1 + wob(0.45, n + 20.0) * env * (1.0 - s1)); d2 = sqrt(d2 * d2 + gone * gone); float d3 = abs(y - bend - wob(u, n + 40.0) * env + fork * s1); d3 = sqrt(d3 * d3 + gone * gone); g += past * s1 * on * hot * 0.55 * (exp(-sq2(d2 / wd)) + exp(-sq2(d3 / wd)) + 0.25 * wd / (d2 + wd) + 0.25 * wd / (d3 + wd));
            float2 e = o - d * reach; g += on * tone(fract(n * 0.27)) * (exp(-dot(e, e) * 900.0) * 0.55 + exp(-dot(e, e) * 9000.0) * 0.8);
        }
        float kc = r / core; float3 metal = float3(0.0); if (kc < 1.04) { float3 nn = float3(o / core, sqrt(max(0.0, 1.0 - kc * kc))); metal = mix(tone(0.4), float3(1.0, 0.9, 0.95), 0.55) * (0.35 + 0.55 * kick + 0.30 * nn.z) + float3(1.0) * pow(max(0.0, dot(nn, normalize(float3(-0.45, -0.55, 0.7)))), 30.0); } g = mix(g, max(metal, g * 0.6), smoothstep(1.03, 0.94, kc)); g += mix(tone(0.4), float3(1.0, 0.8, 1.0), 0.4) * exp(-max(0.0, r - core) * 26.0) * (0.25 + 0.75 * kick) * smoothstep(0.94, 1.0, kc);
        // The glass itself: bright at its rim, with a window and a lamp in it
        float fres = pow(k, 9.0); g += mix(tone(0.3), float3(0.8, 0.85, 1.0), 0.5) * fres * (0.30 + 0.45 * loud); float2 w1 = float2(asin(clamp(o.x / R, -1.0, 1.0)), asin(clamp(o.y / R, -1.0, 1.0))); float2 win = (w1 - float2(-0.62, -0.58)); win = turn(win, 0.5); float pane = smoothstep(0.17, 0.15, abs(win.x)) * smoothstep(0.24, 0.22, abs(win.y)) * smoothstep(0.004, 0.014, abs(win.x)) * smoothstep(0.004, 0.014, abs(win.y)); g += float3(0.75, 0.85, 1.0) * pane * 0.13 * (1.0 - 0.6 * smoothstep(-0.2, 0.3, win.y)); g += tone(0.7) * exp(-sq2((r - R * 0.90) * 70.0)) * smoothstep(0.2, 1.0, cos(a - 0.85)) * 0.32; g += float3(0.9, 0.95, 1.0) * exp(-sq2((r - R * 0.965) * 260.0)) * (0.25 + 0.5 * smoothstep(-0.3, 1.0, cos(a + 2.2)));
        c = mix(c, g, smoothstep(R + px, R - px, r));
    }
    c += tone(0.4) * exp(-max(0.0, r - R) * 9.0) * (0.04 + 0.14 * kick) * step(R, r); return done(soft(c * (1.55 + 0.5 * wow)), xy);
}
""",
    "lasers" to PAINT + """
uniform float wow;
uniform float2 figure;
// A fan of beams from one lamp. No loop over the beams: the angle tells which one is nearest
float3 fan(float2 p, float2 o, float mid, float gap, float many, float n, float px, float smoke) {
    float2 v = p - o; float r = length(v) + 0.0001; float a = atan(v.x, -v.y) - mid; a -= 6.2831853 * floor(a / 6.2831853 + 0.5); float id = clamp(floor(a / gap + 0.5), -many, many); float off = a - id * gap; float d = abs(off) < 1.5 ? abs(sin(off)) * r : 9.0; float l = level(fract((id + many) / (2.0 * many + 1.0) * 0.85 + n * 0.07)); float w = 0.0011 + px * 0.55 + 0.0010 * r; float on = (0.05 + 1.35 * l * l) * (0.80 + 0.20 * sin(t * 31.0 + id * 2.0)); float fall = 1.0 / (0.55 + 0.9 * r);
    float3 ink = tone(fract(pong((id + many) / (2.0 * many + 1.0) + n * 0.23 + go * 0.02))); return (ink * (w / (d + w) * 0.30 + exp(-sq2(d / (w * 1.6))) * 1.10 + exp(-d * 42.0) * 0.11 * smoke) + float3(1.0) * exp(-sq2(d / (w * 0.75))) * 0.75) * on * fall * (0.45 + 0.90 * smoke);
}
float3 show(float2 p, float tall, float px) {
    float smoke = 0.25 + 1.5 * sq2(fbm(p * float2(2.2, 2.8) + float2(go * 0.10, -t * 0.05))); float fine = fb3(p * 9.0 + float2(-go * 0.25, t * 0.2)); smoke *= 0.6 + 0.8 * fine; float3 c = float3(0.006, 0.006, 0.016) + mix(tone(0.2), tone(0.8), 0.5 + 0.5 * sin(p.x * 2.0 + go * 0.1)) * 0.040 * smoke * (0.5 + 1.8 * loud + kick); float low = 0.5 * tall * 0.56; float high = -0.5 * tall * 0.86;
    for (int i = 0; i < 5; i++) { float n = float(i); float side = n - 2.0; float2 o = float2(side * 0.23 * max(1.0, 1.0 / tall * 1.55), low); float gap = mix(0.085, 0.16, 0.5 + 0.5 * sin(go * 0.23 + n)) * (1.0 + 0.35 * hit) * (1.0 + wow); float mid1 = side * 0.10 + 0.42 * sin(go * 0.41 + side * 0.9); float mid2 = -side * 0.33 + 0.16 * sin(go * 0.8); float mid = mix(mix(mid1, mid2, figure.x), side * 0.26, figure.y); c += fan(p, o, mid, gap, 4.0, n, px, smoke); float r = length((p - o) * float2(1.0, 1.4)); c += tone(pong(n * 0.23 + go * 0.02)) * (0.0035 / (r + 0.010)) * (0.3 + 1.2 * level(n * 0.22)) + float3(1.0) * 0.0009 / (r + 0.004); }
    for (int i = 0; i < 4; i++) { float n = float(i); float side = n - 1.5; float2 o = float2(side * 0.30 * max(1.0, 1.0 / tall * 1.55), high); float mid = 3.14159265 + side * 0.22 + 0.5 * sin(go * 0.33 + n * 1.6) * (1.0 - 0.6 * figure.x); c += fan(p, o, mid, 0.115 + 0.05 * sin(go * 0.3 + n * 2.0), 2.0, n + 5.0, px, smoke) * (0.30 + 0.80 * figure.y + 0.4 * wow); float r = length((p - o) * float2(1.0, 1.6)); c += tone(pong(n * 0.31)) * 0.0022 / (r + 0.010) * (0.3 + level(0.4 + n * 0.15)); }
    // A sheet of light seen from below, with the smoke drifting through it
    float2 v = p - float2(0.0, high * 0.35); float an = v.x / max(0.03, abs(v.y)); float sheet = exp(-abs(abs(an) - (0.9 + 0.5 * sin(go * 0.27))) * 2.2) * step(0.0, v.y); float curl = vein(float2(an * 1.3, 0.55 / max(0.05, abs(v.y)) + go * 0.35)); c += tone(pong(0.5 + an * 0.2 + go * 0.03)) * sheet * curl * curl * (0.05 + 0.55 * bass) * smoothstep(0.02, 0.35, v.y) * 0.75; return c;
}
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y); float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; 
    float px = 1.0 / s; float line1 = 0.5 * tall * 0.60; float3 c; if (p.y < line1) c = show(p, tall, px); else { float d = p.y - line1; float2 g = float2(p.x / (0.35 + d * 2.2), 1.0 / (0.10 + d)); float wet = 0.010 + 0.035 * fb3(g * float2(5.0, 7.0)); c = show(float2(p.x + (vn(float2(p.x * 40.0, d * 160.0)) - 0.5) * wet, line1 - d * 1.35 - wet), tall, px * 2.5) * mix(0.55, 0.18, smoothstep(0.0, 0.5, d)) * (0.65 + 0.35 * smoothstep(0.47, 0.44, max(abs(fract(g.x * 2.0) - 0.5), abs(fract(g.y * 1.2) - 0.5)))); }
    c += tone(0.5) * exp(-abs(p.y - line1) * 30.0) * (0.03 + 0.08 * loud); return done(soft(c * (1.7 + 0.8 * wow)), xy);
}
""",
    "crowd" to PAINT + """
uniform float wow;
uniform float2 figure;
float3 beam(float2 p, float2 o, float a, float wide, float3 ink, float smoke) { float2 v = p - o; float2 d = float2(sin(a), cos(a)); float x = dot(v, d); float y = abs(v.x * d.y - v.y * d.x); float w = 0.0045 + wide * max(0.0, x); float in1 = smoothstep(0.0, 0.03, x); return ink * in1 * (exp(-sq2(y / w)) * 0.55 + exp(-sq2(y / (w * 0.35))) * 0.45) * (0.35 + 1.1 * smoke) / (0.45 + 1.7 * max(0.0, x)); }
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y); float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; 
    float px = 1.0 / s; float low = tall * 0.5 - (0.52 + 0.10 * (tall - 1.0)); float wideS = min(size.x / s * 0.5, 0.86); float roof = -low * 0.0 - tall * 0.5 + 0.115 * tall; float smoke = fbm(p * 2.4 + float2(go * 0.12, -t * 0.03)); float fine = fb3(p * 8.0 + float2(go * 0.2, 3.0)); float hz = smoke * (0.6 + 0.8 * fine); float3 c = mix(float3(0.008, 0.008, 0.022), tone(0.3) * 0.13, smoothstep(-tall * 0.5, low, p.y) * hz) * (0.7 + 0.8 * loud);
    // The great screen: small lamps, a hundred to a side, with a picture that is the music
    float2 half1 = float2(wideS * 0.80, (low - roof) * 0.40); float2 m = float2(0.0, mix(roof, low, 0.52)); float2 q = (p - m) / half1; float bow = 1.0 + 0.10 * q.x * q.x; q.y /= bow; float cells = 74.0; float2 g = q * float2(cells, cells * half1.y / half1.x); float2 id = (floor(g) + 0.5) / float2(cells, cells * half1.y / half1.x); float dotR = length(fract(g) - 0.5); float fuzz = clamp(px * cells / half1.x, 0.0, 1.0); float led = mix(smoothstep(0.46, 0.24, dotR), 0.45, smoothstep(0.35, 0.9, fuzz)); float in1 = step(abs(q.x), 1.0) * step(abs(q.y), 1.0);
    float2 z = id * float2(half1.x / half1.y, 1.0); float r = length(z); float an = atan(z.x, -z.y); float around = abs(an) / 3.14159265; float lv = level(around); float edge = 0.44 + 0.05 * hit; float3 pic = float3(0.0); float ray = r - edge; float spoke = smoothstep(0.42, 0.30, abs(fract(around * 32.0) - 0.5)); pic += tone(around) * step(0.02, ray) * step(ray, 0.03 + 0.52 * lv) * spoke * (0.7 + 0.8 * smoothstep(0.0, 0.5, ray)); pic += tone(0.5) * exp(-abs(ray) * 38.0) * (0.5 + 0.9 * kick); float2 u = turn(id * 3.0, go * 0.10); float swirl = vein(float2(an * 1.4 + r * 2.5 - go * 0.5, r * 3.0 - go * 0.8)); pic += mix(tone(0.15), tone(0.85), swirl) * swirl * swirl * step(r, edge) * (0.30 + 1.1 * bass); pic += mix(tone(0.05), tone(0.35), 0.5 + 0.5 * id.x) * 0.16 * (0.4 + level(abs(id.x))) * step(edge, r) * (0.4 + 0.6 * step(id.y, 1.0 - 1.7 * level(abs(id.x)) + 0.0) * 0.0 + 0.6 * step(1.0 - 1.5 * level(abs(id.x)), id.y));
    c = mix(c, pic * led * 1.35 + float3(0.006), in1); float2 fr = abs(q) - 1.0; c += tone(0.5) * exp(-max(max(fr.x * half1.x, fr.y * half1.y), 0.0) * 9.0) * (1.0 - in1) * (0.05 + 0.18 * loud);
    // Steel towers and the bridge with the lamps
    float tw = abs(abs(p.x) - half1.x - 0.055); float steel = smoothstep(0.030, 0.027, tw) * step(roof - 0.03, p.y) * step(p.y, low); float2 st = float2(tw, fract((p.y - roof) / 0.055) - 0.5); float rods = max(smoothstep(0.022, 0.026, tw), smoothstep(0.10, 0.04, abs(abs(st.y) - tw / 0.055))); float br = abs(p.y - roof); float bridge = smoothstep(0.024, 0.021, br) * step(abs(p.x), half1.x + 0.085); float rods2 = max(smoothstep(0.016, 0.019, br), smoothstep(0.10, 0.04, abs(abs(fract(p.x / 0.045) - 0.5) - br / 0.045))); float3 iron = float3(0.055, 0.055, 0.075) + tone(0.5) * 0.10 * loud; c = mix(c, iron, max(steel * rods, bridge * rods2) * 0.9);
    // Moving heads above, others on the stage, all with a mind for the beat
    for (int i = 0; i < 8; i++) { float n = float(i); float side = (n - 3.5) / 3.5; float l = level(abs(side)); float a = mix(-side * 0.55 + 0.45 * sin(go * 0.55 + n * 0.8), side * 0.75 * sin(go * 0.4), figure.x) ; c += beam(p, float2(side * half1.x, roof + 0.02), a, 0.045, tone(abs(side)), hz) * (0.05 + 1.25 * l) * (1.0 - 0.35 * wow); float dl = length(p - float2(side * half1.x, roof + 0.022)); c += mix(tone(abs(side)), float3(1.0), 0.5) * 0.0011 / (dl + 0.005) * (0.4 + 1.6 * l); }
    for (int i = 0; i < 6; i++) { float n = float(i); float side = (n - 2.5) / 2.5; float l = level(0.2 + 0.7 * abs(side)); float a = 3.14159265 + side * 0.40 + 0.40 * sin(go * 0.47 + n * 1.9) * (1.0 - 0.5 * figure.y); c += beam(p, float2(side * half1.x * 1.1, low - 0.01), a, 0.030, tone(1.0 - abs(side)), hz) * (0.04 + 1.05 * l); }
    // The edge of the stage, a desk with someone at it, and fire at the drop
    float desk = smoothstep(0.115, 0.112, abs(p.x)) * smoothstep(low - 0.052, low - 0.049, p.y) * step(p.y, low); float2 dj = p - float2(0.006 * sin(go * 2.0), low - 0.092 - 0.008 * hit); float man = max(smoothstep(0.0165, 0.0145, length(dj * float2(1.1, 0.9))), smoothstep(0.036, 0.033, abs(dj.x)) * smoothstep(0.018, 0.024, dj.y) * step(dj.y, 0.06) * smoothstep(0.044, 0.034, length(float2(dj.x, (dj.y - 0.055))) - 0.004)); c = mix(c, float3(0.010, 0.010, 0.016), man); float dk = level(abs(floor(p.x / 0.0145) + 0.5) / 8.0); c = mix(c, float3(0.014) + tone(abs(p.x) * 7.0) * step(low - 0.046 + 0.040 * (1.0 - dk), p.y) * smoothstep(0.44, 0.34, abs(fract(p.x / 0.0145) - 0.5)) * 0.9, desk); c += tone(0.6) * exp(-abs(p.y - low) * 90.0) * step(abs(p.x), half1.x + 0.09) * (0.25 + 0.7 * loud);
    for (int i = 0; i < 4; i++) { float n = float(i); float side = (n < 1.5 ? -1.0 : 1.0) * (0.55 + 0.30 * mod(n, 2.0)); float2 v = p - float2(side * half1.x, low); float up = -v.y; float hgt = 0.05 + 0.75 * wow; float f = up / hgt; float w = 0.030 * (1.0 - f) + 0.020 * f; float flame = smoothstep(1.0, 0.0, f) * exp(-sq2((v.x + 0.02 * (vn(float2(up * 18.0 - t * 9.0, n)) - 0.5) * f * 3.0) / w)) * step(0.0, up) * (0.4 + fb3(float2(v.x * 30.0, up * 14.0 - t * 8.0))); c += mix(float3(1.0, 0.75, 0.35), float3(1.0, 0.30, 0.08), clamp(f, 0.0, 1.0)) * flame * wow * 1.35; }
    // Mist over the heads, lit by all of it
    float mist = smoothstep(low - 0.12, low + 0.06, p.y); c = mix(c, mix(tone(0.35), tone(0.75), 0.5 + 0.5 * sin(p.x * 3.0 + go * 0.2)) * (0.10 + 0.34 * loud + 0.18 * kick) * (0.45 + 0.9 * hz) * exp(-max(0.0, p.y - low) * 3.2), mist * 0.9); return done(soft(c * (1.65 + 0.7 * wow)), xy);
}
""",
    "creation" to PAINT + """
float smin(float a, float b, float k) { float h = max(k - abs(a - b), 0.0) / k; return min(a, b) - h * h * k * 0.25; }
float cap(float2 q, float2 a, float2 b, float ra, float rb) { float2 v = b - a; float2 w = q - a; float h = clamp(dot(w, v) / dot(v, v), 0.0, 1.0); h = h * h * (3.0 - 2.0 * h) * 0.5 + h * 0.5; return length(w - v * clamp(dot(w, v) / dot(v, v), 0.0, 1.0)) - mix(ra, rb, h); }
// How deep inside the dust a place is, more than 0 inside. One smooth body, so there is no seam where the parts meet.
float dust(float2 g, float k) {
    float2 w = float2(vn(g * 3.0 + 2.0) + 0.5 * vn(g * 6.5 + 1.0), vn(g * 3.0 + 19.0) + 0.5 * vn(g * 6.5 + 7.0)) - 0.75; float2 q = (g + w * 0.10) / k; float d = cap(q, float2(-0.30, 0.75), float2(-0.20, 0.10), 0.170, 0.105); d = smin(d, cap(q, float2(-0.20, 0.10), float2(-0.10, -0.42), 0.105, 0.080), 0.12); d = smin(d, cap(q, float2(-0.10, -0.42), float2(0.00, -0.62), 0.085, 0.050), 0.10); d = smin(d, cap(q, float2(0.02, 0.75), float2(0.13, 0.12), 0.120, 0.055), 0.14); d = smin(d, cap(q, float2(0.13, 0.12), float2(0.19, -0.14), 0.055, 0.080), 0.08); d = smin(d, cap(q, float2(0.26, 0.80), float2(0.33, 0.30), 0.100, 0.036), 0.14); d = smin(d, cap(q, float2(0.33, 0.30), float2(0.38, 0.18), 0.036, 0.050), 0.06); d = smin(d, 0.66 - 0.05 * sin(q.x * 5.0 + 1.0) - q.y, 0.22); return -d * k + (fb3(g * 9.0 + 4.0) - 0.5) * 0.085 + (vn(g * 38.0) - 0.5) * 0.010;
}
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y); float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; 
    float2 g = p * (1.0 - 0.03 * sin(go * 0.04)) + float2(0.02 * sin(go * 0.03), 0.0); float k = tall > 1.3 ? 1.0 : 0.62; g += 0.004 * float2(sin(go * 0.2 + g.y * 9.0), cos(go * 0.17 + g.x * 9.0)); float px = 1.0 / s; float d = dust(g, k); float2 sun = normalize(float2(0.60, -0.80)); float l = level(clamp(0.5 - g.y * 0.55, 0.0, 1.0));
    float3 blue = mix(float3(0.055, 0.150, 0.360), tone(0.0), 0.22); float3 gold = mix(float3(0.95, 0.56, 0.24), tone(0.6), 0.25); float3 rust = float3(0.30, 0.095, 0.050);
    // Far gas: thin blue veils with darker lanes, and stars of many sizes behind them
    float2 w = float2(fb3(p * 2.2), fb3(p * 2.2 + 5.0)); float haze = fbm(p * 1.5 + 1.1 * w + 11.0); float veil = vein(p * 1.8 + 1.4 * w + float2(go * 0.01, 0.0)); float3 c = mix(float3(0.010, 0.016, 0.045), blue, smoothstep(0.28, 0.80, haze) * (0.55 + 0.45 * loud)) + blue * veil * veil * 0.50 * (0.4 + 0.9 * bass) + float3(0.30, 0.10, 0.14) * smoothstep(0.55, 0.85, fbm(p * 1.9 + 30.0)) * 0.25; float cover = smoothstep(-0.030, 0.045, d); c += (stars(p, 9.0, 0.80) * 0.9 + stars(p + 3.0, 22.0, 0.78) * 0.55 + stars(p + 8.0, 52.0, 0.74) * 0.38) * (1.0 - 0.9 * cover);
    // Gas boiling off the side that faces the young stars
    float off = max(0.0, -d); float lee = dust(g - sun * 0.05, k); float faces = smoothstep(-0.01, 0.07, lee - d); float steam = vein(float2(dot(g, sun) * 7.0 - go * 0.12, dot(g, float2(-sun.y, sun.x)) * 13.0) + w); c += mix(blue * 2.4, float3(0.62, 0.82, 1.0), 0.35) * exp(-off * 24.0) * faces * (0.10 + 0.75 * steam) * (0.35 + 0.9 * l) * (1.0 - cover);
    if (d > -0.05) {
        // Light has to come through the dust in front of it: four steps towards the lamp add up what is in the way
        float dark = 0.0; float x = 0.016; for (int i = 0; i < 4; i++) { dark += max(0.0, dust(g + sun * x, k)) * (0.55 + 0.2 * float(i)); x *= 2.05; } float day = exp(-dark * 7.5); float2 e = float2(0.010, 0.0); float2 slope = float2(dust(g + e.xy, k) - d, dust(g + e.yx, k) - d) / 0.010; float turnTo = clamp(0.5 - 0.5 * dot(slope, sun) * 0.8, 0.0, 1.0);
        float2 grain = g + 0.05 * (float2(fb3(g * 6.0), fb3(g * 6.0 + 9.0)) - 0.5); float rope = vein(float2(grain.x * 15.0 + 3.0 * w.x, grain.y * 5.5)); float fine = vein(grain * 24.0 + w * 3.0); float3 body = mix(rust * 0.55, rust * 1.5, turnTo); body = mix(body, gold, day * (0.35 + 0.65 * turnTo)); body *= 0.30 + 0.95 * rope * (0.55 + 0.75 * fine); body *= 0.45 + 0.85 * day; body += gold * day * turnTo * rope * rope * 0.35; body *= 0.55 + 0.85 * l + 0.12 * kick; float lip = exp(-abs(d - 0.012) * 85.0) * faces; body += mix(gold, float3(1.0, 0.93, 0.80), 0.6) * lip * (0.25 + 0.70 * l + 0.25 * kick) * (0.4 + 0.8 * steam); c = mix(c, body, smoothstep(-0.012, 0.030, d));
    }
    // Young stars in the tips, red through the dust, and a few big ones with the six points of a mirror telescope
    for (int i = 0; i < 9; i++) { float n = float(i); float2 o = i == 0 ? float2(0.00, -0.615) * k : (i == 1 ? float2(0.195, -0.155) * k : (i == 2 ? float2(0.385, 0.165) * k : float2(hash(float2(n, 2.0)) - 0.5, (hash(float2(n, 5.0)) - 0.62) * tall) * 0.88)); float2 v = p - o; float r = length(v); float l2 = level(fract(n * 0.19)); if (i < 3) c += float3(1.0, 0.30, 0.13) * (exp(-r * 30.0) * (0.18 + 0.60 * kick) + 0.0010 / (r + 0.006)) * (0.6 + l2); else { float spike = 0.0; for (int j = 0; j < 3; j++) { float2 u = turn(v, float(j) * 1.0471976); spike += exp(-abs(u.x) / (px * 0.8 + 0.0005)) * exp(-abs(u.y) * (24.0 + 9.0 * n)); } c += mix(float3(1.0, 0.86, 0.66), float3(0.70, 0.84, 1.0), step(0.55, hash(float2(n, 8.0)))) * (spike * 0.75 + exp(-r * r * 40000.0) * 2.0 + 0.00055 / (r + 0.004)) * (0.25 + 1.3 * l2) * (1.0 - 0.5 * cover); } }
    return done(soft(c * 1.75), xy);
}
""",
    "pillars" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float side = smoothstep(-0.45, 0.45, p.x + 0.25 * (fbm(p * 1.4 + 3.0) - 0.5)); float n = fbm(p * 2.0 + float2(go * 0.03, 4.0)); float n2 = fbm(p * 4.6 - float2(go * 0.05, 1.0) + n); float3 red = mix(float3(1.0, 0.10, 0.10), tone(1.0), 0.6); float3 blue = mix(float3(0.16, 0.24, 1.0), tone(0.0), 0.6); float3 ink = mix(red, blue, side); float r = length(p * float2(1.0, 0.85));
    // Smoke that takes the colour of the lights, and a polished floor that keeps a little of it
    float3 c = float3(0.012, 0.010, 0.026) + ink * exp(-r * 2.6) * (0.16 + 0.34 * loud + 0.20 * kick) * (0.45 + 1.1 * n); c += ink * pow(n2, 3.0) * exp(-r * 1.4) * (0.35 + 0.9 * bass); float a = atan(p.y, p.x); c += ink * exp(-abs(r - 0.42) * 7.0) * level(abs(a) / 3.1416) * 0.24;
    float2 g = p * 7.0 + float2(go * 0.05, -go * 0.10); float2 i = floor(g); float2 u = g - i - 0.5 - 0.5 * (float2(hash(i + 1.0), hash(i + 2.0)) - 0.5); float h = hash(i + 7.0); c += ink * step(0.72, h) * smoothstep(0.20 * h, 0.0, length(u)) * (0.05 + 0.5 * level(fract(h * 9.0))); return done(soft(c), xy);
}
""",
    "hologram" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float3 c = mix(float3(0.006, 0.008, 0.024), float3(0.012, 0.014, 0.040), y); float n = fbm(p * 1.7 + float2(go * 0.02, 3.0)); c += tone(0.0) * exp(-length((p - float2(-0.20, 0.20)) * float2(1.0, 1.6)) * 3.6) * (0.05 + 0.20 * bass) + tone(1.0) * exp(-length((p - float2(0.10, -0.05)) * float2(1.0, 1.4)) * 3.0) * (0.07 + 0.20 * loud + 0.08 * kick); c += mix(tone(0.1), tone(0.9), n) * pow(n, 3.0) * 0.12;
    // Fine dust in the beam
    c += stars(p + float2(0.0, -go * 0.012), 20.0, 0.80) * mix(tone(0.1), tone(1.0), vn(p * 3.0)) * 0.7 * exp(-length(p) * 1.4); float scan = 0.94 + 0.06 * sin(xy.y / s * 900.0); return done(soft(c * scan), xy);
}
""",
    "drum" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float hz = 0.02; float3 c = mix(float3(0.006, 0.012, 0.012), float3(0.050, 0.070, 0.066), smoothstep(0.0, 0.6, y)); float d = max(p.y - hz + 0.12, 0.0); float2 q = p.y > hz - 0.12 ? float2(p.x / (0.35 + d), 1.6 / (0.30 + d)) : p * 1.8; float n = fbm(q * 1.5 + float2(go * 0.03, -go * 0.04)); float n2 = fbm(q * 3.8 + n * 2.0 + 9.0); float mist = smoothstep(0.35, 0.80, n) * (0.4 + 0.9 * n2); c += float3(0.20, 0.27, 0.26) * mist * (0.30 + 0.9 * smoothstep(0.35, 0.8, y)) * (0.7 + 0.5 * loud); c += tone(0.0) * exp(-length((p - float2(0.0, -0.10)) * float2(0.8, 1.6)) * 4.0) * (0.10 + 0.36 * bass); c += tone(1.0) * exp(-length((p - float2(0.0, 0.32)) * float2(1.0, 2.0)) * 4.5) * (0.06 + 0.22 * kick) * (0.3 + n2);
    // Out of focus lights and grains of ash
    for (int k = 0; k < 2; k++) { float m = float(k); float2 g = p * (4.0 + 7.0 * m) + float2(m * 3.0, -go * (0.05 + 0.03 * m)); float2 i = floor(g); float2 u = g - i - 0.5 - 0.6 * (float2(hash(i + 1.0), hash(i + 2.0)) - 0.5); float h = hash(i + 5.0 + m); c += mix(tone(0.0), float3(0.6), 0.6) * step(0.74, h) * smoothstep(0.11, 0.08, length(u)) * (0.02 + 0.16 * level(fract(h * 8.0))); }
    c *= 1.0 - 0.55 * exp(-length((p - float2(0.0, 0.34)) * float2(1.3, 5.0)) * 3.0); return done(soft(c * 1.2), xy);
}
""",
    "palace" to PAINT + """
uniform float ground;
float3 sandy(float2 p, float g) { float2 b = float2(p.x * 60.0, p.y * 130.0); float2 i = floor(float2(b.x + 0.5 * mod(floor(b.y), 2.0), b.y)); return float3(0.80, 0.52, 0.32) * (0.80 + 0.22 * hash(i) + 0.16 * (vn(p * 300.0) - 0.5)) * g; }
// The palace from in front; v is the height above its terrace
float3 hall(float2 p, float2 q) {
    float x = abs(p.x); float v = p.y; float3 glow1 = float3(1.0, 0.62, 0.22); float up = smoothstep(-0.02, 0.60, v);
    float3 c = mix(float3(0.060, 0.170, 0.420), float3(0.008, 0.024, 0.110), up); float wisp = fbm(float2(p.x * 1.4 + go * 0.010, v * 5.0 - p.x * 1.2)); c += float3(0.12, 0.20, 0.38) * smoothstep(0.50, 0.78, wisp) * (0.6 + 0.7 * loud); c += stars(p + 3.0, 26.0, 0.82) * up * 0.8; c += glow1 * exp(-max(v, 0.0) * 9.0) * 0.16 * (0.6 + bass);
    float mid = step(x, 0.170); float top = mid > 0.5 ? 0.255 : 0.165; float wall = step(v, top);
    // Towers with domes at the corners of the middle and further out
    for (int k = 0; k < 3; k++) { float at1 = k == 0 ? 0.145 : 0.185 + 0.33 * float(k); float dx = x - at1; float t0 = k == 0 ? 0.255 : 0.165; float dome = length(float2(dx, (v - t0 - 0.030) * 0.92)); if (dome < 0.027 && v > t0 + 0.028) c = mix(sandy(p, 1.0) * 1.1, glow1, 0.25) * (0.35 + 0.75 * smoothstep(0.03, -0.02, dx * sign(p.x) * 0.6 + (v - t0 - 0.05))); if (abs(dx) < 0.0016 && v > t0 + 0.05 && v < t0 + 0.075) c = float3(1.0, 0.8, 0.4); if (abs(dx) < 0.030 && v > t0 + 0.023 && v < t0 + 0.029) c = sandy(p, 0.9); if (abs(dx) < 0.025 && v > t0 && v < t0 + 0.024) { float u = abs(fract(dx * 62.0) - 0.5); c = u > 0.30 ? sandy(p, 0.75) : glow1 * (0.35 + 0.7 * level(0.2 + 0.3 * float(k))); } }
    if (wall > 0.5 && v > -0.001) {
        float many = mid > 0.5 ? 0.112 : 0.0735; float cell = floor(p.x / many + 0.5); float u = p.x - cell * many; float half1 = many * 0.34; float spring = mid > 0.5 ? 0.120 : 0.082; float l = level(clamp(abs(cell) / (mid > 0.5 ? 3.0 : 9.0), 0.0, 1.0)); float a = abs(u) / half1;
        c = sandy(p, 0.30 + 0.55 * exp(-v * 5.0) + 0.18 * l); c += glow1 * 0.40 * exp(-abs(abs(u) - many * 0.5) * 90.0) * exp(-v * 9.0) * (0.5 + 1.2 * l);
        // Pointed arches with scalloped edges, and a second smaller one within
        float crown = spring + half1 * 1.05 * sqrt(max(0.0, 1.0 - pow(min(a, 1.0), 1.7))) + 0.0022 * abs(sin(a * 14.0)); float frame = many * 0.44; float box = step(abs(u), frame) * step(v, spring + half1 * 1.45); if (box > 0.5) { c = sandy(p, 0.62 + 0.45 * l) + glow1 * 0.12; float2 t = fract(float2(u, v) * 110.0) - 0.5; c *= 0.88 + 0.20 * smoothstep(0.30, 0.22, abs(length(t) - 0.22)); float edge = min(frame - abs(u), spring + half1 * 1.45 - v); c *= 0.72 + 0.35 * smoothstep(0.0, 0.0025, edge); }
        if (a < 1.0 && v < crown) { float deep = crown - v; float a2 = abs(u) / (half1 * 0.62); float in2 = step(a2, 1.0) * step(v, spring * 0.80 + half1 * 0.62 * sqrt(max(0.0, 1.0 - a2 * a2))); float lamp = exp(-length(float2(u, v - spring * 0.70)) * 38.0); c = mix(float3(0.92, 0.44, 0.12), float3(1.0, 0.72, 0.34), exp(-v * 16.0)) * (0.40 + 0.75 * l) * (0.60 + 0.4 * smoothstep(0.0, 0.012, deep)); float2 jali = abs(fract(turn(float2(u, v), 0.785) * 120.0) - 0.5); if (in2 > 0.5) c = mix(float3(0.50, 0.18, 0.05), float3(1.0, 0.80, 0.45), smoothstep(0.10, 0.22, min(jali.x, jali.y))) * (0.45 + 0.9 * l); c += float3(1.0, 0.85, 0.55) * lamp * (0.6 + 1.0 * l + 0.4 * kick); }
        // Cornice, brackets and battlements
        float d = top - v; if (d < 0.026) { c = sandy(p, 0.55) + glow1 * 0.10 * l; if (d > 0.012 && d < 0.020) c *= 0.55 + 0.6 * step(0.5, fract(p.x * 90.0)); if (d > 0.020 && d < 0.023) c *= 1.5; if (d < 0.009) { float m = abs(fract(p.x * 62.0) - 0.5); if (d < 0.0085 * smoothstep(0.10, 0.42, m)) c = mix(float3(0.060, 0.170, 0.420), c, 0.12); } }
        if (d > 0.026 && d < 0.052 && mid < 0.5) c *= 0.80 + 0.12 * step(0.35, abs(fract(p.x * 27.0) - 0.5));
    }
    return c;
}
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float v = ground - p.y; float3 c; float edge = -0.034; float3 warm = float3(1.0, 0.62, 0.24);
    if (v > edge) { c = hall(float2(p.x, max(v, 0.0)), xy); if (v < 0.0) { float2 t = float2(fract(p.x * 46.0) - 0.5, (v - edge) / 0.034 * 1.0 - 0.5); float post = step(0.44, abs(fract(p.x * 5.75) - 0.5)); float hole = step(abs(length(t) - 0.33), 0.09) + step(abs(abs(t.x) - abs(t.y)), 0.07); c = post > 0.5 || abs(t.y) > 0.40 || hole > 0.5 ? sandy(p, 0.62) + warm * 0.10 : float3(0.10, 0.07, 0.07); } }
    else {
        float d = edge - v; float z = 1.0 / (d + 0.10); float wave = vn(float2(p.x * z * 5.0, z * 9.0 + go * 0.5)) + 0.5 * vn(float2(p.x * z * 13.0 + go * 0.4, z * 24.0 - go * 0.7)) - 0.75; float2 m = float2(p.x + wave * 0.020 * (0.4 + d * 2.0), d * 0.92 + wave * 0.030 * (0.3 + d * 2.0)); c = hall(m, xy) * float3(0.40, 0.55, 0.60) * exp(-d * 0.8) + float3(0.004, 0.050, 0.062); c += float3(0.10, 0.36, 0.40) * pow(clamp(wave + 0.55, 0.0, 1.0), 4.0) * (0.25 + 0.7 * bass);
        // The causeway down the middle, wider as it comes near
        float road = 0.055 + d * 0.42; float rail = road + 0.010 + 0.05 * d; float x = abs(p.x); if (x < rail) { float2 t = float2(p.x * z, z * 2.2 + 0.0); float2 g = fract(t * 5.0) - 0.5; float2 i = floor(t * 5.0); c = sandy(t * 0.12, 0.42) * (0.75 + 0.30 * hash(i)) * (0.70 + 0.30 * smoothstep(0.5, 0.44, max(abs(g.x), abs(g.y)))); c = mix(c, float3(0.09, 0.07, 0.07), step(max(abs(g.x), abs(g.y)), 0.17) * 0.8); c += warm * exp(-d * 5.0) * 0.45 + warm * 0.30 * exp(-(rail - x) * 26.0) * (0.3 + 0.8 * level(clamp(d * 1.6, 0.0, 1.0))); if (x > road) { float post = step(0.5, fract(z * 9.0)); c = sandy(p, 0.85) * (0.65 + 0.35 * post) + warm * 0.10; } } }
    return done(soft(c * 1.45), xy);
}
""",
    "prisms" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float r = length(p * float2(0.9, 0.7) - float2(-0.04, -0.12)); float3 c = mix(float3(0.86, 0.85, 0.88), float3(0.46, 0.45, 0.53), smoothstep(0.10, 0.95, r)); float n = fbm(p * 2.2 + go * 0.02); float n2 = fbm(p * 2.6 + 7.0 - go * 0.015); c = mix(c, tone(n * 1.3 - 0.15), 0.04 + 0.08 * loud);
    // Coloured light thrown on the paper, and the soft shadow underneath
    float2 o = p - float2(0.02, 0.40); float fall = exp(-dot(o * float2(1.5, 3.0), o * float2(1.5, 3.0)) * 2.2); c *= 1.0 - 0.30 * fall; for (int k = 0; k < 3; k++) { float m = float(k); float2 q = turn(p, 0.5 + m * 0.7) + float2(m * 0.37, m * 0.21); float band = vein(q * float2(3.0, 1.2) + go * 0.03 + m * 5.0); c += (tone(fract(m * 0.37 + n2)) - 0.45) * pow(band, 3.0) * (0.05 + 0.34 * level(0.15 + 0.35 * m)); }
    c *= 0.985 + 0.03 * vn(xy * 0.9); return done(c, xy);
}
""",
    "strands" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float3 c = mix(float3(0.150, 0.115, 0.185), float3(0.055, 0.040, 0.082), smoothstep(0.0, 0.95, length(p - float2(-0.15, -0.25 * tall)))); float n = fbm(p * 1.3 + go * 0.015); c *= 0.85 + 0.35 * n; c += mix(tone(0.1), tone(0.9), n) * exp(-length(p) * 2.4) * (0.02 + 0.13 * loud + 0.06 * kick); float2 g = p * 16.0 + float2(go * 0.02, -go * 0.03); float2 i = floor(g); float2 u = g - i - 0.5 - 0.6 * (float2(hash(i + 1.0), hash(i + 2.0)) - 0.5); float h = hash(i + 4.0); c += mix(tone(0.0), tone(1.0), h) * step(0.86, h) * exp(-dot(u, u) * 160.0) * (0.15 + 0.9 * level(fract(h * 9.0))); return done(soft(c * 1.15), xy);
}
""",
    "comets" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float n = fbm(p * 1.8 + float2(go * 0.03, 1.0)); float n2 = fbm(p * 3.6 + n * 2.0 - go * 0.03); float3 c = float3(0.004, 0.006, 0.010) + tone(0.0) * pow(n, 3.0) * exp(-length(p + float2(0.18, 0.05)) * 2.6) * (0.25 + 0.8 * bass) + tone(1.0) * pow(n2, 3.0) * exp(-length(p - float2(0.12, 0.10)) * 2.8) * (0.22 + 0.7 * loud);
    for (int k = 0; k < 2; k++) { float m = float(k); float2 g = p * (3.4 + 4.0 * m) + float2(m * 3.0 + go * 0.05, -go * 0.02); float2 i = floor(g); float2 u = g - i - 0.5 - 0.6 * (float2(hash(i + 1.0), hash(i + 2.0)) - 0.5); float h = hash(i + 5.0 + m); c += mix(tone(0.0), tone(1.0), step(0.5, fract(h * 17.0))) * step(0.66, h) * smoothstep(0.26 * h, 0.04, length(u)) * (0.02 + 0.22 * level(fract(h * 8.0))); } return done(soft(c), xy);
}
""",
    "jellyfish" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float floor1 = 0.36 * tall; float3 c = mix(float3(0.030, 0.150, 0.320), float3(0.006, 0.030, 0.090), smoothstep(0.0, 0.85, y)); float2 o = float2(0.10, -0.62 * tall); float2 v = p - o; float a = atan(v.x, v.y); float ray = pow(vn(float2(a * 13.0 + 3.0, go * 0.10)), 2.0) + 0.6 * pow(vn(float2(a * 31.0, go * 0.13 + 7.0)), 3.0); c += float3(0.20, 0.52, 0.78) * ray * exp(-length(v) / tall * 1.35) * (0.45 + 0.8 * level(clamp(0.5 + a * 0.9, 0.0, 1.0)));
    c += float3(0.16, 0.46, 0.70) * exp(-length(v * float2(1.2, 1.0)) * 2.2 / tall) * (0.5 + 0.3 * kick); float haze = fbm(p * float2(2.0, 3.0) + float2(go * 0.02, 0.0)); c += float3(0.03, 0.11, 0.18) * haze;
    // Hills of coral far away, each a little darker
    for (int k = 0; k < 3; k++) { float n = float(k); float top = floor1 - 0.15 + 0.075 * n - 0.16 * (fbm(float2(p.x * (2.4 + n) + n * 7.0, n * 3.0)) - 0.4) - 0.10 * smoothstep(0.22, 0.60, abs(p.x)) - 0.018 * vn(float2(p.x * 40.0, n)); float in1 = smoothstep(-0.004, 0.006, p.y - top); float3 rock = mix(float3(0.035, 0.150, 0.250), float3(0.010, 0.040, 0.075), n * 0.5) * (0.55 + 0.9 * fbm(p * (16.0 - 3.0 * n))); float bloom = smoothstep(0.50, 0.78, fbm(p * (15.0 - 3.0 * n) + n * 9.0)); rock = mix(rock, mix(tone(0.8), tone(1.0), vn(p * 9.0)) * 0.42, bloom * 0.45 * (0.5 + level(clamp(abs(p.x) * 2.0, 0.0, 1.0)))); c = mix(c, rock, in1); }
    float sand = smoothstep(0.0, 0.05, p.y - floor1 - 0.03 - 0.03 * sin(p.x * 5.0)); float net1 = vein(float2(p.x * 7.0 / (0.3 + (p.y - floor1)), (p.y - floor1) * 22.0) * 0.6 + go * 0.05); float3 bed = float3(0.10, 0.25, 0.36) * (0.7 + 0.4 * vn(p * 90.0)) + float3(0.30, 0.65, 0.80) * pow(net1, 4.0) * (0.35 + 0.6 * bass); c = mix(c, bed * exp(-abs(p.x) * 1.4), sand * 0.85);
    float2 g = p * 15.0 + float2(sin(go * 0.1) * 0.6, go * 0.10); float2 i = floor(g); float2 u = g - i - 0.5 - 0.6 * (float2(hash(i + 1.0), hash(i + 2.0)) - 0.5); float h = hash(i + 4.0); c += float3(0.6, 0.85, 1.0) * step(0.80, h) * exp(-dot(u, u) * 90.0) * (0.12 + 0.9 * level(fract(h * 9.0))); return done(soft(c * 1.3), xy);
}
""",
    "river" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float up = size.y > size.x ? 1.0 : 0.0; p = turn(p, -1.05 * up) * mix(0.95, 0.80, up); float x = p.x; float3 c = float3(0.002, 0.003, 0.008); float px = max(1.0, s / 900.0); float away = smoothstep(-0.75, 1.0, x);
    // Three streams of dust: tight and bright where they start, and scattered further on
    for (int i = 0; i < 4; i++) { float n = float(i); float l = level(0.05 + 0.30 * n); float y = (0.17 + 0.09 * l) * sin(x * (3.1 + 0.35 * n) + n * 1.75 + go * 0.13) + 0.05 * sin(x * 6.7 - n * 2.0 + go * 0.21) + 0.05 * (n - 1.5) * away; float wob = fb3(float2(x * 3.0 - go * 0.25, p.y * 4.0 + n * 7.0)) - 0.5; float wide = (0.006 + 0.150 * away * away * (0.7 + 0.8 * l) + 0.020 * vn(float2(x * 5.0 - go * 0.3, n * 9.0))); float d = p.y - y - wob * 0.16 * away; float dens = exp(-pow(abs(d) / wide, 1.25)); float skirt = exp(-max(d, 0.0) * (15.0 - 8.0 * away)) * step(0.0, d) * 0.16 * (0.4 + vn(float2(x * 26.0 - go * 0.5, n)));
        float3 ink = mix(tone(0.15 * n), tone(0.45 + 0.12 * n), smoothstep(-0.45, 0.25, x)); ink = mix(ink, tone(1.0), smoothstep(0.15, 0.85, x + 0.25 * wob)); float2 along = turn(p, -atan(cos(x * 3.1 + n * 1.75 + go * 0.13) * 0.5)); float2 g = along * float2(150.0, 330.0) / px * (1.0 / 1.0) - float2(go * 6.0, 0.0); float2 id = floor(g + n * 41.0); float2 u = fract(g + n * 41.0) - 0.5; float h = hash(id); float bead = exp(-dot(u, u) * 7.0) * step(1.0 - clamp((dens * 0.62 + skirt) * (0.75 + 0.7 * l), 0.0, 0.92), h) * (0.35 + 1.1 * fract(h * 37.0)); c += ink * bead * (0.75 + 1.1 * l + 0.4 * kick); c += mix(ink, float3(1.0), 0.45) * exp(-abs(d) / (0.006 + 0.05 * away)) * (1.0 - 0.80 * away) * (0.22 + 0.75 * l + 0.25 * kick); c += ink * dens * 0.055 * (0.5 + l); }
    c += stars(p + 3.0, 9.0, 0.86) * 0.9 + stars(p, 30.0, 0.90) * 0.35; return done(soft(c * 1.35), xy);
}
""",
    "plume" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float3 c = float3(0.0); float px = max(1.0, s / 900.0);
    // Two clouds of sparks, one in each colour, that twist round each other. The nearest one is out of focus.
    for (int k = 0; k < 3; k++) { float n = float(k); float near1 = k == 2 ? 1.0 : 0.0; float2 q = p * (1.15 - 0.35 * near1) + float2(n * 3.7, n * 1.9); float2 w = float2(fb3(q * 1.2 + go * 0.045), fb3(q * 1.2 + 6.0 - go * 0.035)); float2 z = q + 1.55 * w; float2 w2 = float2(vn(z * 2.1 + 2.0 - go * 0.05), vn(z * 2.1 + 8.0)); z += 0.62 * w2; float gate = smoothstep(0.50, 0.68, fbm(q * 0.95 + w * 1.3 + 13.0 + n * 5.0)); float a = vn(z * 2.3 + 4.0); float b = vn(z * 5.2 + 11.0); float fold = pow(1.0 - abs(a * 2.0 - 1.0), 10.0); float thread = pow(1.0 - abs(b * 2.0 - 1.0), 18.0); float l = level(0.10 + 0.35 * n); float strong = (fold * (0.55 + 1.2 * l) + thread * 0.55 * (0.4 + 1.3 * level(0.8))) * gate; float3 ink = mix(tone(0.0), tone(1.0), k == 1 ? smoothstep(0.35, 0.65, w.x) : (k == 0 ? smoothstep(0.62, 0.38, w.y) : w2.x));
        if (k == 2) { c += ink * (fold * 0.55 + thread * 0.2 + 0.10 * a * gate) * gate * (0.35 + 0.9 * l) * 0.75; } else {
            // Beads on strings: points along the lines of equal height
            float lines = 26.0 + 16.0 * n; float row = a * lines; float2 g = float2(b * 60.0 + go * 0.4, row); float2 id = floor(g); float2 u = fract(g) - 0.5; float bead = exp(-u.y * u.y * 30.0) * exp(-u.x * u.x * 9.0) * step(0.35, hash(id + n * 9.0)); float grain = step(1.0 - (0.10 + 0.55 * strong), hash(floor(xy / px / 1.7) + n * 3.0)) * hash(floor(xy / px / 1.7) + 9.0); c += ink * gate * (bead * (0.25 + 0.9 * l) * (0.25 + fold + 0.6 * thread) + grain * 0.55 * (0.5 + l)); c += mix(ink, float3(1.0), clamp(strong * 0.75 - 0.2, 0.0, 0.85)) * strong * (0.55 + 0.45 * kick); c += ink * gate * 0.028; } }
    return done(soft(c * 1.55), xy);
}
""",
    "folds" to PAINT + """
float sheet(float2 q) { float2 w = float2(vn(q * 1.1 + go * 0.04), vn(q * 1.1 + 5.3 - go * 0.03)); float2 z = q + 1.7 * w; float2 w2 = float2(vn(z * 1.3 + 1.7), vn(z * 1.3 + 8.1 + go * 0.03)); return vn(z * 1.15 + 1.5 * w2) * 0.62 + vn(z * 2.6 + w2 * 1.4 + 3.0) * 0.28 + vn(z * 6.0 + 9.0) * 0.10; }
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float2 q = p * 1.45 + float2(go * 0.016, 0.0); float e = 0.006; float h = sheet(q); float hx = sheet(q + float2(e, 0.0)); float hy = sheet(q + float2(0.0, e)); float2 d = float2(hx - h, hy - h) / e; float3 nrm = normalize(float3(-d * (0.75 + 0.45 * bass), 1.0)); float l = level(clamp(h * 1.6 - 0.3, 0.0, 1.0));
    // Thin skin: its colour depends on the way it leans, like that of a soap film
    float film = dot(nrm, normalize(float3(0.5, -0.7, 0.55))); float lean = length(d); float3 cool = tone(0.0); float3 rose = tone(0.5); float3 ember = tone(1.0); float band = fract(h * 3.2 + film * 0.55 + go * 0.010); float3 ink = mix(cool, rose, smoothstep(0.15, 0.55, band)); ink = mix(ink, ember, smoothstep(0.60, 0.80, band) * 0.75); ink = mix(ink, cool, smoothstep(0.84, 1.0, band)); float day = clamp(film, 0.0, 1.0); float edge = pow(1.0 - nrm.z, 1.5); float gleam = pow(clamp(dot(nrm, normalize(float3(0.30, -0.45, 1.0))), 0.0, 1.0), 38.0);
    float3 c = ink * (0.055 + 0.85 * day * day) * (0.55 + 1.0 * l + 0.2 * kick) + mix(ink, float3(1.0), 0.30) * edge * (0.50 + 0.9 * l) + float3(1.0, 0.95, 1.0) * gleam * 0.30; c *= 0.40 + 0.85 * smoothstep(0.22, 0.60, h);
    // Combed lines in the hollows, and beads of light over the crests
    float comb = 0.5 + 0.5 * cos(h * 330.0); c *= 1.0 - 0.28 * comb * smoothstep(0.55, 0.30, h); float2 g = turn(q, 0.5) * 46.0 + d * 0.9; float2 id = floor(g); float2 u = fract(g) - 0.5; float r = hash(id); float zone = smoothstep(0.46, 0.60, vn(q * 1.8 + 21.0)); float bead = exp(-dot(u, u) * (34.0 - 14.0 * l)) * step(0.22, r) * zone; c += mix(cool, float3(1.0), 0.55) * bead * (0.18 + 1.25 * level(fract(r * 7.0))) * (0.4 + day);
    // Hot seams where the folds meet
    float seam = pow(1.0 - abs(vn(q * 1.6 + 1.4 * float2(vn(q * 1.3 + 2.0), vn(q * 1.3 + 7.0)) + 31.0) * 2.0 - 1.0), 80.0); c += mix(ember, float3(1.0, 0.92, 0.75), 0.45) * seam * (0.10 + 1.3 * kick + 0.3 * loud); return done(soft(c * 1.7), xy);
}
""",
    "threads" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float up = size.y > size.x ? 1.0 : 0.0; p = turn(p, -0.62 * up) * mix(0.92, 0.72, up); float x = p.x; float3 c = float3(0.0); float px = 1.0 / s;
    float tall1 = 1.0 + 0.9 * up; float mid1 = 0.125 * tall1 * sin(x * 3.6 - go * 0.25) + 0.06 * sin(x * 6.4 + 1.0 + go * 0.17); float veil = 0.0; float under = exp(-abs(p.y - mid1) * 5.0);
    for (int i = 0; i < 34; i++) { float n = float(i) / 33.0; float l = level(n); float m1 = n * 2.0 - 1.0; float open = tall1 * 0.05 + tall1 * 0.115 * (0.5 + 0.5 * sin(x * 2.5 + 1.7 + go * 0.11)) + 0.05 * l; float y = mid1 + m1 * open + tall1 * (0.022 + 0.055 * l) * sin(x * (4.6 + 1.7 * n) + n * 5.0 + go * (0.35 + 0.25 * n)) + 0.05 * m1 * sin(x * 7.0 - go * 0.4 + n * 3.0) * exp(-pow((x + 0.35) * 5.0, 2.0)); float slope = (0.022 + 0.055 * l) * (4.6 + 1.7 * n) * cos(x * (4.6 + 1.7 * n) + n * 5.0 + go * (0.35 + 0.25 * n)) + 0.45 * cos(x * 3.6 - go * 0.25); float d = abs(p.y - y) / sqrt(1.0 + slope * slope); float three = float(i - (i / 3) * 3); float3 ink = mix(tone(0.0), tone(1.0), clamp(n * 0.9 + 0.35 * sin(x * 2.0 + go * 0.1), 0.0, 1.0)); float line = exp(-d / (px * 0.85 + 0.0009)); float halo = exp(-d * 95.0) * 0.11;
        float dash; if (three > 1.5) { float f = fract(x * 52.0 + go * 1.4 + n * 7.0) - 0.5; dash = exp(-f * f * 28.0) * 1.8; } else { dash = 0.40 + 0.75 * pow(vn(float2(x * 7.0 - go * (0.8 + n), n * 50.0)), 1.5); } c += mix(ink, float3(1.0), 0.30 * line) * (line * dash * (0.40 + 1.35 * l) + halo * (0.35 + 1.3 * l) + exp(-d * 24.0) * 0.012 * (0.4 + l)); }
    c += mix(tone(0.0), tone(1.0), 0.5 + 0.7 * x) * under * 0.05 * (0.6 + bass + kick); float2 g = p * 26.0 + float2(go * 0.4, 0.0); float2 id = floor(g); float2 u = g - id - 0.5; float h = hash(id); c += mix(tone(0.0), tone(1.0), fract(h * 9.0)) * step(0.90, h) * smoothstep(0.24, 0.10, length(u)) * smoothstep(0.30, 0.08, abs(p.y - mid1)) * smoothstep(0.10, 0.55, abs(x)) * (0.12 + 0.9 * hat + 0.4 * loud); return done(soft(c * 1.7), xy);
}
""",
    "glass" to PAINT + """
float3 h3(float3 p) { p = fract(p * float3(0.1031, 0.1030, 0.0973)); p += dot(p, p.yxz + 33.33); return fract((p.xxy + p.yxx) * p.zyx); }
float3 cells(float3 p) { float3 i = floor(p); float3 f = p - i; float a = 9.0; float b = 9.0; float who = 0.0; for (int k = 0; k < 27; k++) { float n = float(k); float3 g = float3(n - 3.0 * floor(n / 3.0), floor(n / 3.0) - 3.0 * floor(n / 9.0), floor(n / 9.0)) - 1.0; float3 h = h3(i + g + 7.0); float3 v = g + 0.5 + 0.40 * (h - 0.5) * 2.0 - f; float d = dot(v, v); if (d < a) { b = a; a = d; who = h.x; } else if (d < b) b = d; } return float3(sqrt(a), sqrt(b), who); }
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float R = 0.445 * (1.0 + 0.022 * kick + 0.02 * bass); float r = length(p) / R; float smoke = fbm(p * 2.2 + float2(go * 0.03, 0.0) + fb3(p * 3.0)); float3 c = mix(float3(0.020, 0.028, 0.045), float3(0.11, 0.14, 0.20), pow(smoke, 2.0) * 1.3) + mix(tone(0.2), tone(0.8), smoke) * exp(-abs(r - 1.0) * 5.0) * (0.10 + 0.30 * loud);
    if (r < 1.0) {
        float z = sqrt(1.0 - r * r); float3 col = float3(0.0); float3 q0 = float3(p / R, z); float ca = cos(go * 0.09); float sa = sin(go * 0.09);
        // The far wall first, then the near one
        for (int k = 0; k < 2; k++) { float side = k == 0 ? -1.0 : 1.0; float3 q = float3(q0.xy * (k == 0 ? 0.90 : 1.0), q0.z * side); float3 v = float3(q.x * ca + q.z * sa, q.y, q.z * ca - q.x * sa); float3 f = cells(v * 3.05 + 4.0); float gap = f.y - f.x; float l = level(f.z); float wall = 1.0 - smoothstep(0.030, 0.115, gap); float bead = exp(-sq2((gap - 0.045) / 0.020)); float inner = smoothstep(0.09, 0.34, gap);
            // A film whose thickness runs from cell to cell gives each its own rainbow
            float thick = 1.4 * f.x + 1.7 * f.z + 0.9 * q.y + 0.5 * z + 0.05 * go; float3 film = 0.52 + 0.48 * cos(6.2831853 * (thick + float3(0.0, 0.33, 0.67))); film = mix(film, tone(fract(thick * 0.5)), 0.25); float fres = sq2(1.0 - z); float glare = pow(clamp(dot(normalize(q0 + 0.35 * float3(f.x - 0.4, f.z - 0.5, 0.0)), normalize(float3(-0.25, -0.62, 0.72))), 0.0, 1.0), 10.0); float3 pane = film * (0.07 + 0.60 * l + 0.40 * fres + 0.42 * glare) * (0.45 + 0.55 * inner); float3 frame = float3(0.72, 0.78, 0.88) * (0.22 + 0.55 * clamp(-q0.y * 0.7 + 0.45, 0.0, 1.0)) + float3(1.0) * bead * (0.40 + 0.5 * kick) + film * 0.16; float dim = k == 0 ? 0.42 : 1.0; col = mix(col * 0.80 + pane * dim, frame * dim, wall * (k == 0 ? 0.6 : 0.92)); }
        col += float3(0.8, 0.88, 1.0) * pow(1.0 - z, 3.0) * 0.42; c = mix(c, col, smoothstep(1.0, 0.985, r)); }
    return done(soft(c * 1.35), xy);
}
""",
    "veils" to PAINT + """
float3 rain(float x) { return 0.54 + 0.46 * cos(6.2831853 * (x + float3(0.0, 0.33, 0.67))); }
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float3 c = float3(0.006, 0.008, 0.016) + rain(fb3(p * 0.8 + 3.0) + 0.55) * 0.05 * fb3(p * 1.7 + go * 0.02);
    // Sheets of fine net, each folded on itself. Seen along a fold the threads lie close together and shine.
    for (int k = 0; k < 7; k++) {
        float n = float(k); float l = level(n / 6.0); float2 q = turn(p, 0.9 * n + 0.10 * sin(go * 0.05 + n)); q += 0.15 * float2(vn(q * 2.2 + n * 5.0 + go * 0.05), vn(q * 2.2 + n * 9.0 - go * 0.04)); q.y += 0.30 * sin(n * 2.4) - 0.07; float x = q.x * 2.4 + n; float mid1 = 0.17 * sin(x + go * 0.10) + 0.08 * sin(x * 2.3 - go * 0.13 + n); float turn1 = sin(x * 0.85 + n * 1.3 + go * 0.07); float half1 = (0.045 + 0.20 * abs(turn1)) * (0.80 + 0.55 * l); float u = (q.y - mid1) / half1; float d = abs(u); if (d < 1.12) {
            float in1 = smoothstep(1.0, 0.985, d); float arcs = asin(clamp(u, -1.0, 1.0)) * 1.2; float3 ink = rain(0.02 + 0.115 * n + 0.10 * u + 0.16 * q.x); ink = mix(ink, tone(fract(n * 0.31)), 0.22); float edge = exp(-(1.0 - min(d, 1.0)) * 13.0) + 0.7 * exp(-abs(d - 1.0) * half1 * 330.0); float skin = 0.11 + 0.24 * pow(d, 3.0) + 0.10 * abs(turn1);
            float line = pow(0.5 + 0.5 * cos(arcs * 31.0), 14.0); float2 g = float2(q.x * 92.0, arcs * 26.0); float2 e = fract(g) - 0.5; float dotp = exp(-dot(e, e) * 22.0); float lit = 0.30 + 1.25 * l + 0.25 * kick; c = c * (1.0 - 0.20 * in1) + ink * in1 * (skin * lit + line * 0.30 * lit * step(0.4, fract(n * 0.37)) + dotp * (0.12 + 0.55 * l) * (0.4 + d)); c += mix(ink, float3(1.0, 0.95, 0.80), 0.35) * edge * (0.24 + 0.85 * l) * (in1 + 0.3); } }
    float2 g = p * 34.0; float2 i = floor(g); float2 u2 = g - i - 0.5 - 0.35 * (float2(hash(i), hash(i + 4.0)) - 0.5); c += float3(0.8, 0.9, 1.0) * exp(-dot(u2, u2) * 90.0) * (0.10 + 0.8 * level(hash(i + 8.0)) * step(0.5, hash(i + 2.0))); return done(soft(c * 1.55), xy);
}
""",
    "squares" to PAINT + """
float cap(float2 p, float2 a, float2 b, float r) { float2 v = b - a; float2 q = p - a; return length(q - v * clamp(dot(q, v) / dot(v, v), 0.0, 1.0)) - r; }
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float2 o = float2(0.0, 0.07 * tall); float2 v = p - o; float ground = 0.110; float under = v.y - ground; float2 q = v; float wet = 0.0; float3 c = float3(0.012, 0.010, 0.030); float grit = 0.0;
    if (under > 0.0) { float z = 1.0 / (under + 0.10); float2 g = float2(v.x * z * 3.0, z * 2.4 + go * 0.55); grit = fbm(g); wet = 1.0; q = float2(v.x + (grit - 0.5) * 0.10, ground - under * 0.95 - (grit - 0.5) * 0.12); }
    // Frames of light, one behind the other, each turned a little further. Every one is a part of the sound.
    float run = fract(go * 0.55); float3 light = float3(0.0);
    for (int i = 0; i < 26; i++) { float n = float(i); float z = n + 1.0 - run; float k = 0.62 / pow(z, 0.86) * (0.8 + 0.2 * tall); float2 e = turn(q, 0.17 * z - 0.23 + 0.05 * sin(go * 0.1)) / k; float2 b = abs(e) - float2(0.86, 0.86); float d = abs(length(max(b, 0.0)) + min(max(b.x, b.y), 0.0) - 0.12) * k; float l = level(fract((n + floor(go * 0.55)) * 0.137)); float show = smoothstep(0.0, 0.7, z) * exp(-z * 0.035); float side = clamp(0.5 - 0.95 * q.y / (k + 0.05), 0.0, 1.0); float3 ink = mix(tone(1.0), tone(0.0), smoothstep(0.32, 0.78, side)); ink = mix(ink, tone(0.5), exp(-sq2((side - 0.50) * 5.0)) * 0.6); float thin = 0.0016 + 0.0050 / z; float core = exp(-pow(d / thin, 2.0)); light += (mix(ink, float3(1.0), 0.80) * core * 1.25 + ink * (0.0036 / (d + 0.0045)) * (0.25 + 0.75 / sqrt(z)) * exp(-d * 3.2)) * show * (0.42 + 1.15 * l + 0.30 * kick); }
    light += tone(0.5) * exp(-length(q) * 9.0) * (0.35 + 0.6 * bass);
    if (wet > 0.5) { c = light * (0.16 + 0.55 * smoothstep(0.35, 0.75, grit)) * exp(-under * 0.6) + mix(tone(0.5), tone(1.0), smoothstep(0.1, 0.6, abs(v.x))) * (0.10 + 0.55 * grit) * (0.35 + 0.8 * loud + 0.3 * kick) * exp(-under * 1.1); } else c += light;
    // Someone walks towards the end of it
    float step1 = sin(go * 1.9); float2 w = (v - float2(0.0, 0.215)) / 0.215; w.y += 0.012 * abs(step1); float body = cap(w, float2(0.0, -0.60), float2(0.0, -0.36), 0.115); body = min(body, cap(w, float2(-0.115, -0.60), float2(-0.150, -0.33 + 0.02 * step1), 0.045)); body = min(body, cap(w, float2(0.115, -0.60), float2(0.150, -0.33 - 0.02 * step1), 0.045)); body = min(body, length(w - float2(0.0, -0.835)) - 0.085); body = min(body, cap(w, float2(-0.05, -0.34), float2(-0.055, -0.03 - 0.035 * max(step1, 0.0)), 0.050)); body = min(body, cap(w, float2(0.05, -0.34), float2(0.055, -0.03 - 0.035 * max(-step1, 0.0)), 0.050)); float aa = 1.5 / (s * 0.215); float shade1 = smoothstep(0.20, 0.0, abs(w.x) - 0.10 - 0.05 * w.y) * smoothstep(-0.02, 0.06, w.y) * exp(-max(w.y, 0.0) * 1.3); c *= 1.0 - 0.75 * shade1; c = mix(c, float3(0.010, 0.006, 0.018) + tone(0.5) * exp(min(body, 0.0) * 26.0) * 0.55 * (0.5 + kick), smoothstep(aa, -aa, body)); return done(soft(c * 1.25), xy);
}
""",
    "lightroom" to PAINT + """
float3 lamps(float2 p, float half1, float many, float seed, float far1) {
    // A long room with lamps in rows on its walls, floor and ceiling
    float k = max(abs(p.x), abs(p.y)); float z = half1 / max(k, 1e-3); float other = abs(p.x) > abs(p.y) ? p.y / k : p.x / k; float wall = abs(p.x) > abs(p.y) ? (p.x > 0.0 ? 0.0 : 1.0) : (p.y > 0.0 ? 2.0 : 3.0); float2 g = float2((other * 0.5 + 0.5) * many, z * 3.4 + go * 0.9); float2 i = floor(g); float2 u = fract(g) - 0.5; float h = hash(i + wall * 17.0 + seed); float l = level(fract((i.x + wall * 3.0) / many * 0.93 + 0.03)); float d2 = u.x * u.x * 1.0 + u.y * u.y * 0.55; float a = atan(p.y, p.x) / 6.2831853; float3 ink = mix(tone(clamp(0.5 + p.x * 0.9, 0.0, 1.0)), 0.54 + 0.46 * cos(6.2831853 * (a + 0.12 * i.y / (1.0 + z) + float3(0.62, 0.95, 0.28))), 0.62); ink = ink * ink * 1.25; float fog = exp(-z * far1); float on = (0.18 + 1.5 * l + 0.35 * kick) * (0.7 + 0.3 * h); return ink * exp(-d2 * 22.0) * on * fog * 0.55 + mix(ink, float3(1.0), 0.42) * exp(-d2 * 130.0) * on * 1.7 * fog + ink * 0.055 * (0.5 + l) * fog;
}
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; p += 0.018 * float2(sin(go * 0.13), cos(go * 0.11)); float2 v = size.y > size.x ? float2(p.x, p.y * 0.72) : float2(p.x * 0.72, p.y); float r = length(v); float3 c = mix(tone(0.0), tone(1.0), clamp(0.5 + p.x * 0.9, 0.0, 1.0)) * (0.05 + 0.10 * loud) * (0.5 + 0.6 * fb3(p * 3.0)); c += lamps(v, 0.42, 9.0, 0.0, 0.055); c += lamps(turn(v, 0.785), 0.20, 9.0, 5.0, 0.10) * 0.55 * smoothstep(0.05, 0.16, r); c += lamps(v, 0.86, 13.0, 9.0, 0.030) * 0.35;
    // Large lights close by, out of focus
    float2 g = p * 3.4 + float2(go * 0.05, 0.0); float2 i = floor(g); float2 u = g - i - 0.5 - 0.5 * (float2(hash(i + 1.0), hash(i + 2.0)) - 0.5); float h = hash(i + 5.0); float3 ink = mix(tone(0.0), tone(1.0), clamp(0.5 + p.x * 0.9, 0.0, 1.0)); c += ink * step(0.66, h) * smoothstep(0.20, 0.15, length(u)) * smoothstep(0.28, 0.6, r) * (0.05 + 0.40 * level(fract(h * 9.0))); c += ink * step(0.80, h) * exp(-abs(u.y) * 60.0) * exp(-abs(u.x) * 5.0) * smoothstep(0.28, 0.6, r) * 0.35 * (0.3 + hat); c *= smoothstep(0.012, 0.050, max(abs(v.x), abs(v.y))) * 0.92 + 0.08; return done(soft(c * 1.45), xy);
}
""",
    "mirrors" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float tall = size.y / s; float wide = size.x / s; float2 p = (xy - size / 2.0) / s; float up = tall > wide ? 1.0 : 0.0; float2 box = float2(0.5 * wide, 0.5 * tall) - float2(0.045, 0.045) - (1.0 - up) * float2(0.0, 0.055) - up * float2(0.0, 0.10); float2 o = float2(0.0, -0.030); float2 v = p - o; float3 c = float3(0.012, 0.018, 0.060) * (0.8 + 0.4 * fb3(p * 6.0)) + tone(0.0) * 0.030; float2 e = abs(v) - box; float out1 = max(e.x, e.y);
    if (out1 < 0.0) {
        c = float3(0.001, 0.002, 0.010); float R = min(0.255, 0.30 * min(1.0, max(tall, wide) / 1.6)) * (1.0 + 0.02 * kick); float2 way = up > 0.5 ? float2(0.0, 1.0) : float2(1.0, 0.0); float apart = R * 0.62; float2 eye = float2(0.05 * sin(go * 0.09), 0.04 * cos(go * 0.07)); float hidden = 0.0;
        // Two rings of light between two mirrors, seen again and again, each time further off
        for (int i = 15; i >= 0; i--) { float n = float(i); float k = 1.0 + 0.085 * n; float2 q = v * k - eye * n * 0.10; float d = abs(min(abs(length(q - way * apart) - R), abs(length(q + way * apart) - R))) / k; float l = level(n / 15.0); float on = exp(-n * 0.17) * (0.30 + 1.25 * l + 0.35 * kick); float3 ink = mix(tone(0.0), tone(0.45), n / 15.0); c += ink * (0.0034 / (d + 0.0050)) * on * 0.42 * smoothstep(0.25, 0.0, d) + mix(ink, float3(1.0), 0.75) * exp(-pow(d / (0.0052 / k), 2.0)) * on * 1.15; }
        float in1 = min(length(v - way * apart), length(v + way * apart)) - R; float outside = smoothstep(-0.03, 0.05, in1);
        // Rows of small lamps along the frame, running back into the dark
        float2 f = v / box; float m1 = max(abs(f.x), abs(f.y)); float z = 1.0 / max(m1, 0.02) - 1.0; float2 w = v / m1; float along = abs(f.x) > abs(f.y) ? w.y : w.x; float2 g = float2(along * 46.0, z * 26.0 - 0.0); float2 id = floor(g); float2 u = fract(g) - 0.5; float part = abs(id.x) / (46.0 * max(box.x, box.y)); float l2 = level(clamp(part, 0.0, 1.0)); float strip = step(0.80, fract(id.x * 0.0911 + floor(go * 1.6) * 0.07)); float3 ink2 = mix(tone(1.0), mix(tone(0.0), tone(0.6), 0.5), strip); c += (ink2 * exp(-dot(u, u) * 9.0) * 0.40 + mix(ink2, float3(1.0), 0.6) * exp(-dot(u, u) * 46.0)) * exp(-z * 2.6) * outside * (0.22 + 1.5 * l2 + 0.3 * kick) * step(0.0, z); }
    else if (out1 < 0.030) { float grain = vn(float2((e.x > e.y ? p.y : p.x) * 11.0, (e.x > e.y ? p.x : p.y) * 170.0)); c = mix(float3(0.16, 0.070, 0.034), float3(0.36, 0.17, 0.085), grain) * (0.55 + 0.35 * loud) * (0.6 + 0.6 * smoothstep(0.030, 0.0, out1)); }
    else { float below = v.y - box.y - 0.030; c += mix(tone(0.0), tone(1.0), smoothstep(0.15, 0.6, abs(v.x) / max(box.x, 0.2))) * exp(-abs(out1 - 0.03) * 13.0) * (0.05 + 0.30 * loud) ; if (below > 0.0) c += mix(tone(0.0), tone(1.0), smoothstep(0.2, 0.55, abs(v.x))) * exp(-below * 6.0) * (0.10 + 0.5 * bass + 0.2 * kick) * (0.45 + 0.9 * fbm(float2(p.x * 9.0, p.y * 26.0))); }
    return done(soft(c * 1.45), xy);
}
""",
    "ledtunnel" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float2 o = float2(0.035 * sin(go * 0.10), 0.085 + 0.03 * sin(go * 0.07)); float r = length(p); for (int i = 0; i < 4; i++) { r = length(p - o * clamp(1.0 - r * 1.35, 0.0, 1.0)); } float2 v = p - o * clamp(1.0 - r * 1.35, 0.0, 1.0); float a = atan(v.x, -v.y) / 6.2831853; float z = 0.30 / (r + 0.018); float run = go * 0.62; float many = 190.0; float deep = z * 24.0 + run * 9.0; float2 g = float2(a * many, deep); float2 id = floor(g); float2 u = fract(g) - 0.5; float dotp = exp(-dot(u, u) * 13.0); float hot = exp(-dot(u, u) * 40.0); float fog = exp(-z * 0.16) * smoothstep(0.02, 0.14, r); float fine = smoothstep(9.0, 2.5, z * 1.6); float col = floor((a + 0.5) * 32.0); float part = abs(a) * 2.0; float l = level(part);
    float3 violet = mix(tone(0.0), tone(0.5), 0.55); float3 c = violet * 0.10 * (0.6 + 0.5 * loud) + mix(tone(0.0), float3(0.10, 0.08, 0.40), 0.5) * 0.16 * exp(-r * 1.5); c += violet * mix(0.45, dotp, fine) * 0.30 * (0.5 + 0.9 * l);
    // Hoops of white and rose, in pairs, that come towards us and swell with the bass
    float hoop = fract(deep / 22.0); float ring = smoothstep(0.02, 0.06, hoop) * smoothstep(0.24, 0.20, hoop) * (0.55 + 0.45 * step(0.03, abs(hoop - 0.13))); float body = ring * (0.50 + 0.9 * bass + 0.35 * kick); c += mix(tone(1.0), float3(1.0, 0.90, 0.95), hot) * mix(0.45, dotp * 0.8 + hot, fine) * body * 1.25; c += tone(1.0) * exp(-abs(hoop - 0.13) * 13.0) * 0.16 * (0.5 + bass);
    // Blue signs between them: columns of lamps that show the sound
    float reach = fract(deep / 22.0) - 0.30; float bar = step(0.0, reach) * step(reach, 0.62 * level(part) + 0.02); float bit = step(0.42, hash(float2(floor(id.x / 2.0), id.y) + floor(deep / 22.0) * 3.0)); float gap = step(0.30, fract((a + 0.5) * 26.0)); c += mix(tone(0.0), float3(0.35, 0.95, 1.0), 0.45) * bar * bit * gap * mix(0.40, dotp * 0.7 + hot * 1.3, fine) * (0.55 + 1.2 * l); c *= fog * 0.95 + 0.05; c += violet * exp(-r * 13.0) * (0.30 + 0.45 * kick); float floor1 = exp(-sq2(v.x / (0.05 + 0.20 * max(v.y, 0.0)))) * step(0.0, v.y) * smoothstep(0.10, 0.2, r); c += mix(violet, float3(0.8, 0.6, 1.0), 0.4) * floor1 * 0.10 * (0.6 + 0.6 * vn(p * 60.0)); return done(soft(c * 1.55), xy);
}
""",
    "plates" to PAINT + """
uniform float2 grid1;
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float2 cell = size / grid1; float2 g = xy / cell; float2 id = floor(g); float side = min(cell.x, cell.y * 0.90) * 0.94; float2 mid1 = (id + 0.5) * cell - float2(0.0, cell.y * 0.030); float2 p = (xy - mid1) / side * 2.0; float n = id.x + id.y * grid1.x; float all1 = grid1.x * grid1.y; float l = level(n / max(all1 - 1.0, 1.0)); float3 c = float3(0.004, 0.004, 0.007); float e = max(abs(p.x), abs(p.y));
    if (e < 1.0) {
        // A square plate held in its middle. Where two of its waves cancel, the sand comes to rest.
        float a = 1.0 + floor(n * 0.55); float b = a + 1.0 + floor(2.99 * hash(float2(n, 3.0))) ; float w = 0.42 + 0.30 * hash(float2(n, 8.0)) + 0.05 * sin(go * 0.3 + n); float2 q = p * 1.5707963 * 1.04; float even = cos(a * q.x * 1.0) * cos(b * q.y) + cos(b * q.x) * cos(a * q.y); float odd = cos((a + 2.0) * q.x) * cos((b - 1.0) * q.y) + cos((b - 1.0) * q.x) * cos((a + 2.0) * q.y); float f = mix(even, odd, w * 0.75) + 0.10 * cos(length(p) * (4.0 + b)); float2 dx = float2(0.012, 0.0); float2 q1 = (p + dx.xy) * 1.5707963 * 1.04; float2 q2 = (p + dx.yx) * 1.5707963 * 1.04;
        float f1 = mix(cos(a * q1.x) * cos(b * q1.y) + cos(b * q1.x) * cos(a * q1.y), cos((a + 2.0) * q1.x) * cos((b - 1.0) * q1.y) + cos((b - 1.0) * q1.x) * cos((a + 2.0) * q1.y), w * 0.75) + 0.10 * cos(length(p + dx.xy) * (4.0 + b)); float f2 = mix(cos(a * q2.x) * cos(b * q2.y) + cos(b * q2.x) * cos(a * q2.y), cos((a + 2.0) * q2.x) * cos((b - 1.0) * q2.y) + cos((b - 1.0) * q2.x) * cos((a + 2.0) * q2.y), w * 0.75) + 0.10 * cos(length(p + dx.yx) * (4.0 + b)); float slope = length(float2(f1 - f, f2 - f)) / 0.012; float d = abs(f) / (slope + 0.35); float px = max(1.0, s / 1000.0); float2 gr = floor(xy / px / 1.3); float h = hash(gr + floor(t * 11.0 * (l + 0.1)) * 0.37 * step(0.92, hash(gr + 5.0))); float wide = 0.016 + 0.045 * l * l + 0.03 * kick * l; float sand = step(1.0 - clamp(exp(-pow(d / wide, 1.7)) * 1.05, 0.0, 1.0), h) + 0.8 * step(0.9985 - 0.045 * exp(-d * 7.0) - 0.020 * l * l, h);
        float sheen = smoothstep(1.2, -1.0, p.y + 0.4 * p.x) * (0.5 + 0.5 * hash(float2(n, 1.0))); c = float3(0.030, 0.032, 0.040) + float3(0.26, 0.27, 0.30) * pow(sheen, 3.0) * 0.55 + tone(n / all1) * 0.10 * l * (1.0 - e * 0.5) + tone(n / all1) * 0.09 * (0.5 + 0.5 * sin(f * 9.0 - t * 14.0)) * l * l; float ring = abs(length(p) - 0.085); sand += step(0.35, h) * (exp(-ring * 95.0) + step(length(p), 0.022)); c += mix(float3(0.97, 0.96, 0.92), tone(n / all1), 0.10 + 0.40 * l) * clamp(sand, 0.0, 1.3) * (0.40 + 0.85 * l) * (0.75 + 0.5 * fract(h * 77.0)); c *= smoothstep(1.0, 0.985, e); }
    return done(soft(c * 1.45), xy);
}
""",
    "horizon" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float up = size.y > size.x ? 1.0 : 0.0; float2 v = turn(p, 0.12 + 0.20 * up + 0.03 * sin(go * 0.03)) * mix(0.92, 1.02, up); float R = 0.178 * (1.0 + 0.012 * bass); float r = length(v); float a = atan(v.y, v.x); float l0 = level(0.1); float3 white = mix(float3(1.0, 0.93, 0.86), tone(1.0), 0.2); float3 ember = mix(float3(0.86, 0.34, 0.12), tone(0.5), 0.35); float3 ash = float3(0.10, 0.060, 0.050);
    float dust = fbm(p * 2.3 + 3.0 + 0.6 * fb3(p * 3.0)); float3 c = float3(0.016, 0.020, 0.028) + float3(0.10, 0.12, 0.15) * pow(dust, 3.5) * 1.6; float bend = 1.0 + 0.10 * R / max(r, R); c += (stars(p * bend, 17.0, 0.82) + stars(p * bend + 5.0, 34.0, 0.88) * 0.6) * (0.5 + dust);
    // Light from the far side of the disc, bent over the top and, fainter, under the bottom
    float flat1 = v.y + 0.012; float arch = r / R; float spin = a * 2.0 - go * 0.25; float strand = 0.45 * vn(float2(arch * 26.0, spin)) + 0.35 * vn(float2(arch * 61.0, spin * 1.7 + 5.0)) + 0.35 * vn(float2(arch * 11.0, spin * 3.0 + 2.0)); float top = smoothstep(1.06, 1.16, arch) * (exp(-(arch - 1.12) * 2.2) * 1.30 + 0.30 * exp(-sq2((arch - 1.95) * 4.5))) * smoothstep(2.35, 1.9, arch); float over = smoothstep(0.05, -0.03, flat1); float l = level(clamp((arch - 1.05) * 0.85, 0.0, 1.0)); float3 warm = mix(white, ember, smoothstep(1.25, 2.0, arch) * 0.85); c = mix(c, c * 0.25, over * smoothstep(2.3, 1.2, arch) * 0.6); c += warm * top * over * strand * (0.55 + 1.35 * l + 0.25 * kick) * 1.25; float low = smoothstep(1.05, 1.12, arch) * smoothstep(1.62, 1.18, arch); c += mix(white, ember, 0.45) * low * smoothstep(0.02, 0.09, flat1) * strand * (0.28 + 0.75 * level(0.75)) * 0.95;
    float ring = exp(-abs(arch - 1.030) * 85.0) + 0.35 * exp(-abs(arch - 1.03) * 16.0); c *= smoothstep(0.985, 1.02, arch); c += white * ring * (0.55 + 0.7 * kick + 0.4 * loud) * smoothstep(0.03, -0.02, flat1 - 0.02);
    // The near side of the disc: a river of torn, glowing gas seen almost from its edge
    float far1 = abs(v.x); float swell = 0.046 + 0.062 * exp(-pow(far1 / 0.34, 2.0)) + 0.020 * far1; float2 q = float2(v.x * 3.0 + go * 0.20 * (1.0 + 0.4 / (0.3 + far1)), v.y * 17.0); float torn = fbm(q + 0.8 * fb3(q * 1.4)); float torn2 = fbm(q * float2(2.3, 1.9) + 7.0 - float2(go * 0.12, 0.0)); float line1 = v.y - 0.012 + 0.030 * (torn - 0.5); float body = exp(-pow(abs(line1 - 0.012) / (swell * (0.5 + 0.35 * step(0.0, line1))), 1.6)); float heat = clamp(1.05 - line1 / swell * 0.9 + (torn2 - 0.5) * 1.1 - 0.35 * smoothstep(0.35, 0.9, far1), 0.0, 1.0); float l2 = level(clamp(far1 * 1.5, 0.0, 1.0)); float3 gas = mix(ash, ember, smoothstep(0.18, 0.55, heat)); gas = mix(gas, white, smoothstep(0.52, 0.98, heat * (0.75 + 0.5 * torn))); float solid = smoothstep(0.10, 0.45, body * (0.55 + 0.9 * torn)); c = mix(c, gas * (0.30 + 1.0 * torn2) * (0.45 + 1.45 * l2 + 0.25 * kick), solid); c += white * exp(-abs(line1 + 0.010) * 95.0) * (0.18 + 0.85 * l0 + 0.4 * kick) * (0.3 + 1.1 * torn) * exp(-far1 * 1.6); c += ember * exp(-abs(v.y) * 13.0) * exp(-far1 * 2.6) * (0.10 + 0.28 * loud); float soot = smoothstep(0.50, 0.72, fbm(float2(v.x * 2.4 + go * 0.12, v.y * 15.0) + 23.0)) * exp(-sq2((v.y - swell * 1.15) / 0.050)); c *= 1.0 - 0.72 * soot; return done(soft(c * 1.45), xy);
}
""",
    "web" to PAINT + """
half4 main(float2 raw) { float2 xy = (raw - 0.5 * size) * cam.z + 0.5 * size + cam.xy * min(size.x, size.y);
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float3 deep = mix(float3(0.02, 0.05, 0.42), tone(0.0), 0.45); float3 pale = mix(float3(0.55, 0.78, 0.95), tone(0.5), 0.30); float3 hot = mix(float3(1.0, 0.22, 0.24), tone(1.0), 0.5); float3 c = float3(0.0); float cover = 0.45 + 0.75 * fb3(p * 1.1 + 2.0);
    // Three layers of the great net, slowly passing one another. Threads run between the knots, and matter flows along them.
    for (int k = 0; k < 3; k++) { float n = float(k); float2 q = turn(p, 0.4 * n + go * 0.006 * (n - 1.0)) * (2.5 + 1.15 * n) + n * 7.0 + go * 0.012; q += 0.55 * (float2(fb3(q * 1.1), fb3(q * 1.1 + 5.0)) - 0.5) + 0.10 * (float2(vn(q * 6.0), vn(q * 6.0 + 3.0)) - 0.5);
        // The net itself: borders between the nearest points
        float2 i = floor(q); float2 f = q - i; float a = 9.0; float b = 9.0; float d3 = 9.0; float who = 0.0; float2 va = float2(0.0); for (int j = 0; j < 9; j++) { float m1 = float(j); float2 g = float2(m1 - 3.0 * floor(m1 / 3.0), floor(m1 / 3.0)) - 1.0; float2 v = g + 0.5 + 0.92 * (float2(hash(i + g + 1.0), hash(i + g + 4.0)) - 0.5) - f; float d = length(v); if (d < a) { d3 = b; b = a; a = d; who = hash(i + g + 9.0); } else if (d < b) { d3 = b; b = d; } else if (d < d3) d3 = d; } float edge = b - a; float knot = d3 - a; float l = level(who); float fray = 0.55 + 0.9 * vein(q * 3.4 + 3.0); float thread = exp(-edge * (46.0 - 14.0 * l)) * fray + 0.45 * exp(-edge * 9.0) * pow(vein(q * 4.6 + 9.0), 3.0); float core = exp(-knot * (13.0 - 4.0 * kick)); float beads = pow(vn(q * 17.0 + who * 9.0 - go * 0.4), 7.0) * 3.2; float dim = 1.0 - 0.24 * n;
        c += (deep * (0.055 + 0.30 * exp(-edge * 3.2)) * (0.6 + 0.8 * loud) + pale * thread * (0.14 + 0.80 * l) * (0.55 + beads) + mix(pale, hot, 0.45) * exp(-edge * 34.0) * exp(-knot * 4.5) * (0.35 + 0.9 * l)) * cover * dim; c += (hot * core * core * (0.65 + 1.4 * bass + 0.7 * kick) + mix(hot, float3(1.0), 0.6) * exp(-knot * 46.0) * (0.7 + kick)) * dim * step(0.30, fract(who * 7.0)); c += deep * pow(vein(q * 2.2 + 13.0), 4.0) * 0.45 * cover * dim * (0.4 + level(0.5)); }
    c += (stars(p, 36.0, 0.86) * 0.35 + stars(p + 4.0, 60.0, 0.86) * 0.25) * mix(float3(1.0), hot, 0.25); c *= 1.0 - 0.30 * dot(p * 0.8, p * 0.8); return done(soft(c * 1.45), xy);
}
""",
)

/** The colours each scene was painted in, for the low, middle and high notes. They can be exchanged for the person's own. */
val PAINTS: Map<VizStyle, List<Int>> = mapOf(
    VizStyle.Symphony to listOf(0xFF2F6FE0.toInt(), 0xFF9A4FD0.toInt(), 0xFFFFC765.toInt()),
    VizStyle.Golden to listOf(0xFF2E7BE8.toInt(), 0xFFFFB24A.toInt(), 0xFFFFF0C4.toInt()),
    VizStyle.Bubbles to listOf(0xFF2456B8.toInt(), 0xFF6F9BE8.toInt(), 0xFFFFC05A.toInt()),
    VizStyle.River to listOf(0xFF2C7BE8.toInt(), 0xFF8FE0C4.toInt(), 0xFFF0A050.toInt()),
    VizStyle.Horizon to listOf(0xFF6C8CB0.toInt(), 0xFFE07840.toInt(), 0xFFFFE8D0.toInt()),
    VizStyle.Web to listOf(0xFF1C3CD8.toInt(), 0xFF90D8F0.toInt(), 0xFFFF3850.toInt()),
    VizStyle.Creation to listOf(0xFF2C68D8.toInt(), 0xFFF0A840.toInt(), 0xFFFFE0A0.toInt()),
    VizStyle.Lake to listOf(0xFF4B6BE0.toInt(), 0xFFC67BE0.toInt(), 0xFFFFB08A.toInt()),
    VizStyle.Skyline to listOf(0xFF2FC8F0.toInt(), 0xFFC43BE0.toInt(), 0xFFFF4F8A.toInt()),
    VizStyle.Street to listOf(0xFF5A6CFF.toInt(), 0xFFE03CC0.toInt(), 0xFFFF2A55.toInt()),
    VizStyle.Squares to listOf(0xFF1F5CFF.toInt(), 0xFFE020D8.toInt(), 0xFFFF1838.toInt()),
    VizStyle.Lightroom to listOf(0xFF1E90FF.toInt(), 0xFFE048D8.toInt(), 0xFFFFA048.toInt()),
    VizStyle.Mirrors to listOf(0xFF3CA8FF.toInt(), 0xFF3448F0.toInt(), 0xFFFF2860.toInt()),
    VizStyle.Ledtunnel to listOf(0xFF1E50FF.toInt(), 0xFFA048E8.toInt(), 0xFFFF78B0.toInt()),
    VizStyle.Plates to listOf(0xFF58A8FF.toInt(), 0xFFF0E080.toInt(), 0xFFFF9A5C.toInt()),
    VizStyle.Stardust to listOf(0xFF14B4FF.toInt(), 0xFF8A5CFF.toInt(), 0xFFFF2C55.toInt()),
    VizStyle.Silk to listOf(0xFF2FC4B2.toInt(), 0xFFFF9440.toInt(), 0xFFF0606A.toInt()),
    VizStyle.Plume to listOf(0xFF1FE0D0.toInt(), 0xFFA04BE0.toInt(), 0xFFF03CE0.toInt()),
    VizStyle.Folds to listOf(0xFF1E9CE8.toInt(), 0xFFE838B8.toInt(), 0xFFFF9A48.toInt()),
    VizStyle.Threads to listOf(0xFFF03CD8.toInt(), 0xFFFF5C8A.toInt(), 0xFFFF9A50.toInt()),
    VizStyle.Veils to listOf(0xFFFF9A2C.toInt(), 0xFF3CA0E0.toInt(), 0xFFD04890.toInt()),
    VizStyle.Glass to listOf(0xFF8FD0F0.toInt(), 0xFFD0A0F0.toInt(), 0xFFF0D8A0.toInt()),
    VizStyle.Pillars to listOf(0xFF4A6CFF.toInt(), 0xFFE060C0.toInt(), 0xFFFF3038.toInt()),
    VizStyle.Hologram to listOf(0xFF22E8E0.toInt(), 0xFF6A5CF0.toInt(), 0xFFC040F0.toInt()),
    VizStyle.Cathedral to listOf(0xFF1FB7C4.toInt(), 0xFFC34BA8.toInt(), 0xFFFF9A3C.toInt()),
    VizStyle.Drum to listOf(0xFF20F0E0.toInt(), 0xFF7A40F0.toInt(), 0xFFFF3414.toInt()),
    VizStyle.Reactor to listOf(0xFF22E0F0.toInt(), 0xFF7A5CFF.toInt(), 0xFFC94BFF.toInt()),
    VizStyle.Blossom to listOf(0xFF7FA8DC.toInt(), 0xFFC89AD0.toInt(), 0xFFF08AA8.toInt()),
    VizStyle.Petals to listOf(0xFFE88AAC.toInt(), 0xFFF7B7CB.toInt(), 0xFFFFE9EC.toInt()),
    VizStyle.Apsaras to listOf(0xFF7C6BC8.toInt(), 0xFFFFC45A.toInt(), 0xFFFF8FA8.toInt()),
    VizStyle.Moons to listOf(0xFF3C78B8.toInt(), 0xFFE8A85C.toInt(), 0xFFFFE0A8.toInt()),
    VizStyle.Palace to listOf(0xFF2FB0C0.toInt(), 0xFFFFB050.toInt(), 0xFFFFE8B8.toInt()),
    VizStyle.Worldtree to listOf(0xFF6FA85C.toInt(), 0xFFD8C860.toInt(), 0xFFFFF0B0.toInt()),
    VizStyle.Prisms to listOf(0xFF70D8F0.toInt(), 0xFFF070D0.toInt(), 0xFFFFD040.toInt()),
    VizStyle.Strands to listOf(0xFF5C9CE8.toInt(), 0xFFA884D8.toInt(), 0xFFF07898.toInt()),
    VizStyle.Comets to listOf(0xFF20D8E8.toInt(), 0xFF5C90F0.toInt(), 0xFFFF8A30.toInt()),
    VizStyle.Jellyfish to listOf(0xFF2FB8F0.toInt(), 0xFF9C8CF0.toInt(), 0xFFFF7890.toInt()),
    VizStyle.City to listOf(0xFF14C8FF.toInt(), 0xFFFF2A9C.toInt(), 0xFFFFB040.toInt()),
    VizStyle.Mirrorball to listOf(0xFF5A3CFF.toInt(), 0xFFFF4F9A.toInt(), 0xFFFFB454.toInt()),
    VizStyle.Tesla to listOf(0xFF1EC8FF.toInt(), 0xFFC040FF.toInt(), 0xFFFF7A3C.toInt()),
    VizStyle.Lasers to listOf(0xFF18E0FF.toInt(), 0xFF7A3CFF.toInt(), 0xFFFF2E86.toInt()),
    VizStyle.Crowd to listOf(0xFF2C6CFF.toInt(), 0xFFB43CFF.toInt(), 0xFFFF5A64.toInt()),
)
