# Balcão JavaFX local (12.3)

## Executar

Requisitos: JDK 11 ou superior e Maven. Na raiz do repositório:

```powershell
mvn clean verify
mvn javafx:run
```

## Demonstração

O FXML e o CSS estão em `src/main/resources/com/sebo/desktop/`. A tela usa
`BalcaoService` para procurar exemplares, consultar o cliente, iniciar uma
venda, aprovar ou recusar Pix simulado, confirmar dinheiro, cancelar e abrir
um comprovante pelo ID da venda atual. A aplicação cria funcionário, clientes e
livros fictícios em memória quando inicia; ao fechá-la, os dados são perdidos.

Os totais e as transições continuam no núcleo. O comprovante mostra o ID da
venda, exemplar, título, valor histórico, meio, data e status, sem CPF. A
disponibilidade exibida reflete o estado atual e não é uma reserva durável.
Não há SQL Server nesta demonstração, serviço externo ou pagamento real. O botão de comprovante consulta o ID da venda atual; a busca de vendas anteriores não faz parte desta tela.

O contrato funcional é coberto por `BalcaoServiceTest`: venda aprovada,
recusa sem baixa, cancelamento, nova tentativa e consulta do comprovante.
