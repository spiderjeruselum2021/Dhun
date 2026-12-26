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

private const val BASE = """
uniform float2 size;
uniform float3 c0;
uniform float3 c1;
uniform float3 c2;
const float3 NIGHT = float3(0.0314, 0.0392, 0.1098);
float3 tone(float t) { t = clamp(t, 0.0, 1.0); return t < 0.5 ? mix(c0, c1, t * 2.0) : mix(c1, c2, t * 2.0 - 1.0); }
float3 shade(float q, float l) { return l <= 1.0 ? mix(NIGHT, tone(q), max(l, 0.0)) : mix(tone(q), float3(1.0), min(l - 1.0, 1.0)); }
float pong(float x) { return 1.0 - abs(fract(x / 2.0) * 2.0 - 1.0); }
half4 done(float3 c, float2 xy) { float n = fract(52.9829189 * fract(dot(xy, float2(0.06711056, 0.00583715)))); return half4(half3(clamp(c + (n - 0.5) / 255.0, 0.0, 1.0)), 1.0); }
"""

private const val LEVELS = """
uniform float bars[16];
float level(float q) { float x = clamp(q, 0.0, 1.0) * 15.0; float s = 0.0; for (int i = 0; i < 16; i++) { s += bars[i] * max(0.0, 1.0 - abs(x - float(i))); } return s; }
"""

private const val MUSIC = LEVELS + """
uniform float t;
uniform float kick;
uniform float bass;
uniform float loud;
float hash(float2 p) { p = fract(p * float2(0.1031, 0.1030)); p += dot(p, p.yx + 33.33); return fract((p.x + p.y) * p.x); }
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
float3 inside(float2 c) { float d = length(float2(c.x + 0.3, c.y)); return shade(pong(d * 5.0 - go * 0.7), 0.05 + 0.30 * level(pong(d * 1.3)) + 0.08 * kick); }
half4 main(float2 xy) {
    float k = 2.0 * zoom / min(size.x, size.y); float2 p = (xy - size / 2.0) * k;
    float2 c = float2(cam.x - (p.x * turn.y + p.y * turn.x), cam.y + p.x * turn.x - p.y * turn.y);
    float a = c.x - 0.25; float q = a * a + c.y * c.y;
    // Every pixel leaves through the same door at the end. Leaving early here and there left specks on some graphics chips.
    float still = q * (q + a) <= 0.25 * c.y * c.y || (c.x + 1.0) * (c.x + 1.0) + c.y * c.y <= 0.0625 ? 1.0 : 0.0;
    float2 z = float2(0.0); float2 d = float2(0.0); float r = 0.0; float n = 0.0; float2 mark = float2(9.0); float next = 8.0;
    for (int i = 0; i < 160; i++) {
        if (still > 0.5 || n >= top || r > 256.0) break;
        d = 2.0 * float2(z.x * d.x - z.y * d.y, z.x * d.y + z.y * d.x) + float2(1.0, 0.0);
        z = float2(z.x * z.x - z.y * z.y, 2.0 * z.x * z.y) + c; r = dot(z, z); n += 1.0;
        // A point that comes back to where it was will go round for ever
        float2 v = z - mark; if (dot(v, v) < 1e-11) still = 1.0; if (n >= next) { mark = z; next *= 1.6; }
    }
    float free = r > 256.0 ? 1.0 : 0.0; r = max(r, 256.0);
    float deep = sqrt(max(0.0, n + 1.0 - log(log(r) / 2.0) * 1.4427)); float l = level(pong(deep * 0.16));
    float3 out1 = shade(pong(deep * 0.75 - go), min(1.35, 0.10 + 0.085 * deep * (0.7 + 1.1 * l) + 0.55 * l * min(1.0, deep / 4.0) + 0.15 * kick));
    // How far the edge of the set is, in pixels: threads thinner than one pixel fade instead of sparkling
    float away = sqrt(r) * log(r) / 2.0 / max(length(d), 1e-9) / k;
    return done(mix(inside(c), out1, free * clamp(away * 1.6, 0.0, 1.0)), xy);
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
    for (int i = 0; i < 110; i++) {
        r = length(o); if (r < 1.02) { lost = 1.0; break; } if (r > 14.0 && dot(o, v) > 0.0) break;
        float dt = clamp(r * 0.10, 0.045, 0.8); float3 was = o; v += -1.5 * h2 * o / (r * r * r * r * r) * dt; o += v * dt;
        if (was.y * o.y < 0.0) {
            float3 q = mix(was, o, was.y / (was.y - o.y)); float d = length(q.xz);
            if (d > 2.4 && d < 9.5) {
                float a = atan(q.z, q.x); float spin = a - t * 5.5 / pow(d, 1.5) * 2.2; float u = (d - 2.4) / 7.1; float l = level(u * 0.9);
                float n = 0.55 + 0.25 * sin(d * 9.0 + sin(spin * 2.0) * 1.6) + 0.20 * sin(d * 21.0 - spin * 3.0) * sin(spin * 5.0 + d * 3.0);
                // The side that rushes towards us looks brighter
                float beam = 1.0 + 0.62 * (-q.x / d) / sqrt(d * 0.42); float glow = n * smoothstep(0.0, 0.05, u) * pow(1.0 - u, 1.4) * (0.55 + 1.7 * l + 0.8 * kick * exp(-abs(u - (1.0 - kick)) * 7.0)) * beam * beam;
                c += left * shade(clamp(1.05 - u * 1.25, 0.0, 1.0), 1.0 + 0.75 * (1.0 - smoothstep(0.0, 0.25, u))) * glow; left *= 1.0 - clamp(glow * 0.75, 0.0, 0.85);
            }
        }
    }
    if (lost < 0.5) c += left * (float3(1.0) * sky(normalize(v)) + NIGHT * 0.7);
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
    float3 c = shade(mix(0.08, 0.80, phase), 0.04 + cloud * (0.55 + 0.95 * l) + 0.16 * lines1 + dots1 * (0.6 + l)); return done(c + tone(1.0) * exp(-length(p) * 7.0 / wide * 6.0) * (0.35 + kick), xy);
}
""",
    "fresnel" to BASE + MUSIC + """
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float tall = size.y / s; float2 q = p * 1.25;
    for (int i = 0; i < 5; i++) { float n = float(i) + 1.0; q += float2(sin(q.y * 1.5 * n * 0.7 + t * 0.23 * n + n * 1.7), cos(q.x * 1.4 * n * 0.7 - t * 0.19 * n + n * 0.6)) * (0.30 + 0.06 * bass) / n; }
    // The film is thicker towards the bottom, as gravity pulls it down. Its thickness, in millionths of a metre, decides the colour.
    float film = 0.42 + 0.34 * (p.y / tall + 0.5) + 0.17 * sin(q.x * 1.6) + 0.13 * sin(q.y * 2.1 + q.x) + 0.05 * level(fract(length(q) * 0.4)) * sin(length(q) * 9.0 - t * 2.0) + 0.03 * kick;
    float3 phase = 2.0 * 3.14159265 * 1.33 * max(film, 0.0) / float3(0.650, 0.532, 0.450); float3 light = 0.5 - 0.5 * cos(phase * 2.0) * exp(-film * 0.75);
    float l = level(clamp(length(p) * 0.8, 0.0, 1.0)); float2 e = float2(cos(q.x * 1.6) + cos(q.y * 2.1 + q.x), cos(q.y * 2.1 + q.x)); float gleam = pow(max(0.0, dot(normalize(float3(e * 0.35, 1.0)), normalize(float3(-0.45, -0.55, 0.75)))), 26.0);
    float3 c = light * (0.35 + 0.75 * l); c = mix(float3(dot(c, float3(0.3, 0.5, 0.2))), c, 0.80); c = mix(c, c * (0.35 + 1.3 * tone(pong(film * 3.0))), 0.45); return done(c + gleam * (0.35 + 0.5 * loud), xy);
}
""",
    "tesla" to BASE + MUSIC + """
uniform float2 wave[8];
uniform float orb;
float soft(float x) { float i = floor(x); float f = x - i; f = f * f * (3.0 - 2.0 * f); return mix(hash(float2(i, 7.3)), hash(float2(i + 1.0, 7.3)), f) * 2.0 - 1.0; }
float wrap(float a) { return a - 6.2831853 * floor(a / 6.2831853 + 0.5); }
float3 hue(float x) { return 0.55 + 0.45 * cos(6.2831853 * (x + float3(0.0, 0.33, 0.67))); }
half4 main(float2 xy) {
    float s = min(size.x, size.y); float2 p = (xy - size / 2.0) / s; float r = length(p) + 1e-5; float a = atan(p.y, p.x); float px = 1.0 / s; float3 c = NIGHT * (1.0 - 0.35 * r);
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
)
