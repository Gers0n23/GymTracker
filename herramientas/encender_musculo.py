#!/usr/bin/env python3
"""Enciende un grupo muscular sobre un cuerpo base, componiendo el brillo en codigo.

Por que compositar en vez de generar: pedirle el brillo al modelo, con o sin mascara,
falla de forma sistematica (enciende la pierna entera, la rodilla, o se mimetiza con el
fondo oscuro y apenas pinta nada). El recorte anatomico y la intensidad son decisiones
exactas que ya viven en `BodyMap.kt`, asi que no hay razon para delegarlas en un modelo
aproximado. El modelo genera lo que sabe hacer — el cuerpo — y el codigo hace el resto.

Lo que hace que no parezca un parche pegado: el calor se modula con el relieve del
propio render, de modo que las estriaciones del musculo que ya estan en la imagen
aparecen dentro del brillo. Encima va un bloom para la luz derramada.

Ventaja de fondo: con dos cuerpos base (frontal y dorsal) quedan cubiertos los 12 grupos
en cualquier intensidad, en vez de generar y versionar una imagen por grupo.

Uso:
    python herramientas/encender_musculo.py assets/anclas/cuerpo_frontal.png quads \\
        --salida assets/generadas/quads_encendido.png
"""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

try:
    import numpy as np
    from PIL import Image, ImageFilter
    from scipy import ndimage
except ImportError:
    sys.exit("ERROR: faltan dependencias. Instala con: python -m pip install Pillow numpy scipy")

sys.path.insert(0, str(Path(__file__).resolve().parent))
from mascara_inpaint import CALIBRACION, cargar_calibracion, proyectar_region  # noqa: E402
from mascara_muscular import RAMPA_BRASA  # noqa: E402


def _rampa(intensidad: np.ndarray) -> np.ndarray:
    xs = np.array([p for p, _ in RAMPA_BRASA])
    salida = np.zeros((*intensidad.shape, 3), dtype=np.float32)
    for canal in range(3):
        ys = np.array([c[canal] for _, c in RAMPA_BRASA], dtype=np.float32)
        salida[..., canal] = np.interp(intensidad, xs, ys)
    return salida


def _campo_de_calor(binaria: np.ndarray, caida: float) -> np.ndarray:
    """Convierte el recorte del musculo en un campo 0..1 que brilla desde dentro."""
    # BodyMap define cada grupo como varios poligonos sueltos y los huecos entre ellos
    # salen como grietas negras dentro del brillo: se cierran antes de nada.
    binaria = ndimage.binary_closing(
        binaria, structure=np.ones((max(3, binaria.shape[1] // 60),) * 2))

    radio = max(binaria.shape) / 70.0
    # No se vuelve a multiplicar por la binaria: dejar que el desenfoque se apague solo
    # da un borde fundido, en vez del recorte duro que delata un parche pegado.
    campo = np.asarray(
        Image.fromarray((binaria * 255).astype(np.uint8)).filter(
            ImageFilter.GaussianBlur(radio)),
        dtype=np.float32) / 255.0

    # El musculo se enfria hacia su extremo inferior, que casi siempre da a una
    # articulacion: sin esto el punto mas caliente acaba sobre la rodilla.
    filas = np.where(binaria.any(axis=1))[0]
    if len(filas):
        y0, y1 = filas[0], filas[-1]
        t = np.clip((np.arange(binaria.shape[0]) - y0) / max(y1 - y0, 1), 0.0, 1.0)
        avance = np.clip((t - 0.35) / 0.65, 0.0, 1.0)
        campo *= (1.0 - (1.0 - caida) * avance ** 1.3)[:, None]

    pico = campo.max()
    return campo / pico if pico > 0 else campo


def _relieve(base: np.ndarray) -> np.ndarray:
    """Detalle local del render, normalizado a 0..1.

    Es lo que hace que el brillo siga las estriaciones que el modelo ya dibujo, en vez
    de quedar como una mancha plana encima del muslo.
    """
    lum = base.max(axis=2)
    suave = np.asarray(Image.fromarray(lum.astype(np.uint8)).filter(
        ImageFilter.GaussianBlur(max(base.shape) / 120.0)), dtype=np.float32)
    detalle = lum - suave
    p = np.percentile(np.abs(detalle), 98) or 1.0
    return np.clip(0.5 + detalle / (2 * p), 0.0, 1.0)


def encender(base_ruta: Path, musculo: str, vista: str, salida: Path,
             intensidad: float, caida: float, bloom: float, calib: dict) -> None:
    img = Image.open(base_ruta).convert("RGB")
    base = np.asarray(img, dtype=np.float32)

    recorte = np.asarray(proyectar_region(img.size, musculo, vista, calib),
                         dtype=np.float32) / 255.0
    calor = _campo_de_calor(recorte > 0.5, caida)

    # El relieve modula el calor: crestas mas calientes, surcos mas apagados.
    relieve = _relieve(base)
    calor = np.clip(calor * (0.55 + 0.9 * relieve), 0.0, 1.0)

    brillo = _rampa(calor) * np.clip(intensidad, 0.0, 1.0)

    # Mezcla "screen", no suma. La suma satura los tres canales y el musculo termina
    # blanco — es exactamente lo que hacia que pareciera una lampara en vez de una
    # brasa. Con screen el tono maximo sigue siendo el ambar de la rampa.
    salida_rgb = 255.0 - (255.0 - base) * (255.0 - brillo) / 255.0

    # Bloom: la luz derramada alrededor del musculo. Esta si es aditiva, porque es luz
    # en el aire, pero su nivel es bajo y no llega a saturar.
    if bloom > 0:
        radio = max(img.size) / 55.0
        difuso = np.stack([
            np.asarray(Image.fromarray(np.clip(brillo[..., c], 0, 255).astype(np.uint8))
                       .filter(ImageFilter.GaussianBlur(radio)), dtype=np.float32)
            for c in range(3)], axis=-1)
        # Solo fuera del musculo: apilar el halo sobre el nucleo es justo lo que lo
        # lavaba a blanco, porque sumaba verde sobre un ambar que ya estaba al tope.
        salida_rgb = salida_rgb + difuso * bloom * (1.0 - calor)[..., None]

    salida.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.clip(salida_rgb, 0, 255).astype(np.uint8)).save(salida)
    print(f"OK  {salida}  musculo={musculo}  vista={vista}  "
          f"intensidad={intensidad}  bloom={bloom}")


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__,
                                formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("base", type=Path, help="Cuerpo base ya renderizado, apagado")
    p.add_argument("musculo", help="bodyMapId, ej. quads, chest, back")
    p.add_argument("--vista", choices=["frontal", "dorsal"], default="frontal")
    p.add_argument("--salida", type=Path, required=True)
    p.add_argument("--intensidad", type=float, default=1.0,
                   help="1.0 = musculo primario; ~0.35 para secundarios")
    p.add_argument("--caida", type=float, default=0.35,
                   help="calor restante en el extremo inferior del musculo")
    p.add_argument("--bloom", type=float, default=0.55, help="luz derramada alrededor")
    for n in ("eje", "cabeza", "entrepierna", "rodilla", "pies", "escala-x"):
        p.add_argument(f"--{n}", type=float)
    args = p.parse_args()

    guardada = cargar_calibracion(args.base) or {}
    calib = {}
    for nombre, defecto in (("eje", None), ("cabeza", None), ("entrepierna", None),
                            ("rodilla", None), ("pies", None), ("escala_x", 1.0)):
        v = getattr(args, nombre)
        if v is None:
            v = guardada.get(nombre, defecto)
        if v is None:
            sys.exit(f"ERROR: falta --{nombre.replace('_', '-')} y no hay calibracion "
                     f"guardada para {args.base.name} en {CALIBRACION}")
        calib[nombre] = float(v)

    encender(args.base, args.musculo, args.vista, args.salida,
             args.intensidad, args.caida, args.bloom, calib)


if __name__ == "__main__":
    main()
