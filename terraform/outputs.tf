output "postgres_container_id" {
  description = "PostgreSQL container ID"
  value       = docker_container.postgres.id
}

output "postgres_host" {
  description = "PostgreSQL host connection string"
  value       = "localhost:5432"
}

output "backend_container_ids" {
  description = "Backend container IDs"
  value       = [for container in docker_container.backend : container.id]
}

output "backend_endpoints" {
  description = "Backend service endpoints"
  value = [
    for i in range(var.backend_replicas) :
    "http://localhost:${8080 + i}"
  ]
}

output "frontend_container_ids" {
  description = "Frontend container IDs"
  value       = [for container in docker_container.frontend : container.id]
}

output "network_name" {
  description = "Docker network name"
  value       = docker_network.vpms_net.name
}

output "deployment_info" {
  description = "Deployment summary"
  value = {
    backend_replicas  = var.backend_replicas
    frontend_replicas = var.frontend_replicas
    database          = "PostgreSQL 15"
    network           = docker_network.vpms_net.name
  }
}
