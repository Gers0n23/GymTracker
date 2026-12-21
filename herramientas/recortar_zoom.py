#!/usr/bin/env python3
"""Recorta un cuerpo completo ya encendido en un "zoom" dinámico sobre un músculo.

Para las 10 miniaturas genéricas de grupo muscular (sesión activa, biblioteca de
ejercicios, selector) — ver docs/guia-estilo-visual.md y la ficha en
assets/prompts/zoom_grupos_musculares.md.

Por qué recorte + realce en código y no una segunda pasada generativa: el encendido ya
pasó por el pipeline de máscara (herramientas/mascara_inpaint.py + generar_imagen.py),
que es el único que garantiza la anatomía correcta (§3.2 de la biblia). Pedirle al
modelo que "recomponga como un zoom mas dinamico" es una generacion libre sobre esa
imagen, y una generacion libre puede reinventar la fibra o el corte — exactamente lo
que la mascara existe para evitar. El recorte no corre ese riesgo: la anatomia que
entra es la anatomia que sale, nomas mas cerca y con mas brillo.

Qué hace "más dinámico" sin tocar la anatomía:
  1) Recorta un cuadrado centrado en el centroide de la máscara, con margen generoso.
  2) Reescala con Lanczos (conserva el bloom).
  3) Suma una capa extra de bloom (screen, igual que encender_musculo.py) para que la
     brasa se sienta más viva que la referencia estática del cuerpo completo.

Uso:
    python herramientas/recortar_zoom.py assets/generadas/zoom_chest_v1_full.png \\
        assets/generadas/inpaint_chest_masc.png \\
        --salida assets/generadas/zoom_chest_v1.png
"""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

try:
    import numpy as np
    from PIL import Image, ImageFilter
except ImportError:
    sys.exit("ERROR: faltan dependencias. Instala con: python -m pip install Pillow numpy")


def recortar(entrada: Path, mascara: Path, salida: Path, margen: float,
             lado: int, bloom: float) -> None:
    img = Image.open(entrada).convert("RGB")
    masc = np.asarray(Image.open(mascara).convert("L").resize(img.size))

    ys, xs = np.where(masc > 127)
    if len(xs) == 0:
        sys.exit(f"ERROR: la mascara {mascara} esta vacia")

    cx, cy = xs.mean(), ys.mean()
    bw, bh = xs.max() - xs.min(), ys.max() - ys.min()
    medio_lado = max(bw, bh) * (1 + margen) / 2

    x0 = int(np.clip(cx - medio_lado, 0, img.width))
    x1 = int(np.clip(cx + medio_lado, 0, img.width))
    y0 = int(np.clip(cy - medio_lado, 0, img.height))
    y1 = int(np.clip(cy + medio_lado, 0, img.height))

    # Recorte cuadrado real: si el margen se salió del lienzo por un lado, se compensa
    # del lado contrario para no terminar con un rectángulo desigual.
    w, h = x1 - x0, y1 - y0
    lado_final = min(w, h)
    x0 = x0 + (w - lado_final) // 2
    y0 = y0 + (h - lado_final) // 2
    recorte = img.crop((x0, y0, x0 + lado_final, y0 + lado_final))
    recorte = recorte.resize((lado, lado), Image.Resampling.LANCZOS)

    if bloom > 0:
        base = np.asarray(recorte, dtype=np.float32)
        # Todo lo cálido (rojo dominante sobre el gris/azul del cuerpo) alimenta el bloom
        # extra — es una aproximación barata al "calor" sin recalcular la máscara al
        # tamaño nuevo.
        calor = np.clip((base[..., 0] - base[..., 2]) / 60.0, 0.0, 1.0)
        radio = lado / 40.0
        difuso = np.stack([
            np.asarray(Image.fromarray(np.clip(base[..., c] * calor, 0, 255).astype(np.uint8))
                       .filter(ImageFilter.GaussianBlur(radio)), dtype=np.float32)
            for c in range(3)], axis=-1)
        realzado = base + difuso * bloom
        recorte = Image.fromarray(np.clip(realzado, 0, 255).astype(np.uint8))

    salida.parent.mkdir(parents=True, exist_ok=True)
    recorte.save(salida)
    print(f"OK  {salida}  {lado}x{lado}  recorte=({x0},{y0},{x0+lado_final},{y0+lado_final})")


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("entrada", type=Path, help="PNG del cuerpo completo ya encendido")
    p.add_argument("mascara", type=Path, help="Máscara del músculo (misma que se usó al encender)")
    p.add_argument("--salida", type=Path, required=True)
    p.add_argument("--margen", type=float, default=0.85, help="margen alrededor del bbox del músculo (0.85 = 85%% extra por lado)")
    p.add_argument("--lado", type=int, default=1600, help="tamaño del cuadrado de salida")
    p.add_argument("--bloom", type=float, default=0.35, help="intensidad del bloom extra (0 = desactivado)")
    args = p.parse_args()
    recortar(args.entrada, args.mascara, args.salida, args.margen, args.lado, args.bloom)


if __name__ == "__main__":
    main()
