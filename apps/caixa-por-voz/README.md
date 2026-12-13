# Caixa do Sebo por Voz

Laboratório acadêmico de livro-caixa de despesas operacionais fictícias, separado das compras do Sebo Digital. Não confirma pagamento nem movimenta dinheiro. O servidor escuta somente em `127.0.0.1`.

## Rodar e testar

Requer JDK 25, Gradle Wrapper 9.4.1 (SHA-256 fixado) e MySQL 8 em loopback para executar a aplicação. No PowerShell, prepare um banco **novo e descartável** e configure credenciais locais:

```powershell
$env:JAVA_HOME = 'C:\caminho\para\jdk-25'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
cmd /c 'mysql.exe -h 127.0.0.1 -u root -p < src\main\resources\db\schema-mysql.sql'
$env:CAIXA_DB_USER = 'seu-usuario-local'
$env:CAIXA_DB_PASSWORD = 'sua-senha-local'
.\gradlew.bat clean build
.\gradlew.bat bootRun
```

O script cria `caixa_sebo_demo` e falha se esse banco já existir. O schema é validado na inicialização; nenhum SQL Server do Sebo é usado. Para voz com OpenAI, defina `OPENAI_API_KEY` no ambiente e execute `.\gradlew.bat bootRun --args='--spring.profiles.active=real'`. Nenhuma chamada paga foi feita. Sem chave, o perfil `demo` mantém REST disponível e responde erro claro na rota de voz.

Para os testes sem MySQL, Docker ou credenciais:

```powershell
$env:JAVA_HOME = 'C:\caminho\para\jdk-25'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat clean build
```

## API e limites

`POST /api/despesas` recebe JSON com `descricao`, `categoria` e `valorCentavos` (centavos inteiros, de 1 a 5.000.000). Toda gravação exige `Idempotency-Key` UUID: replay igual reutiliza o recibo; a mesma chave com conteúdo diferente retorna 409. Consulte por `GET /api/despesas?categoria=EMBALAGENS`.

`POST /api/voz` recebe multipart `audio` em WAV (até 10 MiB e 60 segundos) e exige a mesma chave por requisição. “Gastei R$ 18 com embalagens” salva 1800 centavos. Ambiguidade não grava. Áudio e transcrição permanecem em memória e não vão para logs. TTS roda após o commit; se falhar, a resposta textual mantém o ID do recibo e pede para não repetir o lançamento.

O perfil `test` usa adaptadores falsos e H2; os testes cobrem REST, multipart por MockMvc e HTTP de loopback, replay concorrente e falha de síntese após commit. H2 não valida MySQL. A inspiração é o problema da [issue #13 do Sebo Digital](https://github.com/Micel357/Sebo-Digital/issues/13) e o desafio [Spring Boot/Spring AI da DIO](https://web.dio.me/lab/desenvolvendo-sua-api-inteligente-com-reconhecimento-de-fala-e-spring-boot-1/learning/68a98b5a-435c-492c-8da2-ee9ef88e1538).
