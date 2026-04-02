# install tools

## Install docker
```bash

# Update system
sudo apt update && sudo apt upgrade -y

# Install essential tools
sudo apt install -y curl wget git net-tools

# Install Docker
curl -fsSL https://get.docker.com -o get-docker.sh
sudo sh get-docker.sh

# Add your user to docker group 
sudo usermod -aG docker $USER

# Aplicar mudanças 
newgrp docker

# Install Docker Compose
sudo apt install -y docker-compose-plugin
```
## install git
```bash

sudo apt install -y git

sudo git --version
```
## Install terraform

```bash
# Instalar dependências
sudo apt install -y gnupg software-properties-common

wget -O- https://apt.releases.hashicorp.com/gpg | sudo gpg --dearmor -o /usr/share/keyrings/hashicorp-archive-keyring.gpg
echo "deb [signed-by=/usr/share/keyrings/hashicorp-archive-keyring.gpg] https://apt.releases.hashicorp.com $(lsb_release -cs) main" | sudo tee /etc/apt/sources.list.d/hashicorp.list
sudo apt update && sudo apt install terraform
```
### 5. Instalar Node.js (para o script de configuração do Keycloak)

```bash
# Instalar Node.js 20.x LTS
curl -fsSL https://deb.nodesource.com/setup_20.x | sudo -E bash -
sudo apt install -y nodejs

# Verificar instalação
node --version
npm --version
```
## install service to change files 

sudo apt install -y nano
# or
sudo apt install -y vim

## Install OpenSSL para certificados

```bash
# Instalar dependências
sudo apt install -y openssl

# Verificar instalação
openssl version
```

# clone do repositorio

git clone https://github.com/detiuaveiro/group-project-es2526_104.git

cd group-project-es2526_104

# Configure variables

### No ficherio .env

cp .env.example .env
nano .env
```bash
alterar
DOMAIN=###
FLAGSMITH_API_KEY=##
GEMINI_API_KEY=##
GEMINI_PROJECT_ID=##
```

### No ficherio generate-certs.hs
```bash
preecher a linha com o domain
DOMAIN=###
```
### No ficherio terraform/terraform.tfvars

cp terraform.tfvars.example terraform.tfvars

```bash

domain = ###
flagsmith_api_key = ##
gemini_api_key = ##
```
### No ficherio nginx/nginx.cloud.conf

nas linhas 84 e 94 no server_name é preciso adicionar o Dominio do server


### no ficheiro generate-certs.sh
```bash

DOMAIN=#
preencher com o dominio certo
```

# certificados

chmod +x generate-certs.sh
./generate-certs.sh




# Inicializar
## backend

cd backend/
docker build -t vpms_backend:latest .

## frontend

cd ../frontend/
docker build -t vpms_frontend:latest -f Dockerfile.prod .

## terraform

cd ../terraform/

terraform init
terraform validate
terraform plan -out=tfplan
terraform apply -auto-approve tfplan
## docker

cd ..
docker compose -f docker-compose.cloud.yml up -d

## setup do keycloak
cd frontend/src/utils

```bash
preencher com o dominio certo
export DOMAIN=##

node setup-keycloak-realm.js
```


