#!/usr/bin/env bash
# Inputs: private Brand Key archive, Eclipse compiler 3.40.0. Never write into the Client.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
python3 "$here/../Packaging/BrandKeyV720/verify.py" "$1" > "$tmp/report.json"
echo "05cc22a24e7982970f63a405fc6c820bc80b806f27f3c5a6236fc475f8f7152b  $2" | sha256sum -c -
python3 - "$1" "$tmp" <<'PY'
from zipfile import ZipFile
from io import BytesIO
from pathlib import Path
import sys
target = Path(sys.argv[2])
with ZipFile(sys.argv[1]) as package:
    (target/'rt.jar').write_bytes(package.read('Tool Xiang/jre/lib/rt.jar'))
    with ZipFile(BytesIO(package.read('Tool Xiang/Runtime.dat'))) as runtime:
        for item in runtime.namelist():
            if item.endswith('.jar'):
                runtime.extract(item, target)
PY
java -jar "$2" -1.8 -encoding UTF-8 -bootclasspath "$tmp/rt.jar" \
  -cp "$tmp/bundles/core.jar:$tmp/bundles/mod-auto-dibuon.jar:$tmp/bundles/mod-auto-farm.jar" -d "$tmp/classes" "$here/src" "$here/tests"
if [[ $# == 3 ]]; then records=$(realpath "$3"); fi
cd "$tmp"
for test in local.compat.{GemReviveFlow,GemReviveBridge,TradeGemHooks}Test \
    IIlIiIliiiillIi1lilii1lill1I.NativeDialogTest; do
    timeout 30 java -Xverify:all -Djava.awt.headless=true -cp 'classes:bundles/*' "$test"
done
timeout 30 java -Xverify:all -Djava.awt.headless=true -cp 'classes:bundles/*' \
    local.compat.TradeGemHooksTest --client-config
if [[ $# == 3 ]]; then
    timeout 30 java -Xverify:all -Djava.awt.headless=true -Duser.home="$tmp" -cp 'classes:bundles/*' \
        local.compat.TradeGemHooksTest --winforms "$records"
fi
