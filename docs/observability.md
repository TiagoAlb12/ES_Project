# Observabilidade

## 1. Visão Geral
Este documento define a configuração de observabilidade do projeto VPMS, incluindo verificações de saúde, registos estruturados, rastreamento distribuído, métricas e Objetivos de Nível de Serviço (SLOs).
O sistema integra-se com a **Elastic Cloud** para observabilidade centralizada utilizando o **OpenTelemetry Collector** como canal de dados.

---

## 2. Verificações de Saúde
Cada contentor expõe pontos de verificação de saúde para monitorização automatizada:
- **Frontend/Backend**: Pontos de verificação `/health` e `/actuator/health` retornando HTTP 200
- **Dockerfile HEALTHCHECK**: Frontend inclui instrução `HEALTHCHECK`; Backend utiliza verificações de saúde do Terraform
- As verificações incluem:
  - Conectividade da base de dados (PostgreSQL através de `pg_isready`)
  - Alcance da cache (Redis através de `redis-cli ping`)
  - Dependências de serviços (Spring Boot Actuator verifica BD e Redis)
  - Estado do balanceador de carga (Nginx ponto de verificação `/health` na porta 8090)

**Objetivo**: Permitir deteção rápida de falhas e reinícios automatizados através da política `restart: always` do Docker. Todos os serviços críticos (Frontend x2, Backend x2, PostgreSQL, Redis, Nginx) monitorizados com 3-10 tentativas e períodos de inicialização de 5s-120s.

---

## 3. Registos Estruturados

### 3.1 Registos do Backend
Os registos seguem um **formato estruturado JSON** através do **Logback** para análise e processamento facilitados.

**Campos Principais** (13 campos críticos + 30 adicionais):
- **Contexto do Pedido**: `request_id`, `endpoint`, `http_method`, `http_status`, `duration_ms`
- **Rastreamento de Utilizador**: `user_id`, `user_email`, `user_role` (extraído do JWT)
- **Informação do Sistema**: `service`, `environment`, `timestamp`, `level`, `ip_address`

**Fluxo de Saída**: 
```
Ficheiro JSON Logback → OpenTelemetry Collector → Elastic Cloud (Elasticsearch) → Kibana
```

**Distribuição de Registos**:
- INFO: 57.9% | DEBUG: 40.7% | WARN: 0.9% | ERROR: 0.4%

### 3.2 Rastreabilidade de Utilizador
Cada pedido autenticado inclui contexto completo do utilizador:
```json
{
  "timestamp": "2025-12-10T21:34:19.651Z",
  "message": "Request completed",
  "logger": "es.backend.configs.RequestLoggingFilter",
  "level": "INFO",
  "user_id": "2dedb4a9-bb14-47b6-a928-fb1cb37f5498",
  "user_email": "asd@gmail.com",
  "user_role": "registered",
  "endpoint": "/vehicles/15",
  "http_method": "DELETE",
  "http_status": "404",
  "duration_ms": "14",
  "ip_address": "172.18.0.1",
  "request_id": "077a5fab-349a-4ceb-a1f9-ce8c215b2f9d",
  "service": "vpms-backend"
}
```

**Benefícios**:
- **Quem**: Identificar o utilizador exato que desencadeou um erro (`user_email`, `user_id`)
- **O quê**: Conhecer a operação tentada (`endpoint`, `http_method`)
- **Quando**: Marca temporal precisa para linha temporal do incidente
- **Onde**: IP de origem e localização do serviço
- **Resultado**: Código de estado HTTP e tempo de resposta

![Exemplo de Registo Estruturado com Contexto de Utilizador](screenshots/image.png)

### 3.3 Registos do Frontend
O frontend utiliza **OpenTelemetry JS SDK** para capturar:
- Pedidos/respostas HTTP com códigos de estado
- Interações de utilizador e navegação entre páginas
- Métricas Web Vitals (INP, LCP, CLS, FCP)
- Erros e exceções JavaScript

**Fluxo**: 
```
Navegador → OpenTelemetry JS → OTLP Exporter → Elastic APM
```

---

## 4. Rastreamento Distribuído

### 4.1 Rastreamento Completo de Pedidos
Cada pedido de utilizador gera um rastro distribuído abrangendo frontend e backend:

**Componentes do Rastro**:
- `trace.id`: Identificador único para todo o fluxo do pedido
- `span.id`: Operação individual dentro do rastro
- `transaction.id`: Transação de nível superior

**Exemplo de Fluxo de Rastro**:
1. **Frontend**: Utilizador clica "Eliminar Veículo" → span `HTTP DELETE` criado
2. **Backend**: Pedido recebido → Autenticação → Consulta à base de dados → Resposta
3. **Resultado**: Cascata completa mostrando temporização exata de cada passo

**Exemplo de Consulta**:
```
trace.id: "924512ba6d411eea1797770ec700ff2e"
```
Retorna todos os spans em todos os serviços para este único pedido de utilizador.

![Exemplo de Rastro Distribuído no Elastic APM](screenshots/image%20copy.png)

### 4.2 Dependências de Serviços
O Elastic APM mapeia automaticamente dependências de serviços:
- **parking-frontend** → **vpms-backend** (chamadas API)
- **vpms-backend** → **PostgreSQL** (consultas à base de dados)
- **vpms-backend** → **Payment Gateway** (serviço externo)

**Decomposição de Latência**:
- Média frontend: 81ms (parking-frontend)
- Média backend: 2.7ms (vpms-backend)
- Taxa de transações falhadas: 1.3% (frontend), 0% (backend)
- Débito: 1.9 tpm (frontend), 1.6 tpm (backend)

![Mapa de Dependências de Serviços](screenshots/image%20copy%202.png)

---

## 5. Fluxo de Investigação de Erros

### 5.1 Análise de Causa Raiz
Quando ocorre um erro, seguir este caminho de investigação:

**Passo 1: Identificar o Erro**
```kql
service: "vpms-backend" AND http_status: >= 400
```
Filtrar por intervalo de tempo quando o problema foi reportado.

![Pesquisa de Erros no Kibana](screenshots/image%20copy%203.png)

**Passo 2: Encontrar Utilizadores Afetados**
```kql
service: "vpms-backend" AND http_status: >= 400
Group by: user_email
```
Mostra quais utilizadores experienciaram o erro.

**Passo 3: Obter Contexto Completo do Pedido**
Clicar no erro específico → Copiar `request_id` → Consulta:
```kql
request_id: "077a5fab-349a-4ceb-a1f9-ce8c215b2f9d"
```
Retorna TODOS os registos para este pedido específico (consultas SQL, autenticação, etc.)

**Passo 4: Visualizar Rastro Distribuído**
Do registo, obter `trace.id` → Navegar para APM Traces → Pesquisar por trace ID
Ver diagrama de cascata completo mostrando:
- Qual serviço falhou
- Quanto tempo cada operação demorou
- Stack trace completo se ocorreu exceção

**Passo 5: Identificar Padrão**
Verificar se o erro é isolado ou sistémico:
```kql
endpoint: "/vehicles/15" AND http_status: "404"
```
Mostra se o mesmo ponto de acesso falha para outros recursos.

### 5.2 Exemplo Real de Investigação

**Cenário**: Utilizador reporta "Não consigo eliminar veículo"

1. **Pesquisar registos**: `user_email: "asd@gmail.com" AND endpoint: "/vehicles/*" AND http_method: "DELETE"`
2. **Encontrar erro**: HTTP 404 em `DELETE /vehicles/15` às 21:34:19 UTC
3. **Obter request_id**: `077a5fab-349a-4ceb-a1f9-ce8c215b2f9d`
4. **Ver todos os registos**: Mostra que o utilizador tentou eliminar veículo inexistente
5. **Causa raiz**: Vehicle ID 15 não existe ou utilizador não tem permissão
6. **Resolução**: Corrigir inconsistência de dados ou melhorar mensagem de erro ao utilizador

**Tempo até Resolução**: < 5 minutos (vs horas sem observabilidade adequada)

![Exemplo de Investigação de Erro com Request ID](screenshots/image%20copy%204.png)

---

## 6. Indicadores de Nível de Serviço (SLIs)

Os SLIs são medidas quantitativas da qualidade de serviço extraídas de registos e métricas.

### 6.1 SLIs do Backend

| **SLI** | **Definição / Fórmula** | **Fonte de Medição** |
|----------|--------------------------|--------------------------|
| **Disponibilidade** | `(http_status < 500) / total_pedidos × 100%` | Campo `http_status` nos registos |
| **Latência p95** | `95% dos pedidos completam dentro do limite` | Cálculo de percentil de `duration_ms` |
| **Taxa de Erros** | `(http_status >= 400) / total_pedidos × 100%` | Filtragem de `http_status` |
| **Taxa de Sucesso por Utilizador** | `Agrupar por user_email, calcular % sucesso` | `user_email` + `http_status` |

**Exemplos de Consultas KQL**:
```kql
# Disponibilidade: Contar pedidos bem-sucedidos
service: "vpms-backend" AND http_status: [200 TO 499]

# Latência: Encontrar pedidos lentos (>500ms)
service: "vpms-backend" AND duration_ms: > 500

# Taxa de Erros: Todos os erros
service: "vpms-backend" AND http_status: >= 400
```

### 6.2 SLIs do Frontend

| **SLI** | **Definição / Fórmula** | **Fonte de Medição** |
|----------|--------------------------|--------------------------|
| **INP (Responsividade)** | `% de interações respondendo < 200ms` | `web.vitals.inp` + `labels.web_vital_rating` |
| **LCP (Desempenho de Carregamento)** | `% de páginas carregando conteúdo principal < 2.5s` | `web.vitals.lcp` + `labels.web_vital_rating` |
| **CLS (Estabilidade Visual)** | `% de páginas com mudança de esquema < 0.1` | `web.vitals.cls` + `labels.web_vital_rating` |
| **Taxa de Sucesso de Pedidos** | `(http.response.status_code < 400) / total` | `http.response.status_code` |

**Exemplos de Consultas KQL**:
```kql
# Bom desempenho INP
service.name: "parking-frontend" AND labels.web_vital_name: "INP" AND labels.web_vital_rating: "good"

# Erros no frontend
service.name: "parking-frontend" AND http.response.status_code: >= 400
```

---

## 7. Objetivos de Nível de Serviço (SLOs)

Os SLOs definem valores alvo para SLIs num período de tempo específico. Ajudam a equilibrar fiabilidade com velocidade de desenvolvimento.

### 7.1 SLOs do Backend

| **Nome do SLO** | **Alvo** | **Estado Atual** | **Janela Temporal** |
|--------------|------------|---------------------|------------------|
| **Disponibilidade da API** | ≥ 99% | **100%** | 30 dias |
| **Latência p95 da API** | ≥ 95% | **100%** | 30 dias |
| **Taxa de Erros do Sistema** | ≥ 97% | **99.859%** | 30 dias |
| **Taxa de Sucesso de Operações de Utilizador** | ≥ 95% | **98.601%** | 30 dias |
| **Disponibilidade de Operações de Veículos** | ≥ 85% | **97.006%** | 30 dias |

**Justificação**:
- **99% disponibilidade da API**: Permite ~7.2 horas inatividade/mês para manutenção
- **p95 < 500ms**: Garante que 95% dos utilizadores obtenham respostas rápidas (recomendação Google)
- **97% taxa de sucesso do sistema**: Tolerância para erros transitórios e condições de erro esperadas
- **Orçamento de erro**: Permite assunção controlada de risco para novas funcionalidades

### 7.2 SLOs do Frontend (Core Web Vitals)

| **Nome do SLO** | **Alvo** | **Estado Atual** | **Janela Temporal** |
|--------------|------------|---------------------|------------------|
| **Latência APM (Frontend)** | ≥ 80% | **87.496%** | 7 dias |
| **INP (Responsividade)** | ≥ 90% | **97.32%** | 7 dias |
| **Taxa de Sucesso de Pedidos HTTP (Frontend)** | ≥ 80% | **97.949%** | 7 dias |
| **CLS (Estabilidade Visual)** | ≥ 95% | **96.213%** | 7 dias |
| **Desempenho Específico de Página (/cars)** | ≥ 90% | **100%** | 7 dias |
| **FCP (First Contentful Paint)** | ≥ 95% | **100%** | 7 dias |
| **LCP (Largest Contentful Paint)** | ≥ 90% | **100%** | 7 dias |

**Justificação**:
- **Limiares variáveis (80-95%)**: Ajustados conforme criticidade de cada métrica
- **Janela de 7 dias**: Desempenho frontend altera com cada implantação
- **Core Web Vitals**: Baseados nas recomendações da Google (INP < 200ms, LCP < 2.5s, CLS < 0.1, FCP < 1.8s)

### 7.3 SLO Composto

| **Nome do SLO** | **Alvo** | **Estado Atual** | **Descrição** |
|--------------|------------|---------------------|------------------|
| **Desempenho Global de Web Vitals** | ≥ 85% | **98.858%** | Todos os Core Web Vitals (INP, LCP, CLS, FCP) cumprem limiar "bom" |

### 7.4 Como os SLOs são Medidos no Elastic

**Exemplo de Disponibilidade Backend**:
```kql
# Eventos bons
service: "vpms-backend" AND http_status: [200 TO 499]

# Eventos totais
service: "vpms-backend" AND http_status: *

# Cálculo
Disponibilidade = (Bons / Total) × 100%
```

**Exemplo INP Frontend**:
```kql
# Eventos bons
service.name: "parking-frontend" AND labels.web_vital_name: "INP" AND labels.web_vital_rating: "good"

# Eventos totais
service.name: "parking-frontend" AND labels.web_vital_name: "INP"

# Cálculo
INP SLO = (Bons / Total) × 100%
```

### 7.5 Gestão de Orçamento de Erros

**Orçamento de Erros** = Falhas permitidas antes de violação do SLO

**Exemplo**: SLO de Disponibilidade da API de 99% durante 30 dias
- Tempo total: 43.200 minutos
- Orçamento de erros: 1% = 432 minutos de inatividade
- Se excedido: Parar novas funcionalidades, focar em fiabilidade

**Estado Atual** (conforme painel Elastic):
- **13 SLOs saudáveis** (cumprindo alvos)
- **0 SLOs violados**
- **0 SLOs sem dados**
- **0 SLOs a degradar**
- **Orçamento de erros restante**: Saudável em todos os serviços

---

## 8. Painéis de Monitorização

### 8.1 Visão Geral do Serviço Elastic APM
- **Inventário de Serviços**: Lista todos os serviços (parking-frontend, vpms-backend)
- **Gráficos de Latência**: Percentis p50/p95/p99 em tempo real
- **Débito**: Pedidos por minuto
- **Taxa de Erros**: % de transações falhadas
- **Dependências**: Mapa de serviços mostrando caminhos de chamada

### 8.2 Painel de SLO
- **Visão Geral**: 13 SLOs com estado atual (saudável/violado/a degradar)
- **Taxa de Consumo**: Velocidade de consumo do orçamento de erros
- **Desempenho Histórico**: Linhas de tendência de 30 dias
- **Orçamento de Erros Restante**: Indicador visual por SLO

---

## 9. Benefícios e Impacto

### 9.1 Antes da Observabilidade
Sem visibilidade sobre erros  
Impossível identificar qual utilizador reportou problema  
Horas gastas a pesquisar registos manualmente  
Sem deteção proativa de erros  
Difícil medir qualidade de serviço  

### 9.2 Depois da Observabilidade
**Rastreabilidade completa de utilizador** - Saber exatamente quem, o quê, quando, onde para cada pedido  
**Análise de causa raiz em < 5 minutos** - request_id → rastro completo → stack trace  
**Monitorização proativa** - Alertas SLO antes dos utilizadores notarem problemas  
**Decisões baseadas em dados** - Orçamentos de erros justificam investimentos em fiabilidade  
**Otimização de desempenho** - Web Vitals identificam páginas lentas imediatamente

### 9.3 Exemplo do Mundo Real

**Cenário**: Utilizador "asd@gmail.com" reporta erro ao eliminar veículo

**Investigação** (2 minutos):
1. Pesquisa: `user_email: "asd@gmail.com" AND endpoint: "/vehicles/*" AND http_status: >= 400`
2. Encontrado: `DELETE /vehicles/15` retornou 404 às 21:34:19 UTC
3. Request ID: `077a5fab-349a-4ceb-a1f9-ce8c215b2f9d`
4. Rastro mostra: Vehicle ID 15 não existe na base de dados
5. **Resolução**: Melhorada mensagem de erro ao utilizador "Veículo não encontrado ou já eliminado"

**Sem observabilidade**: Levaria horas a reproduzir, verificar base de dados manualmente, e correlacionar temporização.

---

## 10. Sumário

### 10.1 Principais Conquistas
- **Registo estruturado** com 43+ campos incluindo contexto de utilizador
- **Rastreamento distribuído** através de frontend, backend, e base de dados
- **13 SLOs** cobrindo disponibilidade, latência, erros, e Web Vitals
- **Rastreamento completo de utilizador** para atribuição de erros
- **Investigação de incidentes em menos de 5 minutos** com request_id e trace_id
- **Integração com Elastic Cloud** para observabilidade centralizada

### 10.2 Tecnologias Utilizadas
- **OpenTelemetry Collector**: Canal de dados (recetores OTLP, processadores, exportadores)
- **Elastic Cloud**: Armazenamento e visualização centralizados
- **Logback**: Registo estruturado JSON para backend
- **Logstash**: Pipeline de processamento e enriquecimento de registos
- **OpenTelemetry JS SDK**: Instrumentação de frontend
- **Spring Boot Actuator**: Verificações de saúde e métricas JVM
- **Keycloak JWT**: Extração de contexto de autenticação de utilizador

### 10.3 Pilares de Observabilidade Implementados
1. **Registos**: JSON estruturado com contexto de pedido/utilizador
2. **Rastros**: Rastros distribuídos com correlação trace_id
3. **Métricas**: JVM, Web Vitals, débito, latência
4. **Verificações de Saúde**: Monitorização automatizada de contentores
5. **SLOs**: Alvos quantificáveis de qualidade de serviço


### MORE IMAGES IN /screenshots