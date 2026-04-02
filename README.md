# Parking Lot Management System (VPMS)

## Repository for our Software Engineering project at University of Aveiro.




## Project Abstract
- The Vehicle & Parking Management System is a web-based software application designed to streamline and optimize vehicle access and parking management for places like corporate campuses, residential complexes, or public garages. Its main goals are to enhance security, improve parking efficiency, and provide real-time visibility of parking occupancy while reducing manual administrative work.

## Key Features:

- Real-time Parking Metrics

- Park Management

- Schedule Parking

- Subscription Method



## Architecture Diagram

<p align="center">
    <img height="400px;" src="docs/Iteration-6/Diagrams/arquitetura.png">
</p>


## Data Struture Diagram


<p align="center">
    <img height="400px;" src="docs/Iteration-6/Diagrams/class_diagram.png">
</p>


## Docker Diagram

<p align="center">
    <img height="400px;" src="docs/Iteration-6/Diagrams/deployment_diagram.png">
</p>



## Component Diagram

<p align="center">
    <img height="400px;" src="docs/Iteration-6/Diagrams/components_diagram.png">
</p>


## Project team

<table>
  <tr>

<td align="center" width="50px;"></td>
    <td align="center"><a href="https://github.com/TiagoAlb12"><img src="https://avatars0.githubusercontent.com/TiagoAlb12?v=3" width="150px;" alt="Tiago"/><br /><sub><b>Tiago Albuquerque</b><br><i>112901</i></sub></a><hr><b>Service Analyst</b><br><a href="https://github.com/TiagoAlb12" title="Code">💻</a><a href="https://github.com/TiagoAlb12" title="Tools">🔀</a><a href="https://github.com/TiagoAlb12" title="Tools">🔨</a></td>
    <td align="center"><a href="https://github.com/brunotavaresz"><img src="https://avatars0.githubusercontent.com/brunotavaresz?v=3" width="150px;" alt="Bruno"/><br /><sub><b>Bruno Meixedo</b><br><i>113372</i></sub></a><hr><b>QA Engineer</b><br><a href="https://github.com/brunotavaresz" title="Code">💻</a> <a href="https://github.com/brunotavaresz" title="Tests">⚠️</a> <a href="https://github.com/brunotavaresz" title="Tools">🔨</a></td>
    <td align="center"><a href="https://github.com/ttabelhaxd"><img src="https://avatars0.githubusercontent.com/ttabelhaxd?v=3" width="150px;" alt="Abel"/><br /><sub><b>Abel Teixeira</b><br><i>113655</i></sub></a><hr><b>DevOps Master</b><br><a href="https://github.com/ttabelhaxd" title="Code">💻</a><a href="https://github.com/ttabelhaxd" title="Design">🎨</a><a href="https://github.com/ttabelhaxd" title="Tools">🔧</a></td>
    <td align="center"><a href="https://github.com/MinolePato"><img src="https://avatars0.githubusercontent.com/MinolePato?v=3" width="150px;" alt="Francisco"/><br /><sub><b>Francisco Pinto</b><br><i>113763</i></sub></a><hr><b>Scrum Master</b><br><a href="https://github.com/MinolePato" title="Code">💻</a><a href="https://github.com/MinolePato" title="Tools">🎯</a><a href="https://github.com/MinolePato" title="Tools">🔧</a></td>    
    <td align="center"><a href="https://github.com/Jose-Pedro-Ferreira-Marques"><img src="https://avatars0.githubusercontent.com/Jose-Pedro-Ferreira-Marques?v=3" width="150px;" alt="Pequeno Zé"/><br /><sub><b>José Marques</b><br><i>114321</i></sub></a><hr><b>Product Owner</b><br><a href="https://github.com/Jose-Pedro-Ferreira-Marques" title="Code">💻</a><a href="https://github.com/Jose-Pedro-Ferreira-Marques" title="Blogposts">📝</a><a href="https://github.com/Jose-Pedro-Ferreira-Marques" title="Tools">🔧</a></td>

<td align="center" width="50px;"></td>
</tr>
</table>

# Development

## Directory Struture

### .github

- Templates for issues and pull requests, along with the workflow for deploying the project to the server.

### backend

- Backend implementation of the project developed in Java, utilizing Spring and Maven.

### docs
- Documentation of the project divided into its different iterations.

### frontend
- Frontend implementation of the project developed with React.

### grafana
- Grafana configuration files for monitoring and visualization.

### keycloack-theme
- Custom theme for Keycloak authentication server.

### logstash
- Logstash configuration files for log management.

### nginx
- Configuration of Nginx proxy.

### perf 
- Performance testing scripts and configurations (k6).

### prometheus
- Prometheus configuration files for monitoring and data collection.

### ssl-certs
- Self-signed SSL certificates for local development.

### tempo
- Tempo configuration files for tracing.

### terraform
- Terraform scripts for infrastructure provisioning.

### wiremock
- Wiremock stubs for simulating external services (payment) during testing.

## Branchs

###

- `master` : This branch contains the latest stable version of the project and reports.

- `dev` : This branch contains the most recent version of the project.


### Branch struture

- ```<Developmentcomponent>/<IssueRelatedToTheComponent>```

# Documentation

## API Swagger

To access the Swagger documentation(pode estar down):
- `` https://vpmsfinal.westeurope.cloudapp.azure.com/swagger-ui/index.html ``

To access local Swagger documentation:
- `` https://deti-engsoft-04/swagger-ui/index.html ``

## Project Report

- [Report](docs/Iteration-6/ES%20Product%20Specification%20Report_final.pdf)
- [QA Manual](docs/Iteration-6/ES%20Quality%20Manual_final.pdf)
- [Final Presentation](docs/Final_Presentation-ES.pdf)
## 

# Project Setup Guide

## Running the Project

### Local Development

#### Prerequisites
Change the /etc/hosts to include the following line:
- ``127.0.0.1 deti-engsoft-04``

Generate the SSL certificates for local development:
```bash
sudo nano generate-certs.sh
```
Paste the following code into the file:
```bash
#!/bin/bash

# Script to generate self-signed SSL certificates for NGINX

CERT_DIR="./ssl-certs"
DOMAIN="deti-engsoft-04"

echo "Creating SSL certificate directory..."
mkdir -p $CERT_DIR

echo "Generating self-signed SSL certificate for $DOMAIN..."

openssl req -x509 -nodes -days 365 -newkey rsa:2048 \
  -keyout $CERT_DIR/nginx-selfsigned.key \
  -out $CERT_DIR/nginx-selfsigned.crt \
  -subj "/C=PT/ST=Coimbra/L=Coimbra/O=VPMS/OU=IT/CN=$DOMAIN" \
  -addext "subjectAltName=DNS:$DOMAIN,DNS:localhost,DNS:*.ua.pt"

echo "Generating Diffie-Hellman parameters (this may take a while)..."
openssl dhparam -out $CERT_DIR/dhparam.pem 2048

echo "Setting proper permissions..."
chmod 600 $CERT_DIR/nginx-selfsigned.key
chmod 644 $CERT_DIR/nginx-selfsigned.crt
chmod 644 $CERT_DIR/dhparam.pem

echo "✅ SSL certificates generated successfully!"
echo "Certificates location: $CERT_DIR"
ls -lh $CERT_DIR
```

Make the script executable and run it:
```bash
chmod +x generate-certs.sh
sudo ./generate-certs.sh
```

#### Run the project

- ``docker compose up --build``
- ``docker compose down``


#### Keycloak
Setup do realm do keycloak (local)
- `` cd frontend/src/utils``
- `` export DOMAIN=deti-engsoft-04``
- `` node setup-keycloak-realm.js``

### VPMS (Production)

#### Prerequisites
Change the /etc/hosts to include the following line:
- ``192.168.160.4 deti-engsoft-04``

#### Acesssing the Aplication in Cloud environment (pode estar down)
- ``https://vpmsfinal.westeurope.cloudapp.azure.com/``
#### Admin Access
- ``email: admin@gmail.com``
- ``pass: admin123``

- ``email: user@gmail.com``
- ``pass: user123``
#### Acesssing the Runner

To access the runner
- ``cd /actions-runner``
- ``sudo ./svc.sh start``

To see the status

- ``sudo ./svc.sh status``

To stop the service

- `` sudo ./svc.sh stop ``
#### Network Requirements

