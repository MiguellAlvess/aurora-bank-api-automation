# Aurora Bank API Automation

Projeto independente de automação de testes da API Aurora Bank. Nesta primeira etapa, a cobertura funcional está
restrita à disponibilidade de horário para solicitação de empréstimos, conforme a User Story AUR-153.

## Tecnologias

- Java 21
- Maven Wrapper
- Rest Assured e Rest Assured JSON Schema Validator
- TestNG
- Hamcrest
- Lombok
- Jackson Databind

## Pré-requisitos

- JDK 21 configurado
- Docker disponível para o Postgres da aplicação
- Repositório `aurora-bank-api` disponível separadamente

## Iniciar a aplicação

Execute os comandos abaixo no diretório do projeto original `aurora-bank-api`, nunca neste projeto de automação:

```bash
docker compose up -d
docker compose ps
./mvnw spring-boot:run
```

No Windows, use `mvnw.cmd spring-boot:run`. A disponibilidade pode ser confirmada em
`http://localhost:8080/actuator/health`, que deve responder `{"status":"UP"}`.

## URL base

A automação usa `http://localhost:8080` por padrão. Para outro ambiente, defina `AURORA_BASE_URL`:

```bash
AURORA_BASE_URL=http://localhost:8080 ./mvnw clean test
```

## Estrutura

```text
src/test/java/br/com/miguel/aurorabank/
├── config/       # configuração compartilhada dos testes
├── entity/       # massa de cliente
├── helpers/      # preparação de cliente, autenticação, conta e relógio
└── tests/        # testes funcionais do horário de empréstimos
src/test/resources/
├── schemas/      # JSON Schema da resposta de horário
└── testng.xml    # suíte TestNG sem paralelismo
docs/
└── test-scenarios.md
```

## Execução

Todos os testes:

```bash
./mvnw clean test
```

Uma classe específica:

```bash
./mvnw -Dtest=LoanScheduleTest test
```

No Windows, substitua `./mvnw` por `mvnw.cmd`. Os relatórios do Surefire são gerados em
`target/surefire-reports/`.

O relógio da aplicação é compartilhado. A suíte não executa em paralelo e restaura o relógio após cada teste que o
modifica. Execute os testes em uma instância local dedicada, sem outras automações concorrentes.

Os cenários implementados estão documentados em [docs/test-scenarios.md](docs/test-scenarios.md).

## Escopo atual

Esta etapa cobre os seis limites temporais da AUR-153, além da exigência de autenticação para a consulta. Cadastro,
login, abertura de conta, consulta de saldo e depósito são usados apenas como recursos de preparação; não constituem
cobertura funcional própria. Simulação, contratação, pagamento e consulta de empréstimos ficam fora desta etapa.

## Observações de contrato

- O Swagger apresenta `LocalTime` como um objeto no exemplo genérico, mas a serialização efetiva configurada pela
  aplicação representa `abertura` e `fechamento` como strings ISO locais (`08:00:00` e `19:00:00`).
- O campo `agora` é uma data e hora local de Brasília sem offset. Por isso, o schema valida o formato local, sem `Z`.
- Quando a solicitação está permitida, `mensagem` é nulo no DTO e é omitido pela configuração Jackson da aplicação.
