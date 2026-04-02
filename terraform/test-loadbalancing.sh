#!/bin/bash

# Test Load Balancing Script

echo "========================================"
echo "   Testing Load Balancing"
echo "========================================"
echo ""

GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

print_info() {
    echo -e "${YELLOW}ℹ $1${NC}"
}

print_success() {
    echo -e "${GREEN}✓ $1${NC}"
}

print_info "Making 20 requests to check distribution..."
echo ""

backend1_count=0
backend2_count=0

for i in {1..20}; do
    response=$(curl -k -I https://localhost/api/actuator/health 2>&1 | grep -i "x-upstream-server")

    if echo "$response" | grep -q "vpms-backend-1"; then
        echo "Request $i: Backend 1"
        backend1_count=$((backend1_count + 1))
    elif echo "$response" | grep -q "vpms-backend-2"; then
        echo "Request $i: Backend 2"
        backend2_count=$((backend2_count + 1))
    else
        echo "Request $i: Unknown backend"
    fi

    sleep 0.5
done

echo ""
echo "========================================"
echo "   Results"
echo "========================================"
echo "Backend 1 handled: $backend1_count requests"
echo "Backend 2 handled: $backend2_count requests"
echo ""

if [ $backend1_count -gt 0 ] && [ $backend2_count -gt 0 ]; then
    print_success "Load balancing is working! Traffic is distributed between replicas."
else
    echo "⚠️  Warning: Traffic might not be properly distributed"
fi
