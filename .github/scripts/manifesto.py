"""Gera atualizacao.json (versão + SHA-256, tamanho e assinatura de cada instalador).

Uso: python3 manifesto.py <versão> <pasta com os instaladores>

O app só instala um arquivo cujo hash confere com este manifesto e cuja entrada
foi assinada (Ed25519) pela chave privada do segredo UPDATE_SIGNING_KEY, lida da
variável de ambiente de mesmo nome (32 bytes crus em base64). O texto assinado é
o mesmo de UpdateSignature.message no módulo updater.

Sem a variável, as entradas saem sem assinatura (os apps recusam); com
--exigir-assinatura, o script falha em vez disso (usado na release).
"""
import base64
import hashlib
import json
import os
import pathlib
import sys

CONTEXTO = "compose-playground-update/1"


def assinador():
    chave = os.environ.get("UPDATE_SIGNING_KEY", "").strip()
    if not chave:
        return None
    from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey

    privada = Ed25519PrivateKey.from_private_bytes(base64.b64decode(chave))

    def assinar(versao, nome, sha256, tamanho):
        texto = "\n".join([CONTEXTO, versao, nome, sha256.lower(), str(tamanho)]).encode()
        return base64.b64encode(privada.sign(texto)).decode()

    return assinar


args = [a for a in sys.argv[1:] if not a.startswith("--")]
exigir = "--exigir-assinatura" in sys.argv
versao, pasta = args[0], pathlib.Path(args[1])
assinar = assinador()
if assinar is None and exigir:
    sys.exit("UPDATE_SIGNING_KEY não configurada: os apps instalados recusariam esta release (ver docs/seguranca.md)")

arquivos = {}
for f in sorted(pasta.iterdir()):
    if f.suffix in (".msi", ".deb", ".dmg"):
        h = hashlib.sha256()
        with f.open("rb") as entrada:
            for bloco in iter(lambda: entrada.read(1 << 20), b""):
                h.update(bloco)
        entrada_manifesto = {"sha256": h.hexdigest(), "size": f.stat().st_size}
        if assinar:
            entrada_manifesto["signature"] = assinar(versao, f.name, entrada_manifesto["sha256"], entrada_manifesto["size"])
        arquivos[f.name] = entrada_manifesto
(pasta / "atualizacao.json").write_text(json.dumps({"version": versao, "files": arquivos}, indent=2))
estado = "assinado" if assinar else "SEM assinatura"
print(f"atualizacao.json: versão {versao}, {len(arquivos)} instaladores, {estado}")
