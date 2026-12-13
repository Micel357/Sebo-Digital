# v1.1.0 — notas e checklist de preparação

**Estado:** rascunho local. Última release publicada: `v1.0.0`. O `pom.xml` já declara `1.1.0`, mas a versão ainda não foi publicada.

## Notas propostas

- Serviços Java 11 com persistência de clientes em memória ou SQL Server via JDBC; demais serviços continuam em memória.
- Suíte JUnit 5, Mockito e Cucumber, validada por Maven e CI de pull requests.
- CPF com formato e dígitos verificadores válidos, sem normalização permissiva; cadastros legados inválidos exigem auditoria antes do rollout.
- Funcionários e exemplares com IDs estáveis; títulos repetidos coexistem e resoluções ambíguas exigem ID.
- Compras são cadastradas como pendentes e só ficam pagas após confirmação por estratégia simulada Pix ou dinheiro. Nenhum pagamento real é processado.

## Antes de publicar

- [ ] Aprovar o diff final das issues #12, #13 e #14, incluindo revisão de segurança e compatibilidade.
- [ ] Integrar em `main` e confirmar CI verde no **SHA final de `main`** com `mvn clean verify` em Java 11.
- [x] Validar o schema versionado e a ida/volta de cliente fictício em SQL Server descartável, sem dados reais. Evidência independente no código de `dc11d79`: SQL Server 2022 Developer 16.0.4315.2 em ambiente cloud efêmero, limitado a `127.0.0.1`; scripts `000`/`001` aplicados, banco de teste com nome exclusivo; Corretto Java 11.0.33.1 e driver `13.6.2.jre11`. `SqlServerConnectionIntegrationTest` e `SqlServerClienteRoundTripIntegrationTest`: 2/2 aprovados, zero ignorados. A ida/volta cobriu cadastro, busca com e sem máscara, atualização, duplicidade sem sobrescrita e remoção.
- [x] Executar Maven 3.9.11 `clean verify` integral com **ambos** os testes SQL opt-in habilitados no mesmo ambiente descartável, no snapshot de código `dc11d79` (desde então, apenas documentação mudou). Corretto Java 11, SQL Server 2022 Developer 16.0.4315.2 em loopback e JavaAgent Byte Buddy 1.14.12 via `argLine`: **BUILD SUCCESS**, 59 testes, 0 falhas, 0 erros, 0 ignorados; JAR empacotado. Esta execução não substitui CI verde no SHA final de `main`.
- [ ] Decidir se o valor informado na compra é aceitável para a release; o modelo de livro ainda não define preço autoritativo para conferência.
- [ ] Auditar CPFs legados inválidos antes de ativar a validação, sem migração ou exclusão automática.
- [ ] Conferir README e CHANGELOG contra o SHA final e aprovar estas notas.
- [ ] Só depois, criar a tag anotada `v1.1.0` apontando exatamente ao SHA final de `main`, publicar a GitHub Release e verificar tag, assets e notas.
- [ ] Fechar cada issue apenas com evidência da correção integrada e validada.
