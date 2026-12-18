# Aurora Bank API Automation

Projeto independente de automação de testes da API Aurora Bank. O escopo cobre o módulo de empréstimos das User
Stories AUR-150 a AUR-156: política de crédito, simulação, contratação, horário, pagamento, antecipação e consultas.

## Objetivo

Validar os contratos e as regras de negócio do módulo de empréstimos com cenários independentes, dados exclusivos,
cálculos financeiros próprios, autorização entre clientes e JSON Schema Validation.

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
src/main/java/br/com/miguelalves/aurora_bank_api_automation/
├── entity/                 # massas de cliente, simulação e contratação
├── helpers/                # preparação de dados, relógio e cálculos financeiros independentes
└── requestSpecification/   # configuração HTTP compartilhada
src/test/java/br/com/miguelalves/aurora_bank_api_automation/
├── config/                 # ciclo de vida e contexto compartilhado dos testes
└── tests/                  # testes funcionais das User Stories AUR-150 a AUR-156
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
./mvnw -Dtest=InstallmentPaymentTest,InstallmentPrepaymentTest test
./mvnw -Dtest=LoanListTest,LoanSearchTest,InstallmentListTest test
```

No Windows, substitua `./mvnw` por `mvnw.cmd`. Os relatórios do Surefire são gerados em
`target/surefire-reports/`.

O relógio da aplicação é compartilhado. A suíte não executa em paralelo e restaura o relógio após cada teste que o
modifica. Execute os testes em uma instância local dedicada, sem outras automações concorrentes.

Os cenários implementados estão documentados em [docs/test-scenarios.md](docs/test-scenarios.md).

## Cenários automatizados

### Disponibilidade de horário

| User Story | Cenário | Resultado esperado |
|---|---|---|
| AUR-153 | 07:59:59 | Solicitação bloqueada antes da abertura |
| AUR-153 | 08:00:00 e 08:00:01 | Solicitação permitida a partir da abertura |
| AUR-153 | 12:00:00 e 18:59:59 | Solicitação permitida durante o expediente |
| AUR-153 | 19:00:00, 19:00:01 e 20:00:00 | Solicitação bloqueada no fechamento e depois dele |
| AUR-153 | Consulta sem token ou com token inválido | HTTP 401 |

### Simulação de empréstimos

| User Story | Cenário | Resultado esperado |
|---|---|---|
| AUR-151 | Simulação aprovada e reprovada | HTTP 200 com decisão e dados financeiros coerentes |
| AUR-151 | Campos ausentes, nulos ou incompatíveis | HTTP 400 com erro correspondente |
| AUR-151 | Simulação às 07:59:59 e 20:00:00 | Permanece disponível fora da janela de contratação |
| AUR-151 | Simulação aprovada ou reprovada | Não cria empréstimo nem altera saldo |
| AUR-151 | Sem token ou com token inválido | HTTP 401 |

### Política de crédito

| User Story | Cenário | Resultado esperado |
|---|---|---|
| AUR-150 | R$ 1.000,00/1x; R$ 10.000,00/12x; R$ 20.000,00/24x; R$ 100.000,00/48x | Parcela Price e total calculados independentemente |
| AUR-150 | Valores de R$ 999,99 a R$ 100.000,01 | Aceitação somente entre R$ 1.000,00 e R$ 100.000,00 |
| AUR-150 | Quantidades 0, 1, 2, 47, 48 e 49 | Aceitação somente entre 1 e 48 parcelas |
| AUR-150 | Rendas de R$ 5.000,00 a R$ 20.000,00 | Limite de 20% até R$ 15.000,00 e 50% acima desse valor |
| AUR-150 | Parcela abaixo, igual e um centavo acima do limite | Igualdade aceita e excesso recusado |
| AUR-150 | Cliente com empréstimo ativo | Parcelas existentes consideradas no comprometimento acumulado |

### Contratação de empréstimos

| User Story | Cenário | Resultado esperado |
|---|---|---|
| AUR-152 | R$ 10.000,00 em conta corrente própria | Empréstimo `ATIVO` e crédito integral na conta |
| AUR-152 | R$ 20.000,00 sem motivo | Contratação permitida no limite |
| AUR-152 | R$ 20.000,01 e R$ 25.000,00 com motivo | Contratação permitida com justificativa persistida |
| AUR-152 | Valor acima de R$ 20.000,00 sem motivo ou com motivo vazio | HTTP 422, sem crédito ou registro |
| AUR-152 | Política de crédito reprovada | HTTP 422, sem crédito ou registro |

### Validação de credenciais

| User Story | Cenário | Resultado esperado |
|---|---|---|
| AUR-152 | E-mail incorreto ou pertencente a outro cliente | HTTP 422 sem efeitos financeiros |
| AUR-152 | Senha incorreta ou ausente | HTTP 422 sem efeitos financeiros |
| AUR-152 | E-mail ausente | HTTP 400 com erro no campo `email` |

### Validação da conta de destino

| User Story | Cenário | Resultado esperado |
|---|---|---|
| AUR-152 | Conta corrente ou poupança própria e ativa | Contratação permitida na conta selecionada |
| AUR-152 | Conta inexistente | HTTP 404 sem crédito |
| AUR-152 | Conta pertencente a outro cliente | HTTP 403 sem crédito na conta alheia |

### Geração de parcelas

| User Story | Cenário | Resultado esperado |
|---|---|---|
| AUR-152 | Contratação em 31/01/2027, em três parcelas | Vencimentos em 28/02, 31/03 e 30/04 |
| AUR-152 | Cronograma recém-criado | Numeração sequencial, valores Price e parcelas em aberto |

### Integridade financeira

| User Story | Cenário | Resultado esperado |
|---|---|---|
| AUR-151 | Simulação aprovada ou reprovada | Saldo e quantidade de empréstimos permanecem inalterados |
| AUR-152 | Contratação aprovada | Saldo final igual ao saldo inicial mais o valor contratado |
| AUR-152/AUR-153 | Contratação recusada por regra, conta, credencial ou horário | Nenhum crédito ou empréstimo criado |

### Pagamento de parcelas — AUR-154

| User Story | Cenário | Resultado esperado |
|---|---|---|
| AUR-154 | Pagamento no vencimento e após o vencimento | Valor contratado debitado, sem antecipação |
| AUR-154 | Saldo um centavo acima ou exatamente igual à parcela | Pagamento permitido |
| AUR-154 | Saldo um centavo abaixo da parcela | HTTP 422, sem débito ou alteração da parcela |
| AUR-154 | Segunda tentativa sobre parcela paga | HTTP 422 e ausência de segundo débito |
| AUR-154 | Conta de recebimento ou outra conta própria | Pagamento permitido com conta ativa |
| AUR-154 | Conta inexistente ou de outro cliente | Operação recusada sem débito |
| AUR-154 | Empréstimo ou parcela inexistente e empréstimo alheio | Operação recusada sem efeitos financeiros |
| AUR-154 | Sem token ou com token inválido | HTTP 401 |
| AUR-154 | Pagamento às 20h | Disponível fora da janela de contratação |
| AUR-154 | Pagamento de todas as parcelas | Empréstimo passa de `ATIVO` para `QUITADO` |

### Antecipação de parcelas — AUR-155

| User Story | Cenário | Resultado esperado |
|---|---|---|
| AUR-155 | Antecipação em um, dois e três meses | Desconto calculado por `parcela / (1 + 0,022)^meses` |
| AUR-155 | Menos de um mês até o vencimento | Pagamento normal, sem desconto de antecipação |
| AUR-155 | Exatamente um mês até o vencimento | Parcela identificada como antecipada |
| AUR-155 | Saldo igual ao valor com desconto | Antecipação permitida mesmo abaixo do valor original |
| AUR-155 | Saldo um centavo abaixo do valor com desconto | HTTP 422 sem débito ou antecipação indevida |
| AUR-155 | Segunda tentativa sobre parcela antecipada | HTTP 422, preservando valor e data originais |
| AUR-150/AUR-154 | Simulação antes e depois da quitação | Quitação libera o comprometimento de renda |

### Acompanhamento de empréstimos — AUR-156

| Endpoint | Cenário | Resultado esperado |
|---|---|---|
| `GET /api/emprestimos` | Cliente sem empréstimos | HTTP 200, array vazio e schema válido |
| `GET /api/emprestimos` | Um ou vários empréstimos | Dados preparados retornados do mais recente para o mais antigo |
| `GET /api/emprestimos` | Dois clientes com empréstimos próprios | Cada cliente visualiza somente os próprios registros |
| `GET /api/emprestimos/{id}` | Empréstimo ativo, parcialmente pago ou quitado | Detalhe representa corretamente o estado e a quantidade paga |
| `GET /api/emprestimos/{id}` | ID inexistente ou empréstimo alheio | HTTP 404 ou 403, respectivamente |
| Lista e detalhe | Mesmo empréstimo | Valor, parcelas, status e quantidade paga permanecem consistentes |
| `GET /api/emprestimos/{id}/parcelas` | Cronograma com três parcelas | Numeração, vencimentos, valores e estados corretos |
| Filtro `pagas=true` | Parcela normal e antecipada pagas | Retorna somente ambas as parcelas pagas |
| Filtro `pagas=false` | Parcela em aberto ou empréstimo quitado | Retorna somente abertas ou array vazio após quitação |
| Parcelas pagas | Pagamento normal e antecipação | Data, valor efetivo e indicador de antecipação corretos |
| Parcelas em aberto | Vencimento atual, vencido e futuro | Valor atual e tipo `PAGAMENTO` ou `ANTECIPACAO` corretos |
| Consultas GET | Antes e depois das consultas | Saldo, parcelas, status e quantidade de empréstimos inalterados |
| Três endpoints de consulta | Sem token, token inválido ou fora do horário | Autenticação obrigatória; consultas autenticadas disponíveis às 20h |

### Schema Validation

| User Story | Cenário | Resultado esperado |
|---|---|---|
| AUR-153 | Resposta de disponibilidade | Estrutura compatível com `loan-schedule-schema.json` |
| AUR-151 | Resposta de simulação | Estrutura compatível com `loan-simulation-schema.json` |
| AUR-152 | Contratação e detalhe | Estrutura compartilhada de `loan-response-schema.json` |
| AUR-151/AUR-152/AUR-156 | Lista de empréstimos | Array validado por `loan-list-schema.json`, com `$ref` para o schema do item |
| AUR-152/AUR-156 | Lista de parcelas com ou sem filtro | Array validado por `loan-installments-schema.json` |
| AUR-154/AUR-155 | Parcela aberta ou paga | Estrutura compartilhada de `installment-schema.json` |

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
- pagamento normal, validação de saldo, duplicidade e quitação;
- antecipação de um a três meses, desconto financeiro e persistência;
- integração entre quitação e comprometimento de renda;
- listagem e detalhe de empréstimos ativos, parcialmente pagos e quitados;
- ordenação, isolamento entre clientes, filtros de parcelas e valores atuais para pagamento;
- integridade das consultas e disponibilidade fora do horário comercial.

Cadastro, login e abertura de conta são recursos de preparação, não coberturas funcionais completas desses módulos.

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
- GET `/api/emprestimos` utiliza `loan-list-schema.json`, cujo item referencia `loan-response-schema.json`.
- Respostas de pagamento normal e antecipação usam o mesmo `installment-schema.json`; a listagem de parcelas
  referencia esse schema para evitar duplicação.
- Os três endpoints da AUR-156 retornam arrays ou objetos diretamente, sem objeto externo de paginação.
- A implementação ordena a listagem por ID decrescente. O teste controla as datas e exige a ordem cronológica
  definida pela User Story, sem reordenar a resposta.

## Limitações conhecidas

- A API não oferece exclusão de clientes, contas ou empréstimos. O isolamento é feito com clientes exclusivos.
- Não existe endpoint público para preparar contas bloqueadas ou encerradas.
- O relógio é global e compartilhado; por isso a suíte é sequencial e o restaura após cada teste que o altera.
- A implementação consultada não soma empréstimos ativos no comprometimento, não valida a senha da contratação e não
  exige motivo acima de R$ 20.000,00. As expectativas continuam fundamentadas nas User Stories.
- O pagamento normal é recalculado pela implementação com taxa de 4,4%, embora a AUR-154 determine o débito do valor
  contratado a 2,2%. Os testes preservam o valor previsto no contrato.
- A API estava indisponível em `localhost:8080` durante a implementação da AUR-156. A compilação foi validada, mas os
  resultados funcionais desta etapa não são apresentados como aprovados. A execução final descobriu 136 casos:
  126 falharam por conexão recusada e 10 foram ignorados após falhas de preparação.
