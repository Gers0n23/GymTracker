#!/usr/bin/env python3
"""Construye la mascara binaria de inpainting de un grupo muscular sobre un cuerpo base.

Esta es la pieza que hace repetible el pipeline. Pedirle al modelo "ilumina los
cuadriceps y no toques el resto" no funciona: enciende la pierna entera, la rodilla, o
apaga la imagen completa. Con una mascara real, el endpoint de inpainting
(`fal-ai/flux-pro/v1/fill`) **preserva el negro pixel a pixel y solo regenera el blanco**:
el recorte deja de ser una suplica al modelo y pasa a ser una garantia del API.

Los poligonos de BodyMap.kt viven en un viewBox 100x200 con proporciones estilizadas y
el cuerpo generado tiene otras, asi que hay que alinearlos. La alineacion es explicita,
no adivinada: el cuerpo casi negro sobre fondo degradado no se puede segmentar por
umbral (el fondo llega a ser mas claro que el interior del cuerpo), y da igual, porque
en todo el proyecto hay solo dos cuerpos base — frontal y dorsal — que se calibran una
vez y quedan anotados en `assets/anclas/calibracion.json`.

Para calibrar uno nuevo: se corre con `--overlay`, se mira el PNG, se ajustan los
valores y se repite. Es gratis, no gasta API.

Uso:
    python herramientas/mascara_inpaint.py assets/anclas/cuerpo_frontal.png quads \\
        --salida assets/generadas/inpaint_quads.png \\
        --overlay assets/generadas/inpaint_quads_overlay.png
"""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

try:
    import numpy as np
    from PIL import Image, ImageDraw, ImageFilter
except ImportError:
    sys.exit("ERROR: faltan dependencias. Instala con: python -m pip install Pillow numpy")

sys.path.insert(0, str(Path(__file__).resolve().parent))
from mascara_muscular import cargar_regiones, musculos_disponibles  # noqa: E402

RAIZ = Path(__file__).resolve().parent.parent
CALIBRACION = RAIZ / "assets/anclas/calibracion.json"


def _extension_figura(regiones) -> tuple[float, float, float, float]:
    """Caja que ocupan realmente los poligonos dentro del viewBox 100x200."""
    xs = [x for _, pts in regiones for x, _ in pts]
    ys = [y for _, pts in regiones for _, y in pts]
    return min(xs), min(ys), max(xs), max(ys)


def _limites_muslo(regiones) -> tuple[float, float]:
    """Entrepierna y rodilla en coordenadas del viewBox.

    Se leen del propio muslo: donde empieza es la entrepierna y donde termina es la
    rodilla. Son las dos anclas que hacen falta para que la pierna no se estire mal.
    """
    muslo = {"quads", "hamstrings"}
    ys = [y for mid, pts in regiones if mid in muslo for _, y in pts]
    if not ys:
        _, vy0, _, vy1 = _extension_figura(regiones)
        return vy0 + 0.47 * (vy1 - vy0), vy0 + 0.73 * (vy1 - vy0)
    return min(ys), max(ys)


def cargar_calibracion(base: Path) -> dict | None:
    if not CALIBRACION.exists():
        return None
    return json.loads(CALIBRACION.read_text(encoding="utf-8")).get(base.name)


def proyectar_region(tamano: tuple[int, int], musculo: str, vista: str,
                     calib: dict) -> Image.Image:
    """Dibuja el grupo muscular sobre un lienzo del tamano del cuerpo base.

    Devuelve una imagen "L" con el recorte en blanco. Es la pieza compartida entre la
    mascara de inpainting y el compositor de brillo, para que ambos usen exactamente la
    misma alineacion.
    """
    ancho, alto = tamano
    regiones = cargar_regiones(vista)
    if musculo not in {m for m, _ in regiones if m}:
        sys.exit(f"ERROR: '{musculo}' no existe en la vista {vista}. "
                 f"Opciones: {', '.join(musculos_disponibles(vista))}")

    vx0, vy0, vx1, vy1 = _extension_figura(regiones)
    vy_entrepierna, vy_rodilla = _limites_muslo(regiones)

    # Vertical: lineal por tramos con cuatro anclas. Torso, muslo y pierna baja se
    # escalan por separado; con una sola escala el muslo aterriza sobre la rodilla,
    # porque el render tiene la pierna inferior proporcionalmente mas larga que el mapa.
    ys_mapa = np.array([vy0, vy_entrepierna, vy_rodilla, vy1])
    ys_img = np.array([calib["cabeza"], calib["entrepierna"],
                       calib["rodilla"], calib["pies"]])

    # Horizontal: dos parametros independientes, porque uno solo no basta. `escala_x`
    # controla el ANCHO de cada poligono; `separacion` controla cuanto se aparta del eje
    # del cuerpo. Con una sola escala centrada en el eje, ensanchar tambien aleja: en un
    # cuerpo con las piernas mas juntas que el mapa, la mascara se sale por fuera del
    # muslo antes de llegar a cubrirlo por dentro. Con separacion=1.0 se comporta igual
    # que antes, asi que las calibraciones viejas siguen valiendo.
    k = ((calib["rodilla"] - calib["entrepierna"]) / (vy_rodilla - vy_entrepierna)
         * calib.get("escala_x", 1.0))
    separacion = calib.get("separacion", 1.0)
    cx_mapa = (vx0 + vx1) / 2.0

    lienzo = Image.new("L", (ancho, alto), 0)
    d = ImageDraw.Draw(lienzo)
    for mid, pts in regiones:
        if mid == musculo:
            # El centro de cada poligono se reposiciona; los puntos se escalan respecto
            # de ese centro, no del eje. Asi el ancho y la separacion no se arrastran.
            cx_pol = sum(x for x, _ in pts) / len(pts)
            cx_img = calib["eje"] + (cx_pol - cx_mapa) * k * separacion
            d.polygon([(cx_img + (x - cx_pol) * k,
                        float(np.interp(y, ys_mapa, ys_img))) for x, y in pts], fill=255)

    if not np.asarray(lienzo).any():
        sys.exit(f"ERROR: la region de '{musculo}' quedo fuera del lienzo; revisa la calibracion")
    return lienzo


def construir(base: Path, musculo: str, vista: str, salida: Path,
              overlay: Path | None, eje: float, cabeza: float, entrepierna: float,
              rodilla: float, pies: float, escala_x: float, separacion: float,
              difuminado: int) -> None:
    img = Image.open(base).convert("RGB")
    lienzo = proyectar_region(img.size, musculo, vista, {
        "eje": eje, "cabeza": cabeza, "entrepierna": entrepierna,
        "rodilla": rodilla, "pies": pies, "escala_x": escala_x,
        "separacion": separacion,
    })

    if difuminado:
        # Un borde suave evita la costura dura tipica del inpainting.
        lienzo = lienzo.filter(ImageFilter.GaussianBlur(difuminado))

    salida.parent.mkdir(parents=True, exist_ok=True)
    lienzo.save(salida)
    print(f"OK  {salida}  {img.width}x{img.height}  musculo={musculo}  vista={vista}  "
          f"cubre {(np.asarray(lienzo) > 127).mean():.1%} del lienzo")

    if overlay:
        # Revision visual: sin esto es imposible saber si la mascara aterrizo bien.
        base_rgb = np.asarray(img, dtype=np.float32)
        tinte = np.zeros_like(base_rgb)
        tinte[..., 0] = 255.0
        alfa = (np.asarray(lienzo, dtype=np.float32) / 255.0)[..., None] * 0.55
        mezcla = base_rgb * (1 - alfa) + tinte * alfa
        overlay.parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(np.clip(mezcla, 0, 255).astype(np.uint8)).save(overlay)
        print(f"OK  {overlay}  (revision visual)")


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__,
                                formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("base", type=Path, help="Cuerpo base ya renderizado, apagado")
    p.add_argument("musculo", help="bodyMapId, ej. quads, chest, back")
    p.add_argument("--vista", choices=["frontal", "dorsal"], default="frontal")
    p.add_argument("--salida", type=Path, required=True)
    p.add_argument("--overlay", type=Path, help="PNG de revision con la mascara en rojo")
    p.add_argument("--eje", type=float, help="x del eje del cuerpo, en px")
    p.add_argument("--cabeza", type=float, help="y de la coronilla, en px")
    p.add_argument("--entrepierna", type=float, help="y de la entrepierna, en px")
    p.add_argument("--rodilla", type=float, help="y del centro de la rotula, en px")
    p.add_argument("--pies", type=float, help="y de la planta, en px")
    p.add_argument("--escala-x", type=float, help="ajuste fino del ancho (1.0 = automatico)")
    p.add_argument("--separacion", type=float,
                   help="cuanto se aparta cada region del eje del cuerpo (1.0 = como el mapa). "
                        "Bajarlo junta las piernas sin adelgazarlas")
    p.add_argument("--difuminado", type=int, default=6, help="suavizado del borde, en px")
    args = p.parse_args()

    guardada = cargar_calibracion(args.base) or {}

    # Un solo escala_x no sirve para todo el cuerpo: el torso y los muslos tienen anchos
    # muy distintos, sobre todo en el cuerpo femenino (cintura estrecha, muslo ancho). Lo
    # que valga para las piernas desborda la espalda hacia el fondo. Por eso cada musculo
    # puede sobrescribir la calibracion base.
    guardada = {**guardada, **guardada.get("por_musculo", {}).get(args.musculo, {})}

    def valor(nombre, defecto=None):
        v = getattr(args, nombre)
        if v is None:
            v = guardada.get(nombre, defecto)
        if v is None:
            sys.exit(f"ERROR: falta --{nombre.replace('_', '-')} y no hay calibracion "
                     f"guardada para {args.base.name} en {CALIBRACION}")
        return float(v)

    construir(args.base, args.musculo, args.vista, args.salida, args.overlay,
              valor("eje"), valor("cabeza"), valor("entrepierna"), valor("rodilla"),
              valor("pies"), valor("escala_x", 1.0), valor("separacion", 1.0),
              args.difuminado)


if __name__ == "__main__":
    main()
