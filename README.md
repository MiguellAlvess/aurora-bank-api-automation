# Aurora Bank API Automation

Projeto independente de automação de testes da API Aurora Bank. O escopo atual cobre a política de crédito, a
simulação e contratação de empréstimos e a disponibilidade de horário, conforme as User Stories AUR-150 a AUR-153.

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
├── entity/       # massas de cliente, simulação e contratação
├── helpers/      # preparação de cliente, autenticação, conta, empréstimo e relógio
└── tests/        # testes de horário, simulação, contratação e política de crédito
src/test/resources/
├── schemas/      # schemas de horário, simulação, empréstimo e parcelas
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
./mvnw -Dtest=LoanSimulationTest test
./mvnw -Dtest=LoanRequestTest,LoanScheduleTest test
```

No Windows, substitua `./mvnw` por `mvnw.cmd`. Os relatórios do Surefire são gerados em
`target/surefire-reports/`.

O relógio da aplicação é compartilhado. A suíte não executa em paralelo e restaura o relógio após cada teste que o
modifica. Execute os testes em uma instância local dedicada, sem outras automações concorrentes.

Os cenários implementados estão documentados em [docs/test-scenarios.md](docs/test-scenarios.md).

## Escopo atual

O projeto cobre:

- limites temporais e autenticação da consulta de horário da AUR-153;
- cálculo independente pela Tabela Price, taxa e total da AUR-150;
- limites de valor e quantidade de parcelas;
- faixas e limites exatos de comprometimento de renda;
- comprometimento acumulado por empréstimos em andamento;
- aprovação, reprovação financeira, validações de entrada e autenticação da simulação;
- disponibilidade da simulação fora do horário comercial;
- ausência de movimentação de saldo ou criação de empréstimo após simular.
- contratação em conta corrente e poupança próprias;
- confirmação de credenciais e justificativa para valores superiores a R$ 20.000,00;
- rejeição por conta inválida, conta de outro cliente e política de crédito;
- crédito integral na conta selecionada e persistência do empréstimo;
- geração determinística do cronograma mensal, inclusive a partir do último dia do mês;
- fronteiras da janela de contratação e ausência de efeitos fora do horário.

Cadastro, login e abertura de conta são recursos de preparação, não coberturas funcionais completas desses módulos.
Pagamento, antecipação e acompanhamento completo permanecem fora do escopo atual.

## Observações de contrato

- O Swagger apresenta `LocalTime` como um objeto no exemplo genérico, mas a serialização efetiva configurada pela
  aplicação representa `abertura` e `fechamento` como strings ISO locais (`08:00:00` e `19:00:00`).
- O campo `agora` é uma data e hora local de Brasília sem offset. Por isso, o schema valida o formato local, sem `Z`.
- Quando a solicitação está permitida, `mensagem` é nulo no DTO e é omitido pela configuração Jackson da aplicação.
- A taxa mensal e o comprometimento são frações decimais: `0.022` representa 2,2% e `0.20` representa 20%.
- Nas simulações aprovadas, `motivoReprovacao` é nulo e omitido pela configuração Jackson. Nas reprovadas, é uma
  string com o motivo da política de crédito.
- A documentação do relógio cita a simulação entre as funcionalidades afetadas pelo horário, enquanto o critério de
  aceite da AUR-153 afirma que ela permanece disponível. Os testes priorizam o critério de aceite.
- A AUR-150 exige comprometimento acumulado, mas a implementação consultada compara somente a nova parcela com o
  limite de renda. O teste mantém o resultado esperado pelo requisito para evidenciar essa divergência.
- O status inicial exposto pelo contrato é `ATIVO`, representação técnica do empréstimo em andamento.
- A AUR-152 exige confirmação de senha e motivo acima de R$ 20.000,00. A implementação consultada não valida a senha
  recebida e não aplica a obrigatoriedade condicional do motivo. Os testes preservam as expectativas da User Story.
- POST `/api/emprestimos` e GET `/api/emprestimos/{id}` retornam o mesmo DTO e usam o schema compartilhado
  `loan-response-schema.json`. A lista de parcelas usa `loan-installments-schema.json`.
