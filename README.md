# Sebo Digital

Estou resgatando alguns projetos antigos da faculdade para testar minhas capacidades e colocar em prática o que fui aprendendo durante o curso de Análise e Desenvolvimento de Sistemas. O Sebo Digital está sendo modernizado aos poucos, mantendo o projeto acadêmico como referência.

## Estado atual

O projeto tem modelos e serviços Java para clientes, funcionários, livros e compras. O serviço de clientes agora pode usar persistência JDBC no SQL Server; os demais serviços continuam guardando dados em memória. Os testes existentes seguem usando o adaptador em memória.

O núcleo Java 11/Maven ainda não inclui API REST Spring Boot, frontend nem integração com a Open Library. Separadamente, o módulo [Caixa por Voz](apps/caixa-por-voz/README.md) oferece uma API REST para o livro-caixa de despesas operacionais fictícias; ele não acrescenta endpoints REST ao fluxo de compras do núcleo. Consulte também os guias de [configuração](config/README.md) e de [dados e persistência](data/README.md).

## Tecnologias

- Java 11
- Maven
- Microsoft JDBC Driver for SQL Server
- JUnit 5, Mockito e Cucumber
- GitHub Actions para validar pull requests

## Executar a suíte

Requisitos: JDK 11 ou superior e Maven.

```bash
mvn clean verify
```

## Balcão JavaFX local (v1.2.0)

A demonstração desktop usa os casos de uso de `BalcaoService` com catálogo e
clientes fictícios em memória. Pix e dinheiro são simulados; o comprovante
não expõe CPF. Com JDK 11 ou superior, execute `mvn javafx:run` na raiz. O
escopo e os limites estão em [docs/balcao-v1.2-12.3-javafx.md](docs/balcao-v1.2-12.3-javafx.md).

A suíte padrão não precisa de um SQL Server ativo. O driver JDBC está no escopo `runtime`, e o smoke test do banco fica desativado a menos que seja solicitado explicitamente.

## Strategy no fluxo de compras (desafio DIO)

A [issue #13](https://github.com/Micel357/Sebo-Digital/issues/13) registra que `CompraService.adicionarCompra` marcava uma compra como `PAGA` sem confirmação. O cadastro valida quantidade e meio de pagamento, busca o preço do exemplar e registra `PENDENTE`. O fluxo novo usa `new Compra(cpf, idExemplar, meio, dataHora)`: ele não recebe um total do operador. `confirmarPagamento` só marca `PAGA` quando a `EstrategiaPagamento` escolhida confirma; uma recusa permite outra tentativa. O serviço guarda uma cópia privada da compra; consulte novamente o histórico ou relatório para observar o estado após a confirmação. As cópias consultadas preservam a identidade e também podem ser usadas para confirmar, sem serem retidas pelo serviço. Espaços nas pontas do meio são removidos e a comparação ignora maiúsculas/minúsculas. Meios históricos como `Cartão de Crédito` continuam cadastráveis, mas permanecem pendentes até que uma estratégia correspondente seja fornecida. As implementações `PixSimulado` e `DinheiroSimulado` ficam em `src/main/java/com/sebo/service`, com cobertura em `src/test/java/com/sebo/service`. Não há pagamento real ou integração bancária. Execute `mvn clean verify` na raiz para testar.

## Identidade de funcionários, exemplares e compras

O cadastro atribui um código ao funcionário e um ID a cada exemplar de livro; títulos iguais podem coexistir. `buscarPorTitulo` e `atualizarEstado(String, ...)` só funcionam quando o título identifica um exemplar único. Para títulos repetidos, use `buscarTodosPorTitulo`, `buscarPorId` e `atualizarEstado(long, ...)`. Uma compra representa **um exemplar e uma unidade**: informe `Compra.idLivro` quando o título for ambíguo. O relatório por CPF/título também exige resultado único; use `obterRelatorioCompra(UUID idCompra)` para selecionar uma compra específica. Os serviços de funcionário, livro e compra guardam cópias próprias, e suas consultas devolvem cópias. `limpar()` remove o cadastro em memória, mas não reutiliza códigos ou IDs na instância do serviço. Compras já registradas preservam o título e o ID do exemplar mesmo depois da limpeza do acervo; não há persistência desses dados além da memória.

Somente uma compra pode ser confirmada por ID de exemplar na instância de `CompraService`. Recusa ou erro da estratégia mantém a compra pendente; depois da primeira aprovação, a estratégia de outra compra do mesmo exemplar nem é chamada. O controle de venda persiste mesmo após `CompraService.limpar()` nesta instância. Cada exemplar vendável precisa ter preço positivo representável em centavos. O preço cadastrado é copiado no registro ao abrir a venda e usado na confirmação, sem conversão para `double` no serviço. Consultas novas usam `getValorTotalExato()`. A API Java histórica de `Compra` ainda compila, mas o valor informado por ela é ignorado no cadastro. Um exemplar sem preço continua consultável pelo catálogo antigo, mas não pode ser vendido.

O operador pode cancelar uma compra pendente pelo ID. Compra cancelada não pode ser paga; compra paga não pode ser cancelada por esse método. Recusa num pagamento simulado deixa a compra retomável e não dá baixa. Esse fluxo é em memória, numa instância, sem reserva durável ou garantia entre processos.

## SQL Server

Antes de usar a validação de CPF da issue #12 com dados legados, consulte os CPFs de `dbo.Clientes` em ambiente autorizado e passe cada valor por `ValidadorCPF.validarCPF`. Separe os inválidos para revisão manual; não os corrija removendo caracteres nem apague registros automaticamente. O contrato aceita somente 11 dígitos ASCII ou `000.000.000-00` com dígitos verificadores válidos. As buscas rejeitam entradas malformadas, e `toString` dos modelos omite o CPF integral.

A integração usa JDBC e as variáveis de ambiente `SEBO_DB_URL`, `SEBO_DB_USER` e `SEBO_DB_PASSWORD`. O arquivo `.env.example` mostra valores locais de exemplo; Java e Maven não carregam arquivos `.env` automaticamente. Configure as variáveis no terminal ou na configuração de execução do IntelliJ.

1. Conecte ao SQL Server com uma conta que possa criar bancos e execute `database/sqlserver/000_create_database.sql`.
2. Abra uma conexão com o banco `SeboDigital` e execute `database/sqlserver/001_create_clientes.sql`.
3. Configure as variáveis de ambiente. Exemplo para um servidor local:

```text
SEBO_DB_URL=jdbc:sqlserver://localhost:1433;databaseName=SeboDigital;encrypt=true;trustServerCertificate=true;loginTimeout=30
SEBO_DB_USER=sa
SEBO_DB_PASSWORD=<sua senha local>
```

`trustServerCertificate=true` serve apenas para desenvolvimento local com certificado autoassinado. Para outros ambientes, configure um certificado confiável e use `trustServerCertificate=false`.

O serviço pode ser composto com o repositório SQL Server assim:

```java
ClienteService clientes = SqlServerConfiguration.clienteServiceFromEnvironment();
```

No IntelliJ, use **Run > Edit Configurations** e preencha as três variáveis em **Environment variables**. Para configurar a conexão visual do banco, use a janela **Database**; essa conexão é uma ferramenta de administração e não substitui as variáveis JDBC usadas pelo código.

Para executar o smoke test contra o SQL Server configurado, use uma configuração JUnit para `SqlServerConnectionIntegrationTest` com `-Dsebo.sqlserver.integration=true` em **VM options**. Pelo terminal, depois de definir as mesmas variáveis no ambiente:

```bash
mvn -Dsebo.sqlserver.integration=true -Dtest=SqlServerConnectionIntegrationTest test
```

Sem a propriedade `sebo.sqlserver.integration=true`, o teste de conexão é ignorado. O smoke test exige o banco e a tabela já criados pelos scripts acima.

Para testar **gravação e leitura reais** em SQL Server, crie um banco local, novo e vazio chamado `SeboDigitalTeste_<identificador-unico>` (mínimo de oito caracteres no identificador) e execute `database/sqlserver/001_create_clientes.sql` conectado a ele. Esse script cria a tabela de clientes; o script `000_create_database.sql` usa o nome fixo `SeboDigital` e não deve ser executado para o banco descartável. Configure `SEBO_DB_URL` para `jdbc:sqlserver://localhost:<porta>;databaseName=<nome-do-banco>;...`, mais `SEBO_DB_USER` e `SEBO_DB_PASSWORD` somente no ambiente local. Execute `mvn -Dsebo.sqlserver.roundtrip=true -Dsebo.sqlserver.disposableDatabase=<nome-do-banco> -Dtest=SqlServerClienteRoundTripIntegrationTest test`. O teste exige loopback, confere `DB_NAME()` e tabela vazia antes de escrever, cadastra cliente fictício pelo serviço, consulta CPF com e sem máscara, verifica duplicidade e remove somente o cliente criado. Ele fica desativado na suíte normal. Não use um banco com dados existentes.

## Estrutura

```text
.
├── database/sqlserver/   # scripts iniciais do banco e da tabela de clientes
├── config/
├── data/
├── docs/
├── src/
│   ├── main/java/com/sebo/
│   │   ├── models/
│   │   ├── persistence/  # adaptadores em memória e JDBC
│   │   └── service/
│   └── test/
│       ├── java/com/sebo/
│       └── resources/features/
├── tests/
├── pom.xml
└── CHANGELOG.md
```

A versão do código é `1.1.0`, conforme o `pom.xml`. Nesta etapa de desenvolvimento da v1.2, os pagamentos continuam simulados e as vendas ficam em memória. Consulte a página [Releases](https://github.com/Micel357/Sebo-Digital/releases) para confirmar a disponibilidade pública desta versão. O histórico está no [CHANGELOG](CHANGELOG.md), e as [notas e verificações da v1.1.0](docs/release-v1.1.0-checklist.md) registram o escopo e os critérios de publicação. A tag e a GitHub Release devem apontar para o commit final de `main` após revisão e CI.
