#!/usr/bin/env bash
# Copyright (c) 2026 Amel Maouchi. All rights reserved, see LICENSE.
# Stops everything started by ./start.sh.   ./stop.sh --db   also stops PostgreSQL (the data is kept).
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
RUN="$ROOT/.run"

kill_tree() { # kill a process and its children (npx starts child processes)
  local pid="$1" child
  for child in $(pgrep -P "$pid" 2>/dev/null); do kill_tree "$child"; done
  kill "$pid" 2>/dev/null
}

if [ -f "$RUN/pids" ]; then
  while read -r pid; do [ -n "$pid" ] && kill_tree "$pid"; done < "$RUN/pids"
  rm -f "$RUN/pids"
fi

# safety net: anything still listening on our ports (a service started by hand, for example)
for port in 4200 8080 8081 8082 8083 8084 8085 8761 8888 9082 9083 9084; do
  if command -v lsof >/dev/null; then pids="$(lsof -ti tcp:$port -sTCP:LISTEN 2>/dev/null)"
  else pids="$(ss -ltnp 2>/dev/null | grep ":$port " | grep -o 'pid=[0-9]*' | cut -d= -f2 | sort -u)"; fi
  for pid in $pids; do kill "$pid" 2>/dev/null; done
done
echo "Services stopped."

if [ "${1:-}" = "--db" ]; then
  (cd "$ROOT" && docker compose stop) && echo "PostgreSQL stopped (data kept)."
fi
