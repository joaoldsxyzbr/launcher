"""Resume traços pareados da busca, mantendo os valores brutos no artefato."""
import json
import math
import sys

MODOS = ("tecla", "ime_acento", "ime_typo", "colar", "ime_ausente")
MEDIDAS = ("fila_ns", "ate_textwatcher_ns", "textwatchers_ns", "entrada_total_ns", "primeiro_ns", "estavel_ns")

def percentil(amostras, q):
    dados = sorted(amostras)
    return dados[math.ceil(len(dados) * q) - 1]

def resumir(linhas, modos=MODOS, tamanho=32, somente_cpu=False):
    pares = {m: {"UI": {}, "CPU": {}} for m in modos}
    for linha in linhas:
        if not linha.strip():
            continue
        tipo, modo, id_, *valores = linha.strip().split(",")
        v = tuple(map(int, valores))
        if tipo not in ("UI", "CPU") or modo not in pares or min(v, default=-1) < 0:
            raise ValueError(f"Amostra inválida: {linha}")
        grupo = pares[modo][tipo]
        if id_ in grupo or len(v) != (2 if tipo == "CPU" else len(MEDIDAS)):
            raise ValueError(f"Amostra duplicada ou incompleta: {linha}")
        if tipo == "UI" and not v[1] + v[2] <= v[3] <= v[4] <= v[5]:
            raise ValueError(f"Intervalos inválidos: {linha}")
        grupo[id_] = v
    saida = {}
    for modo, p in pares.items():
        if ((somente_cpu and (len(p["CPU"]) != tamanho or p["UI"])) or
                (not somente_cpu and (len(p["UI"]) != tamanho or p["UI"].keys() != p["CPU"].keys()))):
            raise ValueError(f"Coorte incompleta: {modo}")
        medidas = dict(zip(MEDIDAS, zip(*p["UI"].values())))
        medidas["cpu_parede_ns"] = [v[0] for v in p["CPU"].values()]
        medidas["cpu_thread_ns"] = [v[1] for v in p["CPU"].values()]
        if any(parede < cpu for parede, cpu in p["CPU"].values()):
            raise ValueError(f"Tempo ativo excedeu relógio de parede: {modo}")
        saida[modo] = {m: {"n": len(v), "p50": percentil(v, .5), "p95": percentil(v, .95)}
                      for m, v in medidas.items()}
    return saida

if __name__ == "__main__":
    print(json.dumps(resumir(sys.stdin, somente_cpu=sys.argv[1:] == ['--somente-cpu']), indent=2))
