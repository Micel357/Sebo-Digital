# language: pt
Funcionalidade: Integridade entre cadastro, acervo e histórico

  Cenário: Históricos de clientes diferentes não se misturam
    Dado que há dois clientes e dois exemplares fictícios do mesmo título
    Quando cada cliente registra uma compra para seu exemplar
    Então cada histórico contém apenas a compra do respectivo cliente

  Cenário: Histórico permanece consultável depois da remoção do cliente
    Dado que há dois clientes e dois exemplares fictícios do mesmo título
    Quando a primeira cliente registra uma compra e seu cadastro é removido
    Então a compra continua no histórico sem o cadastro atual do cliente

  Cenário: Atualização por CPF não cadastrado não modifica clientes existentes
    Dado que há dois clientes fictícios cadastrados
    Quando tento atualizar um CPF válido que não está cadastrado
    Então os dados e a quantidade dos clientes existentes permanecem iguais

  Cenário: Remoção repetida não afeta outro cliente
    Dado que há dois clientes fictícios cadastrados
    Quando removo a primeira cliente duas vezes
    Então o segundo cadastro continua intacto

  Cenário: Compra pendente conserva o exemplar selecionado por ID
    Dado que há dois clientes e dois exemplares fictícios do mesmo título
    Quando a primeira cliente registra uma compra pendente para o primeiro ID
    E uma atualização ambígua por título é rejeitada e o segundo exemplar é alterado
    Então a confirmação e o histórico continuam ligados ao primeiro ID
