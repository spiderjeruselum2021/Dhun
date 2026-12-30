package com.sharad.dhun

/* Pictures worked out for every pixel of the screen by the graphics chip, so they are as sharp as the screen itself. */

/** One of the [EFFECTS] with the numbers it needs, and sometimes a small grid of values to be smoothed. */
class Effect(val name: String) {
    val numbers = HashMap<String, FloatArray>()
    var grid: IntArray? = null
    var gridW = 0
    var gridH = 0

    fun put(key: String, a: Float) { val had = numbers[key]; if (had != null && had.size == 1) had[0] = a else numbers[key] = floatArrayOf(a) }
    fun put(key: String, a: Float, b: Float) { val had = numbers[key]; if (had != null && had.size == 2) { had[0] = a; had[1] = b } else numbers[key] = floatArrayOf(a, b) }
    fun put(key: String, vararg v: Float) {
        val had = numbers[key]
        if (had != null && had.size == v.size) v.copyInto(had) else numbers[key] = v.copyOf()
    }
    fun colour(key: String, argb: Int) = put(key, (argb shr 16 and 255) / 255f, (argb shr 8 and 255) / 255f, (argb and 255) / 255f)

    /** Values from 0 to 1 are kept with 65,000 steps, or the smoothed picture would show bands. */
    fun grid(values: FloatArray, w: Int, h: Int, top: Float) {
        val g = grid?.takeIf { it.size == w * h } ?: IntArray(w * h).also { grid = it }
        for (i in 0 until w * h) g[i] = 0xFF000000.toInt() or ((values[i] / top).coerceIn(0f, 1f) * 65535f).toInt().shl(8)
        gridW = w; gridH = h
    }
}

internal const val BASE = """
uniform float2 size;
uniform float3 c0;
uniform float3 c1;
uniform float3 c2;
uniform float arc;
const float3 NIGHT = float3(0.0314, 0.0392, 0.1098);
float3 tone(float t) { t = clamp(t, 0.0, 1.0); if (arc >= 0.0) return clamp(0.55 + 0.60 * cos(6.2831853 * (t * 0.84 + arc - float3(0.0, 0.3333, 0.6667))), 0.08, 1.0); return t < 0.5 ? mix(c0, c1, t * 2.0) : mix(c1, c2, t * 2.0 - 1.0); }
float3 shade(float q, float l) { float3 g = tone(q); return l <= 1.0 ? mix(NIGHT, g, max(l, 0.0)) : mix(g, float3(1.0), min(l - 1.0, 1.0)); }
float pong(float x) { return 1.0 - abs(fract(x / 2.0) * 2.0 - 1.0); }
half4 done(float3 c, float2 xy) { float n = fract(52.9829189 * fract(dot(xy, float2(0.06711056, 0.00583715)))); return half4(half3(clamp(c + (n - 0.5) / 255.0, 0.0, 1.0)), 1.0); }
"""

internal const val LEVELS = """
uniform float bars[16];
float level(float q) { float x = clamp(q, 0.0, 1.0) * 15.0; float s = 0.0; for (int i = 0; i < 16; i++) { s += bars[i] * max(0.0, 1.0 - abs(x - float(i))); } return s; }
"""

internal const val MUSIC = LEVELS + """
uniform float t;
uniform float kick;
uniform float bass;
uniform float loud;
float hash(float2 p) { p = fract(p * float2(0.1031, 0.1030)); p += dot(p, p.yx + 33.33); return fract((p.x + p.y) * p.x); }
"""

/** How the last picture of one visual gives way to the next: it runs like wet paint, and opens in holes with a glowing rim. */
const val MELT = """
uniform shader old;
uniform float q;
uniform float2 size;
float spot(float2 p) { p = fract(p * float2(0.1031, 0.1030)); p += dot(p, p.yx + 33.33); return fract((p.x + p.y) * p.x); }
float soft(float2 p) { float2 i = floor(p); float2 f = p - i; f = f * f * (3.0 - 2.0 * f); return mix(mix(spot(i), spot(i + float2(1.0, 0.0)), f.x), mix(spot(i + float2(0.0, 1.0)), spot(i + float2(1.0, 1.0)), f.x), f.y); }
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = xy / s; float n = soft(p * 3.0) * 0.6 + soft(p * 7.0 + 5.0) * 0.3 + soft(p * 15.0 + 9.0) * 0.1; float2 way = float2(soft(p * 4.0 + 3.0) - 0.5, soft(p * 4.0 + 8.0) - 0.5);
    float e = q * q * (3.0 - 2.0 * q); float2 at = xy + way * s * 0.45 * e - (xy - size * 0.5) * 0.16 * e + float2(0.0, -s * 0.10 * e * n);
    float edge = e * 1.25 - 0.12; float keep = smoothstep(edge - 0.10, edge + 0.02, n); half4 c = old.eval(clamp(at, float2(1.0), size - 1.0)); float rim = keep * (1.0 - keep) * 4.0;
    return half4(c.rgb * keep * (1.0 + 0.9 * rim), c.a * keep);
}
"""

private const val CLUB = MUSIC + """
uniform float beats;
float3 hue(float x) { return 0.55 + 0.45 * cos(6.2831853 * (x + float3(0.0, 0.33, 0.67))); }
// Colours as clear as a coloured lamp: the grey in them is taken out
float3 lamp(float x) { float3 c = mix(tone(pong(x * 2.0)), hue(x), 0.25); float low = min(c.r, min(c.g, c.b)); float high = max(c.r, max(c.g, c.b)); return (c - low * 0.82) * high / max(high - low * 0.82, 0.05); }
float2 rot(float2 p, float a) { float c = cos(a); float s = sin(a); return float2(p.x * c - p.y * s, p.x * s + p.y * c); }
"""

/** Slides the picture along inside the unit circle without breaking its geometry, and mirrors what lies outside it. */
private const val DISC = """
uniform float2 drift;
float3 disc(float2 xy) {
    float s = min(size.x, size.y) * 0.60; float2 z = (xy - size / 2.0) / s; float k = 1.0 / s; float r = dot(z, z);
    if (r > 1.0) { z /= r; k /= r; }
    float2 up = z + drift; float2 down = float2(1.0 + dot(drift, z), drift.x * z.y - drift.y * z.x); float m = dot(down, down);
    return float3(float2(dot(up, down), up.y * down.x - up.x * down.y) / m, k * (1.0 - dot(drift, drift)) / m);
}
"""

/** Smooth hills through a grid of values: x is the height, y and z are the slopes. */
private const val SMOOTH = """
uniform shader field;
uniform float2 grid;
float cell(float2 p) { half4 c = field.eval(clamp(p, float2(0.0), grid - 1.0) + 0.5); return (float(c.r) * 65280.0 + float(c.g) * 255.0) / 65535.0; }
float4 weight(float t) { float u = 1.0 - t; return float4(u * u * u, 3.0 * t * t * t - 6.0 * t * t + 4.0, 3.0 * u * u * u - 6.0 * u * u + 4.0, t * t * t) / 6.0; }
float4 slope(float t) { float u = 1.0 - t; return float4(-u * u, 3.0 * t * t - 4.0 * t, 1.0 + 2.0 * t - 3.0 * t * t, t * t) / 2.0; }
float3 hills(float2 xy) {
    float2 p = xy / size * grid - 0.5; float2 f = floor(p); float2 t = p - f;
    float4 wx = weight(t.x); float4 dx = slope(t.x); float4 wy = weight(t.y); float4 dy = slope(t.y); float3 s = float3(0.0);
    for (int j = 0; j < 4; j++) {
        float2 o = f + float2(-1.0, float(j) - 1.0);
        float4 row = float4(cell(o), cell(o + float2(1.0, 0.0)), cell(o + float2(2.0, 0.0)), cell(o + float2(3.0, 0.0)));
        s += float3(dot(row, wx) * wy[j], dot(row, dx) * wy[j], dot(row, wx) * dy[j]);
    }
    return s;
}
"""

val EFFECTS = mapOf(
    "plasma" to BASE + """
uniform float p;
uniform float bend;
uniform float lift;
half4 main(float2 xy) {
    float a = xy.x / size.x * 6.0; float b = xy.y / size.y * 7.5;
    float q = sin(a * bend + p) + sin(b * 0.9 - p * 0.7) + sin((a + b) * 0.6 + p * 0.5) + sin(length(float2(a - 3.0 + sin(p * 0.3) * 2.0, b - 3.7 + cos(p * 0.4) * 2.0)) * 1.6 * bend - p);
    float t = clamp((q / 8.0 + 0.5) * lift, 0.0, 1.0);
    return done(mix(NIGHT, tone(t), min(1.0, 0.15 + t * 1.7)), xy);
}
""",
    "pools" to BASE + """
uniform float time;
uniform float bass;
uniform float3 blob[7];
uniform float3 ink[7];
half4 main(float2 xy) {
    float2 v = xy / size.x * 66.0; float reach = 66.0 * 66.0 * size.y / size.x * 0.03;
    float sum = 0.0; float3 c = float3(0.0); float first = 0.0; float second = 0.0;
    for (int i = 0; i < 7; i++) {
        float n = float(i);
        float2 d = v - blob[i].xy + 2.2 * float2(sin(v.y * 0.16 + time * 0.9 + n), sin(v.x * 0.19 - time * 0.7 + n * 2.0));
        float f = blob[i].z * reach / (dot(d, d) + reach * 0.35); f *= f; f *= f;
        sum += f; c += f * ink[i]; second = max(second, min(first, f)); first = max(first, f);
    }
    float seam = second / (first + 1e-9); seam = seam * seam * seam * (0.10 + 0.28 * bass);
    float near = sqrt(sqrt(first));
    return done(c * (0.62 + 0.475 * near / (near + 0.45)) / (sum + 1e-9) + seam, xy);
}
""",
    "chrome" to BASE + """
uniform float q;
uniform float mid;
uniform float high;
uniform float steep;
float fold(float2 v) {
    float a = v.x; float b = v.y;
    float p = a + 0.55 * sin(b * 1.3 + q * 1.1) + 0.30 * sin(b * 2.7 - q * 0.8 + a);
    float r = b + 0.55 * sin(a * 1.5 - q * 0.9) + 0.30 * sin(a * 2.3 + q * 1.2 + b);
    return sin(p * 1.7 + q) + 0.8 * sin(r * 1.9 - q * 0.7) + (0.25 + 0.5 * mid) * sin((p + r) * 2.3 + q * 1.7) + 0.22 * high * sin(p * 5.0 + r * 3.0 - q * 3.0);
}
float bump(float t, float at, float sharp) { float x = (t - at) * sharp; return exp(-x * x); }
half4 main(float2 xy) {
    float2 v = xy / size.x * 3.2; float e = 0.012;
    float nx = (fold(v + float2(e, 0.0)) - fold(v - float2(e, 0.0))) / (2.0 * e) * steep;
    float ny = (fold(v + float2(0.0, e)) - fold(v - float2(0.0, e))) / (2.0 * e) * steep;
    float t = clamp(0.5 + 0.5 * (ny * 0.85 + nx * 0.5) / sqrt(1.0 + nx * nx + ny * ny), 0.0, 1.0);
    float base = t > 0.5 ? 0.10 + 0.95 * pow(clamp((t - 0.5) / 0.38, 0.0, 1.0), 0.8) : 0.05 + 0.45 * pow(clamp((t - 0.05) / 0.42, 0.0, 1.0), 1.6);
    base = mix(0.05 + 0.45 * pow(clamp((t - 0.05) / 0.42, 0.0, 1.0), 1.6), base, smoothstep(0.495, 0.505, t));
    float shine = clamp(base + 0.85 * bump(t, 0.475, 22.0) + 0.25 * bump(t, 0.2, 22.0), 0.0, 1.0);
    float3 metal = mix(tone(t), float3(0.557, 0.600, 0.702), 0.38);
    return done(shine < 0.65 ? mix(float3(0.02, 0.024, 0.059), metal, shine / 0.65) : mix(metal, float3(1.0), (shine - 0.65) / 0.35), xy);
}
""",
    "fire" to BASE + SMOOTH + """
half4 main(float2 xy) {
    float t = hills(xy).x; float a = smoothstep(0.02, 0.36, t);
    return half4(half3(shade(t * 1.06, 1.0 + 0.5 * smoothstep(0.72, 1.0, t)) * a), a);
}
""",
    "mandelbrot" to BASE + LEVELS + """
uniform float2 cam;
uniform float zoom;
uniform float2 turn;
uniform float top;
uniform float go;
uniform float kick;
// Inside the set nothing escapes, so its colour tells how close a point comes to the middle on its way round
float3 inside(float2 c, float trap, float2 last) { float d = sqrt(trap); float ring = pong(d * 4.2 - go * 0.35); float l = level(pong(d * 1.6)); float vein1 = exp(-abs(fract(d * 7.0 - go * 0.15) - 0.5) * 9.0); return shade(ring, 0.07 + 0.42 * l * (0.35 + 0.65 * d) + 0.10 * kick) + tone(pong(d * 2.0 + 0.3)) * vein1 * (0.06 + 0.50 * l) + tone(0.9) * exp(-d * 16.0) * (0.25 + 0.6 * kick) + tone(pong(atan(last.y, last.x) * 0.32)) * 0.05; }
half4 main(float2 xy) {
    float k = 2.0 * zoom / min(size.x, size.y); float2 p = (xy - size / 2.0) * k;
    float2 c = float2(cam.x - (p.x * turn.y + p.y * turn.x), cam.y + p.x * turn.x - p.y * turn.y);
    float a = c.x - 0.25; float q = a * a + c.y * c.y;
    // Every pixel leaves through the same door at the end. Leaving early here and there left specks on some graphics chips.
    float still = q * (q + a) <= 0.25 * c.y * c.y || (c.x + 1.0) * (c.x + 1.0) + c.y * c.y <= 0.0625 ? 1.0 : 0.0;
    float2 z = float2(0.0); float2 d = float2(0.0); float r = 0.0; float n = 0.0; float2 mark = float2(9.0); float next = 8.0; float trap = 9.0;
    for (int i = 0; i < 160; i++) {
        if ((still > 0.5 && n >= 40.0) || n >= top || r > 256.0) break;
        d = 2.0 * float2(z.x * d.x - z.y * d.y, z.x * d.y + z.y * d.x) + float2(1.0, 0.0);
        z = float2(z.x * z.x - z.y * z.y, 2.0 * z.x * z.y) + c; r = dot(z, z); n += 1.0; trap = min(trap, r);
        // A point that comes back to where it was will go round for ever
        float2 v = z - mark; if (dot(v, v) < 1e-11) still = 1.0; if (n >= next) { mark = z; next *= 1.6; }
    }
    float free = r > 256.0 ? 1.0 : 0.0; r = max(r, 256.0);
    float deep = sqrt(max(0.0, n + 1.0 - log(log(r) / 2.0) * 1.4427)); float l = level(pong(deep * 0.16));
    float3 out1 = shade(pong(deep * 0.75 - go), min(1.35, 0.10 + 0.085 * deep * (0.7 + 1.1 * l) + 0.55 * l * min(1.0, deep / 4.0) + 0.15 * kick));
    // How far the edge of the set is, in pixels: threads thinner than one pixel fade instead of sparkling
    float away = sqrt(r) * log(r) / 2.0 / max(length(d), 1e-9) / k;
    return done(mix(inside(c, trap, z), out1, free * clamp(away * 1.6, 0.0, 1.0)), xy);
}
""",
    "turing" to BASE + LEVELS + SMOOTH + """
uniform float go;
half4 main(float2 xy) {
    float3 g = hills(xy) * 0.6; float high = smoothstep(0.09, 0.25, g.x); float lit = -(g.y + g.z) * 5.6;
    float d = length((xy - size / 2.0) / size * grid) / length(grid / 2.0); float l = level(d * 0.9);
    float light = 0.10 + high * (0.42 + 0.6 * l) + (lit < 0.0 ? lit * 0.6 : lit) * max(high, 0.25);
    float gleam = smoothstep(0.30, 0.55, lit * high) * 0.35;
    return done(shade(pong(d * 1.5 - go + high * 0.45), clamp(light + gleam, 0.03, 1.6)), xy);
}
""",
    // ---- Mathematics
    "poincare" to BASE + MUSIC + DISC + """
half4 main(float2 xy) {
    float3 g = disc(xy); float2 z = g.xy; float k = g.z; float rim = 1.0 - dot(z, z);
    // Seven-sided tiles, three round every corner: impossible on flat paper
    const float A = 0.4487989; float cq = 0.25; float sp = 0.18825510; float d = sqrt(cq / (cq - sp)); float r2 = d * d - 1.0;
    float n = 0.0; float turns = 0.0;
    for (int i = 0; i < 40; i++) {
        float a = atan(z.y, z.x); float w = floor(a / (2.0 * A) + 0.5) * 2.0 * A; float c = cos(w); float s = sin(w);
        z = float2(z.x * c + z.y * s, z.y * c - z.x * s); if (z.y < 0.0) { z.y = -z.y; turns += 1.0; }
        float2 v = z - float2(d, 0.0); float m = dot(v, v);
        if (m >= r2) break;
        z = float2(d, 0.0) + v * r2 / m; k *= r2 / m; n += 1.0; turns += 1.0;
    }
    float2 v = z - float2(d, 0.0); float edge = (length(v) - sqrt(r2)) / k; float spoke = min(z.y, abs(z.y * cos(A) - z.x * sin(A))) / k;
    float l = level(fract(n * 0.17)); float mid = length(z) * 2.0; float pulse = exp(-abs(fract(n * 0.12 - t * 0.25) - 0.5) * 9.0);
    float3 c = shade(pong(n * 0.37 + t * 0.06), (0.16 + 0.75 * l + 0.4 * pulse) * (1.25 - mid * 0.7) * (mod(turns, 2.0) < 1.0 ? 1.0 : 0.72));
    c = mix(NIGHT, c, smoothstep(1.0, 3.5, edge)); c += tone(pong(n * 0.37 + 0.8)) * exp(-spoke * 0.55) * 0.35 * l;
    return done(c * smoothstep(0.0, 0.05, rim + 0.04), xy);
}
""",
    "apollonius" to BASE + MUSIC + DISC + """
half4 main(float2 xy) {
    float3 g = disc(xy); float2 z = g.xy; float k = g.z; float n = 0.0;
    // Each step turns the picture inside out through one of the four circles that pass between the others
    for (int i = 0; i < 48; i++) {
        float m = dot(z, z); float r2 = 0.0; float2 o = float2(0.0);
        if (m < 0.0717968) { r2 = 0.0717968; }
        else {
            o = float2(-2.0, 0.0); if (dot(z - o, z - o) < 3.0) r2 = 3.0;
            else { o = float2(1.0, 1.7320508); if (dot(z - o, z - o) < 3.0) r2 = 3.0; else { o = float2(1.0, -1.7320508); if (dot(z - o, z - o) < 3.0) r2 = 3.0; } }
        }
        if (r2 == 0.0) break;
        float2 v = z - o; float q = r2 / max(dot(v, v), 1e-9); z = o + v * q; k *= q; n += 1.0;
    }
    float best = 1.0 - length(z); float who = 3.0; best = abs(best); float inside = length(z) > 1.0 ? 1.0 : 0.0; float deep = 0.0;
    float2 c0_ = float2(0.5358984, 0.0); float2 c1_ = float2(-0.2679492, 0.4641016); float2 c2_ = float2(-0.2679492, -0.4641016); const float R = 0.4641016;
    float a = R - length(z - c0_); float b = R - length(z - c1_); float c = R - length(z - c2_);
    if (abs(a) < best) { best = abs(a); who = 0.0; } if (abs(b) < best) { best = abs(b); who = 1.0; } if (abs(c) < best) { best = abs(c); who = 2.0; }
    deep = max(max(a, b), max(c, length(z) - 1.0)) / k;
    float l = level(fract(n * 0.13 + who * 0.23)); float e = best / k; float q = pong(n * 0.29 + who * 0.31 + t * 0.07);
    float3 col = shade(q, 0.06 + 0.13 * l + (0.25 + 0.75 * l) * exp(-e / (size.x * 0.018)) + 0.25 * kick * exp(-n * 0.2));
    if (deep < 0.0) col = NIGHT;
    col += tone(1.0 - q) * exp(-e * 0.9) * (0.35 + 0.9 * l);
    return done(col, xy);
}
""",
    "julia" to BASE + MUSIC + """
uniform float2 c;
uniform float2 turn;
uniform float zoom;
half4 main(float2 xy) {
    float k = 2.0 * zoom / min(size.x, size.y); float2 p = (xy - size / 2.0) * k; float2 z = float2(p.x * turn.x - p.y * turn.y, p.x * turn.y + p.y * turn.x);
    float d = 1.0; float r = dot(z, z); float n = 0.0; float trap = 9.0; float2 mark = float2(9.0); float next = 8.0; float still = 0.0;
    for (int i = 0; i < 130; i++) { if (still > 0.5 || r > 256.0) break; d = 2.0 * sqrt(r) * d; z = float2(z.x * z.x - z.y * z.y, 2.0 * z.x * z.y) + c; r = dot(z, z); trap = min(trap, r); n += 1.0; float2 v = z - mark; if (dot(v, v) < 1e-10) still = 1.0; if (n >= next) { mark = z; next *= 1.6; } }
    float glow = sqrt(trap); float3 core = shade(pong(glow * 3.0 - t * 0.25), 0.10 + 0.55 * level(pong(glow * 1.7)) + 0.1 * kick);
    float free = r > 256.0 ? 1.0 : 0.0; r = max(r, 256.0);
    float deep = max(0.0, n + 1.0 - log(log(r) / 2.0) * 1.4427); float s = sqrt(deep); float l = level(pong(s * 0.2));
    float away = sqrt(r) * log(r) / 2.0 / max(d, 1e-9) / k;
    float3 o = shade(pong(s * 0.7 - t * 0.3), min(1.5, 0.05 + 0.13 * s * (0.5 + l) + 0.30 * l * min(1.0, s / 3.0) + 0.5 * exp(-away / 7.0) * (0.4 + l)));
    return done(mix(core, o, free * clamp(away * 1.6, 0.0, 1.0)), xy);
}
""",
    "raphson" to BASE + MUSIC + """
uniform float2 root[5];
uniform float2 rate;
half4 main(float2 xy) {
    float k = 3.0 / min(size.x, size.y); float2 z = (xy - size / 2.0) * k; float near = 9.0; float sum = 0.0;
    for (int i = 0; i < 40; i++) {
        float2 q = float2(0.0); near = 9.0;
        for (int j = 0; j < 5; j++) { float2 v = z - root[j]; float m = max(dot(v, v), 1e-12); near = min(near, m); q += float2(v.x, -v.y) / m; }
        float m = max(dot(q, q), 1e-12); float2 w = float2(q.x, -q.y) / m; float go = near < 1e-6 ? 0.0 : 1.0; z -= go * float2(w.x * rate.x - w.y * rate.y, w.x * rate.y + w.y * rate.x);
        sum += 1.0 - exp(-sqrt(near) * 6.0);
    }
    float who = 0.0; float best = 9.0; for (int j = 0; j < 5; j++) { float2 v = z - root[j]; float m = dot(v, v); if (m < best) { best = m; who = float(j); } }
    float smooth1 = sum * 1.6; float l = level(who / 5.0 + 0.08);
    float ring = 0.5 + 0.5 * cos(smooth1 * 1.3 - t * 1.2); float light = (0.95 - 0.055 * smooth1) * (0.35 + 0.65 * l) * (0.72 + 0.36 * ring) + 0.18 * kick * exp(-smooth1 * 0.2);
    float2 h = (xy - size / 2.0) * k; float spot = 9.0; for (int j = 0; j < 5; j++) { spot = min(spot, length(h - root[j])); }
    float3 c = shade(who / 4.0, max(0.03, light)); return done(c + exp(-spot * 26.0) * (0.6 + 0.8 * kick), xy);
}
""",
    // ---- Physics
    "young" to BASE + MUSIC + """
uniform float gap;
uniform float wave;
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float tall = max(size.x, size.y) / s; if (size.x > size.y) p = float2(p.y, -p.x);
    float wall = tall * 0.5 - 0.16 * tall; float k = 6.2831853 / wave; float go = t * 9.0; float y = wall - p.y; float3 c;
    if (y < 0.0) { float a = 0.5 + 0.5 * cos(k * y - go); c = shade(0.15, 0.08 + 0.75 * a * a * a * (0.4 + loud)); }
    else {
        float r1 = length(float2(p.x - gap, y)) + 1e-4; float r2 = length(float2(p.x + gap, y)) + 1e-4;
        float a1 = cos(k * r1 - go) / sqrt(r1 * 5.0 + 0.4); float a2 = cos(k * r2 - go) / sqrt(r2 * 5.0 + 0.4); float a = a1 + a2; float l = level(clamp(y / tall, 0.0, 1.0));
        float both = cos(k * (r1 - r2) / 2.0); both *= both;
        float b = a * a * (0.55 + 1.5 * l); c = shade(a > 0.0 ? 0.12 + 0.4 * min(1.0, y / tall) : 0.62 + 0.3 * min(1.0, y / tall), 0.05 + 0.16 * both * (0.5 + l) + b * 1.15);
        // The screen at the far end adds up what arrives: bright where the waves agree
        float far = smoothstep(0.075, 0.055, wall + tall * 0.5 - y); c = mix(c, shade(0.95, 0.06 + 1.45 * both * (0.45 + 0.7 * loud) * exp(-p.x * p.x * 3.0)), far);
    }
    float px = 1.5 / s; float bar = smoothstep(0.012 + px, 0.012, abs(y)) * smoothstep(0.0, px * 2.0, min(abs(p.x - gap), abs(p.x + gap)) - 0.022);
    return done(mix(c, float3(0.62, 0.66, 0.78) * (0.5 + 0.3 * kick), bar), xy);
}
""",
    "einstein" to BASE + MUSIC + """
uniform float2 tilt;
float sky(float3 d) {
    float2 u = float2(atan(d.z, d.x) * 28.0, asin(clamp(d.y, -1.0, 1.0)) * 28.0); float2 i = floor(u); float h = hash(i + 7.0); float2 o = fract(u) - 0.2 - 0.6 * float2(hash(i + 3.1), hash(i + 9.7));
    return h > 0.62 ? exp(-dot(o, o) * 260.0) * (h - 0.55) * 3.0 : 0.0;
}
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; if (size.y > size.x) p = float2(p.x * 0.94 - p.y * 0.34, p.x * 0.34 + p.y * 0.94);
    // Follow the light backwards from the eye through curved space. One unit is the size of the hole.
    float ct = tilt.x; float st = tilt.y; float3 o = float3(0.0, 19.0 * st, -19.0 * ct); float3 f = float3(0.0, -st, ct); float3 up = float3(0.0, ct, st);
    float3 v = normalize(f * 1.45 + float3(1.0, 0.0, 0.0) * p.x - up * p.y); float3 h = cross(o, v); float h2 = dot(h, h); float3 c = float3(0.0); float left = 1.0; float r = 19.0; float lost = 0.0;
    float skip = max(0.0, dot(-o, v) - 11.0); o += v * skip;
    for (int i = 0; i < 96; i++) {
        r = length(o); if (r < 1.02) { lost = 1.0; break; } if (r > 14.0 && dot(o, v) > 0.0) break;
        float dt = clamp(r * 0.11, 0.050, 0.9); float3 was = o; v += -1.5 * h2 * o / (r * r * r * r * r) * dt; o += v * dt;
        if (was.y * o.y < 0.0) {
            float3 q = mix(was, o, was.y / (was.y - o.y)); float d = length(q.xz);
            if (d > 2.4 && d < 9.5) {
                float a = atan(q.z, q.x); float spin = a - t * 5.5 / pow(d, 1.5) * 2.2; float u = (d - 2.4) / 7.1; float l = level(u * 0.9);
                float n = 0.55 + 0.25 * sin(d * 9.0 + sin(spin * 2.0) * 1.6) + 0.20 * sin(d * 21.0 - spin * 3.0) * sin(spin * 5.0 + d * 3.0);
                // The side that rushes towards us looks brighter
                float beam = 1.0 + 0.62 * (-q.x / d) / sqrt(d * 0.42); float glow = n * smoothstep(0.0, 0.05, u) * pow(1.0 - u, 1.4 - 0.95 * l) * (0.30 + 2.1 * l + 0.55 * kick + 1.5 * kick * exp(-abs(u - (1.0 - kick)) * 6.0)) * beam * beam;
                c += left * shade(clamp(1.05 - u * 1.25, 0.0, 1.0), 1.0 + 0.75 * (1.0 - smoothstep(0.0, 0.25, u))) * glow; left *= 1.0 - clamp(glow * 0.75, 0.0, 0.85);
            }
        }
    }
    // Rays of sound far behind the hole. Their light is bent round it like that of the stars. Bass below, treble above.
    float3 e = normalize(v); float a2 = abs(atan(e.x, -dot(e, up))) / 3.14159; float m2 = level(a2); float ray = 0.5 + 0.5 * cos(a2 * 150.0); float off = length(float2(e.x, dot(e, up))); float3 halo = shade(a2, 1.0) * m2 * m2 * ray * ray * smoothstep(0.02, 0.20, off) * exp(-off * (4.6 - 3.4 * m2)) * 1.5;
    if (lost < 0.5) c += left * (float3(1.0) * sky(normalize(v)) * (0.5 + 2.0 * level(0.85)) + NIGHT * 0.7 + halo);
    return done(1.0 - exp(-c * 1.35), xy);
}
""",
    "chladni" to BASE + MUSIC + """
uniform float4 mode;
uniform float mixing;
float plate(float2 p, float2 m) { return cos(m.x * p.x) * cos(m.y * p.y) - cos(m.y * p.x) * cos(m.x * p.y); }
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s * 3.14159265; float shake = 0.010 * bass;
    float f = mix(plate(p, mode.xy), plate(p, mode.zw), mixing) * (1.0 + 0.1 * sin(t)); float e = 0.01;
    float gx = mix(plate(p + float2(e, 0.0), mode.xy), plate(p + float2(e, 0.0), mode.zw), mixing) - f; float gy = mix(plate(p + float2(0.0, e), mode.xy), plate(p + float2(0.0, e), mode.zw), mixing) - f;
    // How far away the nearest still line is. Sand gathers there, because everywhere else it is thrown about.
    float d = abs(f) / (length(float2(gx, gy)) / e + 0.6); float r = length(p) / 3.14159265; float l = level(r * 0.9); float w = 0.030 + 0.040 * l + shake;
    float grain = max(1.0, s / 420.0); float2 g = floor(xy / grain); float n = hash(g); float n2 = hash(g + 91.7 + floor(t * 9.0)); float many = exp(-d * d / (w * w));
    float sand = step(n, many * 0.92) * (0.55 + 0.6 * n2 * hash(g + 5.0)); float stray = step(0.994 - 0.01 * bass, n2) * 0.5;
    float3 c = shade(pong(r * 1.6 - t * 0.12), 0.07 + 0.22 * abs(f) * (0.3 + l) + 0.22 * many); c += shade(pong(r * 1.6 - t * 0.12 + 0.55), 1.15 + 0.35 * l + 0.3 * kick) * (sand * (0.5 + 0.6 * l) + stray);
    return done(c, xy);
}
""",
    "schrodinger" to BASE + MUSIC + """
uniform float3 one;
uniform float3 two;
uniform float2 peak;
uniform float2 share;
uniform float2 clock;
uniform float wide;
float orbital(float2 p, float3 q) {
    float r = length(p) + 1e-4; float x = p.y / r; float s = sqrt(max(0.0, 1.0 - x * x)); float n = q.x; float l = q.y; float m = q.z;
    float a = 1.0; for (int i = 0; i < 4; i++) { if (float(i) < m) a *= -(2.0 * float(i) + 1.0) * s; }
    float b = 0.0; for (int i = 0; i < 5; i++) { float k = m + float(i) + 1.0; if (k <= l) { float c = ((2.0 * k - 1.0) * x * a - (k + m - 1.0) * b) / (k - m); b = a; a = c; } }
    float h = 2.0 * r / n; float al = 2.0 * l + 1.0; float g = 1.0; float e = 0.0;
    for (int i = 0; i < 6; i++) { float k = float(i) + 1.0; if (k <= n - l - 1.0) { float c = ((2.0 * k - 1.0 + al - h) * g - (k - 1.0 + al) * e) / k; e = g; g = c; } }
    float side = mod(m, 2.0) > 0.5 && p.x < 0.0 ? -1.0 : 1.0; return pow(h, l) * exp(-h / 2.0) * g * a * side;
}
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s * wide; float a = orbital(p, one) / peak.x; float b = orbital(p, two) / peak.y;
    // Two states at once: the cloud beats at the difference between their energies
    float re = share.x * a * clock.x + share.y * b; float im = share.x * a * clock.y; float d = sqrt(re * re + im * im); float r = length(p) / wide * 2.0; float l = level(clamp(r * 0.7, 0.0, 1.0));
    float phase = 0.5 + 0.5 * re / max(d, 1e-6); float cloud = pow(d, 0.62); float g = hash(floor(xy / max(1.0, s / 700.0)) + floor(t * 12.0) * 3.7);
    float lines1 = smoothstep(0.75, 1.0, cos(cloud * 28.0 - t * 1.5)) * cloud; float dots1 = step(g, min(0.85, d * d * 3.0)) * 0.30;
    float3 c = shade(mix(0.08, 0.80, phase), 0.04 + cloud * (0.45 + 0.85 * l + 0.55 * kick) + 0.16 * lines1 + dots1 * (0.6 + l)); return done(c + tone(1.0) * exp(-length(p) * 7.0 / wide * 6.0) * (0.35 + kick), xy);
}
""",
    "fresnel" to BASE + MUSIC + """
uniform float hop;
uniform float wow;
float fn(float2 p) { float2 i = floor(p); float2 f = p - i; f = f * f * (3.0 - 2.0 * f); return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), f.x), mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x), f.y); }
float3 air(float2 p, float tall) { float n = fn(p * 2.2 + t * 0.03) * 0.6 + fn(p * 5.0 - t * 0.05) * 0.4; float3 c = mix(NIGHT * 0.6, tone(n) * 0.30, 0.35 + 0.4 * n) * (0.7 + 0.5 * loud); for (int k = 0; k < 2; k++) { float m = float(k); float2 g = p * (3.0 + 2.5 * m) + float2(m * 4.0 + 0.05 * t, -0.04 * t); float2 i = floor(g); float h = hash(i + m * 7.0); float d = length(g - i - 0.5 - 0.5 * (float2(hash(i + 1.0), hash(i + 2.0)) - 0.5)); c += tone(h) * step(0.45, h) * smoothstep(0.34, 0.26, d) * (0.6 + 0.6 * smoothstep(0.16, 0.30, d)) * (0.05 + 0.30 * level(fract(h * 7.0))); } return c; }
// What a film of thickness [film], in millionths of a metre, gives back of white light
float3 skin(float film) { float3 phase = 2.0 * 3.14159265 * 1.33 * max(film, 0.0) / float3(0.650, 0.532, 0.450); return 0.5 - 0.5 * cos(phase * 2.0) * exp(-film * 0.55); }
float4 bubble(float2 p, float2 o, float R, float seed) {
    float2 v = (p - o) / R; float a = atan(v.y, v.x); v /= 1.0 + (0.020 + 0.030 * abs(hop)) * sin(a * 2.0 + t * 1.3 + seed) + 0.012 * sin(a * 3.0 - t * 1.9 + seed) + 0.05 * hop * cos(a * 2.0); float r = length(v); if (r > 1.0) return float4(0.0); float z = sqrt(max(0.0, 1.0 - r * r)); float3 n = float3(v, z);
    // Currents in the skin: it is thin above and thick below, and slides round slowly
    float2 q = float2(atan(n.x, n.z + 0.25) * 1.3 + 0.06 * t + seed, n.y * 1.5); float2 e = float2(fn(q * 1.6 + float2(0.0, 0.10 * t)), fn(q * 1.6 + 7.0 - 0.08 * t)) - 0.5; float swirl = fn(q * float2(1.6, 3.4) + e * 2.6) * 0.65 + fn(q * float2(3.6, 8.0) + e * 4.0 + 3.0) * 0.35; float l = level(clamp(0.5 - 0.5 * n.y, 0.0, 1.0));
    float film = 0.06 + 0.70 * pow(clamp(n.y * 0.5 + 0.5 + 0.10 * hop, 0.0, 1.0), 1.25) + 0.36 * (swirl - 0.35) + 0.05 * l * sin(n.y * 40.0 - t * 4.0); float edge = pow(1.0 - z, 1.6); float3 c = skin(film * (0.75 + 0.8 * (1.0 - z))); c = mix(c, c * (0.35 + 1.35 * tone(pong(film * 2.2))), 0.42); float black = smoothstep(0.10, 0.02, film); c *= 1.0 - 0.9 * black;
    float see = (0.16 + 0.95 * edge + 0.40 * l * (0.3 + swirl)) * (0.8 + 0.5 * loud); float3 col = c * see;
    // Windows and lamps, mirrored on the front and upside down on the back
    float3 rr = reflect(float3(0.0, 0.0, -1.0), n); float2 w = rr.xy / (0.35 + abs(rr.z)); float2 u = (w - float2(-0.95, -1.05)) / float2(0.46, 0.60); float pane = smoothstep(1.0, 0.86, max(abs(u.x), abs(u.y))) * smoothstep(0.03, 0.08, abs(u.x)) * smoothstep(0.03, 0.07, abs(u.y)); float2 u2 = (w - float2(0.80, 0.98)) / float2(0.30, 0.36); float pane2 = smoothstep(1.0, 0.7, max(abs(u2.x), abs(u2.y))) * smoothstep(0.03, 0.10, abs(u2.x)); col += (pane * 0.75 + pane2 * 0.28) * mix(float3(1.0), c + 0.35, 0.4) * (0.75 + 0.4 * kick); col += float3(1.0) * exp(-length(v - float2(-0.42, -0.50)) * 26.0) * 0.8;
    col += mix(tone(pong(a * 0.32 + t * 0.03)), float3(1.0), 0.35) * exp(-(1.0 - r) * 46.0) * (0.45 + 0.7 * level(abs(a) / 3.1416)); return float4(col, smoothstep(1.0, 0.985, r) * (0.10 + 0.55 * edge));
}
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float tall = size.y / s; float wide = size.x / s; float2 o = float2(0.025 * sin(t * 0.31), 0.03 * sin(t * 0.43) - 0.02 * hop); float R = 0.40 * (1.0 + 0.05 * hop + 0.05 * wow); float2 v = (p - o) / R; float r = length(v); float2 bend = r < 1.0 ? o + v * R * (1.0 - 0.10 * (1.0 - r * r)) : p; float3 c = air(bend, tall);
    // Small ones rise in the background and in front
    for (int k = 0; k < 9; k++) { float n = float(k); float h = hash(float2(n, 3.0)); float life = fract(t * (0.030 + 0.03 * h) + n * 0.37); float2 at = float2((hash(float2(n, 9.0)) - 0.5) * wide * 1.05 + 0.05 * sin(t * 0.7 + n * 2.0), (0.62 - life * 1.24) * tall); float R1 = (0.025 + 0.075 * h * h) * (0.85 + 0.45 * level(n / 8.0) + 0.6 * wow); if (length(p - at) < R1 * 1.05) { float4 b = bubble(p, at, R1, n * 3.7); c = c * (1.0 - b.a) + b.rgb * smoothstep(0.0, 0.08, life) * smoothstep(1.0, 0.92, life); } }
    if (r < 1.1) { float4 b = bubble(p, o, R, 0.0); c = c * (1.0 - b.a) + b.rgb; } c += tone(0.6) * exp(-abs(r - 1.0) * 9.0) * step(1.0, r) * (0.05 + 0.14 * kick); float burst = 1.0 - wow; c += tone(pong(r * 0.8)) * exp(-abs(r - 1.0 - burst * 2.2) * 14.0) * wow * 0.5; return done(c * (1.0 + 0.1 * c) / (1.0 + 0.22 * c), xy);
}
""",    "tesla" to BASE + MUSIC + """
uniform float2 wave[8];
uniform float orb;
float soft(float x) { float i = floor(x); float f = x - i; f = f * f * (3.0 - 2.0 * f); return mix(hash(float2(i, 7.3)), hash(float2(i + 1.0, 7.3)), f) * 2.0 - 1.0; }
float wrap(float a) { return a - 6.2831853 * floor(a / 6.2831853 + 0.5); }
float3 hue(float x) { return 0.55 + 0.45 * cos(6.2831853 * (x + float3(0.0, 0.33, 0.67))); }
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0 + 0.013) / s; float r = length(p) + 1e-5; float a = atan(p.y, p.x); float px = 1.0 / s; float3 c = NIGHT * (1.0 - 0.35 * r);
    float out1 = smoothstep(orb - 0.004, orb + 0.010, r); float3 g = float3(0.0);
    if (r > orb - 0.01) {
        // Outside: every beat runs outwards along nine turning arms, each arm its own colour
        float beat = 0.0; for (int i = 0; i < 8; i++) { float v = (r - orb - wave[i].x * 0.46) / (0.055 + 0.05 * wave[i].x); beat += wave[i].y * exp(-wave[i].x * 0.55) * exp(-v * v * (v > 0.0 ? 2.6 : 0.8)); }
        float q = clamp((r - orb) / 0.85, 0.0, 1.0); float lift = min(beat, 1.6);
        for (int i = 0; i < 2; i++) {
            // Two sets of arms; the second is finer, turns more tightly and shivers more
            float n = float(i); float many = 9.0 - n * 2.0; float swirl = log(max(r, 0.01) / orb) * (2.1 + n * 1.1); float shiver = (0.05 + 0.13 * lift) * sin(r * (46.0 + 24.0 * n) - t * 7.0 + n * 2.0) * smoothstep(0.0, 0.12, r - orb);
            float u = (a - swirl + t * (0.42 + 0.20 * n) + shiver * 0.45) / 6.2831853 * many; float arm = floor(u + 0.5); float d = abs(u - arm) / many * 6.2831853 * r; float id = arm - many * floor(arm / many);
            float3 ink = mix(tone(pong(id * 0.37 + n * 0.5)), hue(id / many + n * 0.08), 0.55); float on = (0.05 + 0.16 * level(q)) + lift * (0.95 - 0.35 * n); float wide = (0.0022 + 0.0050 * lift + 0.004 * q) * (1.0 - 0.35 * n);
            c += out1 * ink * on * (wide / (d + wide) * 0.55 + 1.15 * exp(-d * d / (wide * wide)) + 0.35 * exp(-d * 22.0)) * (1.0 - 0.55 * q);
            c += out1 * float3(1.0) * lift * 0.40 * exp(-d * d / (wide * wide * 0.16)) * (1.0 - q);
        }
        c += out1 * hue(a / 6.2831853 + r * 0.6 - t * 0.06) * lift * 0.10;
    }
    // Inside the glass
    float in1 = 1.0 - smoothstep(orb - 0.006, orb - 0.002, r);
    if (r < orb) {
    float b = min(r / orb, 1.0); g = tone(0.35) * (0.03 + 0.07 * loud) * (1.0 - b * 0.5) + tone(0.1) * 0.09 * b * b; float ball = orb * 0.17 * (1.0 + 0.08 * kick);
    for (int i = 0; i < 11; i++) {
        float n = float(i); float l = level(n / 10.0); float on = 0.25 + 0.95 * l; float2 far = float2(n * 2.3999632 + 0.55 * sin(t * 0.31 + n * 1.7) + 0.35 * soft(t * 0.5 + n * 11.0), 0.74 + 0.25 * sin(n * 1.9 + t * 0.23));
        // Some reach towards us and end on the front of the glass, the others end at its rim
        float reach = orb * far.y; float k = clamp(r / reach, 0.0, 1.0); float jag = 0.0; float size1 = 0.34; float step1 = 5.0;
        for (int j = 0; j < 4; j++) { jag += size1 * soft(k * step1 + n * 17.0 + float(j) * 5.0 - t * (1.2 + float(j) * 0.9)); size1 *= 0.52; step1 *= 2.1; }
        float bend = (jag * k * (1.25 - k)) + 0.25 * k * k * sin(t * 0.7 + n); float side = wrap(a - far.x - bend); float d = abs(side) * r; float along = smoothstep(reach + 0.012, reach - 0.02, r) * step(abs(side), 1.5);
        float fork = abs(wrap(side - 0.42 * max(0.0, k - 0.45) * (1.0 + 0.6 * soft(k * 9.0 + n * 3.0 - t * 2.0)))) * r; float fork2 = abs(wrap(side + 0.50 * max(0.0, k - 0.62) * (1.0 + 0.6 * soft(k * 11.0 + n * 5.0 - t * 2.3)))) * r;
        float thin = 0.0016 + 0.0016 * l; float3 ink = mix(tone(pong(n * 0.23 + k * 0.6 + t * 0.05)), hue(n * 0.13 + k * 0.25), 0.30);
        float core = thin / (d + thin * 0.55); float arms = (thin * 0.6 / (fork + thin * 0.6)) * smoothstep(0.45, 0.55, k) + (thin * 0.5 / (fork2 + thin * 0.6)) * smoothstep(0.62, 0.72, k);
        g += along * on * (ink * (0.34 * core + 0.55 * core * core + 0.40 * arms * arms + 0.16 * exp(-d * 60.0)) + float3(1.0) * 0.40 * core * core * core * (1.0 - 0.5 * k));
        float2 tip = reach * float2(cos(far.x + 0.25 * sin(t * 0.7 + n)), sin(far.x + 0.25 * sin(t * 0.7 + n))); float2 v = p - tip; float m = dot(v, v) / (orb * orb); g += ink * on * (0.55 * exp(-m * 260.0) + 0.16 * exp(-m * 40.0)); g += on * 0.45 * exp(-m * 1500.0);
    }
    // The metal ball in the middle, with the glow around it
    float e = r / ball; float metal = 1.0 - smoothstep(1.0 - 2.0 * px / ball, 1.0, e); float2 nl = p / ball; float up = sqrt(max(0.0, 1.0 - dot(nl, nl))); float lamp = max(0.0, dot(float3(nl, up), normalize(float3(-0.5, -0.6, 0.7))));
    g += mix(tone(0.6), float3(1.0), 0.35) * (0.55 + 0.9 * kick) * exp(-max(0.0, e - 1.0) * 1.7); g = mix(g, mix(tone(0.5), float3(1.0), 0.45) * (0.22 + 0.5 * lamp + 0.55 * kick) + pow(lamp, 18.0) + tone(0.8) * pow(1.0 - up, 2.0) * 0.8, metal);
    // The glass: a bright rim, a window reflected high on the left and a softer light low on the right
    float edge = pow(b, 14.0); g += mix(tone(0.15), float3(1.0), 0.25) * edge * (0.30 + 0.30 * loud); g += tone(0.8) * pow(b, 5.0) * 0.16;
    float2 w = p / orb; float arc = length(w); float shine = smoothstep(0.035, 0.0, abs(arc - 0.86)) * smoothstep(0.62, 0.15, abs(wrap(a + 2.25))); g += float3(1.0) * shine * 0.38; float2 o = (w - float2(-0.42, -0.56)); o = float2(o.x * 0.82 + o.y * -0.57, o.x * 0.57 + o.y * 0.82); g += float3(1.0) * 0.20 * smoothstep(1.0, 0.2, length(o / float2(0.20, 0.09)));
    float low = smoothstep(0.03, 0.0, abs(arc - 0.90)) * smoothstep(0.45, 0.1, abs(wrap(a - 0.85))); g += tone(0.7) * low * 0.35;
    }
    c = mix(c, g, in1); c += mix(tone(0.4), float3(1.0), 0.5) * exp(-abs(r - orb) / (px * 1.6)) * 0.75; c += out1 * mix(tone(0.5), hue(a / 6.2831853 + t * 0.03), 0.3) * exp(-(r - orb) * 15.0) * (0.16 + 0.35 * kick + 0.2 * loud);
    return done(1.0 - exp(-c * 1.5), xy);
}
""",
    // ---- The club
    "mirrorball" to BASE + CLUB + """
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0 + 0.013) / s; float tall = size.y / s; float2 o = float2(0.0, -0.10 * tall); float R = 0.235 + 0.006 * kick; float2 v = p - o; float r = length(v); float spin = t * 0.32; float px = 1.0 / s;
    // The room: every little mirror throws its own spot of light on the walls, and they all wander together
    float3 c = NIGHT * (1.15 - 0.4 * length(p)) + lamp(t * 0.02) * 0.05 * loud;
    for (int k = 0; k < 2; k++) {
        float n = float(k); float3 d = normalize(float3(v, 0.42 + 0.30 * n)); float lat = asin(clamp(d.y, -1.0, 1.0)); float row = floor(lat * (7.0 + 2.0 * n)); float many = max(5.0, floor(26.0 * cos((row + 0.5) / (7.0 + 2.0 * n)))); float lon = (atan(d.x, d.z) + spin * (n < 0.5 ? 1.0 : -0.8) + 6.2831853) / 6.2831853 * many; float2 id = float2(floor(lon), row + 40.0 * n);
        float2 f = float2(fract(lon), fract(lat * (7.0 + 2.0 * n))) - 0.5 - 0.22 * (float2(hash(id + 1.7), hash(id + 8.3)) - 0.5); float l = level(hash(id + 4.1)); float spot = exp(-dot(f, f) * (26.0 - 10.0 * n)); float on = smoothstep(0.25, 0.4, hash(id + 2.9));
        c += lamp(hash(id) + beats * 0.125) * spot * on * (0.12 + 0.95 * l + 0.25 * kick) * (0.80 - 0.35 * n) * smoothstep(R * 0.9, R * 1.9, r);
    }
    // Shafts of light through the haze
    float a = atan(v.y, v.x); float shaft = 0.0; for (int k = 0; k < 3; k++) { float n = float(k); shaft += pow(0.5 + 0.5 * cos(a * (7.0 + 4.0 * n) + spin * (3.0 + 2.0 * n) * (n == 1.0 ? -1.0 : 1.0) + n * 1.9), 9.0); }
    c += lamp(a / 6.2831853 + t * 0.03) * shaft * (0.05 + 0.22 * loud + 0.12 * kick) * exp(-max(0.0, r - R) * 1.7);
    float cord = smoothstep(0.0035 + px, 0.0035, abs(v.x)) * step(v.y, -R * 0.9); c = mix(c, float3(0.30, 0.32, 0.40) * (0.6 + 0.4 * loud), cord * 0.9);
    // The ball: rows of flat mirrors, each reflecting one direction of the room
    float2 q = v / R; float m = dot(q, q); float in1 = 1.0 - smoothstep(1.0 - 2.5 * px / R, 1.0, sqrt(m)); float3 n3 = float3(q, sqrt(max(0.0, 1.0 - m))); float lat = asin(clamp(n3.y, -1.0, 1.0)); float rows = 17.0; float band = lat / 3.1415927 * rows + 0.5 * rows; float row = floor(band); float mid = ((row + 0.5) - 0.5 * rows) / rows * 3.1415927; float many = max(4.0, floor(34.0 * cos(mid)));
    float lon = (atan(n3.x, n3.z) + spin + 12.5663706) / 6.2831853 * many; float col = floor(lon); float al = (col + 0.5) / many * 6.2831853 - spin; float3 flat1 = float3(sin(al) * cos(mid), sin(mid), cos(al) * cos(mid)); float2 id = float2(col, row); flat1 = normalize(flat1 + 0.10 * (float3(hash(id + 3.0), hash(id + 5.0), hash(id + 7.0)) - 0.5));
    float3 back = 2.0 * flat1.z * flat1 - float3(0.0, 0.0, 1.0); float3 g = NIGHT * 0.6 + float3(0.10, 0.11, 0.15) * (0.6 + 0.4 * back.y * -1.0);
    for (int k = 0; k < 6; k++) { float n = float(k); float w = n * 1.0471976 + t * 0.21; float3 from = normalize(float3(cos(w) * 0.9, -0.55 + 0.7 * sin(n * 2.1 + t * 0.17), sin(w) * 0.7 + 0.25)); float hit = max(0.0, dot(back, from)); g += lamp(n / 6.0 + beats * 0.125) * (pow(hit, 5.0) * 0.50 + pow(hit, 60.0) * 2.6) * (0.35 + 0.95 * level(n / 5.0)); }
    float wink = pow(hash(id + floor(t * 5.0) * 0.37), 22.0); g += float3(1.0) * wink * (0.8 + 1.6 * kick); g *= 0.55 + 0.45 * n3.z; float2 e = abs(float2(fract(lon), fract(band)) - 0.5); float gap = max(e.x * (1.0 + 0.02 * many / max(0.2, n3.z)), e.y); g *= 1.0 - 0.85 * smoothstep(0.42, 0.49, gap);
    c = mix(c, g, in1); c += lamp(t * 0.03 + 0.3) * exp(-max(0.0, r - R) * 9.0) * (1.0 - in1) * (0.10 + 0.25 * kick + 0.12 * loud);
    return done(1.0 - exp(-c * 1.45), xy);
}
""",
    "dancefloor" to BASE + CLUB + """
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0 + 0.013) / s; float tall = size.y / s; float wide = size.x / s; float sky = -0.13 * tall; float y = p.y - sky; float3 c = float3(0.0); float px = 1.0 / s;
    // The wall behind: a screen of light that shows the music, and its mirror image in the floor
    float up = abs(y); float shown = y < 0.0 ? 1.0 : 0.38; float w = (p.x / wide + 0.5) * 24.0; float col = floor(w); float l = level(abs(col - 11.5) / 11.5 * 0.95); float roof = 0.37 * tall; float cells = 20.0; float h = up / roof * cells; float seg = floor(h); float lit = step(seg + 0.5, l * cells * 0.92 + 1.0); float2 f = abs(float2(fract(w), fract(h)) - 0.5);
    float led = smoothstep(0.44, 0.36, f.x) * smoothstep(0.40, 0.30, f.y); float3 ink = lamp(seg / cells * 0.8 + beats * 0.125 + abs(col - 11.5) * 0.012); c += ink * led * (0.05 + lit * (0.42 + 0.65 * l)) * step(up, roof) * shown;
    if (y > 0.0) {
        // The floor: squares of light running away from us
        float z = 0.30 / (y + 0.012); float2 g = float2(p.x * z * 4.4 + 0.5, z * 4.6 + 0.5); float2 id = floor(g); float2 e = abs(fract(g) - 0.5); float blur = clamp(z * z * px * 14.0, 0.015, 0.5); float ring = length(id - float2(0.0, 3.0)); float turn = mod(beats, 32.0); float two = floor(beats / 2.0);
        float check = mod(id.x + id.y + two, 2.0); float wave = 0.5 + 0.5 * sin(ring * 1.35 - t * 4.2); float line1 = 0.5 + 0.5 * sin((id.x + id.y) * 1.1 + t * 3.0); float show = turn < 8.0 ? check : (turn < 16.0 ? wave : (turn < 24.0 ? line1 : (hash(id + two * 3.1) > 0.45 ? 1.0 : 0.0)));
        float mine = level(hash(id * 1.3 + 2.0)); float on = show * (0.30 + 0.85 * mine) + 0.30 * kick * show; float tile = smoothstep(0.47, 0.47 - blur, max(e.x, e.y)); float soft1 = 1.0 - 0.55 * dot(e, e) * 4.0; float far = exp(-z * 0.13);
        float3 q = lamp(hash(id + 0.5 * two) * 0.65 + ring * 0.05 + beats * 0.0625); c = c * 0.55 + (q * on * soft1 * tile * 1.15 + q * 0.035 * tile + q * on * 0.10) * far; c += float3(1.0) * pow(on * tile * soft1, 3.0) * 0.16 * far;
    }
    // Lamps under the roof, sweeping through the haze
    for (int k = 0; k < 6; k++) {
        float n = float(k); float2 o = float2((n - 2.5) / 5.4 * wide * 0.95, -0.52 * tall); float aim = 0.62 * sin(t * (0.62 + 0.07 * n) + n * 2.1) + (2.5 - n) * 0.07; float2 v = rot(p - o, aim); float len = max(v.y, 0.0); float side = abs(v.x) / (0.012 + len * 0.085); float on = 0.10 + 0.80 * level(n / 5.0); float3 q = lamp(n / 6.0 + beats * 0.125);
        c += q * on * exp(-side * side * 1.6) * exp(-len * 0.95) * 0.42 * step(0.0, v.y); c += q * on * exp(-dot(p - o, p - o) * 260.0) * 1.3;
    }
    c += lamp(t * 0.02) * exp(-abs(y) * 13.0) * (0.10 + 0.25 * loud); return done(1.0 - exp(-c * 1.5), xy);
}
""",
    "crowd" to BASE + CLUB + """
uniform float hop;
uniform float wow;
float limb(float2 p, float2 a, float2 b, float r0, float r1) { float2 v = b - a; float k = clamp(dot(p - a, v) / dot(v, v), 0.0, 1.0); return length(p - a - v * k) - mix(r0, r1, k); }
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0 + 0.013) / s; float tall = size.y / s; float wide = size.x / s; float px = 1.0 / s; float2 o = float2(0.0, 0.10 * tall); float3 c = NIGHT * 0.7;
    // The stage: fans of light from behind, and a round screen
    float2 v = p - o; float r = length(v); float a = atan(v.x, -v.y);
    for (int k = 0; k < 9; k++) { float n = float(k); float at = (n - 4.0) * 0.30 + 0.16 * sin(t * 0.7 + n * 1.3) * (mod(n, 2.0) < 1.0 ? 1.0 : -1.0); float d = abs(a - at); float w = 0.030 + 0.030 * kick; float on = 0.12 + 0.95 * level(abs(n - 4.0) / 4.0); c += lamp(n / 9.0 + beats * 0.125) * on * (exp(-d * d / (w * w)) * 0.55 + exp(-d * 9.0) * 0.12) * exp(-r * 0.75) * smoothstep(0.05, 0.25, r); }
    float2 m = p - float2(0.0, -0.07 * tall); float e = length(m); float ang = atan(m.y, m.x); float round1 = 0.20 + 0.02 * kick; float bars1 = level(abs(fract(ang / 6.2831853 + 0.25) * 2.0 - 1.0)); float spoke = smoothstep(0.42, 0.30, abs(fract(ang / 6.2831853 * 48.0) - 0.5)); float reach = round1 + 0.02 + 0.17 * bars1;
    c += lamp(ang / 6.2831853 + t * 0.04) * spoke * smoothstep(reach + px * 2.0, reach, e) * smoothstep(round1, round1 + 0.012, e) * 1.0; c += lamp(t * 0.05) * (exp(-abs(e - round1) * 160.0) * (0.8 + kick) + exp(-abs(e - round1) * 16.0) * 0.30); float disc = 0.5 + 0.5 * cos(e * 90.0 - t * 7.0); c += lamp(0.3 + e * 2.0 - t * 0.05) * disc * smoothstep(round1, round1 - 0.02, e) * (0.12 + 0.55 * loud);
    c += lamp(0.5 + t * 0.03) * exp(-abs(p.y - 0.17 * tall) * 7.0) * (0.12 + 0.30 * loud + 0.15 * kick);
    // The crowd: three rows of dancers seen from behind, hands in the air
    if (p.y > 0.10 * tall) {
    for (int row = 0; row < 3; row++) {
        float n = float(row); float big = 0.105 + 0.055 * n; float base = tall * (0.245 + 0.085 * n); float cell = p.x / (big * 1.25) + n * 0.37; float best = 9.0; float who = 0.0;
        for (int k = -1; k < 2; k++) {
            float i = floor(cell) + float(k); float h1 = hash(float2(i, n * 7.0 + 1.0)); float h2 = hash(float2(i, n * 7.0 + 2.0)); float h3 = hash(float2(i, n * 7.0 + 3.0)); float up1 = max(hop, -0.12) * (0.55 + 0.75 * h3) * (0.35 + 0.9 * loud) + 0.30 * wow * (0.5 + 0.5 * sin(t * 9.0 + h1 * 6.0)) * h3 + 0.02 * sin(t * 1.6 + h1 * 6.0); float sway = 0.12 * sin(t * 2.6 + h2 * 6.28);
            float2 q = float2((cell - i - 0.5 - 0.22 * (h1 - 0.5)) * 1.25, (p.y - base) / big + 0.35 * (h2 - 0.5) + up1); q.x -= sway * (0.6 - q.y) * 0.5; float d = length(q / float2(0.88, 1.0)) - 0.205; d = min(d, limb(q, float2(0.0, 0.16), float2(0.0, 0.34), 0.085, 0.11)); d = min(d, limb(q, float2(-0.19, 0.50), float2(0.19, 0.50), 0.135, 0.135)); d = min(d, limb(q, float2(0.0, 0.55), float2(0.0, 6.0), 0.30, 0.34));
            float lift1 = h1 > 0.35 ? 1.0 : 0.0; float lift2 = h3 > 0.45 ? 1.0 : 0.0; float w1 = 0.20 * sin(beats * 3.1416 + h2 * 1.6); float w2 = 0.20 * sin(beats * 3.1416 + h1 * 1.6 + 0.6);
            float2 e1 = lift1 > 0.5 ? float2(-0.46, 0.06) : float2(-0.42, 0.85); float2 f1 = lift1 > 0.5 ? float2(-0.36 + w1, -0.44 - 0.40 * max(hop, 0.0) - 0.15 * wow) : float2(-0.36, 1.2); float2 e2 = lift2 > 0.5 ? float2(0.46, 0.04) : float2(0.42, 0.85); float2 f2 = lift2 > 0.5 ? float2(0.34 + w2, -0.46 - 0.40 * max(hop, 0.0) - 0.15 * wow) : float2(0.36, 1.2);
            d = min(d, min(limb(q, float2(-0.26, 0.47), e1, 0.082, 0.062), limb(q, e1, f1, 0.060, 0.044))); d = min(d, min(limb(q, float2(0.26, 0.47), e2, 0.082, 0.062), limb(q, e2, f2, 0.060, 0.044))); d = min(d, min(length(q - f1) - 0.062, length(q - f2) - 0.062)); if (h2 > 0.55) { float glow1 = lift1 > 0.5 ? length((q - f1 + float2(0.0, 0.09)) * float2(1.0, 0.7)) : 9.0; c += float3(0.75, 0.86, 1.0) * exp(-glow1 * 16.0) * (1.0 - smoothstep(0.18, 0.42, loud)) * (0.7 + 0.3 * sin(t * 1.3 + h1 * 20.0)); } if (d < best) { best = d; who = h2; }
        }
        float edge = best * big; float3 body = NIGHT * (0.34 - 0.12 * n) + lamp(0.5 + t * 0.03) * 0.035 * (2.0 - n) * loud; float3 rim = lamp(who * 0.5 + beats * 0.125) * exp(min(edge, 0.0) / 0.0045) * (0.55 + 0.6 * loud + 0.5 * kick) * smoothstep(0.55, -0.30, (p.y - base) / big); body += rim * step(edge, 0.0); c = mix(c, body, smoothstep(px, -px, edge));
        c += lamp(0.45 + t * 0.03 + n * 0.1) * 0.045 * loud * smoothstep(0.0, 0.10 * tall, p.y - 0.17 * tall) * (2.0 - n);
    }
    }
    if (wow > 0.02) { for (int k = 0; k < 3; k++) { float n = float(k); float2 g = float2(p.x * (13.0 + 5.0 * n) + 0.6 * sin(p.y * 6.0 + t + n), p.y * (10.0 + 4.0 * n) - t * (2.2 + 0.7 * n) + n * 5.0); float2 i = floor(g); float h = hash(i + n * 31.0); float2 u = g - i - 0.5; float turn1 = t * (2.0 + 5.0 * h) + h * 20.0; u = rot(u, turn1); float bit = smoothstep(0.17, 0.13, abs(u.x)) * smoothstep(0.02 + 0.08 * abs(cos(turn1 * 1.7)), 0.0, abs(u.y) - 0.02) * step(0.66, h); c = mix(c, lamp(h * 3.0) * 1.5 + 0.15, bit * wow); } }
    return done(1.0 - exp(-c * 1.55), xy);
}
""",
    "groove" to BASE + CLUB + """
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0 + 0.013) / s; if (size.x > size.y) p = float2(p.y, -p.x); float tall = max(size.x, size.y) / s; float3 c = float3(0.0);
    // Broad ribbons in the taste of the seventies, bending round two slowly moving centres
    float2 a = float2(-0.42 + 0.10 * sin(t * 0.21), -0.24 * tall + 0.06 * sin(t * 0.17)); float2 b = float2(0.44 + 0.10 * cos(t * 0.19), 0.24 * tall + 0.06 * cos(t * 0.23)); float ra = length(p - a); float rb = length(p - b); float k = smoothstep(-0.32, 0.32, ra - rb + 0.10 * sin(p.x * 3.0 + t * 0.4)); float bump = 0.016 * kick;
    float f = mix(ra, 1.04 + 0.12 * sin(t * 0.13) - rb, k) + 0.035 * sin(p.x * 4.0 + p.y * 2.0 + t * 0.9) * (0.4 + loud) + bump; float wide = 0.086; float u = f / wide - t * 0.42; float i = floor(u); float g = u - i; float id = i - 7.0 * floor(i / 7.0); float l = level(id / 6.0); float px = 1.6 / s / wide;
    float fat = 0.40 + 0.085 * l + 0.02 * kick; float d = abs(g - 0.5); float on = smoothstep(fat + px, fat - px, d); float round1 = 1.0 - pow(d / fat, 2.0) * 0.55; float3 ink = lamp(id / 7.0 * 0.62 + 0.02 + 0.0025 * beats);
    c = mix(tone(0.2) * 0.07 + NIGHT * 0.5, ink * (0.42 + 0.62 * l + 0.14 * kick) * (0.55 + 0.45 * round1), on); c += on * float3(1.0) * pow(max(0.0, 1.0 - abs(g - 0.5 + 0.20) * 7.0), 2.0) * (0.10 + 0.22 * l);
    return done(c, xy);
}
""",
    "vinyl" to BASE + CLUB + """
half4 main(float2 xy) {
    float s = min(size.x, size.y); float fit = mix(1.0, 1.24, smoothstep(1.5, 1.9, size.y / size.x)); float2 p = (xy - size / 2.0 + 0.013) / s * fit; float r = length(p) + 1e-5; float a = atan(p.y, p.x); float px = 1.0 / s; float R = 0.455; float spin = t * 1.15; float far = length(size) / s * 0.5; float3 c = NIGHT * (1.1 - 0.5 * r);
    // Around the record: rings of light that leave it on the beat, and the notes standing in a circle
    float q = clamp((r - R) / max(0.05, far - R), 0.0, 1.0); float ring = 0.5 + 0.5 * cos(r * 34.0 - t * 5.0); c += lamp(r * 0.7 - t * 0.05) * pow(ring, 7.0) * (0.04 + 0.42 * level(q)) * (1.0 - 0.5 * q) * step(R, r); float w = a / 6.2831853 * 72.0; float l0 = level(abs(fract(a / 6.2831853 + 0.25) * 2.0 - 1.0)); float top = R + 0.022 + 0.20 * l0; c += lamp(a / 6.2831853 + t * 0.03) * smoothstep(0.38, 0.28, abs(fract(w) - 0.5)) * smoothstep(top + px, top - px, r) * smoothstep(R + 0.012, R + 0.016, r) * (0.55 + 0.6 * l0);
    float in1 = smoothstep(R + px, R - px, r);
    if (r < R + 0.01) {
        // The record: fine grooves, louder ones brighter, and the two bright fans that light makes on them
        float g = clamp((r - 0.165) / (R - 0.185), 0.0, 1.0); float l = level(g * 0.95); float fine = 0.5 + 0.5 * sin(r * 1500.0 * min(1.0, s / 900.0)); float song = smoothstep(0.012, 0.0, abs(fract(g * 5.0 + 0.02) - 0.02) * 0.2); float wob = 0.5 + 0.5 * sin(r * 210.0 + sin((a - spin) * 3.0) * 1.2);
        float3 d = float3(0.018, 0.020, 0.030) * (0.7 + 0.5 * fine) * (1.0 - 0.6 * song); float fan = pow(abs(cos(a + 0.75 + 0.05 * sin(r * 40.0))), 26.0); float fan2 = pow(abs(cos(a - 0.62)), 60.0); d += (mix(float3(0.8, 0.86, 1.0), lamp(0.55 + g * 0.3), 0.45) * fan * 0.34 + lamp(0.1 + g * 0.4) * fan2 * 0.42) * (0.55 + 0.45 * fine) * (0.55 + 0.45 * wob) * (1.0 - 0.7 * song);
        d += lamp(g * 0.8 + beats * 0.0625) * l * l * (0.16 + 0.24 * wob) * smoothstep(0.0, 0.03, g) * smoothstep(1.0, 0.97, g); d += lamp(g * 0.8 + 0.4) * 0.45 * kick * exp(-abs(g - (1.0 - kick)) * 26.0);
        float rim = smoothstep(0.006, 0.0, abs(r - R + 0.007)); d += float3(0.5, 0.55, 0.7) * rim * (0.20 + 0.6 * fan);
        // The label turns, so you can see the record is moving
        float2 v = rot(p, -spin); float b = atan(v.y, v.x); float lab = smoothstep(0.150 + px, 0.150 - px, r); float ray = b / 6.2831853 * 16.0; float e = abs(fract(ray) - 0.5) * 6.2831853 / 16.0 * r; float cut = smoothstep(0.25 * 6.2831853 / 16.0 * r - px, 0.25 * 6.2831853 / 16.0 * r + px, e); float3 face = mix(tone(0.12), tone(0.85), cut) * (0.62 + 0.25 * loud + 0.15 * kick); face = mix(face, tone(0.5) * 0.9, smoothstep(0.086 + px, 0.086 - px, r)); face = mix(face, float3(0.97), smoothstep(0.005, 0.005 - px * 1.5, abs(r - 0.092))); face = mix(face, float3(0.97), smoothstep(0.004, 0.004 - px * 1.5, abs(r - 0.141)));
        // Dhun's own mark on the label: five notes of different height
        float2 k = v / 0.052; float bar = floor(k.x * 2.5 + 2.5); float inside = step(abs(k.x), 1.0); float tall = 0.30 + 0.60 * level(bar / 4.0); float bx = abs(fract(k.x * 2.5 + 2.5) - 0.5); face = mix(face, float3(0.06, 0.07, 0.14), inside * smoothstep(0.34, 0.26, bx) * smoothstep(tall + 0.04, tall - 0.04, abs(k.y))); face *= 1.0 + 0.35 * fan;
        d = mix(d, face, lab); float pin = smoothstep(0.0095 + px, 0.0095 - px, r); d = mix(d, float3(0.75, 0.78, 0.86) * (0.6 + 0.4 * smoothstep(0.01, -0.01, p.x + p.y)), pin); c = mix(c, d, in1);
    }
    return done(c, xy);
}
""",
    "spotlights" to BASE + CLUB + """
float haze(float2 p) { float n = 0.0; float w = 0.5; for (int i = 0; i < 3; i++) { float2 i0 = floor(p); float2 f = p - i0; f = f * f * (3.0 - 2.0 * f); n += w * mix(mix(hash(i0), hash(i0 + float2(1.0, 0.0)), f.x), mix(hash(i0 + float2(0.0, 1.0)), hash(i0 + float2(1.0, 1.0)), f.x), f.y); p = p * 2.03 + 11.0; w *= 0.5; } return n; }
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0 + 0.013) / s; float tall = size.y / s; float wide = size.x / s; float smoke = haze(p * 3.2 + float2(t * 0.16, -t * 0.10)) * 0.75 + haze(p * 7.0 - float2(t * 0.22, t * 0.05)) * 0.35; float3 c = NIGHT * 0.8 + lamp(t * 0.02) * smoke * 0.05; float ground = 0.40 * tall;
    // Behind the haze stands a wall of lights that shows the sound, bass in the middle
    { float col = p.x / wide * 30.0; float id = floor(col); float q = abs(id + 0.5) / 15.0; float l = level(q); float up1 = (ground - p.y) / (tall * 0.80); float2 g = float2(fract(col) - 0.5, fract(up1 * 34.0) - 0.5); float cell = (1.0 - smoothstep(0.26, 0.42, abs(g.x))) * (1.0 - smoothstep(0.24, 0.40, abs(g.y))); float lit = step(0.0, up1) * step(floor(up1 * 34.0) / 34.0, l * 0.95 - 0.02); c += lamp(0.15 + 0.6 * q + t * 0.02) * cell * lit * (0.10 + 0.32 * l); }
    // Two rows of moving lamps, above and below, that change their figure every few beats
    float figure = floor(beats / 8.0); float part = figure - 4.0 * floor(figure / 4.0);
    for (int k = 0; k < 12; k++) {
        float n = float(k); float low = n > 7.5 ? 1.0 : 0.0; float i = low > 0.5 ? n - 8.0 : n; float many = low > 0.5 ? 4.0 : 8.0; float x = (i + 0.5) / many - 0.5; float2 o = float2(x * wide * 1.02, low > 0.5 ? ground + 0.05 * tall : -0.47 * tall); float side = x < 0.0 ? 1.0 : -1.0;
        float fanned = -x * 1.5 + 0.20 * sin(t * 0.8); float crossed = side * (0.45 + 0.25 * sin(t * 1.3 + i * 0.5)); float swept = 0.62 * sin(t * 1.05 + i * 0.75); float met = x * 1.7 * (0.75 + 0.5 * sin(t * 0.7)); float aim = part < 0.5 ? swept : (part < 1.5 ? crossed : (part < 2.5 ? fanned : met)); if (low > 0.5) aim = -aim * 0.8;
        float2 v = p - o; if (low > 0.5) v.y = -v.y; v = rot(v, aim); float len = max(v.y, 0.0); float l = level(low > 0.5 ? 0.62 + i * 0.12 : i / 7.0); float on = 0.05 + 1.25 * l * l; float w = 0.010 + len * (0.055 + 0.02 * low); float e = abs(v.x) / w; float3 ink = lamp((low > 0.5 ? 0.5 : 0.0) + i / many * 0.5 + beats * 0.0625);
        float beam = exp(-e * e * 1.3) * 0.75 + exp(-e * 1.6) * 0.18; c += ink * on * beam * exp(-len * 0.62) * (0.10 + 1.25 * smoke) * step(0.0, v.y) * (low > 0.5 ? 0.80 : 1.15); c += (ink + 0.35) * on * exp(-dot(p - o, p - o) * 900.0) * 1.6; c += ink * on * exp(-length(p - o) * 13.0) * 0.40;
        // Where a beam meets the floor it leaves a pool of light
        if (low < 0.5) { float down = ground - o.y + 0.03; float hit = o.x + tan(aim) * down * 1.0; float2 g = float2((p.x - hit) / 0.13, (p.y - ground - 0.03) / 0.030); c += ink * on * exp(-dot(g, g)) * 0.60; }
    }
    float floor1 = smoothstep(ground - 0.01, ground + 0.02, p.y); c *= 1.0 - 0.35 * floor1; c += lamp(0.4 + t * 0.02) * exp(-abs(p.y - ground) * 16.0) * (0.06 + 0.20 * loud + 0.10 * kick); return done(1.0 - exp(-c * 1.6), xy);
}
""",
    // The panda, modelled in three dimensions and lit by its own two blades. Everything round it is drawn by PandaStage.
    "panda" to BASE + MUSIC + """
uniform float4 view;
uniform float camx;
uniform float3x3 bodyturn;
uniform float3 bodyat;
uniform float3x3 headturn;
uniform float3 headat;
uniform float3 limb[4];
uniform float3 bone[4];
uniform float3 along1[4];
uniform float3 grip[2];
uniform float3 tip[2];
uniform float4 look;
uniform float2 feet1;
// Android allows such a program only a limited length with every step of its loops counted, so this figure is built from few and simple parts
float egg(float3 p, float3 k, float r) { return (length(p * k) - 1.0) * r; }
float bent(float a, float b, float k) { float q = max(k - abs(a - b), 0.0); return min(a, b) - q * q * 0.25 / k; }
float smoothn(float2 p) { float2 i = floor(p); float2 f = p - i; f = f * f * (3.0 - 2.0 * f); return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), f.x), mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x), f.y); }
const float FRINGE = 8.0;
float tube(float3 p, float3 d, float3 u, float r, float s) { float k = clamp(dot(p, u), 0.0, 1.0); return length(p - d * k) - r + s * k; }
float muzzle(float3 h) { return egg(h - float3(0.0, -0.105, 0.300), float3(6.0, 7.6, 4.6), 0.14); }
float skull(float3 h) { h.x *= 1.0 + 0.38 * h.y; return egg(h, float3(2.16, 2.78, 2.62), 0.37); }
float torso(float3 q) { return bent(egg(q - float3(0.0, 0.68, 0.0), float3(1.62, 1.54, 1.85), 0.58), egg(q - float3(0.0, 1.26, -0.03), float3(2.12, 2.25, 2.45), 0.44), 0.22); }
// x is the white fur, y the black fur, z the things that are not fur
float3 parts(float3 p) {
    float3 q = bodyturn * p + bodyat; float3 h = headturn * p + headat; float x = abs(h.x); float s = abs(q.x);
    float white = min(torso(q), bent(skull(h), muzzle(h), 0.08));
    float ear = max(egg(float3(x - 0.300, h.y - 0.285, h.z + 0.07), float3(7.6, 7.6, 12.5), 0.09), 0.075 - length(float3(x - 0.305, h.y - 0.290, h.z - 0.055)));
    float black = min(ear, length(float3(max(s - 0.36, 0.0), q.y - 1.33, q.z)) - 0.245);
    float3 l = float3(abs(p.x), p.y - (p.x < 0.0 ? feet1.x : feet1.y), p.z); black = min(black, bent(tube(l - float3(0.40, 0.36, 0.05), float3(0.12, -0.14, 0.40), float3(0.63, -0.74, 2.11), 0.265, 0.07), egg(l - float3(0.545, 0.225, 0.52), float3(5.4, 4.5, 8.3), 0.16), 0.10));
    black = min(black, min(bent(tube(p - limb[0], bone[0], along1[0], 0.205, 0.045), tube(p - limb[1], bone[1], along1[1], 0.160, -0.015), 0.07), bent(tube(p - limb[2], bone[2], along1[2], 0.205, 0.045), tube(p - limb[3], bone[3], along1[3], 0.160, -0.015), 0.07)));
    float nose = egg(h - float3(0.0, -0.050, 0.500), float3(17.0, 25.0, 26.0), 0.040); float eyes = length(float3(x - 0.145, h.y - 0.036, h.z - look.w)) - 0.056;
    return float3(white, black, min(nose, eyes));
}
float map(float3 p) { float3 d = parts(p); return min(min(d.x, d.y), d.z); }
float3 lightfrom(float3 p, float3 n, float3 a, float3 b, float3 c, float on, float wrap1) { float3 d = b - a; float3 v = a + d * clamp(dot(p - a, d) / dot(d, d), 0.0, 1.0) - p; float r = length(v); return c * on * max(0.0, dot(n, v / r) + wrap1) / (1.0 + wrap1) / (0.10 + 1.55 * r * r); }
half4 main(float2 xy) {
    float u = view.x * size.x; float2 at = float2(xy.x - 0.5 * size.x, view.y * size.y - xy.y) / u; float3 ro = float3(camx, 2.4, 7.0); float3 rd = normalize(float3(at, 0.0) - ro); float px = 1.0 / (u * 7.0);
    // Only what can touch the panda is followed any further
    float3 lo = (float3(-1.62, -0.02, -0.85) - ro) / rd; float3 hi = (float3(1.62, 3.60, 1.20) - ro) / rd; float3 n0 = min(lo, hi); float3 f0 = max(lo, hi); float from = max(max(n0.x, n0.y), n0.z); float to = min(min(f0.x, f0.y), f0.z);
    // One loop follows the light: straight to the panda, or, where that misses, off the polished floor and up to it
    float land = -ro.y / rd.y; float3 g = ro + rd * land; bool shiny = rd.y < 0.0 && abs(g.x) < 2.1 && g.z > -1.4 && g.z < 2.6; float dark = shiny ? 0.80 * exp(-dot(g.xz * float2(1.0, 1.35) - float2(0.0, 0.10), g.xz * float2(1.0, 1.35) - float2(0.0, 0.10)) * 1.25) : 0.0;
    float3 col = float3(0.0); float alpha = 0.0; float near1 = 9.0; float at1 = from; bool mirror = to <= from; float k = mirror ? 0.02 : from; float end = mirror ? 3.0 : to; float3 o = ro; float3 way1 = rd; if (mirror) { o = g; way1.y = -rd.y; }
    if (!mirror || shiny) {
        for (int i = 0; i < 44; i++) {
            float d = map(o + way1 * k); float w = d / (mirror ? 0.010 : px * k); if (w < near1) { near1 = w; at1 = k; } k += d * 0.96;
            if (w < 0.5) break;
            if (k > end) { if (mirror || near1 < FRINGE || !shiny) break; mirror = true; o = g; way1.y = -rd.y; k = 0.02; end = 3.0; near1 = 9.0; }
        }
    }
    bool hit = near1 < FRINGE; float3 p = o + way1 * at1; rd = way1;
    // The outline is not a line: single hairs reach over it
    float round2 = atan(p.x, p.y - 1.15); float hair = smoothn(float2(round2 * 70.0, length(p.xy) * 7.0)) * 0.65 + smoothn(float2(round2 * 170.0, length(p.xy) * 13.0)) * 0.35; alpha = hit ? 1.0 - smoothstep(0.4, 1.2 + (FRINGE - 1.2) * hair * hair * 1.6, near1) : 0.0; if (mirror) { alpha *= 0.36 * exp(-max(p.y, 0.0) * 1.4); }
    if (hit) {
        float2 e = float2(0.0030, -0.0030); float3 n = normalize(e.xyy * map(p + e.xyy) + e.yyx * map(p + e.yyx) + e.yxy * map(p + e.yxy) + e.xxx * map(p + e.xxx)); float3 v = -rd;
        float3 d = parts(p); float3 h = headturn * p + headat; float3 q = bodyturn * p + bodyat; float3 a = float3(abs(h.x), h.y, h.z); float side = h.x < 0.0 ? -1.0 : 1.0; bool fur = d.z > min(d.x, d.y);
        float grain = 0.0; float3 skin = float3(0.0); float gloss = 0.0; float3 lit = float3(0.0); float3 lamp0 = c0; float3 lamp1 = c2;
        if (fur) {
            // Hair lies along the body, in tufts of finer strands, and each part of the body carries its own
            bool onhead = min(skull(h), muzzle(h)) < min(torso(q), 0.10) || (d.y < d.x && h.y > 0.12 && a.x < 0.46); float2 way = onhead ? float2(atan(h.x, h.z + 0.25) * 26.0 + h.y * 5.0, length(h.xy) * 16.0) : float2(atan(q.x, q.z + 0.8) * 30.0, q.y * 9.0 + abs(q.x) * 4.0);
            float s1 = smoothn(way * float2(0.9, 0.55)); float s2 = smoothn(way * float2(2.7, 1.1) + 9.0); float s3 = smoothn(way * float2(6.5, 1.7) + 31.0); float s4 = smoothn(way * float2(15.0, 2.6) + 57.0); float strand = mix(pow(1.0 - abs(s4 * 2.0 - 1.0), 2.0), 0.35, onhead ? 0.55 : 0.0); grain = s1 * 0.26 + s2 * 0.30 + s3 * 0.26 + s4 * 0.18 - 0.5;
            n = normalize(n + float3((s2 - 0.5) * 0.55 + (s3 - 0.5) * 0.45 + (s4 - 0.5) * 0.55, (s1 - 0.5) * 0.50 - 0.10, (s3 - 0.5) * 0.18));
            float dye = smoothstep(-0.020, 0.024, d.x - d.y + grain * 0.045); dye = onhead ? dye : max(dye, smoothstep(1.02, 1.12, q.y + 0.12 * abs(q.x) + grain * 0.09));
            // The patches round its eyes hang outwards and down
            float2 z = a.xy - float2(0.155, 0.018); z = float2(z.x * 0.80 + z.y * 0.60, z.y * 0.80 - z.x * 0.60); float patch1 = onhead && h.z > 0.0 ? 1.0 - smoothstep(0.78, 1.10, length(z / float2(0.068, 0.108)) + grain * 0.35) : 0.0; dye = max(dye, patch1);
            // White fur is cream, warmer and duller low down; black fur has a trace of brown
            float3 cream = mix(float3(0.80, 0.765, 0.70), float3(0.66, 0.585, 0.485), smoothstep(1.0, 0.1, q.y) * 0.55 + (onhead ? 0.0 : 0.10)); skin = mix(cream, float3(0.030, 0.026, 0.026), dye) * (1.0 + grain * mix(0.80, 1.2, dye)) * (0.84 + 0.30 * strand); skin += float3(0.055, 0.050, 0.060) * strand * dye * smoothstep(0.45, 0.8, s2);
            if (onhead) skin = mix(skin, cream * float3(0.86, 0.80, 0.76), (1.0 - smoothstep(0.0, 0.05, muzzle(h))) * 0.5 * (1.0 - dye));
            // Soles: dark skin with rough pads
            float foot = p.x < 0.0 ? feet1.x : feet1.y; float2 l = float2(abs(p.x) - 0.555, p.y - 0.205 - foot); float pad = 1.0 - smoothstep(0.80, 1.05, length((l + float2(0.0, 0.035)) / float2(0.110, 0.065))); pad = max(pad, 1.0 - smoothstep(0.75, 1.1, length(float2(abs(abs(l.x) - 0.055) - 0.028, l.y - 0.085 + abs(l.x) * 0.25) / 0.027))); skin = mix(skin, float3(0.135, 0.105, 0.100) * (0.8 + 0.5 * s3), pad * step(0.52, p.z) * step(p.y, 0.55));
            float claw = 1.0 - smoothstep(0.75, 1.05, length(float2(abs(abs(l.x) - 0.055) - 0.028, l.y - 0.148 + abs(l.x) * 0.30) / float2(0.011, 0.024))); skin = mix(skin, mix(float3(0.62, 0.54, 0.44), float3(0.20, 0.15, 0.13), smoothstep(0.13, 0.17, l.y)), claw * step(0.45, p.z) * step(p.y, 0.62)); gloss += 0.5 * claw * step(0.45, p.z);
            // The mouth: a dark line under the nose that opens a little after a good cut
            if (onhead && h.z > 0.30) {
                float2 w = float2(abs(h.x), h.y + 0.135); float curve = w.y + 0.014 - 1.6 * w.x * w.x; float line1 = (1.0 - smoothstep(0.003, 0.011, abs(curve))) * (1.0 - smoothstep(0.055, 0.082, w.x)); line1 = max(line1, (1.0 - smoothstep(0.003, 0.009, w.x)) * step(-0.150, h.y) * step(h.y, -0.075));
                float gap = (1.0 - smoothstep(0.85, 1.05, length(float2(h.x, h.y + 0.150 + 0.022 * look.y) / float2(0.062, 0.006 + 0.036 * look.y)))) * smoothstep(0.1, 0.4, look.y); skin = mix(skin, float3(0.055, 0.035, 0.035), line1 * 0.85); skin = mix(skin, mix(float3(0.09, 0.02, 0.025), float3(0.42, 0.15, 0.16), smoothstep(-0.155, -0.185, h.y)), gap);
            }
            gloss += 0.03 + 0.10 * dye;
        } else {
            float nose = egg(h - float3(0.0, -0.050, 0.500), float3(17.0, 25.0, 26.0), 0.040);
            if (nose < 0.010) { float2 w = float2(abs(h.x) - 0.024, h.y + 0.062); skin = float3(0.040, 0.034, 0.036) * (1.0 - 0.8 * (1.0 - smoothstep(0.5, 1.0, length(w / float2(0.012, 0.008))))) * (0.8 + 0.5 * hash(floor(h.xy * 260.0))); gloss = 0.75; }
            else { float2 w = float2(h.x - side * 0.145 - look.x * 0.013, h.y - 0.036); float r = length(w); float a1 = atan(w.y, w.x); float ray = smoothn(float2(a1 * 9.0, r * 60.0)); float3 iris = mix(float3(0.42, 0.20, 0.07), float3(0.85, 0.50, 0.18), ray * smoothstep(0.02, -0.03, w.y)) * (0.55 + 0.75 * smoothstep(0.03, -0.03, w.y)); skin = mix(iris, float3(0.004), 1.0 - smoothstep(0.017, 0.021, r)); skin = mix(skin, float3(0.012, 0.008, 0.008), smoothstep(0.034, 0.041, r)); skin *= 1.0 - 0.7 * smoothstep(0.012, 0.045, w.y); gloss = 1.6; lit += iris * 0.55 * smoothstep(0.018, 0.022, r) * smoothstep(0.041, 0.034, r) + float3(1.3) * (1.0 - smoothstep(0.008, 0.012, length(w - float2(-0.014, 0.017)))) + (lamp0 + float3(0.3)) * 0.8 * (1.0 - smoothstep(0.004, 0.007, length(w - float2(0.014, -0.014)))); }
        }
        // Light: a soft lamp high on the left, the moon behind, the glow of the floor, and the blades
        float3 key = normalize(float3(-0.45, 0.80, 0.62)); float ao = clamp(0.30 + 0.70 * map(p + n * 0.10) / 0.10, 0.0, 1.0) * clamp(0.45 + 0.55 * map(p + n * 0.30) / 0.30, 0.0, 1.0); float shadow = 1.0; float3 moon = mix(c1, float3(1.0), 0.45);
        if (!mirror) { k = 0.05; for (int i = 0; i < 6; i++) { float s1 = map(p + n * 0.02 + key * k); shadow = min(shadow, 0.5 + 0.5 * s1 / (0.16 * k + 0.02)); k += clamp(s1, 0.08, 0.30); if (shadow < 0.0) break; } shadow = smoothstep(0.0, 1.0, max(shadow, 0.0)); }
        float round1 = fur ? 0.35 : 0.0; float day = max(0.0, (dot(n, key) + round1) / (1.0 + round1)); float rim = pow(1.0 - max(0.0, dot(n, v)), fur ? 2.6 : 4.0);
        float3 light = mix(float3(0.80, 0.84, 1.0), mix(c1, float3(1.0), 0.6), 0.25) * day * mix(0.35, 1.0, shadow) * 0.78 + (float3(0.13, 0.14, 0.23) + c1 * 0.06) * ao + mix(c1, float3(0.5), 0.35) * (0.10 + 0.14 * kick) * max(0.0, -n.y * 0.6 + 0.4) * ao;
        float2 on = view.zw; float3 blade = lightfrom(p, n, grip[0], tip[0], lamp0, on.x, round1) + lightfrom(p, n, grip[1], tip[1], lamp1, on.y, round1); light += blade * (0.35 + 0.65 * ao);
        float3 r = reflect(rd, n); float shine = pow(max(0.0, dot(r, key)), fur ? 7.0 : 60.0) * shadow; float3 b0 = normalize(mix(grip[0], tip[0], 0.5) - p); float3 b1 = normalize(mix(grip[1], tip[1], 0.5) - p); float tight = fur ? 6.0 : 40.0;
        col = skin * light + lit + gloss * (shine * float3(0.95, 0.97, 1.0) + lamp0 * on.x * pow(max(0.0, dot(r, b0)), tight) + lamp1 * on.y * pow(max(0.0, dot(r, b1)), tight)) * (fur ? 0.55 : 0.9);
        // The moon lights the edges of the hair
        col += mix(c1, float3(1.0), 0.40) * rim * (fur ? 0.62 : 0.35) * (0.55 + 0.45 * n.y) * ao * (0.75 + 0.55 * kick) * (1.0 + grain * 0.8);
        col = col * (1.0 + col * 0.12) / (1.0 + col * 0.42); col = pow(max(col, float3(0.0)), float3(0.86));
    }
    float all1 = alpha + dark * (1.0 - alpha); float n1 = (hash(xy * 0.37) - 0.5) / 255.0;
    return half4(half3(clamp(col + n1, 0.0, 1.0) * alpha), clamp(all1, 0.0, 1.0));
}
""",
    // Flying through a cloud where stars are born. The cloud is really worked out in depth, step by step along every ray.
    "nebula" to BASE + MUSIC + """
uniform float go;
uniform float flare;
float h3(float3 p) { p = fract(p * float3(0.1031, 0.1130, 0.0973)); p += dot(p, p.yxz + 33.33); return fract((p.x + p.y) * p.z); }
float n3(float3 p) { float3 i = floor(p); float3 f = p - i; f = f * f * (3.0 - 2.0 * f); float2 o = float2(0.0, 1.0); return mix(mix(mix(h3(i), h3(i + o.yxx), f.x), mix(h3(i + o.xyx), h3(i + o.yyx), f.x), f.y), mix(mix(h3(i + o.xxy), h3(i + o.yxy), f.x), mix(h3(i + o.xyy), h3(i + o.yyy), f.x), f.y), f.z); }
float stars(float2 p, float size1, float seed) { float2 i = floor(p); float2 f = p - i - 0.5; float h = hash(i + seed); float2 o = float2(hash(i + seed + 3.7), hash(i + seed + 8.1)) - 0.5; float d = length(f - o * 0.7); float on = step(0.88, h); return on * (exp(-d * d * size1) + 0.25 * exp(-d * 14.0) * step(0.96, h)) * (0.6 + 0.4 * sin(t * 3.0 + h * 90.0)); }
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float a = 0.25 * sin(t * 0.05); p = float2(p.x * cos(a) - p.y * sin(a), p.x * sin(a) + p.y * cos(a)); float3 d = normalize(float3(p, 0.95)); float3 o = float3(1.6 * sin(go * 0.11), 1.2 * cos(go * 0.083), go);
    float3 c = float3(0.0); float left = 1.0; float k = 0.35 + 0.10 * fract(hash(xy * 0.71) + go * 7.31);
    for (int i = 0; i < 21; i++) {
        float3 q = o + d * k; float big = n3(q * 0.42); float mid1 = n3(q * 1.10 + 4.0); float n = big * 0.60 + mid1 * 0.27 + (1.0 - abs(n3(q * 2.9 + mid1 * 2.6 + big * 1.4) * 2.0 - 1.0)) * 0.17; if (n > 0.36) n += (n3(q * 7.3 + mid1 * 3.0) - 0.5) * 0.15; float open = max(smoothstep(0.25, 1.5, length(q.xy - o.xy)), 0.75 * smoothstep(2.5, 7.0, k)); float dens = pow(smoothstep(0.44, 0.74, n), 1.7) * open; float dust = smoothstep(0.50, 0.68, mid1 * 0.75 + (1.0 - big) * 0.30) * open;
        // Young stars sit in the thick of it, one to every few units, and light it from inside
        float3 cell = floor(q / 3.4); float3 at = (cell + 0.5 + (float3(h3(cell), h3(cell + 7.0), h3(cell + 13.0)) - 0.5) * 0.5) * 3.4; float3 v = q - at; float r2 = dot(v, v); float who = h3(cell + 21.0); float lit = (0.16 / (r2 + 0.16)) * step(0.35, who) * (0.35 + 1.1 * mix(bass, loud, step(0.67, who)) + 1.3 * kick);
        float3 gas = mix(tone(clamp(big * 1.7 - 0.45, 0.0, 1.0)), tone(0.95), 0.25 * smoothstep(0.6, 0.8, n)); c += left * (gas * dens * (0.13 + 1.30 * lit)) * (0.85 + 0.5 * loud); left *= 1.0 - clamp(dens * 0.30 + dust * 0.23, 0.0, 0.9); k += 0.22 + k * 0.10; if (left < 0.03) break;
    }
    // The stars themselves: one or two to every slice of depth, sharp, with a cross of light
    for (int i = 1; i < 8; i++) { float n = floor(go / 1.7) + float(i); float z = n * 1.7 - go; if (z > 0.35) { for (int j = 0; j < 2; j++) { float u = n * 2.0 + float(j); float2 at = (float2(hash(float2(u, 3.0)), hash(float2(u, 8.0))) - 0.5) * float2(6.0, 9.0) + o.xy * 0.6; float2 v = p - (at - o.xy) / z * 0.95; float r = length(v); float big = (0.0035 + 0.0030 * hash(float2(u, 5.0))) * (1.0 + 1.2 / z) * (0.7 + 0.8 * mix(bass, loud, hash(float2(u, 9.0))) + 0.8 * kick); float show = smoothstep(14.0, 9.0, z) * smoothstep(0.35, 1.2, z) * mix(0.35, 1.0, left); c += mix(tone(hash(float2(u, 6.0))), float3(1.0), 0.7) * show * (exp(-r * r / (big * big)) * 2.2 + big * 0.35 / (r + 0.02) * smoothstep(0.30, 0.0, r) + 0.5 * (exp(-abs(v.x) / (big * 0.22)) * exp(-abs(v.y) * 26.0) + exp(-abs(v.y) / (big * 0.22)) * exp(-abs(v.x) * 26.0))); } } }
    float far = stars(d.xy / d.z * 26.0 + 40.0, 160.0, 1.0) + stars(d.xy / d.z * 13.0 + 20.0, 240.0, 5.0) * 1.3; c += left * (float3(0.9, 0.95, 1.0) * far + NIGHT * 0.35);
    c += mix(tone(0.6), float3(1.0), 0.4) * exp(-dot(p, p) * 5.0) * flare * 0.30; c = 1.0 - exp(-c * 2.3); return done(pow(c, float3(1.12)), xy);
}
""",
    // The sea at night, seen from below its surface. The jellyfish are drawn over it.
    "ocean" to BASE + MUSIC + """
float smoothn(float2 p) { float2 i = floor(p); float2 f = p - i; f = f * f * (3.0 - 2.0 * f); return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), f.x), mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x), f.y); }
float rough1(float2 p) { return smoothn(p) * 0.55 + smoothn(p * 2.1 + 3.0) * 0.30 + smoothn(p * 4.3 + 7.0) * 0.15; }
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - float2(size.x * 0.5, 0.0)) / s; float tall = size.y / s; float y = p.y / tall; float3 c = mix(mix(tone(0.45), float3(0.10, 0.55, 0.70), 0.55) * 0.42, float3(0.004, 0.018, 0.050), smoothstep(-0.15, 0.62, y)); c = mix(c, tone(0.15) * 0.06 + float3(0.0, 0.010, 0.030), smoothstep(0.55, 1.0, y));
    // Shafts of moonlight reach down from the waves
    float2 o = float2(0.18 * sin(t * 0.07), -0.55); float2 v = p - o; float a = v.x / v.y; float ray = pow(smoothn(float2(a * 9.0 + t * 0.10, t * 0.13)), 2.0) * 0.8 + pow(smoothn(float2(a * 23.0 - t * 0.16, t * 0.21 + 5.0)), 3.0) * 0.7; c += mix(tone(0.5), float3(0.75, 0.95, 1.0), 0.6) * ray * exp(-y * 2.6) * (0.30 + 0.35 * loud + 0.20 * kick);
    float2 w = float2(p.x / (0.10 + y * 1.6), 1.0 / (0.10 + y * 1.6)); float net = 1.0 - abs(smoothn(w * 1.6 + t * 0.3) - smoothn(w * 1.7 - t * 0.27 + 4.0)) * 5.0; c += float3(0.6, 0.95, 1.0) * pow(clamp(net, 0.0, 1.0), 5.0) * exp(-y * 13.0) * 0.55;
    // Plankton: three depths of tiny lights, each following one part of the music
    for (int k = 0; k < 3; k++) { float n = float(k); float z = 5.0 + n * 6.0; float2 q = p * z + float2(0.5 * sin(t * 0.2 + n) + t * 0.05 * (n - 1.0), -t * 0.10 * (1.0 + n * 0.4)); q += 0.35 * float2(sin(q.y * 1.3 + t * 0.5), cos(q.x * 1.1 - t * 0.4)); float2 i = floor(q); float h = hash(i + n * 17.0); float2 u = q - i - 0.5 - 0.6 * (float2(hash(i + 3.3 + n), hash(i + 9.9 + n)) - 0.5); float r = dot(u, u); float on = step(0.42, h) * (0.12 + 1.5 * level(fract(h * 7.0)) * (0.6 + 0.4 * sin(t * 2.0 + h * 40.0))); c += mix(tone(fract(h * 3.7)), float3(0.7, 1.0, 1.0), 0.25) * on * (exp(-r * 420.0) * 1.4 + exp(-r * 34.0) * 0.13) * (1.0 - 0.18 * n); }
    // Weed and rock on the sea bed, one behind the other
    for (int k = 0; k < 3; k++) { float n = float(k); float sway = 0.05 * sin(t * 0.6 + p.x * 3.0 + n) * (1.0 - y); float x = p.x * (3.0 - n * 0.6) + n * 11.0; float ground = 0.93 - 0.05 * n + 0.025 * n * n - 0.10 * rough1(float2(x, n * 5.0)); float blade = pow(smoothn(float2((p.x + sway * 4.0) * (17.0 - n * 3.0) + n * 31.0, n)), 2.2) * (0.15 - 0.03 * n) * smoothn(float2(x * 0.9, 3.0)); float top = ground - blade; float in1 = smoothstep(top, top + 0.006 + 0.01 * (2.0 - n), y); float3 body = mix(c * 0.55, float3(0.0, 0.008, 0.018), 0.45 + 0.25 * n); body += tone(fract(x * 0.11 + 0.3)) * exp(-(y - top) * 70.0) * (0.05 + 0.32 * level(fract(x * 0.17)) + 0.16 * kick) * (0.45 + 0.3 * n); c = mix(c, body, in1); }
    float2 e = xy / size - 0.5; c *= 1.0 - 0.7 * dot(e, e); return done(1.0 - exp(-c * 1.7), xy);
}
""",
    // A city at night through a wet window
    "rainy" to BASE + CLUB + """
uniform float bolt;
float smoothn(float2 p) { float2 i = floor(p); float2 f = p - i; f = f * f * (3.0 - 2.0 * f); return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), f.x), mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x), f.y); }
// Everything outside, [soft] out of focus
float3 city(float2 p, float tall, float soft) {
    float y = p.y / tall; float3 c = mix(float3(0.014, 0.020, 0.050), mix(tone(0.4), float3(0.30, 0.20, 0.34), 0.5) * 0.34, smoothstep(-0.55, 0.16, y) * smoothstep(0.75, 0.22, y)) + float3(0.55, 0.62, 0.85) * bolt * (0.35 + 0.4 * smoothstep(0.1, -0.5, y));
    // Towers with lit windows
    for (int k = 0; k < 3; k++) { float n = float(k); float wide = 0.20 + 0.07 * n; float x = p.x / wide + n * 3.7; float i = floor(x); float h = hash(float2(i, n * 9.0 + 1.0)); float top = -0.30 + 0.17 * n + 0.30 * h * (1.0 - 0.25 * n); float in1 = smoothstep(top - 0.02 - soft * 0.05, top + 0.02 + soft * 0.05, y) * smoothstep(0.0, 0.06 + soft * 0.1, x - i) * smoothstep(1.0, 0.94 - soft * 0.1, x - i); c = mix(c, mix(float3(0.020, 0.024, 0.055), c, 0.42 - 0.18 * n), in1 * step(y, 0.30)); float2 q = float2((x - i) * (9.0 + 4.0 * h), y * tall * (34.0 - 5.0 * n)); float2 j = floor(q); float2 f = abs(q - j - 0.5); float on = step(0.60, hash(j + float2(i * 7.0, n * 3.0))) * smoothstep(0.42 + soft * 0.2, 0.22 - soft * 0.2, max(f.x, f.y)); c += mix(lamp(h), float3(1.0, 0.75, 0.42), 0.55) * on * in1 * step(y, 0.26) * (0.20 + 0.75 * level(h) + 0.12 * kick) * (0.6 + 0.2 * n) * (1.0 - 0.55 * soft); }
    // Street lamps, signs and cars, far out of focus: each becomes a disc of light, and doubles in the wet road
    float road = 0.24; float2 m = p; float wet = 1.0; if (y > road) { m.y = tall * (road - (y - road) * 0.8) + 0.02 * sin(p.y * 60.0 + t * 3.0); wet = 0.42; }
    for (int k = 0; k < 2; k++) { float n = float(k); float z = 3.4 + 3.6 * n; float2 q = m * z + float2(n * 5.3 + (n < 0.5 ? 0.0 : t * 0.10), 0.0); float2 i0 = floor(q); for (int j = 0; j < 9; j++) { float a = float(j); float2 i = i0 + float2(mod(a, 3.0) - 1.0, floor(a / 3.0) - 1.0); float h = hash(i + n * 31.0); float2 at = i + 0.5 + 0.7 * (float2(hash(i + 4.4), hash(i + 8.8)) - 0.5); float line1 = at.y / z / tall; float on = step(0.22, h) * smoothstep(-0.26, 0.04, line1) * smoothstep(road + 0.02, road - 0.04, line1); float r = 0.13 + 0.26 * soft + 0.10 * hash(i + 2.2); float d = length(q - at); float disc = smoothstep(r, r - 0.03 - 0.10 * soft, d) * (0.65 + 0.35 * smoothstep(r * 0.55, r, d)); c += lamp(fract(h * 5.1)) * disc * on * wet * (0.16 + 1.25 * level(fract(h * 9.0)) + 0.35 * kick) * (0.72 - 0.10 * n); } }
    c = mix(c, float3(0.016, 0.018, 0.040) + lamp(0.6) * 0.05, smoothstep(road - 0.03, road + 0.03, y) * 0.55 * step(road, y)); c += lamp(0.1) * exp(-abs(y - road) * 18.0) * 0.16; return c;
}
// xy: how the glass bends the light, z: how clear the drops have wiped it
float3 beads(float2 p, float z, float seed) { float2 q = p * z; float2 i = floor(q); float h = hash(i + seed); float2 u = q - i - 0.5 - 0.5 * (float2(hash(i + seed + 2.0), hash(i + seed + 5.0)) - 0.5); float life = fract(t * 0.035 * (0.5 + h) + h * 9.0); float r = (0.10 + 0.17 * h) * smoothstep(0.0, 0.08, life) * smoothstep(1.0, 0.75, life); float d = length(u); return float3(-u / max(r, 0.01) * smoothstep(r, r * 0.80, d), smoothstep(r, r * 0.7, d)) * step(0.35, h); }
float3 runner(float2 p, float z, float seed) {
    float2 q = float2(p.x * z, p.y * z * 0.30); float col = floor(q.x); float h = hash(float2(col, seed)); q.y -= t * (0.10 + 0.13 * h) * (0.8 + 0.6 * loud) + h * 7.0; float row = floor(q.y); float h2 = hash(float2(col + 3.0, row + seed)); if (h2 < 0.38) return float3(0.0); float2 u = float2(q.x - col - 0.5, q.y - row);
    // It creeps, stops and lets go again
    float e = fract(t * 0.23 + h2 * 5.0); float y0 = 0.74 + 0.16 * (smoothstep(0.55, 0.95, e) - e * 0.9); float side = 0.20 * sin(u.y * 9.0 + h2 * 20.0) * (1.0 - u.y * 0.4) + 0.22 * (h2 - 0.6); float2 v = float2(u.x - side, (u.y - y0) / 0.30 * 1.0); float r = 0.10 + 0.05 * h2; float d = length(v * float2(1.0, v.y < 0.0 ? 0.62 : 1.0)); float drop = smoothstep(r, r * 0.78, d);
    float trail = smoothstep(0.075, 0.035, abs(u.x - side)) * smoothstep(y0, y0 - 0.05, u.y) * smoothstep(0.05, 0.50, u.y); float bead = trail * smoothstep(0.16, 0.10, abs(fract(u.y * 11.0 + h2) - 0.5) * 0.6 + abs(u.x - side)); return float3(-v / r * drop + float2(-(u.x - side) * 9.0, 0.0) * bead * 0.4, max(drop, trail * 0.85));
}
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float tall = size.y / s; float3 g = beads(p, 15.0, 1.0) + beads(p, 27.0, 40.0) * 0.8; float3 r1 = runner(p, 4.6, 3.0); float3 r2 = runner(p + 0.37, 7.7, 19.0); g.xy = mix(g.xy, r1.xy, r1.z); g.xy = mix(g.xy, r2.xy, r2.z * (1.0 - r1.z)); float clear = clamp(max(g.z, max(r1.z, r2.z)), 0.0, 1.0);
    // Breath on the glass, except where drops have run
    float mist = (0.55 + 0.45 * smoothn(p * 2.3 + 3.0)) * (1.0 - clear); float3 c = city(p + g.xy * 0.24, tall, mix(0.10, 1.0, mist)); c = mix(c, c * 0.80 + mix(tone(0.5), float3(0.6, 0.65, 0.8), 0.7) * 0.045, mist); float edge = clear * dot(g.xy, normalize(float2(0.5, 0.8))); c *= 1.0 - 0.35 * max(0.0, edge); c += float3(0.8, 0.9, 1.0) * pow(max(0.0, -edge), 3.0) * 0.20;
    float2 e = xy / size - 0.5; c *= 1.0 - 0.9 * dot(e, e); return done(pow(1.0 - exp(-c * 2.1), float3(0.94)), xy);
}
""",
    // Evening over the hills. The field, the trees and the swordsman are drawn over it.
    "samurai" to BASE + MUSIC + """
uniform float3 sun;
uniform float ground;
float smoothn(float2 p) { float2 i = floor(p); float2 f = p - i; f = f * f * (3.0 - 2.0 * f); return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), f.x), mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x), f.y); }
float rough1(float2 p) { float v = 0.0; float a = 0.5; for (int i = 0; i < 4; i++) { v += a * smoothn(p); p = float2(p.x * 1.62 + p.y * 1.18, p.y * 1.62 - p.x * 1.18) + 3.7; a *= 0.5; } return v / 0.9375; }
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = xy / s; float g = ground; float y = (g - p.y) / g; float2 v = p - sun.xy; float R = sun.z; float r = length(v);
    float3 low = mix(tone(0.72), float3(1.0, 0.62, 0.34), 0.45); float3 mid = mix(tone(0.42), float3(0.70, 0.30, 0.32), 0.40); float3 high = mix(tone(0.05), float3(0.09, 0.08, 0.20), 0.62) * 0.55; float3 c = mix(low, mid * 0.80, smoothstep(0.0, 0.42, y)); c = mix(c, high, smoothstep(0.30, 1.0, y)); c += low * exp(-r * 2.4) * (0.30 + 0.25 * kick);
    // The sun, with thin bars of cloud across it
    float disc = smoothstep(R + 0.002, R - 0.002, r); float3 hot = mix(mix(tone(0.9), float3(1.0, 0.90, 0.70), 0.62), mix(tone(0.6), float3(1.0, 0.42, 0.26), 0.55), smoothstep(-R, R, v.y)); c = mix(c, hot * (1.05 + 0.20 * kick), disc); c += hot * exp(-max(0.0, r - R) * 9.0) * 0.30 * (1.0 - disc);
    float2 q = float2(p.x * 1.1 + t * 0.012, y * 7.5); float k = rough1(q + 0.6 * rough1(q * 0.7)); float k2 = rough1(q + float2(-0.10, -0.32) + 0.6 * rough1(q * 0.7)); float bank = smoothstep(0.50, 0.72, k) * smoothstep(0.10, 0.30, y) * smoothstep(1.05, 0.55, y); c = mix(c, mix(mid * 0.55 + high * 0.3, low * 1.15, clamp(0.5 + (k - k2) * 3.0, 0.0, 1.0)), bank * 0.80);
    // Five ranges of hills, each with mist at its foot
    for (int i = 0; i < 5; i++) { float n = float(i); float z = 1.0 - n / 5.0; float x = p.x * (0.9 + n * 0.45) + n * 7.3 + t * 0.002 * (n + 1.0); float ridge = (0.30 - 0.052 * n) * (0.45 + 0.75 * pow(rough1(float2(x, n * 3.0)), 1.3)) + (i == 1 ? 0.24 * exp(-abs(p.x * s / size.x - 0.24) * 5.2) : 0.0); float in1 = smoothstep(ridge + 0.002, ridge - 0.002, y); float3 hill = mix(mix(mid, high, 0.45) * (0.30 + 0.42 * z), low, 0.42 * z); hill = mix(hill, low * (0.75 + 0.3 * z), smoothstep(ridge, ridge * 0.15, y) * (0.62 * z + 0.12) * (0.7 + 0.6 * smoothn(float2(p.x * 3.0 + t * 0.06 * (n + 1.0), n)))); c = mix(c, hill, in1); }
    float2 e = xy / size - 0.5; c *= 1.0 - 0.55 * dot(e, e); return done(c * (1.0 + 0.1 * c) / (1.0 + 0.2 * c), xy);
}
""",
    // The sky of Indra's city: towering clouds, light from behind them, and far-off floating rock
    "indraloka" to BASE + MUSIC + """
uniform float flare;
float smoothn(float2 p) { float2 i = floor(p); float2 f = p - i; f = f * f * (3.0 - 2.0 * f); return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), f.x), mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x), f.y); }
float rough1(float2 p) { float v = 0.0; float a = 0.5; for (int i = 0; i < 5; i++) { v += a * smoothn(p); p = float2(p.x * 1.62 + p.y * 1.18, p.y * 1.62 - p.x * 1.18) + 3.7; a *= 0.5; } return v / 0.96875; }
half4 main(float2 xy) {
    float s = min(size.x, size.y); float tall = size.y / s; float2 p = (xy - size / 2.0) / s; float y = xy.y / size.y; float2 o = float2(0.05, -0.17 * tall); float3 gold = mix(float3(1.0, 0.80, 0.46), tone(0.8), 0.22); float3 rose = mix(float3(0.98, 0.60, 0.50), tone(0.5), 0.35); float3 deep = mix(float3(0.10, 0.13, 0.40), tone(0.1), 0.35) * 0.75;
    float3 c = mix(deep, rose, smoothstep(0.02, 0.52, y)); c = mix(c, gold, smoothstep(0.34, 0.86, y) * 0.75); float2 v = p - o; float r = length(v); float a = atan(v.y, v.x); c += gold * (exp(-r * 3.0) * (0.75 + 0.35 * kick) + 0.05 / (r + 0.06));
    // Stars that stay visible even by day here
    float2 g = p * 24.0; float2 i0 = floor(g); float h = hash(i0); float2 u = g - i0 - 0.5 - 0.6 * (float2(hash(i0 + 3.0), hash(i0 + 6.0)) - 0.5); c += step(0.72, h) * exp(-dot(u, u) * 130.0) * smoothstep(0.42, 0.0, y) * (0.5 + 0.8 * level(fract(h * 7.0)));
    // Rays that turn slowly and answer the music one by one
    float2 round1 = v / max(r, 1e-4); float ray = pow(smoothn(round1 * 3.4 + t * 0.05 + 9.0), 2.0) + 0.7 * pow(smoothn(round1 * 9.0 - t * 0.07 + 20.0), 3.0); c += gold * ray * exp(-r * 1.5) * (0.12 + 0.34 * level(abs(a) / 3.1416) + 0.14 * kick);
    // Clouds in four depths, piled high, with bright edges towards the light
    for (int i = 0; i < 4; i++) { float n = float(i); float z = 1.7 - n * 0.24; float base = 0.40 + 0.155 * n; float2 q = float2(p.x * z * 1.25 + n * 4.1 + t * (0.010 + 0.007 * n), p.y * z * 1.55 + n * 2.0); float puff = rough1(q); float puff2 = rough1(q + normalize(o - p) * 0.13); float top = base - 0.26 * (puff - 0.30) * (1.0 + 0.5 * smoothn(float2(p.x * 1.6 + n * 5.0 + t * 0.01, n))); float in1 = smoothstep(top - 0.004, top + 0.05, y); float lit = clamp(0.50 + (puff - puff2) * 3.4 - (y - top) * 1.6, 0.0, 1.0); float3 body = mix(mix(deep, rose, 0.55 + 0.08 * n) * (0.62 + 0.10 * n), mix(gold, float3(1.0, 0.97, 0.90), 0.55) * 1.12, lit); body += gold * exp(-abs(y - top - 0.012) * 60.0) * 0.30 * exp(-r * 1.0) * (1.0 + kick); c = mix(c, body, in1 * 0.93); }
    c += gold * flare * exp(-r * 2.2) * 0.35; return done(c * (1.0 + 0.10 * c) / (1.0 + 0.25 * c), xy);
}
""",
    // Lava country, seen from behind a mine cart. The track, the trees and the rider are drawn over it by RideStage, which knows the same hills.
    "ride" to BASE + MUSIC + """
uniform float3 eye1;
uniform float3 right1;
uniform float3 up1;
uniform float3 ahead1;
uniform float2 lens;
uniform float flash;
float smoothn(float2 p) { float2 i = floor(p); float2 f = p - i; f = f * f * (3.0 - 2.0 * f); return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), f.x), mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x), f.y); }
float railx(float z) { return 2.4 * sin(z * 0.08) + 1.2 * sin(z * 0.19 + 1.3); }
float raily(float z) { return 1.2 * sin(z * 0.07 + 0.6) + 0.6 * sin(z * 0.16); }
float land(float2 p) { float d = abs(p.x - railx(p.y)); float away = smoothstep(1.0, 8.0, d); return raily(p.y) - 0.80 - 1.7 * smoothstep(0.1, 0.9, sin(p.y * 0.05 + 2.0)) + away * (1.2 * sin(p.x * 0.41 + p.y * 0.17) * sin(p.y * 0.23 - p.x * 0.2) + 0.5 * sin(p.x * 0.9 + 1.0) * sin(p.y * 0.61) + 0.20 * d); }
// Lava runs where two slow noises are equal: one net of wide streams and one of fine cracks
float3 veins(float2 p) { float2 q = p + 0.9 * float2(smoothn(p * 0.7), smoothn(p * 0.7 + 7.0)); float a = abs(smoothn(q * 0.55) - 0.5); float b = abs(smoothn(q * 1.35 + 3.0) - 0.5); float c = abs(smoothn(q * 3.1 + 11.0) - 0.5); return float3(1.0 - smoothstep(0.0, 0.060, a), 1.0 - smoothstep(0.0, 0.055, b), 1.0 - smoothstep(0.0, 0.05, c)); }
float3 lava(float k) { return mix(float3(0.42, 0.030, 0.008), mix(float3(1.0, 0.30, 0.03), float3(1.0, 0.86, 0.46), smoothstep(0.60, 1.0, k)), smoothstep(0.10, 0.65, k)); }
// Several noises on top of each other, each finer and turned, so that no grid shows
float rough1(float2 p) { float v = 0.0; float a = 0.5; for (int i = 0; i < 4; i++) { v += a * smoothn(p); p = float2(p.x * 1.62 + p.y * 1.18, p.y * 1.62 - p.x * 1.18) + 3.7; a *= 0.5; } return v / 0.9375; }
float3 sky(float3 d) {
    float h = d.y; float3 c = mix(float3(0.98, 0.66, 0.38), float3(0.72, 0.42, 0.36), smoothstep(0.0, 0.20, h)); c = mix(c, float3(0.30, 0.27, 0.36), smoothstep(0.12, 0.46, h)); c = mix(c, float3(0.075, 0.095, 0.17), smoothstep(0.36, 1.0, h)); c = mix(c, tone(0.45), 0.07);
    float az = atan(d.x, d.z); float s = max(0.0, dot(d, normalize(float3(-0.42, 0.20, 0.86)))); float3 sunny = float3(1.0, 0.66, 0.34); c += sunny * (0.42 * pow(s, 18.0) + 1.1 * pow(s, 700.0));
    // Ash and evening cloud, brighter on the side of the sun
    float2 p = float2(az * 2.6 + t * 0.010, h * 7.5 + 0.35 * sin(az * 3.0)); float k = rough1(p); float k2 = rough1(p + float2(-0.16, -0.20)); float in1 = smoothstep(0.46, 0.74, k) * smoothstep(0.02, 0.14, h) * smoothstep(0.80, 0.34, h); float lit = clamp(0.45 + (k - k2) * 3.4, 0.0, 1.0); c = mix(c, mix(float3(0.27, 0.215, 0.25), float3(1.0, 0.70, 0.50) * (0.75 + 0.5 * pow(s, 6.0)), lit), in1 * 0.86);
    // Three volcanoes on the horizon, with gullies worn into their sides, smoke, and lava running down
    for (int i = 0; i < 3; i++) {
        float w = float(i); float a = az - (-0.92 + 0.98 * w); float top = 0.32 - 0.08 * abs(w - 1.0); float wide = 0.036 + 0.012 * w; float o = max(0.0, abs(a) - wide); float down = max(0.0, top - h);
        float side = top * exp(-o * 2.5) - 0.05 * o; float2 g0 = float2(a / (0.10 + down * 1.1) * 3.4 + w * 9.0, down * 5.0 + w); float g = rough1(g0); float g1 = rough1(g0 + float2(-0.22, 0.05)); side += (g - 0.5) * 0.030;
        // Smoke climbs, widens and leans with the wind
        float up = max(0.0, h - top + 0.02); float bend1 = 0.30 * up + 0.9 * up * up; float body = 0.040 + 0.30 * up; float2 v = float2((a - bend1) / body, up / body); float puff = rough1(float2(v.x * 1.5 + w * 3.0, up * 11.0 - t * 0.30 + w * 5.0) + 0.6 * smoothn(float2(v.x * 2.0, up * 15.0 - t * 0.4))); float thick = smoothstep(0.30, 0.66, puff + 0.36 * exp(-v.x * v.x * 1.4) - 0.22 * abs(v.x) - 0.30 * up) * step(top - 0.02, h) * smoothstep(0.75, 0.30, h);
        c = mix(c, mix(mix(float3(0.13, 0.11, 0.13), float3(0.62, 0.42, 0.36), clamp(0.5 - v.x * 0.5 + (puff - 0.5), 0.0, 1.0)), float3(1.0, 0.34, 0.10), exp(-up * 13.0) * (0.35 + 0.5 * kick)), thick * 0.92);
        float in2 = smoothstep(0.003, -0.003, h - min(side, top + (g - 0.5) * 0.02)) * step(-0.05, h); float lit2 = clamp(0.42 + (g - g1) * 3.2 - a * 0.7, 0.0, 1.0); float3 rock = mix(float3(0.075, 0.062, 0.080), float3(0.46, 0.30, 0.25), lit2) * (0.75 + 0.5 * g);
        float run = smoothstep(0.045, 0.0, abs(rough1(float2(g0.x * 0.55, down * 1.6 + w * 7.0)) - 0.47)) * smoothstep(0.24, 0.02, down) * smoothstep(0.0, 0.02, down + 0.01); rock = mix(rock, lava(0.62 + 0.38 * kick), run * (0.35 + 0.65 * level(w / 2.0))); rock = mix(rock, float3(0.80, 0.52, 0.40), 0.62 - 0.48 * smoothstep(0.0, 0.26, h)); c = mix(c, rock, in2);
        c += float3(1.0, 0.32, 0.08) * exp(-dot(float2(a, h - top), float2(a, h - top)) * 420.0) * (0.30 + 0.9 * kick);
    }
    return c;
}
half4 main(float2 xy) {
    float2 q = (xy / size - lens) * float2(size.x, -size.y) / size.x; float3 d = normalize(ahead1 * right1.y + right1 * float3(1.0, 0.0, 1.0) * q.x + up1 * q.y); float k = 0.4; bool hit = false; float was = k;
    for (int i = 0; i < 62; i++) { float3 p = eye1 + d * k; float g = p.y - land(p.xz); if (g < 0.0) { hit = true; break; } was = k; k += max(0.035 + 0.010 * k, g * 0.62); if (k > 74.0 || p.y > 9.0) break; }
    float3 c = float3(0.0);
    if (!hit) { c = sky(normalize(float3(d.x, max(d.y, -0.03), d.z))); }
    else {
        for (int i = 0; i < 7; i++) { float m = (was + k) * 0.5; float3 p = eye1 + d * m; if (p.y > land(p.xz)) was = m; else k = m; }
        float3 p = eye1 + d * k; float e = 0.02 + 0.006 * k; float g0 = land(p.xz); float3 n = normalize(float3(g0 - land(p.xz + float2(e, 0.0)), e, g0 - land(p.xz + float2(0.0, e))));
        // Broken rock: the same noise a little to each side gives its slope
        float2 r2 = p.xz * 2.3; float detail = rough1(r2); float dx = rough1(r2 + float2(0.09, 0.0)) - detail; float dz = rough1(r2 + float2(0.0, 0.09)) - detail; float fine = smoothn(p.xz * 27.0) * 0.6 + smoothn(p.zx * 61.0) * 0.4; float close1 = 1.0 / (1.0 + k * 0.10); n = normalize(n - float3(dx, 0.0, dz) * 4.6 * close1 + float3(fine - 0.5, 0.0, 0.5 - fine) * 0.75 * close1);
        float3 v = veins(p.xz + 0.55 * float2(detail - 0.5, dx * 6.0)); float hotland = smoothstep(0.36, 0.60, smoothn(p.xz * 0.16 + 5.0) + 0.10 * (detail - 0.5)); v *= hotland;
        float3 sun = normalize(float3(-0.42, 0.42, 0.86)); float shade1 = 1.0; float r = 0.25; for (int i = 0; i < 9; i++) { float3 o = p + sun * r; shade1 = min(shade1, 0.5 + (o.y - land(o.xz)) / (0.35 * r + 0.05)); r += 0.18 + 0.30 * r; } shade1 = smoothstep(0.0, 1.0, shade1);
        float patch1 = smoothn(p.xz * 0.33 + 20.0) + 0.55 * (detail - 0.5); float grass = smoothstep(0.54, 0.72, patch1) * smoothstep(0.62, 0.86, n.y) * (1.0 - hotland * 0.7); float3 rock = mix(float3(0.050, 0.043, 0.048), float3(0.270, 0.205, 0.180), smoothstep(0.25, 0.80, detail) * 0.62 + fine * 0.42); rock = mix(rock, mix(float3(0.060, 0.085, 0.030), float3(0.255, 0.255, 0.095), 0.25 + detail * 0.45 + (fine - 0.5) * 0.9), grass);
        float line1 = level(fract(p.z * 0.035 - t * 0.06)); float width = 0.70 + 0.35 * line1 + 0.25 * kick; float heat = max(v.x * width, max(v.y * 0.80, v.z * 0.35)) * (1.0 - 0.85 * grass); float glow = pow(max(v.x, max(v.y * 0.6, 0.0)), 0.6) * (1.0 - 0.8 * grass);
        float day = max(0.0, dot(n, sun)) * shade1; c = rock * (float3(1.95, 1.22, 0.76) * day * 1.45 + float3(0.40, 0.36, 0.46) * (0.55 + 0.45 * n.y)); c += float3(0.95, 0.20, 0.03) * glow * (0.10 + 0.55 * kick + 0.28 * line1); float beatline = exp(-pow((k - 26.0 * (1.0 - kick)) * 0.35, 2.0)) * kick;
        // Plates of crust drift on the lava, dark on top and glowing at their edges
        float plates = rough1(p.xz * 3.6 + float2(0.0, -t * 0.12)); float crust = smoothstep(0.36, 0.62, heat + (detail - 0.5) * 0.45); c = mix(c, lava(clamp(heat * (0.55 + 0.45 * line1 + 0.45 * kick) + (plates - 0.52) * 1.5 + beatline * 0.5, 0.0, 1.0)) * (1.0 + 0.6 * kick), crust); c += float3(1.0, 0.45, 0.12) * beatline * 0.32 * glow;
        float fog = 1.0 - exp(-pow(k / 46.0, 1.6)); c = mix(c, mix(float3(0.86, 0.58, 0.42), float3(0.62, 0.42, 0.40), clamp(p.y * 0.12, 0.0, 1.0)), fog);
    }
    c += float3(1.0, 0.72, 0.42) * flash * 0.18; float2 u = xy / size - 0.5; c *= 1.0 - 0.55 * dot(u, u) * 1.5; c = c * (1.0 + c * 0.12) / (1.0 + c * 0.24); c = pow(max(c, float3(0.0)), float3(0.92));
    return done(c * 1.06, xy);
}
""",
) + GALLERY
