#!/usr/bin/env python3
"""Convierte una imagen generada (PNG 2K) al asset final que consume la app.

Redimensiona al tamaño del preset, exporta WebP y verifica el presupuesto de peso
definido en docs/guia-estilo-visual.md §5. Si el archivo se pasa del presupuesto,
baja la calidad por pasos antes de rendirse (y avisa si aun así no entra).

Uso:
    python herramientas/optimizar_asset.py assets/generadas/x_v1.png \\
        --preset ejercicio --salida app/src/main/res/drawable-nodpi/ej_sentadilla_bulgara.webp

    # ver los presets disponibles
    python herramientas/optimizar_asset.py --listar
"""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

try:
    from PIL import Image
except ImportError:
    sys.exit("ERROR: falta Pillow. Instala con: python -m pip install Pillow")

# (ancho, alto, calidad inicial, presupuesto en KB) — ver guia-estilo-visual.md §5
PRESETS: dict[str, tuple[int, int, int, int]] = {
    "cuerpo":     (810, 1080, 82, 110),   # mapa corporal frontal/dorsal
    "ejercicio":  (1080, 810, 80, 85),    # ilustración de ejercicio (tarjeta 4:3)
    "chip":       (288, 288, 80, 25),     # miniatura de grupo muscular
    "hero":       (1080, 1440, 82, 160),  # onboarding / paywall
    "vacio":      (640, 640, 80, 50),     # empty state
}

CALIDADES = [82, 80, 76, 72, 68, 64, 60]


def optimizar(entrada: Path, salida: Path, preset: str, con_alpha: bool) -> None:
    ancho, alto, q0, presupuesto = PRESETS[preset]

    img = Image.open(entrada)
    img = img.convert("RGBA" if con_alpha else "RGB")

    # LANCZOS conserva el bloom/glow mucho mejor que el resize por defecto,
    # que es justo lo que define este estilo visual.
    if img.size != (ancho, alto):
        img = img.resize((ancho, alto), Image.Resampling.LANCZOS)

    salida.parent.mkdir(parents=True, exist_ok=True)

    escalas = [q for q in CALIDADES if q <= q0] or [q0]
    for q in escalas:
        img.save(salida, "WEBP", quality=q, method=6)
        kb = salida.stat().st_size / 1024
        if kb <= presupuesto:
            print(f"OK  {salida.name}  {ancho}x{alto}  q{q}  {kb:.0f} KB "
                  f"(presupuesto {presupuesto} KB)")
            return

    kb = salida.stat().st_size / 1024
    print(f"AVISO  {salida.name}  {ancho}x{alto}  q{escalas[-1]}  {kb:.0f} KB "
          f"— excede el presupuesto de {presupuesto} KB. "
          f"Suele significar que la imagen tiene demasiado detalle de fondo: "
          f"regenera con fondo más limpio en vez de bajar más la calidad.")


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("entrada", type=Path, nargs="?", help="PNG generado")
    p.add_argument("--salida", type=Path, help="Ruta del .webp final")
    p.add_argument("--preset", choices=sorted(PRESETS))
    p.add_argument("--alpha", action="store_true", help="Conservar transparencia")
    p.add_argument("--listar", action="store_true", help="Mostrar presets y salir")
    args = p.parse_args()

    if args.listar:
        # Sin acentos: las consolas de Windows (cp1252) rompen la salida.
        print(f"{'preset':<12}{'tamano':<14}{'calidad':<10}presupuesto")
        for nombre, (w, h, q, kb) in PRESETS.items():
            print(f"{nombre:<12}{f'{w}x{h}':<14}{f'q{q}':<10}{kb} KB")
        return

    if not (args.entrada and args.salida and args.preset):
        p.error("se requieren entrada, --salida y --preset (o usa --listar)")
    if not args.entrada.exists():
        sys.exit(f"ERROR: no existe {args.entrada}")

    optimizar(args.entrada, args.salida, args.preset, args.alpha)


if __name__ == "__main__":
    main()
