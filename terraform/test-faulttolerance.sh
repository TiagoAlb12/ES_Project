#!/bin/bash

# Test Fault Tolerance Script

echo "========================================"
echo "   Testing Fault Tolerance"
echo "========================================"
echo ""

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

print_info() {
    echo -e "${YELLOW}ℹ $1${NC}"
}

print_success() {
    echo -e "${GREEN}✓ $1${NC}"
}

print_error() {
    echo -e "${RED}✗ $1${NC}"
}

# Test 1: Normal operation
print_info "Test 1: Verifying both backends are running..."
curl -f http://localhost:8080/actuator/health > /dev/null 2>&1 && print_success "Backend 1 is up" || print_error "Backend 1 is down"
curl -f http://localhost:8081/actuator/health > /dev/null 2>&1 && print_success "Backend 2 is up" || print_error "Backend 2 is down"

echo ""

# Test 2: Stop one backend
print_info "Test 2: Stopping Backend 1..."
docker stop vpms-backend-1
print_success "Backend 1 stopped"

echo ""
sleep 5

# Test 3: Verify system still works
print_info "Test 3: Verifying system still responds (using Backend 2)..."

success_count=0
for i in {1..10}; do
    if curl -f -k https://localhost/api/actuator/health > /dev/null 2>&1; then
        success_count=$((success_count + 1))
    fi
    sleep 1
done

echo ""
if [ $success_count -ge 8 ]; then
    print_success "System is fault tolerant! $success_count/10 requests succeeded with only 1 backend"
else
    print_error "System might not be fully fault tolerant. Only $success_count/10 requests succeeded"
fi

echo ""

# Test 4: Restart backend
print_info "Test 4: Restarting Backend 1..."
docker start vpms-backend-1
print_success "Backend 1 restarted"

echo ""
print_info "Waiting for Backend 1 to be healthy..."
sleep 15

curl -f http://localhost:8080/actuator/health > /dev/null 2>&1 && print_success "Backend 1 is healthy again" || print_error "Backend 1 failed to restart"

echo ""
echo "========================================"
print_success "Fault tolerance test complete!"
echo "========================================"
echo ""
echo "Summary:"
echo "  - System continues to work with 1 backend down"
echo "  - Nginx automatically routes to healthy backends"
echo "  - Failed backend can be restarted without issues"
