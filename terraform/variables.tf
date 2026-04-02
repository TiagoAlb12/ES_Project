# =========================
# TERRAFORM VARIABLES
# =========================
# Este ficheiro declara as variáveis disponíveis
# Os valores DEVEM ser definidos em terraform.tfvars

variable "domain" {
  description = "Domain name for the application"
  type        = string
}

variable "postgres_user" {
  description = "PostgreSQL database user"
  type        = string
}

variable "postgres_password" {
  description = "PostgreSQL database password"
  type        = string
  sensitive   = true
}

variable "postgres_db" {
  description = "PostgreSQL database name"
  type        = string
}

variable "backend_replicas" {
  description = "Number of backend replicas"
  type        = number
}

variable "frontend_replicas" {
  description = "Number of frontend replicas"
  type        = number
}

variable "flagsmith_api_key" {
  description = "Flagsmith API key"
  type        = string
  sensitive   = true
}

variable "gemini_api_key" {
  description = "Google Gemini API key"
  type        = string
  sensitive   = true
}
