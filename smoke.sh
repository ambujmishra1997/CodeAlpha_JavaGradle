#!/bin/sh
set -eu
base=http://localhost:8081
test "$(curl --retry 10 --retry-connrefused --retry-delay 1 -fsS "$base/health")" = UP
curl -fsS "$base/" | grep -q '31.2 min'
curl -fsS "$base/?days=30&target=99.9&used=50" | grep -q 'Over budget<strong>6.8 min'
test "$(curl -s -o /dev/null -w '%{http_code}' "$base/?days=0")" = 400
test "$(curl -s -o /dev/null -w '%{http_code}' "$base/missing")" = 404
echo "All five HTTP checks passed."
