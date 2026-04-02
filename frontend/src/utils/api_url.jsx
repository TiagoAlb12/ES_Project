// API Base URL configurada via Terraform
// O valor vem de terraform/terraform.tfvars (variável domain)
// e é passado durante o build do Docker via build_args
export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'https://engsoft-deti-04';

