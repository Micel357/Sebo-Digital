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
- [ ] Validar em SQL Server descartável com dados fictícios o schema e a ida/volta de cadastro, busca, atualização e remoção de cliente; se indisponível, registrar a lacuna explicitamente na decisão de release.
- [ ] Executar `SqlServerClienteRoundTripIntegrationTest` no banco local descartável identificado. Neste ambiente, não há WSL instalado nem Docker, Podman, SqlLocalDB, sqlcmd, serviço MSSQL ou variáveis de conexão; o teste permanece opt-in e não foi executado contra um servidor real.
- [ ] Decidir se o valor informado na compra é aceitável para a release; o modelo de livro ainda não define preço autoritativo para conferência.
- [ ] Auditar CPFs legados inválidos antes de ativar a validação, sem migração ou exclusão automática.
- [ ] Conferir README e CHANGELOG contra o SHA final e aprovar estas notas.
- [ ] Só depois, criar a tag anotada `v1.1.0` apontando exatamente ao SHA final de `main`, publicar a GitHub Release e verificar tag, assets e notas.
- [ ] Fechar cada issue apenas com evidência da correção integrada e validada.
