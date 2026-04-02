# Teste de Performance - VPMS

Este documento apresenta os testes de performance realizados na aplicação VPMS utilizando k6 (carga) e Grafana (visualização de métricas).

## Setup

- **Ferramenta de carga:** k6
- **Observabilidade:** Prometheus + Grafana
- **Stack:** Spring Boot + PostgreSQL + Redis + Keycloak + Nginx

## Tipos de Testes

A suite de testes inclui:

1. **`parking_smoke.js`** - Smoke test rápido (30s, 5 VUs)
   - Cenário: Fluxo básico de estacionamento (entrada → saída)
   - Endpoints públicos sem autenticação

2. **`parking_flow.js`** - Load test completo (3 min, até 50 VUs)
   - Cenário: Fluxo completo de estacionamento (entrada → consulta → saída)
   - Endpoints públicos sem autenticação
   - Thresholds: P95 < 800ms, erro < 1%

3. **`authenticated_flow.js`** - Teste com autenticação Keycloak (2.5 min, até 50 VUs)
   - Cenário: Endpoints protegidos com JWT tokens
   - Inclui: Chatbot/Assistant, User operations, Admin operations
   - Thresholds: P95 < 2s, erro < 5%
   - **Requer setup prévio** - Ver [k6/AUTHENTICATED_TESTS.md](k6/AUTHENTICATED_TESTS.md)

## Execução dos Testes

### 1. Teste de Carga Público (parking_flow.js)

```bash
# Teste completo com carga variável
docker run --rm --network host \
  -e BASE_URL=http://localhost/api \
  -v "$PWD/perf/k6:/scripts" \
  grafana/k6 run /scripts/parking_flow.js

# Smoke test rápido
docker run --rm --network host \
  -e BASE_URL=http://localhost/api \
  -v "$PWD/perf/k6:/scripts" \
  grafana/k6 run /scripts/parking_smoke.js
```

**Configuração:**
- Rampas de carga: 30s → 2m → 30s (0→20→50→0 VUs)
- Thresholds: P95 < 800ms, erro < 1%
- Endpoints: `/parking/entry`, `/parking/exit`, `/parking/active`

### 2. Teste com Autenticação (authenticated_flow.js)

**Pré-requisito:** Criar utilizadores de teste no Keycloak

```bash
# 1. Setup utilizadores (executar uma vez)
./perf/k6/setup-test-users.sh http://localhost:8080

# 2. Executar teste autenticado
docker run --rm --network host \
  -e BASE_URL=http://localhost/api \
  -e KEYCLOAK_URL=http://localhost:8080 \
  -e KEYCLOAK_REALM=VPMS \
  -e KEYCLOAK_CLIENT_ID=vpms-client \
  -v "$PWD/perf/k6:/scripts" \
  grafana/k6 run /scripts/authenticated_flow.js
```

**Configuração:**
- Rampas de carga: 30s → 1m → 30s → 30s (0→10→30→50→0 VUs)
- Thresholds: P95 < 2s, erro < 5% (mais flexível devido a auth)
- Endpoints: `/assistant/message`, `/users/me`, `/vehicles`, `/payments/all`
- Métricas custom: auth_duration, chat_duration, vehicle_duration, admin_duration

Para mais detalhes sobre testes autenticados, consulte [k6/AUTHENTICATED_TESTS.md](k6/AUTHENTICATED_TESTS.md)

## Resultados (parking_flow.js)

Os resultados abaixo referem-se ao teste de **endpoints públicos** sem autenticação.

### 1. HTTP Requests per Second (RPS) — Quantos pedidos HTTP o backend processa por segundo
![HTTP RPS](../docs/screenshots/grafana-rps.png)

**O que vês:** Pico de ~40 requisições/segundo durante o teste, depois cai para zero quando o teste acaba.

**Observações:**
- Throughput estável de ~40 req/s durante o plateau
- Endpoints principais: POST /parking/entry, POST /parking/exit, GET /parking/active/{plate}

---

### 2. HTTP P95 Latency (ms) — Tempo de resposta que 95% dos pedidos conseguiram (experiência do utilizador)
![HTTP P95 Latency](../docs/screenshots/grafana-p95.png)

**O que vês:** Latências entre 20–110 ms durante o teste, com pico de 200 ms no início (aquecimento da JVM).

**Observações:**
- Latência P95 entre 20–110 ms durante o teste
- Pico inicial de ~200 ms (JVM warm-up)
- ✅ Threshold de 800 ms cumprido

---

### 3. JVM Heap Used — Memória RAM que a JVM está a usar para objetos Java
![JVM Heap](../docs/screenshots/grafana-heap.png)

**O que vês:** Memória sobe até ~190 MiB durante o teste, depois desce quando o Garbage Collector limpa. Padrão "dente de serra" é normal e saudável.

**Observações:**
- Heap oscilou entre 50–190 MiB
- Garbage Collector a funcionar corretamente
- Sem memory leaks detectados

---

## Resumo

### Endpoints Públicos (parking_flow.js)

| Métrica | Resultado | Threshold | Status |
|---------|-----------|-----------|--------|
| Throughput | ~40 req/s | - | ✅ |
| Latência P95 | 20-110 ms (plateau) | < 800 ms | ✅ |
| Taxa de erro | 0% | < 1% | ✅ |
| Heap | 50-190 MiB | Estável | ✅ |

### Endpoints Autenticados (authenticated_flow.js)

| Métrica | Resultado | Threshold | Status |
|---------|-----------|-----------|--------|
| Auth Duration (avg) | Variável* | - | ⚠️ |
| Chat P95 | < 1.5s* | < 1.5s | ⏱️ |
| Vehicle P95 | < 1s* | < 1s | ⏱️ |
| Admin P95 | < 1.5s* | < 1.5s | ⏱️ |
| Taxa de erro | < 5%* | < 5% | ⏱️ |

_* Resultados variam conforme configuração do ambiente. Executar teste para obter métricas específicas._

## Conclusão

### Endpoints Públicos
A aplicação demonstrou comportamento estável e adequado sob carga de 50 utilizadores virtuais concorrentes:
- ✅ Latências aceitáveis (P95 bem abaixo do threshold)
- ✅ Zero erros HTTP durante o teste
- ✅ Gestão de memória saudável (GC a funcionar bem)
- ✅ Throughput consistente durante o plateau

### Endpoints Autenticados
Os testes autenticados cobrem cenários mais complexos incluindo:
- ✅ **Chatbot/Assistant** - Interação com IA para responder questões
- ✅ **User Operations** - CRUD de veículos, subscrições, saldo
- ✅ **Admin Operations** - Estatísticas, gestão de pagamentos e utilizadores
- ⚠️ **Overhead de autenticação** - JWT fetch adiciona latência (esperado)
- 📊 **Métricas granulares** - Tracking por categoria de endpoint

---

## Como Replicar

### Setup Inicial

1. Subir a stack completa:
   ```bash
   docker compose up -d
   ```

2. Aguardar serviços iniciarem (~30s):
   ```bash
   # Verificar saúde dos serviços
   docker compose ps
   curl http://localhost/api/parkingzone
   ```

### Testes Públicos (Rápido)

```bash
# Smoke test (30 segundos)
docker run --rm --network host \
  -e BASE_URL=http://localhost/api \
  -v "$PWD/perf/k6:/scripts" \
  grafana/k6 run /scripts/parking_smoke.js

# Load test completo (3 minutos)
docker run --rm --network host \
  -e BASE_URL=http://localhost/api \
  -v "$PWD/perf/k6:/scripts" \
  grafana/k6 run /scripts/parking_flow.js

# Ver resultados
cat perf/k6/summary.txt
```

### Testes Autenticados (Requer Setup)

```bash
# 1. Criar utilizadores de teste (apenas uma vez)
./perf/k6/setup-test-users.sh http://localhost:8080

# 2. Executar teste autenticado
docker run --rm --network host \
  -e BASE_URL=http://localhost/api \
  -e KEYCLOAK_URL=http://localhost:8080 \
  -v "$PWD/perf/k6:/scripts" \
  grafana/k6 run /scripts/authenticated_flow.js

# Ver resultados
cat perf/k6/summary_authenticated.txt
jq '.custom_metrics' perf/k6/results_authenticated.json
```

### Monitorização em Tempo Real

Visualizar no Grafana: http://localhost:3001 (admin/admin)

**Dashboards disponíveis:**
- **VPMS - Spring HTTP Overview** - RPS, latências HTTP, status codes
- **VPMS - JVM Overview** - Heap, threads, GC activity
- **VPMS - Database** - Conexões PostgreSQL, queries
- **VPMS - Redis** - Cache hits/misses, operações

### Análise de Resultados

```bash
# Comparar testes
cat perf/k6/summary.txt | grep "http_req_duration"
cat perf/k6/summary_authenticated.txt | grep "http_req_duration"

# Métricas específicas (teste autenticado)
jq '.custom_metrics | {
  auth_avg_ms: .auth_avg_duration,
  chat_avg_ms: .chat_avg_duration,
  total_errors: (.chat_errors + .vehicle_errors + .admin_errors)
}' perf/k6/results_authenticated.json
```

---
