#!/bin/bash

# Script para gerenciar o tema personalizado do Keycloak VPMS
# Uso: ./keycloak-theme.sh [comando]

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

KEYCLOAK_CONTAINER="vpms_keycloak"
THEME_NAME="vpms"

# Cores para output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

print_success() {
    echo -e "${GREEN}✓${NC} $1"
}

print_error() {
    echo -e "${RED}✗${NC} $1"
}

print_info() {
    echo -e "${BLUE}ℹ${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}⚠${NC} $1"
}

# Verifica se o container do Keycloak está rodando
check_keycloak() {
    if ! docker ps | grep -q "$KEYCLOAK_CONTAINER"; then
        print_error "Container do Keycloak não está rodando!"
        print_info "Execute: docker-compose up -d keycloak"
        exit 1
    fi
}

# Reinicia o Keycloak
restart_keycloak() {
    print_info "Reiniciando o Keycloak..."
    cd "$PROJECT_ROOT"
    docker-compose restart keycloak
    print_success "Keycloak reiniciado com sucesso!"
    print_info "Aguarde alguns segundos para o Keycloak inicializar completamente"
    sleep 5
}

# Verifica se o tema está montado
check_theme() {
    print_info "Verificando se o tema está montado..."
    if docker exec "$KEYCLOAK_CONTAINER" test -d "/opt/keycloak/themes/$THEME_NAME"; then
        print_success "Tema '$THEME_NAME' encontrado no container"
        return 0
    else
        print_error "Tema '$THEME_NAME' não encontrado no container"
        return 1
    fi
}

# Lista os arquivos do tema
list_files() {
    print_info "Arquivos do tema no container:"
    docker exec "$KEYCLOAK_CONTAINER" find "/opt/keycloak/themes/$THEME_NAME" -type f 2>/dev/null || \
        print_error "Não foi possível listar os arquivos do tema"
}

# Mostra os logs do Keycloak
show_logs() {
    print_info "Últimas 50 linhas dos logs do Keycloak:"
    docker logs --tail 50 "$KEYCLOAK_CONTAINER"
}

# Mostra erros nos logs
show_errors() {
    print_info "Procurando erros nos logs do Keycloak..."
    docker logs "$KEYCLOAK_CONTAINER" 2>&1 | grep -i "error\|exception" | tail -20 || \
        print_success "Nenhum erro encontrado nos logs recentes"
}

# Abre o console de administração
open_admin() {
    local url="http://localhost:8084/admin/master/console/"
    print_info "Abrindo console de administração do Keycloak..."
    print_info "URL: $url"
    print_info "Usuário: admin"
    print_info "Senha: admin"
    
    if command -v xdg-open &> /dev/null; then
        xdg-open "$url" 2>/dev/null &
    elif command -v open &> /dev/null; then
        open "$url" 2>/dev/null &
    else
        print_warning "Não foi possível abrir automaticamente. Acesse manualmente:"
        echo "$url"
    fi
}

# Testa o tema
test_theme() {
    local realm="${1:-vpms}"
    local url="http://localhost:8084/realms/$realm/account"
    print_info "Abrindo página de teste do tema..."
    print_info "Realm: $realm"
    print_info "URL: $url"
    
    if command -v xdg-open &> /dev/null; then
        xdg-open "$url" 2>/dev/null &
    elif command -v open &> /dev/null; then
        open "$url" 2>/dev/null &
    else
        print_warning "Não foi possível abrir automaticamente. Acesse manualmente:"
        echo "$url"
    fi
}

# Ajuda
show_help() {
    cat << EOF
${GREEN}Gerenciador de Tema Keycloak VPMS${NC}

${YELLOW}Uso:${NC}
  ./keycloak-theme.sh [comando]

${YELLOW}Comandos disponíveis:${NC}
  ${BLUE}restart${NC}       Reinicia o container do Keycloak
  ${BLUE}check${NC}         Verifica se o tema está instalado corretamente
  ${BLUE}list${NC}          Lista os arquivos do tema no container
  ${BLUE}logs${NC}          Mostra os logs do Keycloak
  ${BLUE}errors${NC}        Mostra apenas erros nos logs
  ${BLUE}admin${NC}         Abre o console de administração
  ${BLUE}test${NC} [realm]  Abre a página de teste (padrão: vpms)
  ${BLUE}status${NC}        Mostra status completo do tema
  ${BLUE}help${NC}          Mostra esta mensagem

${YELLOW}Exemplos:${NC}
  ./keycloak-theme.sh restart
  ./keycloak-theme.sh check
  ./keycloak-theme.sh test vpms
  ./keycloak-theme.sh status

${YELLOW}Passos para ativar o tema:${NC}
  1. Execute: ${GREEN}./keycloak-theme.sh restart${NC}
  2. Execute: ${GREEN}./keycloak-theme.sh admin${NC}
  3. Vá em: Realm Settings > Themes
  4. Selecione "$THEME_NAME" em Login theme
  5. Clique em Save
  6. Execute: ${GREEN}./keycloak-theme.sh test${NC}

${YELLOW}Documentação completa:${NC}
  Veja SETUP.md para instruções detalhadas
EOF
}

# Status completo
show_status() {
    echo
    print_info "=== Status do Tema Keycloak VPMS ==="
    echo
    
    # Container status
    if docker ps | grep -q "$KEYCLOAK_CONTAINER"; then
        print_success "Container Keycloak está rodando"
    else
        print_error "Container Keycloak NÃO está rodando"
        return 1
    fi
    
    echo
    
    # Theme check
    check_theme
    
    echo
    
    # Files count
    local file_count=$(docker exec "$KEYCLOAK_CONTAINER" find "/opt/keycloak/themes/$THEME_NAME" -type f 2>/dev/null | wc -l)
    print_info "Total de arquivos do tema: $file_count"
    
    echo
    print_info "Estrutura do tema:"
    docker exec "$KEYCLOAK_CONTAINER" tree -L 3 "/opt/keycloak/themes/$THEME_NAME" 2>/dev/null || \
        docker exec "$KEYCLOAK_CONTAINER" find "/opt/keycloak/themes/$THEME_NAME" -maxdepth 3 2>/dev/null
    
    echo
    print_info "=== Próximos passos ==="
    echo "  1. Ative o tema: ./keycloak-theme.sh admin"
    echo "  2. Teste o tema: ./keycloak-theme.sh test"
    echo
}

# Main
case "${1:-help}" in
    restart)
        check_keycloak
        restart_keycloak
        ;;
    check)
        check_keycloak
        check_theme
        ;;
    list)
        check_keycloak
        list_files
        ;;
    logs)
        show_logs
        ;;
    errors)
        show_errors
        ;;
    admin)
        check_keycloak
        open_admin
        ;;
    test)
        check_keycloak
        test_theme "$2"
        ;;
    status)
        show_status
        ;;
    help|--help|-h)
        show_help
        ;;
    *)
        print_error "Comando desconhecido: $1"
        echo
        show_help
        exit 1
        ;;
esac
