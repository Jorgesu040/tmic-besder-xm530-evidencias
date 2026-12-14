"""Preparar en WSL un proyecto aislado con funciones concretas del volcado propio."""
from pathlib import Path
import hashlib
import json
import lzma
import os
import subprocess
import sys

repo_root = Path(__file__).resolve().parents[2]
evidence = repo_root / "galeria" / "xmuart-2026-12-13"
meta = json.loads((evidence / "procedencia.json").read_text(encoding="utf-8"))
root = Path(os.environ.get("GHIDRA_PROJECT_DIR", "./xmuart-ghidra-project"))
root.mkdir(parents=True, exist_ok=True)
inputs = root / "inputs"
inputs.mkdir(exist_ok=True)
firmware_dir = Path(os.environ.get("XM530_FIRMWARE_PARTS_DIR", "./firmware-particiones"))
kernel_source = firmware_dir / "kernel.bin"
decoder = lzma.LZMADecompressor()
kernel_bytes = decoder.decompress(kernel_source.read_bytes()[0x3d2c:])
assert decoder.eof
assert hashlib.sha256(kernel_bytes).hexdigest() == meta["kernel"]["decompressed_sha256"]
kernel = inputs / "kernel-arm-descomprimido.bin"
kernel.write_bytes(kernel_bytes)
boot = firmware_dir / "boot.bin"
assert hashlib.sha256(boot.read_bytes()).hexdigest() == meta["boot"]["sha256"]
headless = os.environ.get("GHIDRA_HEADLESS", "analyzeHeadless")
steps = []
project_name = sys.argv[1] if len(sys.argv) > 1 else "Xmuart"
for path, base in [(boot, "0x08000000"), (kernel, "0xc0008000")]:
    args = [headless, str(root), project_name, "-import", str(path),
            "-loader", "BinaryLoader", "-processor", "ARM:LE:32:v7",
            "-cspec", "default", "-loader-baseAddr", base, "-noanalysis",
            "-scriptPath", str(Path(__file__).resolve().parent), "-postScript", "PrepareXmuart.java"]
    logfile = evidence / (path.stem + "-ghidra-import.log")
    print("Iniciando " + path.name, flush=True)
    with logfile.open("w", encoding="utf-8") as log:
        result = subprocess.run(args, stdout=log, stderr=subprocess.STDOUT, text=True, timeout=180)
    steps.append({"argv": args, "returncode": result.returncode, "log": logfile.name})
    text = logfile.read_text(encoding="utf-8")
    print("Terminado " + path.name + " exit=" + str(result.returncode), flush=True)
    if result.returncode or "Anotaciones xmuart completadas:" not in text:
        print(text[-6000:], flush=True)
        break
(evidence / "comandos-ghidra.json").write_text(json.dumps({
    "project": str(root / (project_name + ".gpr")), "scope": "Funciones acotadas; sin analisis global",
    "steps": steps}, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print("Proyecto: " + str(root / (project_name + ".gpr")), flush=True)
