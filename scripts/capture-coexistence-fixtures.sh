#!/usr/bin/env bash
set -euo pipefail

OUT_DIR="coexistence-fixtures"
mkdir -p \
  "${OUT_DIR}/config-service" \
  "${OUT_DIR}/eureka-server" \
  "${OUT_DIR}/Employee-Ratings" \
  "${OUT_DIR}/Employee-Details" \
  "${OUT_DIR}/Employee-Salaries" \
  "${OUT_DIR}/Employee-Composite"

# Config Server & Eureka baselines
curl -fsS http://localhost:8888/employee-details/default > "${OUT_DIR}/config-service/employee-details-default.json"
curl -fsS -H "Accept: application/json" http://localhost:8761/eureka/apps > "${OUT_DIR}/eureka-server/eureka-apps.json"

# Employee-Ratings baselines (200 list, 200 single, fallback on missing ID, B3 trace request)
curl -fsS http://localhost:3333/ratings > "${OUT_DIR}/Employee-Ratings/ratings-list-200.json"
curl -fsS http://localhost:3333/ratings/1 > "${OUT_DIR}/Employee-Ratings/rating-1-200.json"
curl -fsS http://localhost:3333/ratings/999 > "${OUT_DIR}/Employee-Ratings/rating-999-fallback.json"
curl -fsSi -H "X-B3-TraceId: 463ac35c9f6413ad" -H "X-B3-SpanId: a2fb4a1d1a96d312" -H "X-B3-Sampled: 1" \
  http://localhost:3333/ratings/zipkin > "${OUT_DIR}/Employee-Ratings/zipkin-b3-response.txt"

# Employee-Details baselines (200 list, 200 single, @RefreshScope 67, fallback 999)
curl -fsS http://localhost:1111/employees > "${OUT_DIR}/Employee-Details/employees-list-200.json"
curl -fsS http://localhost:1111/employees/1 > "${OUT_DIR}/Employee-Details/employee-1-200.json"
curl -fsS http://localhost:1111/employees/67 > "${OUT_DIR}/Employee-Details/employee-67-refreshscope.json"
curl -fsS http://localhost:1111/employees/999 > "${OUT_DIR}/Employee-Details/employee-999-fallback.json"

# Employee-Salaries baselines (200 list, 200 single, fallback 999)
curl -fsS http://localhost:2222/salaries > "${OUT_DIR}/Employee-Salaries/salaries-list-200.json"
curl -fsS http://localhost:2222/salary/1 > "${OUT_DIR}/Employee-Salaries/salary-1-200.json"
curl -fsS http://localhost:2222/salary/999 > "${OUT_DIR}/Employee-Salaries/salary-999-fallback.json"

# Employee-Composite baselines (200 mashup, zipkin-test, 404 default error format)
curl -fsS http://localhost:1234/composite/1 > "${OUT_DIR}/Employee-Composite/composite-1-200.json"
curl -fsS http://localhost:1234/zipkin-test > "${OUT_DIR}/Employee-Composite/zipkin-test-200.txt"
curl -sS -H "Accept: application/json" http://localhost:1234/non-existent-route > "${OUT_DIR}/Employee-Composite/error-404.json"

echo "Captured SB-1.5 wire fixtures in ${OUT_DIR}/:"
find "${OUT_DIR}" -type f | sort
