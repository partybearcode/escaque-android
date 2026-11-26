#!/usr/bin/env python3
"""Limpia "Endings studies.pgn" para usarlo en Escaque.

Conserva solo lo necesario para jugar: posición (FEN), jugadas, variantes,
símbolos de evaluación (!, ?, =...) como NAG estándar y las jugadas
alternativas aceptadas. Quita autores, años, comentarios de texto, la
etiqueta Remark (con texto en ruso) y el marcado propietario de Chess
Assistant ({%16I}, {#MARKERS}, {#ASSGAME}...).

Uso: python limpiar_pgn.py entrada.pgn salida.pgn [fuentes_privadas.csv]
Requiere python-chess (pip install chess).
"""
import csv
import re
import sys

import chess
import chess.pgn

# Símbolo de comentario -> NAG estándar
SIMBOLOS = {"!": 1, "?": 2, "!!": 3, "??": 4, "!?": 5, "?!": 6, "=": 10,
            "+=": 14, "=+": 15, "+/-": 16, "-/+": 17, "+-": 18, "-+": 19}
TOKEN = re.compile(r"\$\d+|\+/-|-/\+|\+-|-\+|\+=|=\+|!!|\?\?|!\?|\?!|!|\?|=")
REMARK = re.compile(r"^(?P<tipo>[PS])(?:\((?P<puntos>\d+),(?P<nivel>\d+)\))?\s+\+(?P<clase>\w+)")


def limpiar_comentario(nodo):
    """Convierte el comentario en NAGs; devuelve (es_alternativa, texto_quitado)."""
    texto = nodo.comment
    alternativa = "%05or" in texto
    quitado = []
    nags = set()
    # python-chess une los bloques {...} con espacios: se separan por el marcado de Chess Assistant
    for trozo in re.split(r"\s*(?=%\d\d|#)", texto):
        t = trozo.strip()
        if not t or t[0] in "%#{":
            continue
        if TOKEN.sub("", t).strip():
            quitado.append(t)          # texto libre: autor, año, notas
            continue
        for sim in TOKEN.findall(t):
            nags.add(int(sim[1:]) if sim.startswith("$") else SIMBOLOS[sim])
    nodo.comment = "[%alt]" if alternativa else ""
    nodo.starting_comment = ""
    nodo.nags |= nags
    return alternativa, "; ".join(quitado) or None


def recorrer(nodo, autores):
    for hijo in nodo.variations:
        _, autor = limpiar_comentario(hijo)
        if autor:
            autores.append(autor)
        recorrer(hijo, autores)


def objetivo(clase, juego):
    if clase == "V":
        return "win"
    if clase == "D":
        return "draw"
    fin = juego.end()
    tablero = fin.board()
    if tablero.is_stalemate() or 10 in fin.nags:
        return "draw"
    return "win"


def main(entrada, salida, privado=None):
    filas = []
    codigos = {}
    juegos = []
    with open(entrada, encoding="latin-1") as f:
        while (juego := chess.pgn.read_game(f)) is not None:
            juegos.append(juego)

    vistos = set()
    n = 0
    with open(salida, "w", encoding="utf-8", newline="\n") as out:
        for juego in juegos:
            remark = juego.headers.get("Remark", "")
            m = REMARK.match(remark)
            original = juego.comment + " " + " ".join(
                v.comment for v in juego.mainline())
            ass = re.search(r"ASSGAME (\w+)", original)
            ref = remark.split("@", 1)[1].strip() if "@" in remark else ""
            clave = (" ".join(juego.board().fen().split()[:4]),
                     juego.next().move.uci() if juego.next() else "")
            if clave in vistos:
                continue
            vistos.add(clave)
            n += 1
            ident = f"FIN-{n:04d}"
            autores = []
            juego.comment = ""
            recorrer(juego, autores)
            tipo = m.group("tipo") if m else "P"
            clase = m.group("clase") if m else "V"
            es_estudio = clase in ("V", "D")
            jugadas = (len(list(juego.mainline_moves())) + 1) // 2
            if m and m.group("nivel"):
                dificultad = min(10, max(1, int(m.group("nivel")) - 2))
            elif es_estudio:
                dificultad = min(10, 3 + jugadas // 2)
            else:
                dificultad = min(5, max(1, (jugadas + 1) // 2))
            if ass:
                codigos[ass.group(1)] = ident
            cabecera = chess.pgn.Headers()
            cabecera["Event"] = "Escaque - Finales"
            cabecera["Site"] = "-"
            cabecera["Date"] = "????.??.??"
            cabecera["Round"] = str(n)
            cabecera["White"] = "?"
            cabecera["Black"] = "?"
            cabecera["Result"] = "*"
            cabecera["SetUp"] = "1"
            cabecera["FEN"] = juego.headers["FEN"]
            cabecera["EscaqueId"] = ident
            cabecera["Goal"] = objetivo(clase, juego)
            cabecera["Difficulty"] = str(dificultad)
            cabecera["Kind"] = "study" if es_estudio else "exercise"
            if not es_estudio and ref in codigos:
                cabecera["Parent"] = codigos[ref]
            juego.headers = cabecera
            out.write(str(juego) + "\n\n")
            autor = ref if es_estudio else ""
            filas.append([ident, cabecera["Kind"], autor, "; ".join(autores)])

    if privado:
        with open(privado, "w", encoding="utf-8", newline="") as f:
            w = csv.writer(f)
            w.writerow(["id", "tipo", "referencia_original", "comentarios_quitados"])
            w.writerows(filas)
    print(f"{len(juegos)} partidas leídas, {n} puzzles escritos ({len(juegos) - n} duplicados)")


if __name__ == "__main__":
    main(*sys.argv[1:])
