#!/usr/bin/env bash
# Starts the backend and the Vite dev server in the background.
# Logs: /tmp/backend.log and /tmp/frontend.log
cd "$(dirname "$0")/.." || exit 1
nohup ./mvnw -q spring-boot:run > /tmp/backend.log 2>&1 &
nohup npm --prefix frontend run dev > /tmp/frontend.log 2>&1 &
echo "Backend log: /tmp/backend.log  Frontend log: /tmp/frontend.log"
