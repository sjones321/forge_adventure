#!/usr/bin/env bash
# Launch the Forge Web Tabletop (1v1 Commander in Chrome).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT"

PORT="${FORGE_WEBTABLE_PORT:-8765}"
WS_PORT="${FORGE_WEBTABLE_WS_PORT:-8766}"

echo "Building forge-webtable…"
mvn -pl forge-webtable -am package -DskipTests -q

JAR=$(ls -1 forge-webtable/target/forge-webtable-*.jar | grep -v original | head -1)
echo "Starting $JAR"
echo "Open http://localhost:${PORT} in Chrome"
exec java -Xmx2g \
  -Djava.awt.headless=true \
  -Dforge.webtable.assetsDir="$ROOT/forge-gui" \
  -jar "$JAR" --port "$PORT" --ws-port "$WS_PORT" "$@"
