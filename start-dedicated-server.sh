#!/usr/bin/env bash
# Launch Phase 1 dedicated headless Forge duel server (native protocol).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

JAR=$(ls -1 forge-gui-desktop/target/forge-gui-desktop-*-jar-with-dependencies.jar 2>/dev/null | head -n 1 || true)
if [[ -z "${JAR}" ]]; then
  echo "Building forge-gui-desktop fat jar..."
  mvn -pl forge-gui-desktop -am package -DskipTests -q
  JAR=$(ls -1 forge-gui-desktop/target/forge-gui-desktop-*-jar-with-dependencies.jar | head -n 1)
fi

exec java -Xmx2048m -Djava.awt.headless=true \
  -Dforge.useDeltaSync="${FORGE_USE_DELTA_SYNC:-false}" \
  -Dfile.encoding=UTF-8 \
  -jar "$JAR" \
  server \
  --bind "${FORGE_BIND:-0.0.0.0}" \
  --port "${FORGE_PORT:-36743}" \
  --format "${FORGE_FORMAT:-Commander}" \
  --seats "${FORGE_SEATS:-human,human}" \
  --auto-start \
  "$@"
