#!/bin/bash
# Include only source and reviewed documentation. Do not archive the parent workspace.
set -euo pipefail
cd "$(dirname "$0")/.."
python3 - <<'PY'
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
patterns=['.gitignore','*.md','LICENSE','LICENSES/*.txt','.github/*.md','.github/ISSUE_TEMPLATE/*.md','android/*.java','android/AndroidManifest.xml','android/res/drawable/*.xml','macos/*.swift','macos/*.m','macos/Info.plist','macos/host/*.go','macos/host/go.mod','scripts/*.sh','scripts/*.swift','docs/*.md','tests/*.py','tests/*.java']
with ZipFile('dist/OpenPadDisplay-6.0-source.zip','w',ZIP_DEFLATED) as z:
 for p in sorted({p for pat in patterns for p in Path('.').glob(pat)}):
  if p.is_symlink() or not p.resolve().is_relative_to(Path.cwd()): raise ValueError(p)
  z.write(p,'OpenPadDisplay/'+p.as_posix())
PY
cd dist
shasum -a 256 OpenPadDisplay.dmg OpenPadDisplay.apk OpenPadDisplay-6.0-source.zip > SHA256SUMS.txt
shasum -a 256 -c SHA256SUMS.txt
