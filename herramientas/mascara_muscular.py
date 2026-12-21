#!/usr/bin/env python3
"""Genera una mascara visual de un grupo muscular desde los poligonos de BodyMap.kt.

La mascara se usa como imagen de referencia adicional al generar arte: se le pasa al
modelo junto al cuerpo base y se le pide iluminar exactamente la zona marcada. Asi el
recorte anatomico lo decide el codigo (exacto) y no el modelo (aproximado).

Dibuja la silueta completa en gris tenue (para que el modelo pueda alinear) y el grupo
pedido encendido.

Dos paletas:
  brasa  (default) — el grupo se pinta con el degradado de brasa de la marca, con el
         maximo en ambar (#FDBA4A) y NUNCA en blanco. El modelo copia el color que ve
         en la mascara: si la mascara es blanca, genera una lampara; si es brasa,
         genera calor. Ademas el calor cae hacia el borde inferior del musculo, para
         que el punto mas caliente no aterrice en la articulacion.
  blanco — mascara plana de recorte, util solo para depurar la geometria.

Uso:
    python herramientas/mascara_muscular.py quads --salida assets/generadas/mascara_quads.png
    python herramientas/mascara_muscular.py back --vista dorsal --salida ...
    python herramientas/mascara_muscular.py --listar
"""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

try:
    import numpy as np
    from PIL import Image, ImageDraw, ImageFilter
except ImportError:
    sys.exit("ERROR: faltan dependencias. Instala con: python -m pip install Pillow numpy")

RAIZ = Path(__file__).resolve().parent.parent
# La geometria vivia en ui/screens/dashboard/BodyMap.kt hasta que el selector de musculos
# de Explorar la necesito tambien; ahora es un componente compartido y BodyMap.kt solo pone
# los colores de recuperacion encima.
BODYMAP = RAIZ / "app/src/main/java/com/gcordero/gymtracker/ui/components/BodyFigure.kt"

# BodyMap.kt usa un viewBox de 100 x 200 para ambas figuras.
VIEW_W, VIEW_H = 100.0, 200.0

# Degradado de brasa (§4 de la biblia), topado en ambar: sin blanco, para que el
# modelo no interprete el maximo como una fuente de luz.
RAMPA_BRASA = [
    (0.00, (0, 0, 0)),
    (0.22, (90, 20, 4)),        # rescoldo apagado
    (0.45, (194, 65, 12)),      # #C2410C
    (0.72, (249, 115, 22)),     # #F97316
    (1.00, (253, 186, 74)),     # #FDBA4A — el punto mas caliente, ambar
]


def cargar_regiones(vista: str) -> list[tuple[str | None, list[tuple[float, float]]]]:
    """Extrae las regiones de la figura frontal o dorsal de BodyMap.kt."""
    texto = BODYMAP.read_text(encoding="utf-8")

    marcador = "frontBodyFigure" if vista == "frontal" else "backBodyFigure"
    inicio = texto.find(marcador)
    if inicio == -1:
        sys.exit(f"ERROR: no se encontro {marcador} en {BODYMAP}")
    # La figura termina donde arranca la siguiente definicion de nivel superior.
    fin = texto.find("\nprivate val", inicio + 1)
    bloque = texto[inicio: fin if fin != -1 else len(texto)]

    regiones = []
    for m in re.finditer(r'region\(\s*(null|"([^"]+)")\s*,\s*"([^"]+)"', bloque):
        muscle_id = m.group(2)  # None si era `null`
        nums = [float(v) for v in m.group(3).split()]
        pts = list(zip(nums[0::2], nums[1::2]))
        regiones.append((muscle_id, pts))
    return regiones


def musculos_disponibles(vista: str) -> list[str]:
    return sorted({m for m, _ in cargar_regiones(vista) if m})


def _aplicar_rampa(intensidad: np.ndarray) -> np.ndarray:
    """Mapea un campo escalar 0..1 a los colores de brasa, interpolando entre paradas."""
    xs = np.array([p for p, _ in RAMPA_BRASA])
    salida = np.zeros((*intensidad.shape, 3), dtype=np.float32)
    for canal in range(3):
        ys = np.array([c[canal] for _, c in RAMPA_BRASA], dtype=np.float32)
        salida[..., canal] = np.interp(intensidad, xs, ys)
    return salida


def _campo_de_calor(binaria: np.ndarray, caida_inferior: float) -> np.ndarray:
    """Convierte el recorte binario del musculo en un campo de calor 0..1.

    El calor nace en el interior del volumen (no en el borde) y se enfria hacia el
    extremo inferior del musculo, que casi siempre termina en una articulacion.
    """
    # Interior mas caliente que el contorno: desenfocar y volver a recortar deja el
    # borde a media intensidad, que es como se ve algo que brilla POR DENTRO.
    radio = max(binaria.shape) / 90.0
    suave = np.asarray(
        Image.fromarray((binaria * 255).astype(np.uint8)).filter(
            ImageFilter.GaussianBlur(radio)
        ),
        dtype=np.float32,
    ) / 255.0
    campo = suave * binaria

    # Enfriamiento vertical: el tercio inferior del musculo baja hasta `caida_inferior`.
    filas = np.where(binaria.any(axis=1))[0]
    if len(filas):
        y0, y1 = filas[0], filas[-1]
        t = np.clip((np.arange(binaria.shape[0]) - y0) / max(y1 - y0, 1), 0.0, 1.0)
        # Meseta hasta el 55 % de la altura del musculo, luego caida suave.
        # `t` se recorta antes de elevar para no evaluar una potencia de base negativa.
        avance = np.clip((t - 0.55) / 0.45, 0.0, 1.0)
        peso = 1.0 - (1.0 - caida_inferior) * avance ** 1.5
        campo *= peso[:, None]

    pico = campo.max()
    return campo / pico if pico > 0 else campo


def generar(musculo: str, vista: str, salida: Path, ancho: int, alto: int,
            paleta: str, caida_inferior: float) -> None:
    regiones = cargar_regiones(vista)
    if musculo not in {m for m, _ in regiones if m}:
        sys.exit(f"ERROR: '{musculo}' no existe en la vista {vista}. "
                 f"Opciones: {', '.join(musculos_disponibles(vista))}")

    # La figura se escala conservando proporcion y se centra, dejando un margen
    # parecido al de las imagenes generadas (el modelo alinea mejor asi).
    margen = 0.06
    escala = min(ancho * (1 - 2 * margen) / VIEW_W, alto * (1 - 2 * margen) / VIEW_H)
    off_x = (ancho - VIEW_W * escala) / 2
    off_y = (alto - VIEW_H * escala) / 2

    def proyectar(pts):
        return [(off_x + x * escala, off_y + y * escala) for x, y in pts]

    # 1) Silueta completa en gris tenue: da contexto de alineacion al modelo.
    fondo = Image.new("RGB", (ancho, alto), (0, 0, 0))
    d = ImageDraw.Draw(fondo)
    for _, pts in regiones:
        d.polygon(proyectar(pts), fill=(48, 48, 48))

    # 2) Recorte binario del grupo pedido.
    recorte = Image.new("L", (ancho, alto), 0)
    dc = ImageDraw.Draw(recorte)
    for mid, pts in regiones:
        if mid == musculo:
            dc.polygon(proyectar(pts), fill=255)
    binaria = np.asarray(recorte, dtype=np.float32) / 255.0

    if paleta == "blanco":
        capa = np.stack([binaria * 255.0] * 3, axis=-1)
        alfa = binaria
    else:
        intensidad = _campo_de_calor(binaria, caida_inferior)
        capa = _aplicar_rampa(intensidad)
        # El alfa sigue al calor para que el musculo se funda con el cuerpo oscuro
        # en vez de quedar recortado con tijera.
        alfa = np.clip(intensidad * 1.6, 0.0, 1.0) * binaria

    base = np.asarray(fondo, dtype=np.float32)
    mezcla = base * (1 - alfa[..., None]) + capa * alfa[..., None]
    img = Image.fromarray(np.clip(mezcla, 0, 255).astype(np.uint8))
    # Un desenfoque leve evita bordes dentados que el modelo copiaria como recorte duro.
    img = img.filter(ImageFilter.GaussianBlur(ancho / 400))

    salida.parent.mkdir(parents=True, exist_ok=True)
    img.save(salida)
    print(f"OK  {salida}  {ancho}x{alto}  musculo={musculo}  vista={vista}  paleta={paleta}")


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__,
                                formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("musculo", nargs="?", help="bodyMapId, ej. quads, chest, back")
    p.add_argument("--vista", choices=["frontal", "dorsal"], default="frontal")
    p.add_argument("--salida", type=Path)
    p.add_argument("--ancho", type=int, default=864)
    p.add_argument("--alto", type=int, default=1152)
    p.add_argument("--paleta", choices=["brasa", "blanco"], default="brasa")
    p.add_argument("--caida-inferior", type=float, default=0.28,
                   help="intensidad restante en el extremo inferior del musculo (0-1)")
    p.add_argument("--listar", action="store_true")
    args = p.parse_args()

    if args.listar:
        for v in ("frontal", "dorsal"):
            print(f"{v:8} {', '.join(musculos_disponibles(v))}")
        return
    if not (args.musculo and args.salida):
        p.error("se requieren el musculo y --salida (o usa --listar)")

    generar(args.musculo, args.vista, args.salida, args.ancho, args.alto,
            args.paleta, args.caida_inferior)


if __name__ == "__main__":
    main()
