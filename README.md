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
