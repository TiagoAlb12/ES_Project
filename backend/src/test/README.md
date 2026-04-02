# Testes E2E - Unregister

Testes Cucumber/Selenium para o fluxo de utilizadores não registados.

## � Como Executar

1. Certifica-te que o Docker Compose está a correr:
   ```bash
   docker compose up -d
   ```

2. Executa os testes:
   ```bash
   cd backend
   ./mvnw -Dtest=RunCucumberTest -Dfrontend.baseUrl=http://localhost test
   ```

## 📝 O que é testado

- Autorização de pagamento sem autenticação
- Atribuição automática de espaço de estacionamento
