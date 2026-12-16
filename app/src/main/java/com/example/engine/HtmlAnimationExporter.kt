package com.example.engine

import com.example.model.AnimationProject
import com.example.model.VectorShape
import java.util.Locale
import kotlin.math.roundToInt

object HtmlAnimationExporter {

    fun exportToHtml(project: AnimationProject): String {
        val aspect = project.aspectRatio.ratio
        val stageW = 960
        val stageH = (stageW / aspect).roundToInt().coerceIn(240, 1440)
        val safeTitle = escapeHtml(project.title)
        val projectJson = buildProjectJson(project).toString().replace("</", "<\\/")

        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>$safeTitle — Venskiz 2D Vector</title>
<style>
  :root { color-scheme: dark; }
  * { box-sizing: border-box; }
  body {
    margin: 0;
    min-height: 100vh;
    background: #0a0f18;
    color: #f1f5f9;
    font-family: system-ui, -apple-system, Segoe UI, Roboto, sans-serif;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    padding: 20px;
    gap: 14px;
  }
  .header {
    width: 100%;
    max-width: 960px;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
  }
  .title { font-size: 18px; font-weight: 700; margin: 0; }
  .badge {
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    font-size: 12px;
    color: #38bdf8;
    background: #111927;
    border: 1px solid #2b3d57;
    border-radius: 8px;
    padding: 5px 10px;
  }
  .stage-wrap {
    width: 100%;
    max-width: 960px;
    border-radius: 12px;
    overflow: hidden;
    border: 1.5px solid #2b3d57;
    box-shadow: 0 20px 50px rgba(0, 0, 0, 0.55);
    background: #0e1a2b;
  }
  canvas {
    display: block;
    width: 100%;
    height: auto;
  }
  .controls {
    width: 100%;
    max-width: 960px;
    background: #111927;
    border: 1px solid #2b3d57;
    border-radius: 12px;
    padding: 10px 14px;
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
  }
  button {
    background: #38bdf8;
    color: #07131f;
    border: none;
    border-radius: 8px;
    padding: 8px 14px;
    font-weight: 700;
    cursor: pointer;
  }
  button.secondary {
    background: #192436;
    color: #f1f5f9;
    border: 1px solid #2b3d57;
  }
  input[type="range"] {
    flex: 1;
    min-width: 160px;
    accent-color: #38bdf8;
  }
</style>
</head>
<body>
  <div class="header">
    <h1 class="title">$safeTitle</h1>
    <div class="badge" id="frameLabel">F01 / ${project.totalFrames} · ${project.fps}fps</div>
  </div>
  <div class="stage-wrap">
    <canvas id="stage" width="$stageW" height="$stageH"></canvas>
  </div>
  <div class="controls">
    <button id="playBtn">Pause</button>
    <button id="loopBtn" class="secondary">Loop: ON</button>
    <input id="scrubber" type="range" min="0" max="${(project.totalFrames - 1).coerceAtLeast(0)}" value="0" />
  </div>

<script>
(function() {
  const PROJECT = $projectJson;
  const canvas = document.getElementById("stage");
  const ctx = canvas.getContext("2d");
  const playBtn = document.getElementById("playBtn");
  const loopBtn = document.getElementById("loopBtn");
  const scrubber = document.getElementById("scrubber");
  const frameLabel = document.getElementById("frameLabel");

  let currentFrame = 0;
  let playing = true;
  let looping = true;
  let lastTick = performance.now();

  function argbToCss(num, alphaMul = 1) {
    const u = num >>> 0;
    const a = (((u >>> 24) & 0xff) / 255) * alphaMul;
    const r = (u >>> 16) & 0xff;
    const g = (u >>> 8) & 0xff;
    const b = u & 0xff;
    return `rgba(${'$'}{r},${'$'}{g},${'$'}{b},${'$'}{a.toFixed(3)})`;
  }

  function lerp(a, b, t) { return a + (b - a) * t; }

  function lerpArgb(c1, c2, t) {
    const u1 = c1 >>> 0, u2 = c2 >>> 0;
    const a = Math.round(lerp((u1 >>> 24) & 0xff, (u2 >>> 24) & 0xff, t));
    const r = Math.round(lerp((u1 >>> 16) & 0xff, (u2 >>> 16) & 0xff, t));
    const g = Math.round(lerp((u1 >>> 8) & 0xff, (u2 >>> 8) & 0xff, t));
    const b = Math.round(lerp(u1 & 0xff, u2 & 0xff, t));
    return ((a << 24) | (r << 16) | (g << 8) | b) >>> 0;
  }

  function applyEasing(type, rawT) {
    const t = Math.max(0, Math.min(1, rawT));
    if (type === "LINEAR") return t;
    if (type === "EASE_IN") return t * t * t;
    if (type === "EASE_OUT") return 1 - Math.pow(1 - t, 3);
    if (type === "EASE_IN_OUT") return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
    if (type === "BOUNCE") {
      const n1 = 7.5625, d1 = 2.75;
      let x = t;
      if (x < 1 / d1) return n1 * x * x;
      if (x < 2 / d1) return n1 * (x -= 1.5 / d1) * x + 0.75;
      if (x < 2.5 / d1) return n1 * (x -= 2.25 / d1) * x + 0.9375;
      return n1 * (x -= 2.625 / d1) * x + 0.984375;
    }
    return t;
  }

  function evaluateLayer(layer, frameIdx) {
    const sorted = [...layer.keyframes].sort((a, b) => a.frameIndex - b.frameIndex);
    let prev = null, next = null;
    for (const kf of sorted) {
      if (kf.frameIndex <= frameIdx) prev = kf;
      else { next = kf; break; }
    }
    if (!prev) return [];
    if (prev.frameIndex === frameIdx || !prev.tweenEnabled || !next) return prev.shapes;
    const span = Math.max(1, next.frameIndex - prev.frameIndex);
    const t = applyEasing(prev.easing, (frameIdx - prev.frameIndex) / span);
    const nextMap = new Map(next.shapes.map(s => [s.id, s]));
    return prev.shapes.map(s => {
      const e = nextMap.get(s.id);
      if (!e) return s;
      const pts = s.points.length === e.points.length
        ? s.points.map((p, i) => ({ x: lerp(p.x, e.points[i].x, t), y: lerp(p.y, e.points[i].y, t) }))
        : s.points;
      return {
        ...s,
        points: pts,
        fillColor: lerpArgb(s.fillColor, e.fillColor, t),
        strokeColor: lerpArgb(s.strokeColor, e.strokeColor, t),
        strokeWidth: lerp(s.strokeWidth, e.strokeWidth, t),
        tx: lerp(s.tx, e.tx, t),
        ty: lerp(s.ty, e.ty, t),
        rotationDeg: lerp(s.rotationDeg, e.rotationDeg, t),
        scaleX: lerp(s.scaleX, e.scaleX, t),
        scaleY: lerp(s.scaleY, e.scaleY, t),
        alpha: Math.max(0, Math.min(1, lerp(s.alpha, e.alpha, t))),
      };
    });
  }

  function buildFilterString(type, intensity) {
    const t = Math.max(0, Math.min(1, intensity || 0));
    if (type === "NONE" || t <= 0.01) return "none";
    if (type === "BLUR") return `blur(${'$'}{(t * 10).toFixed(1)}px)`;
    if (type === "SEPIA") return `sepia(${'$'}{t.toFixed(2)})`;
    if (type === "NOIR") return `grayscale(${'$'}{t.toFixed(2)}) contrast(${'$'}{(1 + t * 0.45).toFixed(2)})`;
    if (type === "CYBER") return `saturate(${'$'}{(1 + t * 0.85).toFixed(2)}) contrast(${'$'}{(1 + t * 0.2).toFixed(2)})`;
    if (type === "FROST") return `hue-rotate(${'$'}{(-t * 14).toFixed(1)}deg) brightness(${'$'}{(1 + t * 0.1).toFixed(2)})`;
    if (type === "THERMAL") return `sepia(${'$'}{(t * 0.55).toFixed(2)}) saturate(${'$'}{(1 + t * 0.9).toFixed(2)})`;
    return "none";
  }

  function traceShapePath(shape, w, h) {
    const pts = shape.points;
    ctx.beginPath();
    if (shape.kind === "LINE" && pts.length >= 2) {
      ctx.moveTo(pts[0].x * w, pts[0].y * h);
      ctx.lineTo(pts[pts.length - 1].x * w, pts[pts.length - 1].y * h);
    } else if (shape.kind === "RECT" && pts.length >= 2) {
      const l = Math.min(pts[0].x, pts[1].x) * w;
      const t = Math.min(pts[0].y, pts[1].y) * h;
      const r = Math.max(pts[0].x, pts[1].x) * w;
      const b = Math.max(pts[0].y, pts[1].y) * h;
      const rad = Math.min(r - l, b - t) * 0.08;
      if (ctx.roundRect) ctx.roundRect(l, t, r - l, b - t, rad);
      else ctx.rect(l, t, r - l, b - t);
    } else if (shape.kind === "OVAL" && pts.length >= 2) {
      const l = Math.min(pts[0].x, pts[1].x) * w;
      const t = Math.min(pts[0].y, pts[1].y) * h;
      const r = Math.max(pts[0].x, pts[1].x) * w;
      const b = Math.max(pts[0].y, pts[1].y) * h;
      ctx.ellipse((l + r) / 2, (t + b) / 2, Math.max(1, (r - l) / 2), Math.max(1, (b - t) / 2), 0, 0, Math.PI * 2);
    } else if (shape.kind === "STAR" && pts.length >= 2) {
      const l = Math.min(pts[0].x, pts[1].x) * w;
      const t = Math.min(pts[0].y, pts[1].y) * h;
      const r = Math.max(pts[0].x, pts[1].x) * w;
      const b = Math.max(pts[0].y, pts[1].y) * h;
      const cx = (l + r) / 2, cy = (t + b) / 2;
      const rx = Math.max(6, (r - l) / 2), ry = Math.max(6, (b - t) / 2);
      for (let i = 0; i < 10; i++) {
        const ang = -Math.PI / 2 + i * (Math.PI / 5);
        const s = i % 2 === 0 ? 1 : 0.44;
        const px = cx + rx * s * Math.cos(ang);
        const py = cy + ry * s * Math.sin(ang);
        if (i === 0) ctx.moveTo(px, py); else ctx.lineTo(px, py);
      }
      ctx.closePath();
    } else if (pts.length >= 1) {
      ctx.moveTo(pts[0].x * w, pts[0].y * h);
      for (let i = 1; i < pts.length - 1; i++) {
        const mx = ((pts[i].x + pts[i + 1].x) * 0.5) * w;
        const my = ((pts[i].y + pts[i + 1].y) * 0.5) * h;
        ctx.quadraticCurveTo(pts[i].x * w, pts[i].y * h, mx, my);
      }
      const last = pts[pts.length - 1];
      ctx.lineTo(last.x * w, last.y * h);
    }
  }

  function renderFrame(frameIdx) {
    const w = canvas.width, h = canvas.height;
    const scaleFactor = Math.min(w, h) / 540;
    ctx.save();
    ctx.filter = buildFilterString(PROJECT.stageFilterType, PROJECT.stageFilterIntensity);
    ctx.fillStyle = argbToCss(PROJECT.backgroundColorHex, 1);
    ctx.fillRect(0, 0, w, h);
    ctx.restore();

    for (const layer of PROJECT.layers) {
      if (!layer.visible) continue;
      const fType = layer.filterType !== "NONE" ? layer.filterType : PROJECT.stageFilterType;
      const fInt = layer.filterType !== "NONE" ? layer.filterIntensity : PROJECT.stageFilterIntensity;
      const shapes = evaluateLayer(layer, frameIdx);
      for (const s of shapes) {
        if (!s.points.length || s.alpha <= 0.01) continue;
        const xs = s.points.map(p => p.x), ys = s.points.map(p => p.y);
        const cx = ((Math.min(...xs) + Math.max(...xs)) * 0.5) * w;
        const cy = ((Math.min(...ys) + Math.max(...ys)) * 0.5) * h;

        ctx.save();
        ctx.filter = buildFilterString(fType, fInt);
        ctx.translate(s.tx * w, s.ty * h);
        ctx.translate(cx, cy);
        ctx.rotate((s.rotationDeg * Math.PI) / 180);
        ctx.scale(s.scaleX, s.scaleY);
        ctx.translate(-cx, -cy);

        if (PROJECT.dropShadowEnabled) {
          ctx.shadowColor = "rgba(0,0,0,0.45)";
          ctx.shadowBlur = 10 * scaleFactor;
          ctx.shadowOffsetX = 4 * scaleFactor;
          ctx.shadowOffsetY = 7 * scaleFactor;
        }
        if (fType === "GLOW" && fInt > 0.04) {
          ctx.shadowColor = argbToCss(s.filled ? s.fillColor : s.strokeColor, 0.85);
          ctx.shadowBlur = (8 + 26 * fInt) * scaleFactor;
        }

        traceShapePath(s, w, h);
        if (s.filled && s.kind !== "LINE" && ((s.fillColor >>> 24) & 0xff) > 0) {
          ctx.fillStyle = argbToCss(s.fillColor, s.alpha);
          ctx.fill();
        }
        if (s.strokeWidth > 0.2 && ((s.strokeColor >>> 24) & 0xff) > 0) {
          ctx.strokeStyle = argbToCss(s.strokeColor, s.alpha);
          ctx.lineWidth = Math.max(1, s.strokeWidth * scaleFactor);
          ctx.lineCap = "round";
          ctx.lineJoin = "round";
          ctx.stroke();
        }
        ctx.restore();
      }
    }

    scrubber.value = String(frameIdx);
    const numStr = String(frameIdx + 1).padStart(2, "0");
    frameLabel.textContent = `F${'$'}{numStr} / ${'$'}{PROJECT.totalFrames} · ${'$'}{PROJECT.fps}fps`;
  }

  playBtn.addEventListener("click", () => {
    playing = !playing;
    playBtn.textContent = playing ? "Pause" : "Play";
  });
  loopBtn.addEventListener("click", () => {
    looping = !looping;
    loopBtn.textContent = looping ? "Loop: ON" : "Loop: OFF";
  });
  scrubber.addEventListener("input", () => {
    playing = false;
    playBtn.textContent = "Play";
    currentFrame = parseInt(scrubber.value, 10) || 0;
    renderFrame(currentFrame);
  });

  function loop(now) {
    const interval = 1000 / Math.max(1, PROJECT.fps);
    if (playing && now - lastTick >= interval) {
      lastTick = now;
      currentFrame += 1;
      if (currentFrame >= PROJECT.totalFrames) {
        if (looping) currentFrame = 0;
        else { currentFrame = PROJECT.totalFrames - 1; playing = false; playBtn.textContent = "Play"; }
      }
      renderFrame(currentFrame);
    }
    requestAnimationFrame(loop);
  }
  renderFrame(0);
  requestAnimationFrame(loop);
})();
</script>
</body>
</html>
""".trimIndent()
    }

    private fun buildProjectJson(project: AnimationProject): String {
        val sb = StringBuilder()
        sb.append('{')
        sb.append("\"title\":\"").append(escapeJson(project.title)).append("\",")
        sb.append("\"fps\":").append(project.fps).append(',')
        sb.append("\"totalFrames\":").append(project.totalFrames).append(',')
        sb.append("\"backgroundColorHex\":").append(project.backgroundColorHex).append(',')
        sb.append("\"stageFilterType\":\"").append(project.stageFilterType.name).append("\",")
        sb.append("\"stageFilterIntensity\":").append(fmtNum(project.stageFilterIntensity)).append(',')
        sb.append("\"dropShadowEnabled\":").append(project.dropShadowEnabled).append(',')
        sb.append("\"layers\":[")
        project.layers.forEachIndexed { lIdx, layer ->
            if (lIdx > 0) sb.append(',')
            sb.append('{')
            sb.append("\"id\":\"").append(escapeJson(layer.id)).append("\",")
            sb.append("\"name\":\"").append(escapeJson(layer.name)).append("\",")
            sb.append("\"visible\":").append(layer.visible).append(',')
            sb.append("\"filterType\":\"").append(layer.filterType.name).append("\",")
            sb.append("\"filterIntensity\":").append(fmtNum(layer.filterIntensity)).append(',')
            sb.append("\"keyframes\":[")
            val sortedKfs = layer.keyframes.sortedBy { it.frameIndex }
            sortedKfs.forEachIndexed { kIdx, kf ->
                if (kIdx > 0) sb.append(',')
                sb.append('{')
                sb.append("\"frameIndex\":").append(kf.frameIndex).append(',')
                sb.append("\"tweenEnabled\":").append(kf.tweenEnabled).append(',')
                sb.append("\"easing\":\"").append(kf.easing.name).append("\",")
                sb.append("\"shapes\":[")
                kf.shapes.forEachIndexed { sIdx, shape ->
                    if (sIdx > 0) sb.append(',')
                    appendShapeJson(sb, shape)
                }
                sb.append("]}")
            }
            sb.append("]}")
        }
        sb.append("]}")
        return sb.toString()
    }

    private fun appendShapeJson(sb: StringBuilder, s: VectorShape) {
        sb.append('{')
        sb.append("\"id\":\"").append(escapeJson(s.id)).append("\",")
        sb.append("\"kind\":\"").append(s.kind.name).append("\",")
        sb.append("\"points\":[")
        s.points.forEachIndexed { pIdx, p ->
            if (pIdx > 0) sb.append(',')
            sb.append("{\"x\":").append(fmtNum(p.x)).append(",\"y\":").append(fmtNum(p.y)).append('}')
        }
        sb.append("],")
        sb.append("\"fillColor\":").append(s.fillColor).append(',')
        sb.append("\"strokeColor\":").append(s.strokeColor).append(',')
        sb.append("\"strokeWidth\":").append(fmtNum(s.strokeWidth)).append(',')
        sb.append("\"tx\":").append(fmtNum(s.tx)).append(',')
        sb.append("\"ty\":").append(fmtNum(s.ty)).append(',')
        sb.append("\"rotationDeg\":").append(fmtNum(s.rotationDeg)).append(',')
        sb.append("\"scaleX\":").append(fmtNum(s.scaleX)).append(',')
        sb.append("\"scaleY\":").append(fmtNum(s.scaleY)).append(',')
        sb.append("\"alpha\":").append(fmtNum(s.alpha)).append(',')
        sb.append("\"filled\":").append(s.filled)
        sb.append('}')
    }

    private fun fmtNum(v: Float): String = String.format(Locale.US, "%.4f", v)

    private fun escapeJson(raw: String): String {
        val out = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '\\' -> out.append("\\\\")
                '"' -> out.append("\\\"")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    private fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
}
