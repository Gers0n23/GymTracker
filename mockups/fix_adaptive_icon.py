"""
Corrige el clipping del adaptive icon: extrae SOLO el arte de neon (sin el
cuadrado negro de fondo) con transparencia real, y lo reescala para que quepa
dentro de la "safe zone" de 66dp/108dp que Android garantiza visible sin
importar la mascara del launcher (circulo, squircle, etc.).
"""
import os
import numpy as np
from PIL import Image

SRC = "branding/gymtracker-logo.png"   # 1024x1024, cuadrado flush, sin sombra
OUT = "mockups/out"
RES = "app/src/main/res"

FLOOR = 90.0          # mismo umbral usado para el monochrome (ya validado visualmente)
SAFE_FRACTION = 0.60  # fraccion del canvas 108dp que puede ocupar el foreground
CANVAS = 864           # 108dp * 8, resolucion de trabajo antes de bajar a cada densidad

im = Image.open(SRC).convert("RGB")
arr = np.array(im).astype(np.float32)
luminance = arr.max(axis=2)

alpha = np.clip((luminance - FLOOR) / (255 - FLOOR) * 255, 0, 255)
alpha_safe = np.clip(alpha, 1, 255)
unpre = np.clip(arr / (alpha_safe[..., None] / 255.0), 0, 255)

rgba = np.dstack([unpre, alpha]).astype(np.uint8)
art = Image.fromarray(rgba, "RGBA")

# recorte ajustado al arte real (sin margen transparente)
a = np.array(art)[..., 3]
ys, xs = np.where(a > 10)
x0, x1, y0, y1 = xs.min(), xs.max(), ys.min(), ys.max()
trimmed = art.crop((x0, y0, x1 + 1, y1 + 1))
print("trimmed art size", trimmed.size)

# reescalar para que el lado mayor ocupe SAFE_FRACTION del canvas, centrado
tw, th = trimmed.size
scale = (CANVAS * SAFE_FRACTION) / max(tw, th)
new_size = (max(1, round(tw * scale)), max(1, round(th * scale)))
resized = trimmed.resize(new_size, Image.LANCZOS)

canvas = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
px = (CANVAS - new_size[0]) // 2
py = (CANVAS - new_size[1]) // 2
canvas.paste(resized, (px, py), resized)
canvas.save(f"{OUT}/adaptive_foreground_master.png")
print("saved adaptive_foreground_master.png", canvas.size)

# version monocroma (blanco puro + mismo alpha) para el icono tematico
white = np.array(canvas)
white[..., 0] = 255
white[..., 1] = 255
white[..., 2] = 255
mono = Image.fromarray(white, "RGBA")
mono.save(f"{OUT}/adaptive_monochrome_master.png")

# exportar por densidad
adaptive_sizes = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
for density, px_size in adaptive_sizes.items():
    d = f"{RES}/mipmap-{density}"
    os.makedirs(d, exist_ok=True)
    canvas.resize((px_size, px_size), Image.LANCZOS).save(f"{d}/ic_launcher_foreground.webp", "WEBP", quality=97)
    mono.resize((px_size, px_size), Image.LANCZOS).save(f"{d}/ic_launcher_monochrome.webp", "WEBP", quality=97)
    print("saved", density, px_size)

print("done")
