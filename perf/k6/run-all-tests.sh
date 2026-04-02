#!/bin/bash
# Run all K6 performance tests

cd "$(dirname "$0")/../.."

echo "🚀 Running K6 Performance Tests"
echo "================================"

# Test 1: Public endpoints (parking flow)
echo ""
echo "📊 Test 1: Public Endpoints (parking)"
docker run --rm --network host \
  -v $(pwd)/perf/k6:/scripts \
  grafana/k6:latest run \
  -e BASE_URL=http://localhost/api \
  /scripts/parking_flow.js

# Test 2: Authenticated endpoints
echo ""
echo "📊 Test 2: Authenticated Endpoints (user, admin, chatbot)"
docker run --rm --network host \
  -v $(pwd)/perf/k6:/scripts \
  grafana/k6:latest run \
  -e BASE_URL=http://localhost/api \
  -e KEYCLOAK_URL=http://localhost:8084 \
  -e KEYCLOAK_REALM=vpms \
  -e KEYCLOAK_CLIENT_ID=vpms-web \
  /scripts/authenticated_flow.js

echo ""
echo "✅ Tests completed!"
echo "Results saved in:"
echo "  - summary.txt"
echo "  - summary_authenticated.txt"
echo "  - results.json"
echo "  - results_authenticated.json"
