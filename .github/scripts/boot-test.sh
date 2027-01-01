#!/usr/bin/env bash
# Starts a real server with the SSoggySouls plugin/mod, runs a few console commands and fails on errors.
# Usage: .github/scripts/boot-test.sh <paper|fabric|neoforge|forge> <minecraft-version> <jar> [loader-version]
set -euo pipefail

kind="$1"
version="$2"
jar="$(realpath "$3")"
loader="${4:-}"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
cd "$work"

get() { curl -fsSL --retry 5 --retry-all-errors "$@"; }

folder=mods
launch=(-jar server.jar)
case "$kind" in
  paper)
    folder=plugins
    get -o server.jar "$(get "https://fill.papermc.io/v3/projects/paper/versions/${version}/builds/latest" \
      | jq -er '.downloads."server:default".url')"
    ;;
  fabric)
    installer="$(get https://meta.fabricmc.net/v2/versions/installer | jq -er '.[0].version')"
    loader="${loader:-$(get https://meta.fabricmc.net/v2/versions/loader | jq -er '.[0].version')}"
    get -o server.jar "https://meta.fabricmc.net/v2/versions/loader/${version}/${loader}/${installer}/server/jar"
    # fabric-api is a hard dependency (fabric.mod.json "depends") and is not
    # bundled in the mod jar, so also install the latest build for this MC version.
    fapi_version="$(get https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml \
      | grep -oE '<version>[^<]+</version>' | sed -E 's%</?version>%%g' \
      | grep -E "\+${version//./\\.}$" | sort -V | tail -n 1)"
    if [ -z "$fapi_version" ]; then
      echo "::error::fabric ${version}: no Fabric API build found for MC ${version}"
      exit 1
    fi
    echo "Fabric API ${fapi_version}"
    get -o fabric-api.jar "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/${fapi_version}/fabric-api-${fapi_version}.jar"
    ;;
  neoforge)
    get -o installer.jar "https://maven.neoforged.net/releases/net/neoforged/neoforge/${loader}/neoforge-${loader}-installer.jar"
    java -jar installer.jar --installServer > installer.log
    launch=("@libraries/net/neoforged/neoforge/${loader}/unix_args.txt")
    ;;
  forge)
    get -o installer.jar "https://maven.minecraftforge.net/net/minecraftforge/forge/${version}-${loader}/forge-${version}-${loader}-installer.jar"
    java -jar installer.jar --installServer > installer.log
    launch=("@libraries/net/minecraftforge/forge/${version}-${loader}/unix_args.txt")
    ;;
  *)
    echo "Unknown server: $kind" >&2
    exit 2
    ;;
esac

mkdir -p "$folder"
cp "$jar" "$folder/"
if [ "$kind" = fabric ]; then
  cp fabric-api.jar "$folder/"
fi
echo "eula=true" > eula.txt
printf 'level-type=minecraft\\:flat\ngenerate-structures=false\nonline-mode=false\nserver-port=25599\n' > server.properties

mkfifo console
java -Xmx1500M "${launch[@]}" --nogui < console > server.log 2>&1 &
server=$!
exec 3> console

wait_for() {
  # $1: pattern (BRE), $2: timeout seconds, $3: first log line to inspect (default 1)
  local start="${3:-1}"
  for _ in $(seq "$2"); do
    grep -q "$1" < <(tail -n "+$start" server.log) && return 0
    kill -0 "$server" 2>/dev/null || break
    sleep 1
  done
  echo "::error::$kind ${version}: never saw '$1'"
  tail -n 60 server.log
  exit 1
}

wait_for 'Done (' 300

# Smoke test: verify the plugin/mod loaded and responds to commands.
# Only inspect output written after the command is sent, and require the actual
# version response, so earlier "SSoggySouls" lines (e.g. the enable message)
# cannot satisfy the check.
mark=$(( $(wc -l < server.log) + 1 ))
echo "psadmin version" >&3
wait_for 'SSoggySouls.*mode:' 20 "$mark"

echo "stop" >&3
exec 3>&-

# Bound the shutdown wait so a stalled server cannot hang the job.
for _ in $(seq 60); do
  kill -0 "$server" 2>/dev/null || break
  sleep 1
done
if kill -0 "$server" 2>/dev/null; then
  echo "::error::$kind ${version}: server did not stop within 60s; force-killing"
  tail -n 60 server.log
  kill -9 "$server" 2>/dev/null || true
  wait "$server" 2>/dev/null || true
  exit 1
fi
wait "$server"

# Fail if the server logged any errors related to our mod.
# Match WARN/ERROR log-level tokens, not JDK WARNING: native-access notices.
if grep -E 'at .*org\.ssoggy|(WARN|ERROR)(]|:).*(SSoggySouls|ssoggysouls)|Could not load.*SSoggySouls|Failed to load.*ssoggysouls' server.log; then
  echo "::error::$kind ${version}: the server logged a problem"
  exit 1
fi
echo "$kind ${version}: OK"
