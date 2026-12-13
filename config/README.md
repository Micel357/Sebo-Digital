# Configuração

Este guia separa as configurações do núcleo Java/Maven das do módulo independente Caixa por Voz. Os dois usam builds, runtimes, bancos e variáveis de ambiente distintos.

## Núcleo Sebo Digital — Java 11 e Maven

O build da raiz é [Maven com Java 11](../pom.xml). A persistência SQL Server opcional está implementada somente para clientes: por padrão, `ClienteService` usa `InMemoryClienteRepository`; para JDBC, o código compõe `SqlServerClienteRepository` por `SqlServerConfiguration.clienteServiceFromEnvironment()`.

A configuração de JDBC lê exatamente estas variáveis de ambiente: `SEBO_DB_URL`, `SEBO_DB_USER` e `SEBO_DB_PASSWORD`. O arquivo [.env.example](../.env.example) contém apenas valores ilustrativos e o marcador `CHANGE_ME`; não é carregado automaticamente pelo Java ou pelo Maven. Defina os valores no ambiente do processo ou na configuração de execução da IDE e mantenha credenciais reais fora do Git.

Os scripts de referência para o SQL Server são [000_create_database.sql](../database/sqlserver/000_create_database.sql), que cria `SeboDigital`, e [001_create_clientes.sql](../database/sqlserver/001_create_clientes.sql), que cria `dbo.Clientes`. O restante do núcleo — funcionários, livros e compras — continua em memória.

## Caixa por Voz — Java 25, Gradle e Spring Boot

O Caixa por Voz é um módulo separado em [apps/caixa-por-voz](../apps/caixa-por-voz/README.md), com Gradle Wrapper próprio e toolchain Java 25. Ele não altera o build Maven/Java 11 do núcleo.

As [propriedades comuns](../apps/caixa-por-voz/src/main/resources/application.properties) vinculam o servidor a `127.0.0.1`, escolhem `demo` como perfil padrão e apontam a persistência de despesas para MySQL local em `127.0.0.1:3306/caixa_sebo_demo`. Configure `CAIXA_DB_USER` e `CAIXA_DB_PASSWORD` no ambiente do processo. O [schema versionado](../apps/caixa-por-voz/src/main/resources/db/schema-mysql.sql) cria o banco e a tabela próprios do livro-caixa; aplique-o apenas a uma instância local nova e descartável. Essas variáveis e esse schema não configuram o SQL Server do núcleo.

### Perfis

- **demo** é o padrão. [Desativa os seletores de modelos](../apps/caixa-por-voz/src/main/resources/application-demo.properties) e usa adapters que informam indisponibilidade. A transcrição de áudio não é real: a rota de voz retorna falha de transcrição sem gravar uma despesa. A API REST de despesas continua disponível. Este perfil não exige `OPENAI_API_KEY`.
- **real** é opt-in, ativado com `--spring.profiles.active=real`. [Seleciona os modelos OpenAI](../apps/caixa-por-voz/src/main/resources/application-real.properties) para chat, transcrição e síntese e lê `OPENAI_API_KEY` do ambiente. As chamadas reais podem consumir a cota e gerar custos; nenhum segredo deve ser colocado em arquivos versionados. O perfil mantém a configuração MySQL comum e o bind local.
- **test** aponta para H2 em memória, com modo de compatibilidade MySQL e ciclo de vida temporário. O Gradle ativa esse perfil durante os testes; ele não requer MySQL nem chave de IA. Veja [application-test.properties](../apps/caixa-por-voz/src/main/resources/application-test.properties) e [build.gradle](../apps/caixa-por-voz/build.gradle).

Os comandos completos de instalação do artefato local do núcleo, execução, testes e configuração de MySQL estão no [README do Caixa por Voz](../apps/caixa-por-voz/README.md).

## Referência legada

A configuração do pacote acadêmico anterior está preservada apenas para consulta em [LEGADO.md](LEGADO.md) e [pom-legado.xml](pom-legado.xml). Ela não é carregada pelo projeto atual.
