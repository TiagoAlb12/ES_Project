Feature: Fluxo de Unregister (utilizador não registado)
  Como utilizador não registado
  Quero autorizar um pagamento, receber um lugar e pagar quando sair
  Para concluir o estacionamento com sucesso

  Scenario: Autoriza pagamento e recebe espaço com sucesso
    Given que o utilizador acede à página de Unregister
    When seleciona uma zona e avança para pagamento
    And preenche os dados do pagamento e confirma a autorização
    Then o sistema autoriza o pagamento e atribui um espaço
