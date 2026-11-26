#!/usr/bin/env python3
"""Genera los efectos de sonido de Escaque por síntesis (obra propia, CC0).

Uso: python generar_sonidos.py carpeta_salida
Crea WAV PCM 16 bits mono a 22.050 Hz, que SoundPool reproduce sin conversión.
"""
import math
import random
import struct
import sys
import wave

RATE = 22050
random.seed(7)


def escribir(nombre, muestras):
    pico = max(1e-9, max(abs(m) for m in muestras))
    with wave.open(nombre, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(32767 * 0.85 * m / pico)) for m in muestras))


def golpe(dur, freq, ruido, caida):
    """Golpe de madera: seno amortiguado + ruido filtrado."""
    n = int(RATE * dur)
    out, prev = [], 0.0
    for i in range(n):
        t = i / RATE
        env = math.exp(-t * caida)
        prev = 0.6 * prev + 0.4 * random.uniform(-1, 1)
        out.append(env * (math.sin(2 * math.pi * freq * t) + 0.5 * math.sin(2 * math.pi * freq * 2.7 * t) + ruido * prev))
    return out


def tono(freq, dur, vol=1.0, ataque=0.005):
    n = int(RATE * dur)
    return [vol * min(1, (i / RATE) / ataque) * math.exp(-3 * i / n) *
            (math.sin(2 * math.pi * freq * i / RATE) + 0.3 * math.sin(4 * math.pi * freq * i / RATE)) for i in range(n)]


def mezcla(*pistas):
    largo = max(off + len(p) for off, p in pistas)
    out = [0.0] * largo
    for off, p in pistas:
        for i, m in enumerate(p):
            out[off + i] += m
    return out


def main(dest):
    escribir(f"{dest}/sfx_move.wav", golpe(0.12, 420, 1.2, 45))
    escribir(f"{dest}/sfx_capture.wav", mezcla((0, golpe(0.16, 300, 1.6, 30)), (int(RATE * 0.035), golpe(0.12, 520, 1.0, 40))))
    escribir(f"{dest}/sfx_check.wav", mezcla((0, golpe(0.1, 420, 1.0, 45)), (int(RATE * 0.05), tono(880, 0.18, 0.5))))
    nota = lambda f: tono(f, 0.35, 0.7)
    escribir(f"{dest}/sfx_success.wav", mezcla((0, nota(523.25)), (int(RATE * 0.09), nota(659.25)), (int(RATE * 0.18), nota(783.99)), (int(RATE * 0.27), tono(1046.5, 0.6, 0.8))))
    escribir(f"{dest}/sfx_error.wav", mezcla((0, tono(220, 0.22, 0.8)), (int(RATE * 0.12), tono(185, 0.3, 0.8))))
    escribir(f"{dest}/sfx_game_end.wav", mezcla((0, tono(392, 0.4)), (int(RATE * 0.15), tono(523.25, 0.4)), (int(RATE * 0.3), tono(659.25, 0.7))))


if __name__ == "__main__":
    main(sys.argv[1])
