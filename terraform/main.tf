# =========================
# LOCALS - Valores derivados de var.domain
# =========================
locals {
  api_base_url        = "https://${var.domain}"
  keycloak_issuer_uri = "https://${var.domain}/realms/vpms"
}

# =========================
# NETWORK
# =========================
resource "docker_network" "vpms_net" {
  name   = "vpms-net"
  driver = "bridge"
}

# =========================
# VOLUMES
# =========================
resource "docker_volume" "postgres_data" {
  name = "postgres_data"
}

# =========================
# DATABASE
# =========================
resource "docker_image" "postgres" {
  name         = "postgres:15"
  keep_locally = true
}

resource "docker_container" "postgres" {
  name  = "vpms_postgres"
  image = docker_image.postgres.image_id

  restart = "always"

  # Remove container if it already exists
  must_run = true
  rm       = false

  ports {
    internal = 5432
    external = 5432
  }

  env = [
    "POSTGRES_USER=${var.postgres_user}",
    "POSTGRES_PASSWORD=${var.postgres_password}",
    "POSTGRES_DB=${var.postgres_db}"
  ]

  volumes {
    volume_name    = docker_volume.postgres_data.name
    container_path = "/var/lib/postgresql/data"
  }

  healthcheck {
    test     = ["CMD-SHELL", "pg_isready -U ${var.postgres_user}"]
    interval = "10s"
    timeout  = "5s"
    retries  = 5
  }

  networks_advanced {
    name = docker_network.vpms_net.name
  }
}

# =========================
# BACKEND REPLICAS
# =========================
resource "docker_image" "backend" {
  name         = "vpms_backend:latest"
  keep_locally = true

  build {
    context    = "../backend"
    dockerfile = "Dockerfile"
  }
}

resource "docker_container" "backend" {
  count = var.backend_replicas

  name  = "vpms-backend-${count.index + 1}"
  image = docker_image.backend.image_id

  restart = "always"

  # Remove container if it already exists
  must_run = true
  rm       = false

  ports {
    internal = 8080
    external = 8080 + count.index
  }

  env = [
    "SPRING_DATASOURCE_URL=jdbc:postgresql://vpms_postgres:5432/${var.postgres_db}",
    "SPRING_DATASOURCE_USERNAME=${var.postgres_user}",
    "SPRING_DATASOURCE_PASSWORD=${var.postgres_password}",
    "SPRING_REDIS_HOST=vpms_redis",
    "SPRING_REDIS_PORT=6379",
    "SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI=${local.keycloak_issuer_uri}",
    "SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI=http://vpms_keycloak:8080/realms/vpms/protocol/openid-connect/certs",
    "PAYMENT_GATEWAY_URL=http://vpms_wiremock:8080",
    "FLAGSMITH_API_KEY=${var.flagsmith_api_key}",
    "FLAGSMITH_BASE_URL=https://api.flagsmith.com/api/v1",
    "GEMINI_API_KEY=${var.gemini_api_key}"
  ]

  volumes {
    host_path      = abspath("../backend/uploads")
    container_path = "/app/uploads"
  }

  volumes {
    host_path      = abspath("../backend/logs")
    container_path = "/app/logs"
  }

  healthcheck {
    test     = ["CMD-SHELL", "curl -f http://localhost:8080/actuator/health || exit 1"]
    interval = "30s"
    timeout  = "10s"
    retries  = 10
    start_period = "120s"
  }

  networks_advanced {
    name = docker_network.vpms_net.name
  }

  depends_on = [
    docker_container.postgres
  ]
}

# =========================
# FRONTEND REPLICAS (Production Build)
# =========================
resource "docker_image" "frontend" {
  name         = "vpms_frontend:latest"
  keep_locally = true

  build {
    context    = "../frontend"
    dockerfile = "Dockerfile.prod"
    build_args = {
      VITE_API_BASE_URL = local.api_base_url
    }
  }
}

resource "docker_container" "frontend" {
  count = var.frontend_replicas

  name  = "vpms-frontend-${count.index + 1}"
  image = docker_image.frontend.image_id

  restart = "always"

  # Remove container if it already exists
  must_run = true
  rm       = false

  # Production build serves on port 80 (nginx)
  ports {
    internal = 80
    external = 3000 + count.index
  }

  healthcheck {
    test     = ["CMD-SHELL", "wget --quiet --tries=1 --spider http://localhost/health || exit 1"]
    interval = "30s"
    timeout  = "3s"
    retries  = 3
    start_period = "5s"
  }

  networks_advanced {
    name = docker_network.vpms_net.name
  }

  depends_on = [
    docker_container.backend
  ]
}
