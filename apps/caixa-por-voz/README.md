# Caixa do Sebo por Voz

Módulo acadêmico autocontido para registrar despesas operacionais fictícias de um sebo. O livro-caixa é separado das compras de livros do sistema principal; não confirma pagamentos nem movimenta dinheiro. O servidor fica vinculado a `127.0.0.1`.

## Requisitos e execução local

- JDK 25 instalado e selecionado em `JAVA_HOME` (o wrapper baixa Gradle 9.4.1 com SHA-256 fixado).
- MySQL 8.0+ em loopback para executar a aplicação (validação real feita com MySQL Community Server 8.4.13); os testes usam H2 em memória e não dependem de MySQL, Docker ou chave de IA.

Em checkout limpo, instale o artefato Java 11 do núcleo apenas no repositório Maven local. Execute dentro desta pasta com JDK 11 e Maven 3.9.11 disponíveis:

```powershell
$env:JAVA_HOME = 'C:\caminho\para\jdk-11'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
Push-Location ..\..
mvn -DskipTests install
Pop-Location
```

O módulo resolve exclusivamente o grupo `com.sebo` do `%USERPROFILE%\.m2\repository` e busca as demais dependências no Maven Central. O artefato está declarado sem dependências transitivas, evitando trazer dependências de teste do núcleo.

No PowerShell, selecione seu JDK 25 e prepare um banco **local descartável novo** para a demonstração:

```powershell
$env:JAVA_HOME = 'C:\caminho\para\jdk-25'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
cmd /c 'mysql.exe -h 127.0.0.1 -u root -p < src\main\resources\db\schema-mysql.sql'
$env:CAIXA_DB_USER = 'seu-usuario-local'
$env:CAIXA_DB_PASSWORD = 'sua-senha-local'
.\gradlew.bat clean build
.\gradlew.bat bootRun
```

O script SQL cria `caixa_sebo_demo` e a tabela de despesas, e falha se o banco já existir para não reutilizá-lo silenciosamente. `ddl-auto=validate` verifica o schema; a aplicação conecta somente a `127.0.0.1` e não acessa o SQL Server do Sebo. Para rodar a voz com os adaptadores reais, configure `OPENAI_API_KEY` somente no ambiente do processo e ative o perfil `real` (que também carrega a configuração local do banco):

```powershell
$env:OPENAI_API_KEY = 'sua-chave-fornecida-localmente'
.\gradlew.bat bootRun --args='--spring.profiles.active=real'
```

O perfil `real` chama os modelos configurados de transcrição, chat e síntese. Nenhuma chamada paga foi feita para validar este módulo. O perfil `demo` desativa a autoconfiguração dos modelos externos e usa adaptadores que reportam explicitamente indisponibilidade; a rota de voz retorna `TRANSCRIPTION_FAILED` sem gravar despesa, enquanto a API REST continua disponível. O perfil `demo` não precisa de `OPENAI_API_KEY`.

### Segurança e custo local

A aplicação fica bindada a `127.0.0.1` e não implementa autenticação. Isso restringe acesso de rede no padrão, mas não impede outros processos locais de chamar a API. No perfil `real`, esses pedidos podem consumir a cota da chave configurada e o fluxo de voz pode registrar despesas no livro-caixa. Mantenha a demo local; antes de expor o serviço a outros usuários ou à rede, implemente autenticação e limites de uso/custo. Não trate `Idempotency-Key` como credencial.

Se a conexão HTTP cair depois do commit, o registro pode já estar salvo. Ao repetir o mesmo áudio e a mesma chave, o serviço transcreve e valida novamente o comando, confere seu fingerprint e procura o recibo persistido antes de chamar o chat ou a ferramenta de registro. Assim, o replay válido devolve o mesmo recibo sem nova proposta nem gravação. No perfil `real`, a transcrição ainda pode gerar uma chamada ao modelo; TTS também é executado para a resposta. Reutilizar a chave com dados diferentes retorna `409 Conflict` antes do chat.

Para executar a suíte sem MySQL ou credenciais:

Use a instalação Maven do núcleo descrita acima uma vez por checkout limpo, pois o catálogo usa esse artefato local; o banco de teste do módulo continua sendo H2.

```powershell
$env:JAVA_HOME = 'C:\caminho\para\jdk-25'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat clean build
```

## API

Toda gravação exige `Idempotency-Key` no formato UUID. Repetir a chave com os mesmos dados reaproveita o recibo e não duplica a linha; usar a mesma chave com dados diferentes retorna `409 Conflict`. O registro persiste atomicamente antes de responder. Valores REST são **centavos inteiros**, de `1` a `5000000` (R$ 0,01 a R$ 50.000,00); decimais, zero e negativos são rejeitados.

```powershell
curl.exe -X POST http://127.0.0.1:8080/api/despesas `
  -H 'Content-Type: application/json' `
  -H 'Idempotency-Key: 12ed5a54-2b1b-4cce-b9f4-5d3f955b72b3' `
  -d '{"descricao":"caixas de papel","categoria":"EMBALAGENS","valorCentavos":1800}'
curl.exe 'http://127.0.0.1:8080/api/despesas?categoria=EMBALAGENS'
curl.exe --get --data-urlencode 'titulo=Dom Casmurro' http://127.0.0.1:8080/api/catalogo
```

Categorias: `EMBALAGENS`, `TRANSPORTE`, `LIMPEZA`, `ALUGUEL`, `ENERGIA`, `AGUA`, `INTERNET`, `MANUTENCAO`, `MATERIAL_ESCRITORIO` e `OUTROS`.

Envie um áudio WAV PCM sem compressão (PCM clássico ou extensível com subtipo PCM), mono ou estéreo, de 8 a 96 kHz, com 8, 16, 24 ou 32 bits, até 10 MiB e 60 segundos. O servidor confere os campos PCM entre si antes da transcrição. O parser determinístico aceita valor numérico explícito em reais, como “Gastei R$ 18 com embalagens” (`1800` centavos) e “Gastei R$ 18,50 com embalagens” (`1850` centavos); valor por extenso ainda pede esclarecimento e não grava. Frases sem descrição, categoria ou um único valor inequívoco não gravam. Áudio e transcrição ficam apenas em memória durante a requisição e não são registrados em log. A resposta inclui o recibo persistido e áudio MP3 em Base64; se a síntese falhar depois do commit, retorna texto com o mesmo identificador e orienta a não repetir o lançamento.

```powershell
curl.exe -X POST http://127.0.0.1:8080/api/voz `
  -H 'Idempotency-Key: 3f95a203-2b21-4ca3-9c11-159f7d08e1f0' `
  -F 'audio=@C:\caminho\pedido.wav;type=audio/wav'
```

Para consultar por voz, use uma frase explícita como “Quais exemplares de Dom Casmurro?”. A ferramenta recebe um título autorizado pelo parser do servidor e retorna somente `id`, `titulo`, `autor` e `estado`. O perfil local mantém dois exemplares fictícios de `Dom Casmurro` (estados `Bom` e `Regular`) cadastrados por um funcionário fictício no `LivroService` do artefato Maven. A consulta não informa preço, reserva, disponibilidade comercial, cliente ou pagamento.

## Arquitetura e validação

`DespesaUseCases` concentra validação, idempotência e consultas; `TransacaoRegistroDespesa` grava o recibo e a chave única na mesma transação. `VoiceOrchestrator` limita e valida WAV, transcreve, rejeita ambiguidade antes da ferramenta restrita de registro, e só compõe a confirmação a partir do recibo retornado após o commit. TTS roda depois da gravação. O perfil `test` injeta adaptadores falsos e usa H2; os testes exercitam REST, multipart em MockMvc e por HTTP de loopback, replay concorrente e falha de TTS após commit. H2 não substitui validação do banco de demonstração.

Validação adicional em 13/12/2026: executei o JAR standalone no perfil `demo` contra MySQL Community Server 8.4.13, em instância portátil descartável, vinculada somente a `127.0.0.1:3317`, com o schema versionado. Via HTTP, o POST de R$ 18 retornou `201`; a repetição da mesma chave retornou `200` com o mesmo recibo; reutilizar a chave com outros dados retornou `409`; GET por categoria retornou o único registro de 1800 centavos; e o catálogo retornou dois exemplares fictícios distintos de Dom Casmurro. Um WAV PCM válido enviado por multipart retornou `502 TRANSCRIPTION_FAILED`, resultado esperado dos adapters demo sem IA: não houve chamada externa nem gravação. Após reiniciar o JAR, o mesmo ID e valor continuaram disponíveis no GET; consulta SQL confirmou uma linha. A instância MySQL e seu datadir descartável foram encerrados e removidos.

A suíte Gradle foi executada com JDK 25 e Gradle 9.4.1 (`clean build`, modo offline, com o artefato do núcleo no repositório Maven local): `BUILD SUCCESSFUL`, 16 testes, zero falhas, zero erros e zero ignorados.

Para repetir essa validação, use MySQL local novo e descartável, aplique `src/main/resources/db/schema-mysql.sql` conforme os comandos desta seção, crie um usuário local com `SELECT` e `INSERT` sobre `caixa_sebo_demo`, configure `CAIXA_DB_USER` e `CAIXA_DB_PASSWORD`, então execute `.\gradlew.bat clean build` e inicie o artefato com `java -jar build/libs/caixa-por-voz-0.1.0-SNAPSHOT.jar --spring.profiles.active=demo --server.address=127.0.0.1 --spring.datasource.url=jdbc:mysql://127.0.0.1:3317/caixa_sebo_demo`. Use os exemplos HTTP acima para POST/GET e um WAV PCM permitido para conferir a resposta explícita de transcrição indisponível. O teste automatizado com adapters falsos cobre a rota de voz bem-sucedida, mas transcrição/chat/TTS reais e o perfil `real` não foram validados. O catálogo chama `LivroService.buscarTodosPorTitulo` do artefato `com.sebo:sebo-digital-testes:1.1.0`; as classes do núcleo não foram copiadas.

Este recorte foi inspirado no problema descrito na issue [#13 do Sebo Digital](https://github.com/Micel357/Sebo-Digital/issues/13) e no desafio [Desenvolvendo sua API Inteligente com reconhecimento de fala e Spring Boot — DIO](https://web.dio.me/lab/desenvolvendo-sua-api-inteligente-com-reconhecimento-de-fala-e-spring-boot-1/learning/68a98b5a-435c-492c-8da2-ee9ef88e1538). O roteiro de Spring AI também consulta o material [05-spring-ai da DIO](https://github.com/digitalinnovationone/dio-spring-boot-learning-track/tree/main/05-spring-ai). O núcleo Java 11/Maven é consumido como artefato local, sem alterar o projeto principal ou publicar pacote.

### Build reproduzível em checkout limpo

O módulo precisa primeiro do artefato Java 11 do núcleo no repositório Maven que será passado a Gradle. Maven e os JDKs não são incluídos no checkout; use Maven 3.9.11, JDK 11 para o núcleo e JDK 25 para o módulo. Os comandos abaixo usam um repositório Maven isolado e não dependem de um JAR versionado.

PowerShell, a partir da raiz do repositório:

```powershell
$MAVEN_REPO = Join-Path $env:TEMP 'sebo-m2-caixa-voz'
$env:JAVA_HOME = 'C:\caminho\para\jdk-11'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn --batch-mode --no-transfer-progress "-Dmaven.repo.local=$MAVEN_REPO" clean install -DskipTests

$env:JAVA_HOME = 'C:\caminho\para\jdk-25'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
Push-Location apps\caixa-por-voz
.\gradlew.bat --no-daemon --console=plain "-PseboMavenRepository=$MAVEN_REPO" clean build
Pop-Location
```

POSIX shell, a partir da raiz do repositório:

```sh
MAVEN_REPO="$(mktemp -d)"
export JAVA_HOME=/caminho/para/jdk-11
export PATH="$JAVA_HOME/bin:$PATH"
mvn --batch-mode --no-transfer-progress "-Dmaven.repo.local=$MAVEN_REPO" clean install -DskipTests

export JAVA_HOME=/caminho/para/jdk-25
export PATH="$JAVA_HOME/bin:$PATH"
cd apps/caixa-por-voz
./gradlew --no-daemon --console=plain "-PseboMavenRepository=$MAVEN_REPO" clean build
```

O workflow existente da raiz testa apenas Maven/Java 11 e não valida o módulo Gradle. A sequência acima executa manualmente a verificação do módulo.

Validação desta correção: a suíte do módulo passou em Windows com JDK 25 e Gradle 9.4.1: clean build, 29 testes, zero falhas, erros ou ignorados. O núcleo Java 11/Maven 3.9.11 passou mvn --offline --batch-mode --no-transfer-progress "-Dmaven.repo.local=<repositório isolado>" clean verify em cópia limpa de pom.xml e src: 62 testes, zero falhas/erros e dois testes SQL Server opt-in ignorados. A tentativa equivalente no worktree não concluiu porque mvn clean não conseguiu excluir um arquivo ocupado dentro de target; o resultado citado é da cópia isolada. ProfileConfigDataBootstrapTest carrega o ConfigData real via bootstrap Spring Boot para real explícito e para o perfil padrão demo, com H2 isolado, chave fictícia e servidor HTTP local em 127.0.0.1. No perfil real verifica os três seletores openai, os beans de STT/chat/TTS, os adapters contra os endpoints locais simulados, o catálogo fictício e um callback real de tool calling do ChatClient que apenas captura uma proposta em memória; não há gravação no banco nem chamada à OpenAI. O perfil padrão verifica os seletores none e adapters demo. A mesma regressão falhou em cópia temporária com o antigo spring.profiles.group.real=demo por ausência do bean TranscriptionModel, e passou com esta configuração. RealAiConfigurationTest continua verificando isoladamente o encaminhamento de WAV, ferramenta e áudio por mocks. A falha de TTS após commit e o recibo canônico continuam cobertos por testes REST com adapters falsos. WSL/Linux e OpenAI real não foram usados nem validados. O workflow separado .github/workflows/caixa-por-voz.yml testa Java 11/Maven e Java 25/Gradle; o workflow Maven da raiz permanece inalterado.
