"""Bundle src/*.js (3D scene, stamp drawing) into assets/scene.js. Needs Node with esbuild and three 0.188.0.

    npm install --prefix <folder> three@0.188.0 esbuild
    python site/tools/bundle.py <folder>/node_modules/three <path to esbuild>

The bundle is committed, so this only needs re-running when a file in src/ changes.
"""
import gzip
import subprocess
import sys
from pathlib import Path

SITE = Path(__file__).resolve().parent.parent
three, esbuild = sys.argv[1:3]
out = SITE / "assets" / "scene.js"
subprocess.run(["node", esbuild, str(SITE / "src/index.js"), "--bundle", "--minify", "--format=esm", "--legal-comments=inline",
                f"--alias:three={Path(three).resolve().as_posix()}/build/three.module.js", f"--outfile={out}", "--log-level=warning"], check=True)
print(f"scene.js {out.stat().st_size // 1024} KB, {len(gzip.compress(out.read_bytes())) // 1024} KB gzip")
