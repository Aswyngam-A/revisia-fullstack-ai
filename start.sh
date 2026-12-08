#!/usr/bin/env bash
# Copyright (c) 2026 Amel Maouchi. All rights reserved, see LICENSE.
# RévisIA: starts everything (PostgreSQL, the 8 backend services, the Angular app) with one command.
#   ./start.sh                 default: Gemini if GEMINI_API_KEY is set, otherwise the "stub" fake AI
#   ./start.sh --ai=gemini|groq|stub   force an AI mode
#   ./start.sh --no-seed       do not load the test data
#   ./start.sh --test          run the unit tests while building (slower)
# Works on Linux, macOS, and Windows through Git Bash or WSL. Stop everything with ./stop.sh.
set -u

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
RUN="$ROOT/.run"            # logs and process ids (git-ignored)
AI_MODE=""; SEED=1; TESTS=0
for arg in "$@"; do
  case "$arg" in
    --ai=*) AI_MODE="${arg#--ai=}" ;;
    --no-seed) SEED=0 ;;
    --test) TESTS=1 ;;
    -h|--help) sed -n '2,8p' "$0"; exit 0 ;;
    *) echo "Unknown option: $arg"; exit 1 ;;
  esac
done

say()  { printf '\n\033[1;32m==> %s\033[0m\n' "$*"; }
warn() { printf '\033[1;33m!!  %s\033[0m\n' "$*"; }
die()  { printf '\033[1;31mxx  %s\033[0m\n' "$*"; exit 1; }

# true if something listens on the port (bash built-in, works without ss/lsof/nc)
# (tries IPv4 and IPv6: "ng serve" may listen on ::1 only)
port_open() { (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null || (exec 3<>"/dev/tcp/::1/$1") 2>/dev/null; }

wait_port() { # wait_port <port> <name> [seconds]
  local port="$1" name="$2" max="${3:-180}" i=0
  while ! port_open "$port"; do
    i=$((i + 2)); sleep 2
    if [ "$i" -ge "$max" ]; then
      warn "$name did not open port $port after ${max}s. Last log lines:"
      tail -n 15 "$RUN/logs/$name.log" 2>/dev/null
      die "Start failed. See $RUN/logs/$name.log"
    fi
  done
  echo "    $name is up (port $port)"
}

# ---------- 1. prerequisites ----------
say "Checking prerequisites"
command -v java   >/dev/null || die "Java not found. Install JDK 21."
command -v mvn    >/dev/null || die "Maven not found."
command -v node   >/dev/null || die "Node.js not found (22.22+, 24.15+ or 26+)."
command -v npm    >/dev/null || die "npm not found."
command -v curl   >/dev/null || die "curl not found."
command -v docker >/dev/null || die "Docker not found (used only for PostgreSQL)."
docker info >/dev/null 2>&1  || die "Docker is installed but not running. Start Docker Desktop / the docker service."
JAVA_MAJOR="$(java -version 2>&1 | head -n1 | sed -E 's/.*"([0-9]+)[."].*/\1/')"
[ "${JAVA_MAJOR:-0}" -ge 21 ] 2>/dev/null || die "JDK 21 or newer is required (found: ${JAVA_MAJOR:-unknown})."

for p in 8080 8081 8082 8083 8084 8085 8761 8888 4200; do
  if port_open "$p"; then
    # an earlier ./start.sh may still be running
    die "Port $p is already in use. If it is a previous run, execute ./stop.sh first (or free the port)."
  fi
done

# ---------- 2. .env ----------
cd "$ROOT" || exit 1
if [ ! -f .env ]; then
  cp .env.example .env
  say "Created .env from .env.example"
fi
# generate a JWT secret if it still has the placeholder value
if grep -q '^JWT_SECRET=change-me' .env; then
  if command -v openssl >/dev/null; then SECRET="$(openssl rand -base64 48 | tr -d '\n/+=')"
  else SECRET="$(head -c 48 /dev/urandom | base64 | tr -d '\n/+=')"; fi
  sed "s|^JWT_SECRET=.*|JWT_SECRET=$SECRET|" .env > .env.tmp && mv .env.tmp .env
  echo "    generated a random JWT_SECRET in .env"
fi
set -a; . ./.env; set +a

PROFILE_ARG=""
if [ -z "$AI_MODE" ]; then
  if [ -n "${GEMINI_API_KEY:-}" ]; then AI_MODE="gemini"; else AI_MODE="stub"; fi
fi
case "$AI_MODE" in
  gemini) [ -n "${GEMINI_API_KEY:-}" ] || die "GEMINI_API_KEY is empty in .env (or use --ai=stub)." ;;
  groq)   [ -n "${GROQ_API_KEY:-}" ]   || die "GROQ_API_KEY is empty in .env (or use --ai=stub)."; PROFILE_ARG="--spring.profiles.active=groq" ;;
  stub)   PROFILE_ARG="--spring.profiles.active=stub"
          warn "AI mode: stub (fake quizzes and explanations). Put GEMINI_API_KEY in .env for the real AI." ;;
  *) die "Unknown AI mode '$AI_MODE' (gemini, groq or stub)." ;;
esac
echo "    AI mode: $AI_MODE"

# ---------- 3. build ----------
if ls backend/*/target/*-SNAPSHOT.jar >/dev/null 2>&1 && [ "$(ls backend/*/target/*-SNAPSHOT.jar | wc -l)" -ge 8 ]; then
  say "Backend already built (delete backend/*/target to rebuild)"
else
  say "Building the backend (first run: a few minutes)"
  if [ "$TESTS" -eq 1 ]; then (cd backend && mvn -q verify) || die "Backend build/tests failed."
  else (cd backend && mvn -q -DskipTests package) || die "Backend build failed."; fi
fi
if [ ! -d frontend/revisia-web/node_modules ]; then
  say "Installing the frontend dependencies"
  (cd frontend/revisia-web && npm ci) || die "npm ci failed."
fi

# ---------- 4. database ----------
say "Starting PostgreSQL (if it is not already running)"
docker compose up -d postgres >/dev/null 2>&1 || docker compose up -d >/dev/null 2>&1 || die "docker compose failed."
i=0
until docker exec revisia-postgres pg_isready -U revisia >/dev/null 2>&1; do
  i=$((i + 2)); sleep 2; [ "$i" -ge 60 ] && die "PostgreSQL did not become ready."
done
echo "    PostgreSQL is ready"

# ---------- 5. services ----------
mkdir -p "$RUN/logs"; : > "$RUN/pids"

start() { # start <service> [extra java args...]   (always from the service folder: config-server reads ../config-repo)
  local name="$1"; shift
  ( cd "$ROOT/backend/$name" && nohup java -jar "target/$name-0.1.0-SNAPSHOT.jar" "$@" > "$RUN/logs/$name.log" 2>&1 & echo $! >> "$RUN/pids" )
}
SEED_ARG=""; [ "$SEED" -eq 1 ] && SEED_ARG="--spring.profiles.active=seed"

say "Starting the technical services"
start config-server;    wait_port 8888 config-server
start discovery-server; wait_port 8761 discovery-server

say "Starting the business services"
# a seed does nothing when the tables already have rows, so it is safe on every start
start ai-service $PROFILE_ARG
start user-service $SEED_ARG
start course-service $SEED_ARG
start quiz-service $SEED_ARG
wait_port 8084 ai-service; wait_port 8081 user-service; wait_port 8082 course-service
wait_port 8083 quiz-service; wait_port 9083 quiz-service
# the attempt seed asks quiz-service for the answer keys, so it starts after quiz-service
start attempt-service $SEED_ARG; wait_port 8085 attempt-service

say "Starting the gateway and the frontend"
start api-gateway; wait_port 8080 api-gateway
( cd "$ROOT/frontend/revisia-web" && nohup npx ng serve > "$RUN/logs/frontend.log" 2>&1 & echo $! >> "$RUN/pids" )
wait_port 4200 frontend 240

# Eureka needs about 30 s before the gateway can route to a new service: wait until a login works
say "Waiting for the services to be routable (Eureka)"
i=0
until curl -s -o /dev/null -w '%{http_code}' -X POST http://localhost:8080/api/auth/login \
      -H 'Content-Type: application/json' -d '{"email":"x","password":"x"}' 2>/dev/null | grep -q '^40[01]$'; do
  i=$((i + 3)); sleep 3
  [ "$i" -ge 120 ] && { warn "The gateway still answers 503; it usually needs a few more seconds."; break; }
done

say "RévisIA is running"
cat <<MSG
    Open:      http://localhost:4200
    Teacher:   teacher1@revisia.dz   (password: password123)
    Student:   student1@revisia.dz   (password: password123)
    Eureka:    http://localhost:8761
    Logs:      $RUN/logs/<service>.log
    Stop all:  ./stop.sh
MSG
[ "$SEED" -eq 1 ] || warn "Started without test data: there are no accounts until you run ./start.sh without --no-seed."
