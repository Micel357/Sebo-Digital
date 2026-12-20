# Balcão local: contrato de aplicação (12.2)

`com.sebo.application.BalcaoService` é o ponto de entrada para o JavaFX.
Na mesma sessão, instancie **um** `LivroService`, **um** `ClienteService`
e **um** `CompraService` que compartilhem esses serviços. Passe um
`Clock` ao balcão. Carregue dados fictícios em memória para a demo.

| Ação na interface | Caso de uso | Resultado |
| --- | --- | --- |
| Procurar no catálogo | `consultarCatalogo(termo)` | ID, título, autor, estado, preço e indicador de disponibilidade. Sem preço não vende. |
| Conferir cliente | `consultarNomeCliente(cpf)` | Nome apenas. O CPF fica na entrada da UI e não no comprovante. |
| Iniciar venda | `registrarVenda(cpf, idExemplar, meio)` | Venda pendente, identificador e total definido pelo núcleo. |
| Confirmar pagamento simulado | `confirmarPix(id, boolean)` ou `confirmarDinheiro(id, BigDecimal)` | Venda paga se aprovada; pendente se recusada. Atualize o catálogo. |
| Cancelar venda | `cancelarVenda(id)` | Venda cancelada; não é possível confirmar depois. |
| Emitir comprovante | `consultarComprovante(id)` | Só uma venda paga, com o preço histórico e sem dados de contato ou CPF. |

A interface não calcula o total e não determina quando baixar estoque.
Ao fechar a aplicação, os dados da demo não são preservados. Não há
pagamento real, SQL Server de produção ou comunicação externa nesta fase.
A disponibilidade é uma consulta do estado atual; não é reserva durável.
O núcleo revalida a venda na confirmação.

Valide catálogo, recusa em dinheiro, nova tentativa, cancelamento e comprovante
com `mvn -Dtest=BalcaoServiceTest test` e execute a suíte completa antes do merge.
