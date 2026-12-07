#!/usr/bin/env bash
# Starts the backend and the Vite dev server in the background.
# Logs: /tmp/backend.log and /tmp/frontend.log
# setsid gives each server its own session. Without it, Codespaces stops
# both servers when this script (the postStartCommand) returns.
cd "$(dirname "$0")/.." || exit 1
setsid nohup ./mvnw -q spring-boot:run < /dev/null > /tmp/backend.log 2>&1 &
setsid nohup npm --prefix frontend run dev < /dev/null > /tmp/frontend.log 2>&1 &
echo "Backend log: /tmp/backend.log  Frontend log: /tmp/frontend.log"
