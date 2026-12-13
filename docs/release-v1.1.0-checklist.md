# v1.1.0 — notas de release e checklist

**Versão do código:** `1.1.0` (conforme `pom.xml`). **Disponibilidade pública:** confirme na [página Releases](https://github.com/Micel357/Sebo-Digital/releases).

Estas notas descrevem uma release acadêmica e seus critérios de publicação; não afirmam que ela já foi publicada.

## Notas propostas

- Serviços Java 11 com persistência de clientes em memória ou SQL Server via JDBC; demais serviços continuam em memória.
- Suíte JUnit 5, Mockito e Cucumber, validada por Maven e CI de pull requests.
- CPF com formato e dígitos verificadores válidos, sem normalização permissiva; a auditoria de CPFs legados é requisito antes do rollout em banco existente.
- Funcionários e exemplares com IDs estáveis; títulos repetidos coexistem e resoluções ambíguas exigem ID.
- Compras e vendas ficam em memória. Pix e dinheiro são estratégias simuladas, sem processamento real; usam o total informado na compra, pois `Livro` não tem preço autoritativo para conferência.

## Critérios de publicação

- [ ] Aprovar o diff final das issues #12, #13 e #14, incluindo revisão de segurança e compatibilidade.
- [ ] Integrar em `main` e confirmar CI verde no **SHA final de `main`** com `mvn clean verify` em Java 11.
- [x] Validar o schema versionado e a ida/volta de cliente fictício em SQL Server descartável, sem dados reais. Evidência independente no código de `dc11d79`: SQL Server 2022 Developer 16.0.4315.2 em ambiente cloud efêmero, limitado a `127.0.0.1`; scripts `000`/`001` aplicados, banco de teste com nome exclusivo; Corretto Java 11.0.33.1 e driver `13.6.2.jre11`. `SqlServerConnectionIntegrationTest` e `SqlServerClienteRoundTripIntegrationTest`: 2/2 aprovados, zero ignorados. A ida/volta cobriu cadastro, busca com e sem máscara, atualização, duplicidade sem sobrescrita e remoção.
- [x] Executar Maven 3.9.11 `clean verify` integral com **ambos** os testes SQL opt-in habilitados no snapshot de código `dc11d79`. Corretto Java 11, SQL Server 2022 Developer 16.0.4315.2 em loopback e JavaAgent Byte Buddy 1.14.12 via `argLine`: **BUILD SUCCESS**, 59 testes, 0 falhas, 0 erros, 0 ignorados; JAR empacotado. Commits de código posteriores não foram cobertos por essa execução SQL; ela não substitui validação no SHA final de `main`.
- [x] No snapshot de código `e706fd6` (patch de reentrada Strategy), Maven 3.9.11 `clean verify` em Java 11: **BUILD SUCCESS**, 62 testes, 0 falhas, 0 erros, 2 ignorados (testes SQL opt-in). A validação SQL real acima continua vinculada ao snapshot `dc11d79`.
- [x] Execução independente de Maven 3.9.11 `clean verify` no snapshot de código identificado como `e706fd6` (a correspondência byte a byte do material executado ainda será confirmada), Java 11, SQL Server 2022 Developer 16.0.4315.2 em loopback, ambos os testes JDBC opt-in habilitados e JavaAgent Byte Buddy via `argLine`: **BUILD SUCCESS**, 62 testes, 0 falhas, 0 erros, 0 ignorados. Evidência de validação local; não representa validação em produção.
- [ ] Decidir se o valor informado na compra é aceitável para a release; o modelo de livro ainda não define preço autoritativo para conferência.
- [ ] Antes do rollout da validação em banco existente, auditar CPFs legados inválidos para revisão; nenhuma auditoria de dados de produção foi executada. Isso não é necessário para um banco descartável, novo e vazio. Não fazer migração nem exclusão automática.
- [ ] Conferir README e CHANGELOG contra o SHA final e aprovar estas notas.
- [ ] Só depois, criar a tag anotada `v1.1.0` apontando exatamente ao SHA final de `main`, publicar a GitHub Release e verificar tag, assets e notas.
- [ ] Fechar cada issue apenas com evidência da correção integrada e validada.
