# Dados e persistência

Este guia descreve onde os dados do núcleo e do Caixa por Voz ficam armazenados. Não há base recuperada nem dados de produção incluídos neste repositório.

## Núcleo Sebo Digital — dados em memória

O núcleo não persiste todas as entidades em banco. Funcionários, livros e compras ficam nas estruturas em memória de `FuncionarioService`, `LivroService` e `CompraService`; os registros se perdem quando o processo ou as instâncias desses serviços são recriados. O repositório padrão de clientes também é `InMemoryClienteRepository`.

Há um adaptador JDBC SQL Server opcional **somente para clientes**, composto por `SqlServerConfiguration`. Os scripts [000_create_database.sql](../database/sqlserver/000_create_database.sql) e [001_create_clientes.sql](../database/sqlserver/001_create_clientes.sql) criam, respectivamente, o banco `SeboDigital` e a tabela `dbo.Clientes`. Esses scripts definem schema; não contêm nem recuperam registros. Consulte o [guia de configuração](../config/README.md) antes de configurar a conexão.

## Caixa por Voz — livro-caixa MySQL separado

O módulo [Caixa por Voz](../apps/caixa-por-voz/README.md) persiste despesas operacionais fictícias no MySQL local `caixa_sebo_demo`, tabela `operational_expenses`. O [schema versionado](../apps/caixa-por-voz/src/main/resources/db/schema-mysql.sql) define campos de descrição, categoria, valor inteiro em centavos, chave e fingerprint de idempotência e horário de criação. Essa tabela pertence ao livro-caixa; não é o cadastro de compras de livros e não representa pagamento ou movimentação financeira.

O áudio e a transcrição são mantidos apenas em memória durante a requisição, sem persistência em arquivo ou no banco. O catálogo consultado pelo módulo também é uma fixture em memória, composta por dois exemplares fictícios de Dom Casmurro registrados pelo `LivroService`; não é um acervo MySQL nem um estoque comercial.

## Banco dos testes

O perfil `test` do módulo usa H2 em memória no modo de compatibilidade MySQL, com `create-drop`; ele não grava no MySQL local e não demonstra, por si só, validação contra MySQL. Veja [application-test.properties](../apps/caixa-por-voz/src/main/resources/application-test.properties) e a configuração de testes no [build.gradle](../apps/caixa-por-voz/build.gradle).

## Referência legada

A pasta `data/` não é importada pelo runtime atual. [livros-teste-legado.csv](livros-teste-legado.csv) preserva quatro exemplos associados a testes antigos de `LivroService`; não é um catálogo, dump de banco ou conjunto de registros de produção. A origem e as limitações estão em [LEGADO.md](LEGADO.md). Para a configuração histórica, consulte também [config/LEGADO.md](../config/LEGADO.md).
