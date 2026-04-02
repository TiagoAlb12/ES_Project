# VPMS Terraform Cloud Deployment

Este guia explica como fazer deployment da aplicação VPMS usando **Terraform** para Infrastructure as Code (IaC) com **alta disponibilidade** e **load balancing**.

## Arquitetura

### Gerido pelo Terraform
- **PostgreSQL**: 1 instância (base de dados partilhada)
- **Backend**: 2 réplicas (portas 8080, 8081)
- **Frontend**: 2 réplicas
- **Network**: `vpms-net` (Docker bridge network)

### Gerido pelo Docker Compose
- **Nginx**: Load balancer (distribui tráfego entre réplicas)
- **Keycloak**: Autenticação
- **Redis**: Cache
- **Prometheus**: Métricas
- **Grafana**: Visualização
- **Wiremock**: Mock do Payment Gateway
- **OpenTelemetry Collector**: Observabilidade
- **Tempo**: Trace storage

## Benefícios da Solução



## Pré-requisitos

1. **Terraform** instalado (>= 1.0)
   ```bash
   # Verificar versão
   terraform --version
   ```

2. **Docker** instalado e em execução
   ```bash
   docker --version
   docker ps
   ```

3. **Docker Compose** instalado
   ```bash
   docker-compose --version
   ```

## Instalação do Terraform

### Windows
```powershell
# Com Chocolatey
choco install terraform

# Ou descarregar de: https://www.terraform.io/downloads
```

### Linux
```bash
# Ubuntu/Debian
wget -O- https://apt.releases.hashicorp.com/gpg | sudo gpg --dearmor -o /usr/share/keyrings/hashicorp-archive-keyring.gpg
echo "deb [signed-by=/usr/share/keyrings/hashicorp-archive-keyring.gpg] https://apt.releases.hashicorp.com $(lsb_release -cs) main" | sudo tee /etc/apt/sources.list.d/hashicorp.list
sudo apt update && sudo apt install terraform
```

### macOS
```bash
# Com Homebrew
brew tap hashicorp/tap
brew install hashicorp/tap/terraform
```

##  Configuração

### 1. Criar ficheiro de variáveis

```bash
cd terraform
cp terraform.tfvars.example terraform.tfvars
```

### 2. Editar `terraform.tfvars` (opcional)

```hcl
# Personalizar passwords e configurações
postgres_password = "your_secure_password"
flagsmith_api_key = "your_api_key"

# Ajustar número de réplicas (se necessário)
backend_replicas  = 2
frontend_replicas = 2
```

### 3. Configurar o Docker Provider

Se estás em **Linux/Mac**, o ficheiro `provider.tf` já está configurado.

Se estás em **Windows**, edita `provider.tf`:
```hcl
provider "docker" {
  host = "npipe:////./pipe/docker_engine"  # Descomentar para Windows
}
```

##  Deployment

### Opção 1: Deployment Local (Manual)

#### Passo 1: Build das imagens Docker

```bash
# Backend
cd backend
docker build -t vpms_backend:latest .

# Frontend
cd ../frontend
docker build -t vpms_frontend:latest -f Dockerfile.prod .
```

#### Passo 2: Inicializar Terraform

```bash
cd ../terraform
terraform init
```

Este comando:
- Descarrega o provider Docker
- Inicializa o backend (state management)
- Prepara o diretório de trabalho

#### Passo 3: Validar configuração

```bash
terraform validate
```

#### Passo 4: Ver o plano de deployment

```bash
terraform plan
```

Este comando mostra:
- Recursos que serão criados
- Recursos que serão modificados
- Recursos que serão destruídos

#### Passo 5: Aplicar a infraestrutura

```bash
terraform apply
```

Digite `yes` quando solicitado.

#### Passo 6: Iniciar serviços restantes

```bash
cd ..
docker-compose -f docker-compose.cloud.yml up -d
```

### Opção 2: Deployment via GitHub Actions

1. Fazer push para a branch `master` ou `terraform_implementation`
2. Ou ir a **Actions** → **Deploy with Terraform to Cloud** → **Run workflow**


## Verificação

### 1. Ver outputs do Terraform

```bash
cd terraform
terraform output
```

Mostra:
- IDs dos containers
- Endpoints dos serviços
- Informação da rede
- Resumo do deployment

### 2. Verificar containers em execução

```bash
docker ps --filter "name=vpms_"
```

Deves ver:
- `vpms_postgres` (1 instância)
- `vpms_backend_1` e `vpms_backend_2` (2 réplicas)
- `vpms_frontend_1` e `vpms_frontend_2` (2 réplicas)
- `vpms_nginx` (load balancer)
- Outros serviços (keycloak, redis, etc.)

### 3. Verificar rede Docker

```bash
docker network inspect vpms-net
```

### 4. Health checks

```bash
# Backend replica 1
curl http://localhost:8080/actuator/health

# Backend replica 2
curl http://localhost:8081/actuator/health

# PostgreSQL
docker exec vpms_postgres pg_isready -U postgres

# Aplicação via Nginx (load balanced)
curl -k https://localhost/api/actuator/health
```

## Testar Load Balancing

### Teste 1: Verificar distribuição de pedidos

```bash
# Fazer múltiplos pedidos e ver qual backend responde
for i in {1..10}; do
  curl -k -I https://localhost/api/actuator/health 2>&1 | grep -i "x-upstream-server"
  sleep 1
done
```

Deves ver pedidos a alternar entre `vpms_backend_1:8080` e `vpms_backend_2:8080`.

### Teste 2: Fault Tolerance

```bash
# Parar uma réplica
docker stop vpms_backend_1

# Tentar aceder à API (deve continuar a funcionar via backend_2)
curl -k https://localhost/api/actuator/health

# Reiniciar a réplica
docker start vpms_backend_1
```

A aplicação deve continuar disponível mesmo com 1 réplica em baixo! ✅



## Atualizar a Infraestrutura

### Modificar número de réplicas

Edita `terraform.tfvars`:
```hcl
backend_replicas  = 3  # Aumentar para 3 réplicas
frontend_replicas = 3
```

Depois:
```bash
terraform plan
terraform apply
```

**Importante**: Se aumentares réplicas, também precisas atualizar `nginx.cloud.conf` para incluir os novos upstreams!

### Atualizar código do backend/frontend

```bash
# Rebuild da imagem
docker build -t vpms_backend:latest ./backend

# Recriar containers
terraform apply -replace="docker_container.backend[0]" -replace="docker_container.backend[1]"
```

##  Destruir a Infraestrutura

### Parar serviços do Docker Compose

```bash
docker-compose -f docker-compose.cloud.yml down
```

### Destruir recursos do Terraform

```bash
cd terraform
terraform destroy
```

Digite `yes` quando solicitado.

Isto remove:
- Todos os containers geridos pelo Terraform
- Volumes (dados da BD serão perdidos!)
- Rede Docker

## Estrutura de Ficheiros

```
terraform/
├── provider.tf          # Configuração do provider Docker
├── variables.tf         # Definição de variáveis
├── main.tf             # Recursos principais (containers, network, volumes)
├── outputs.tf          # Outputs úteis
├── terraform.tfvars    # Valores das variáveis (gitignored)
├── terraform.tfvars.example  # Exemplo de configuração
├── .gitignore          # Ignora state e variáveis sensíveis
└── README.cloud.md     # Este ficheiro

nginx/
└── nginx.cloud.conf    # Configuração Nginx com load balancing

docker-compose.cloud.yml # Serviços não geridos pelo Terraform

.github/workflows/
└── deploy_terraform_cloud.yml  # CI/CD pipeline
```

## Troubleshooting

### Erro: "Cannot connect to Docker daemon"

```bash
# Verificar se Docker está a correr
docker ps

# Windows: Verificar se Docker Desktop está iniciado
# Linux: Iniciar daemon
sudo systemctl start docker
```

### Erro: "Network vpms-net already exists"

```bash
# Opção 1: Importar rede existente
terraform import docker_network.vpms_net vpms-net

# Opção 2: Remover rede e recriar
docker network rm vpms-net
terraform apply
```

### Erro: "Port already in use"

```bash
# Ver o que está a usar a porta
# Windows
netstat -ano | findstr :8080

# Linux/Mac
lsof -i :8080

# Parar o processo ou usar porta diferente em variables.tf
```

### Containers não ficam healthy

```bash
# Ver logs do container
docker logs vpms_backend_1

# Verificar health check
docker inspect vpms_backend_1 | grep -A 10 Health
```

### State file corrompido

```bash
# Backup do state
cp terraform.tfstate terraform.tfstate.backup

# Recriar state
terraform refresh
```

## Conceitos Terraform

### State File (`terraform.tfstate`)
- Guarda o estado atual da infraestrutura
- **NÃO fazer commit** deste ficheiro (contém informação sensível)
- Para produção, usar **remote state** (S3, Azure Storage, Terraform Cloud)

### Plan vs Apply
- `terraform plan`: Previsão do que vai acontecer (dry-run)
- `terraform apply`: Executa as mudanças realmente

### Idempotência
- Correr `terraform apply` múltiplas vezes = mesmo resultado
- Terraform deteta o estado atual e aplica apenas diferenças


