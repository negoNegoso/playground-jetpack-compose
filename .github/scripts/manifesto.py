"""Gera atualizacao.json (versão + SHA-256 e tamanho de cada instalador).

Uso: python3 manifesto.py <versão> <pasta com os instaladores>
O app só instala um arquivo cujo hash confere com este manifesto.
"""
import hashlib
import json
import pathlib
import sys

versao, pasta = sys.argv[1], pathlib.Path(sys.argv[2])
arquivos = {}
for f in sorted(pasta.iterdir()):
    if f.suffix in (".msi", ".deb", ".dmg"):
        h = hashlib.sha256()
        with f.open("rb") as entrada:
            for bloco in iter(lambda: entrada.read(1 << 20), b""):
                h.update(bloco)
        arquivos[f.name] = {"sha256": h.hexdigest(), "size": f.stat().st_size}
(pasta / "atualizacao.json").write_text(json.dumps({"version": versao, "files": arquivos}, indent=2))
print(f"atualizacao.json: versão {versao}, {len(arquivos)} instaladores")
