# Sistema de Observabilidade - Logs e SLOs

## Visão Geral

Este documento descreve o sistema de logs e SLOs do projeto VPMS (Vehicle Parking Management System). O sistema possui **dois pipelines de logs**:

- **PARTE 1 - LOGS LOCAIS**: Para desenvolvimento e debug (Kibana local)
- **PARTE 2 - LOGS NA CLOUD + SLOS**: Para monitoramento de produção e qualidade de serviço (Elastic Cloud) ⭐

---

# PARTE 1: LOGS LOCAIS

## Arquitetura Local

**Fluxo**: Backend (Logback) → Arquivo JSON → Logstash → Elasticsearch Local → Kibana Local

### Componentes

- **Logback**: Gera logs estruturados em JSON no arquivo `/app/logs/application.json`
- **Logstash**: Lê o arquivo e envia para Elasticsearch
- **Elasticsearch**: Armazena logs em índices diários (ex: `logback-2025.11.12`)
- **Kibana**: Interface web em http://localhost:5601

### Visualizações Locais

#### Discover - Visão Geral dos Logs
![Kibana Discover](prints/discover.png)

Mostra todos os logs capturados com timeline e distribuição temporal.

#### Distribuição por Level (Severidade)
![Distribuição por Level](prints/level.png)

Estatísticas de severidade dos logs: INFO, DEBUG, WARN, ERROR.

#### Distribuição por Duration (Tempos de Resposta)
![Distribuição por Duration](prints/duration.png)

Tempos de resposta das requisições HTTP em milissegundos.

#### Data View - Campos Disponíveis
![Data View](prints/data_view.png)

Campos estruturados disponíveis: timestamp, level, endpoint, duration_ms, request_id, service, etc.

#### Elasticsearch - Índices
![Elasticsearch Indices](prints/indices.png)

Índices criados no Elasticsearch local com estatísticas de documentos e armazenamento.

---

# PARTE 2: LOGS NA CLOUD + SLOS

**Esta é a parte mais importante do sistema de observabilidade**, pois permite monitoramento em produção e criação de SLOs para garantir a qualidade do serviço.

## Arquitetura Cloud

**Fluxo**: Backend (Logback) → Arquivo JSON → OpenTelemetry Collector → Elastic Cloud (US Central)

### Componentes

- **OpenTelemetry Collector**: Lê o arquivo de logs e envia para Elastic Cloud
- **Elastic Cloud**: Armazena logs com alta disponibilidade na região US Central
- **SLOs**: Service Level Objectives para monitoramento de qualidade
 
---

## Logs na Cloud

### Logs de Criação de Veículos
![Logs Vehicles](prints/LOGS_VEHICLES.png)

Logs capturados das operações de criação de veículos no sistema:
- Endpoint: `/vehicles`
- Método: POST
- Status: 200 (sucesso)
- Campos capturados: endpoint, service, http_method, http_status, duration_ms, request_id, etc.

### Logs Gerais do Sistema
![Logs Gerais](prints/LOGS.png)

Visualização geral dos logs capturados no Elastic Cloud:
- Logs de todas as operações do backend (GET, POST, PUT, DELETE)
- Campos estruturados com 85+ atributos
- Timeline de eventos
- Filtros e pesquisa avançada

### Campos Importantes

Os logs na cloud possuem **85 campos estruturados**, incluindo:

- `attributes.endpoint` - Endpoint da API (ex: `/vehicles`, `/balance`)
- `attributes.http_method` - Método HTTP (GET, POST, PUT, DELETE)
- `attributes.http_status` - Status code (200, 404, 500, etc.)
- `attributes.duration_ms` - Tempo de resposta em milissegundos
- `attributes.level` - Nível do log (INFO, DEBUG, WARN, ERROR)
- `attributes.service` - Nome do serviço (`vpms-backend`)
- `attributes.request_id` - UUID único da requisição
- `attributes.ip_address` - IP do cliente
- `@timestamp` - Timestamp do evento

### Filtros KQL Úteis

Para pesquisar logs específicos no Elastic Cloud:

```kql
# Todos os logs do backend
attributes.service:"vpms-backend"

# Logs de um endpoint específico
attributes.endpoint:"/vehicles" AND attributes.http_method:"POST"

# Logs com erro
attributes.service:"vpms-backend" AND attributes.level:"ERROR"

# Logs de uma requisição específica (usar request_id)
attributes.request_id:"fdc886f1-a6c1-46e2-8f0c-f8d68fe84c2f"

# Requisições lentas (> 100ms)
attributes.duration_ms > 100
```

---

## SLOs (Service Level Objectives)

![SLOs Dashboard](prints/SLO.png)

### O que são SLOs?

SLOs são **objetivos de qualidade de serviço** que definem o nível de performance esperado do sistema. Por exemplo: "99% das requisições devem ser bem-sucedidas".

### Benefícios dos SLOs

**Monitoramento de qualidade** - Sabes sempre se o serviço está funcionando bem  
**Detecção precoce** - Identificas problemas antes dos utilizadores reclamarem  
**Métricas objetivas** - Números concretos de performance  

### SLOs Criados

O dashboard mostra os SLOs configurados para monitorizar:

1. **Disponibilidade** - Percentagem de requisições bem-sucedidas (sem erros 5xx)
2. **Latência** - Tempo de resposta das APIs
3. **Taxa de erro** - Percentagem de requisições que falharam

### Como Funcionam?

- **Target**: Objetivo definido (ex: 99% de disponibilidade)
- **Atual**: Valor medido em tempo real
- **Status**: 
  - ✅ **Healthy** - Cumprindo objetivo
  - 🔴 **Violated** - Abaixo do objetivo

### Exemplo de SLO

**Disponibilidade da API de Veículos:**
- **Target**: 99% (máximo 1% de erros)
- **Query**: `attributes.service:"vpms-backend" AND attributes.endpoint:"/vehicles"`
- **Condição**: Contar requisições com `http_status >= 500` (erros)
- **Período**: Últimos 30 dias

---

## Configuração Técnica

### OpenTelemetry Collector

O ficheiro `otel-collector-config.yaml` configura:

- **Receiver filelog**: Lê logs de `/logs/application*.json`
- **Parser JSON**: Extrai campos estruturados dos logs
- **Exporter OTLP**: Envia logs para Elastic Cloud
- **Pipeline**: `receivers: [filelog]` → `exporters: [otlp/elastic]`

### Volumes (docker-compose.yml)

```yaml
otel-collector:
  volumes:
    - ./otel-collector-config.yaml:/etc/otel-collector-config.yaml
    - ./backend/logs:/logs:ro  # Acesso aos logs do backend
```

---

## Resumo

**PARTE 1 (LOCAL)**: Útil para desenvolvimento e debug rápido no Kibana local (http://localhost:5601).

**PARTE 2 (CLOUD)**: Essencial para produção, oferece logs centralizados no Elastic Cloud e SLOs para monitorar a qualidade do serviço em tempo real. Com os SLOs, consegues garantir que o sistema mantém os níveis de disponibilidade e performance esperados.
