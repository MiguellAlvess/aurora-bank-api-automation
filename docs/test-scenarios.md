# Cenários de teste

Os cenários abaixo cobrem somente o endpoint `GET /api/emprestimos/horario` da User Story AUR-153.

| ID | User Story | Cenário | Precondição | Entrada | Resultado esperado | Status HTTP | Método automatizado |
|---|---|---|---|---|---|---|---|
| AUR-153-01 | AUR-153 | Antes da abertura | Cliente autenticado e relógio controlado | 07:59:59 | `permitido=false`, janela 08:00–19:00 e mensagem de bloqueio | 200 | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-153-02 | AUR-153 | Horário exato de abertura | Cliente autenticado e relógio controlado | 08:00:00 | `permitido=true`, janela 08:00–19:00 e mensagem ausente | 200 | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-153-03 | AUR-153 | Durante o expediente | Cliente autenticado e relógio controlado | 12:00:00 | `permitido=true`, janela 08:00–19:00 e mensagem ausente | 200 | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-153-04 | AUR-153 | Último segundo permitido | Cliente autenticado e relógio controlado | 18:59:59 | `permitido=true`, janela 08:00–19:00 e mensagem ausente | 200 | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-153-05 | AUR-153 | Horário exato de fechamento | Cliente autenticado e relógio controlado | 19:00:00 | `permitido=false`, janela 08:00–19:00 e mensagem de bloqueio | 200 | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-153-06 | AUR-153 | Após o fechamento | Cliente autenticado e relógio controlado | 20:00:00 | `permitido=false`, janela 08:00–19:00 e mensagem de bloqueio | 200 | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-153-07 | AUR-153 | Consulta sem token | Nenhum cabeçalho de autenticação | Sem token | Requisição rejeitada com mensagem de autenticação necessária | 401 | `shouldRejectRequestWithoutToken` |
| AUR-153-08 | AUR-153 | Consulta com token inválido | Cabeçalho de autenticação presente | `Bearer invalid-token` | Requisição rejeitada com mensagem de autenticação necessária | 401 | `shouldRejectRequestWithInvalidToken` |

Em todos os casos de sucesso HTTP 200, o teste também valida o JSON Schema e a coerência de `agora` com o relógio
fixado. O relógio é restaurado ao final de cada cenário parametrizado.

## Etapa 2 — Política de crédito e simulação

| ID | User Story | Cenário | Precondição | Entrada | Resultado esperado | Status HTTP | Método automatizado |
|---|---|---|---|---|---|---|---|
| AUR-151-09 | AUR-151 | Simulação aprovada | Cliente com renda de R$ 10.000,00 | R$ 10.000,00 em 12x | Aprovação; parcela R$ 957,25; total R$ 11.487,00; taxa 0,022; limite R$ 2.000,00 | 200 | `shouldApproveLoanSimulation` |
| AUR-151-10 | AUR-150/AUR-151 | Reprovação financeira | Cliente com renda de R$ 5.000,00 | R$ 10.000,00 em 12x | Reprovação com motivo de comprometimento acima de 20%; demais dados financeiros presentes | 200 | `shouldRejectSimulationWhenIncomeLimitIsExceeded` |
| AUR-150-11 | AUR-150 | Tabela Price | Cliente com renda de R$ 1.000.000,00 | R$ 1.000,00/1x; R$ 10.000,00/12x; R$ 20.000,00/24x; R$ 100.000,00/48x | Parcela e total iguais ao cálculo independente | 200 | `shouldCalculateInstallmentsUsingPriceTable` |
| AUR-150-12 | AUR-150 | Fronteiras válidas de valor | Cliente com renda de R$ 1.000.000,00 | R$ 1.000,00; R$ 1.000,01; R$ 99.999,99; R$ 100.000,00 em 48x | Valores aceitos e refletidos na resposta | 200 | `shouldAcceptValidLoanAmountBoundaries` |
| AUR-150-13 | AUR-150 | Valores inválidos | Cliente autenticado | R$ 999,99; R$ 100.000,01; zero; -R$ 0,01 | Validação do limite mínimo ou máximo no campo `valor` | 400 | `shouldRejectInvalidLoanAmount` |
| AUR-150-14 | AUR-150 | Fronteiras válidas de parcelas | Cliente com renda de R$ 1.000.000,00 | 1, 2, 47 e 48 parcelas para R$ 1.000,00 | Quantidades aceitas e refletidas na resposta | 200 | `shouldAcceptValidInstallmentBoundaries` |
| AUR-150-15 | AUR-150 | Quantidades inválidas de parcelas | Cliente autenticado | 0 e 49 parcelas | Validação dos limites no campo `parcelas` | 400 | `shouldRejectInvalidInstallmentCount` |
| AUR-150-16 | AUR-150 | Faixas de comprometimento | Clientes sem empréstimos | Rendas R$ 5.000,00; R$ 14.999,99; R$ 15.000,00; R$ 15.000,01; R$ 20.000,00 | Percentual 0,20 até R$ 15.000,00 e 0,50 acima; `parcelaMaxima` coerente | 200 | `shouldApplyCorrectIncomeCommitmentLimit` |
| AUR-150-17 | AUR-150 | Transição da faixa de renda | Clientes exclusivos | Mesma simulação de R$ 60.000,00/24x para rendas R$ 15.000,00 e R$ 15.000,01 | Reprovada na faixa de 20% e aprovada na faixa de 50% | 200 | `shouldChangeApprovalOnlyAboveHighIncomeThreshold` |
| AUR-150-18 | AUR-150 | Limite exato por centavo | Clientes sem empréstimos | Rendas R$ 5.110,05; R$ 5.110,00; R$ 5.109,95 para R$ 1.000,00/1x | Aprovada abaixo e no limite de R$ 1.022,00; reprovada um centavo acima | 200 | `shouldRespectExactCommitmentLimit` |
| AUR-150-19 | AUR-150 | Comprometimento acumulado | Cliente exclusivo, com ou sem empréstimo ativo de R$ 1.000,00/1x | Nova simulação de R$ 1.000,00/1x; rendas R$ 5.110,00, R$ 10.220,00 e R$ 10.219,95 | Sem empréstimo: aprovada; soma no limite: aprovada; soma um centavo acima: reprovada | 200 | `shouldConsiderExistingLoansInIncomeCommitment` |
| AUR-151-20 | AUR-151 | Campos obrigatórios e tipos | Cliente autenticado | Campos ausentes, nulos, incompatíveis, parcelas fracionárias e corpo vazio | Requisição rejeitada com mensagem e campo correspondentes ao contrato | 400 | `shouldRejectInvalidRequiredFields` |
| AUR-153-21 | AUR-151/AUR-153 | Simulação fora do horário | Cliente aprovável e relógio controlado | 07:59:59 e 20:00:00 | Simulação disponível e aprovada independentemente da janela de contratação | 200 | `shouldAllowSimulationOutsideBusinessHours` |
| AUR-151-22 | AUR-151 | Integridade após simular | Cliente e conta exclusivos, sem empréstimos | Simulação aprovada e reprovada de R$ 1.000,00/1x | Saldo inalterado e lista de empréstimos vazia | 200 | `shouldNotChangeAccountBalanceOrCreateLoan` |
| AUR-151-23 | AUR-151 | Simulação sem token | Nenhuma autenticação | R$ 10.000,00 em 12x | Requisição rejeitada com mensagem de autenticação necessária | 401 | `shouldRejectSimulationWithoutToken` |
| AUR-151-24 | AUR-151 | Simulação com token inválido | JWT inválido | R$ 10.000,00 em 12x | Requisição rejeitada com mensagem de autenticação necessária | 401 | `shouldRejectSimulationWithInvalidToken` |

### Cálculo independente

A parcela esperada é calculada no teste pela fórmula Price
`PMT = P × i × (1 + i)^n / ((1 + i)^n - 1)`, com taxa `i = 0,022`, `MathContext.DECIMAL128` nos cálculos
intermediários e `RoundingMode.HALF_UP` somente ao final, em duas casas. O total multiplica a parcela já arredondada
pelo número de parcelas. Os resultados independentes são:

| Valor | Parcelas | Parcela | Total |
|---:|---:|---:|---:|
| R$ 1.000,00 | 1 | R$ 1.022,00 | R$ 1.022,00 |
| R$ 10.000,00 | 12 | R$ 957,25 | R$ 11.487,00 |
| R$ 20.000,00 | 24 | R$ 1.081,53 | R$ 25.956,72 |
| R$ 100.000,00 | 48 | R$ 3.394,27 | R$ 162.924,96 |

O exemplo de R$ 10.000,00 em 12x do README original coincide com o cálculo independente.

### Divergências e limitações

- A AUR-150 determina que empréstimos em andamento sejam somados ao comprometimento. A implementação consultada
  não busca empréstimos existentes ao simular e compara apenas a nova parcela com `parcelaMaxima`. A expectativa do
  cenário AUR-150-19 permanece fundamentada no critério de aceite.
- O texto de suporte ao relógio lista a simulação entre os recursos afetados pelo horário, mas a AUR-153 afirma que
  simular continua disponível a qualquer hora. O cenário AUR-153-21 prioriza o critério de aceite.
- A API não disponibiliza exclusão dos registros auxiliares. O isolamento é garantido com um cliente exclusivo em
  cada cenário que altera estado.
- A execução funcional desta etapa ainda não foi confirmada porque a API estava indisponível em `localhost:8080`
  durante a implementação. Não há resultados de aprovação ou reprovação inventados nesta documentação.

## Etapa 3 — Contratação de empréstimos

| ID | User Story | Cenário | Precondição | Entrada | Resultado esperado | Status HTTP | Método automatizado |
|---|---|---|---|---|---|---|---|
| AUR-153-25 | AUR-153 | Um segundo após a abertura | Cliente autenticado e relógio fixo | 08:00:01 | Consulta informa `permitido=true` | 200 | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-153-26 | AUR-153 | Um segundo após o fechamento | Cliente autenticado e relógio fixo | 19:00:01 | Consulta informa `permitido=false` e mensagem de bloqueio | 200 | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-152-27 | AUR-152 | Contratação convencional e crédito | Cliente com renda de R$ 100.000,00 e conta corrente sem saldo | R$ 10.000,00 em 12x, sem motivo | Empréstimo `ATIVO`, saldo acrescido em R$ 10.000,00, lista e detalhe consistentes | 201 | `shouldContractLoanWithValidDataAndCreditSelectedAccount` |
| AUR-152-28 | AUR-152 | Contratação acima de R$ 20.000,00 | Cliente aprovável e conta própria | R$ 25.000,00 em 48x, motivo “Reforma da residência” | Contratação criada com motivo persistido | 201 | `shouldContractLoanAboveTwentyThousandWithReason` |
| AUR-152-29 | AUR-152 | Limite sem justificativa | Cliente aprovável e conta própria | R$ 20.000,00 em 48x, sem motivo | Contratação aceita porque o valor não ultrapassa o limite | 201 | `shouldAcceptLoanOfExactlyTwentyThousandWithoutReason` |
| AUR-152-30 | AUR-152 | Primeiro centavo com justificativa | Cliente aprovável e conta própria | R$ 20.000,01 em 48x, motivo válido | Contratação aceita e motivo persistido | 201 | `shouldAcceptLoanImmediatelyAboveThresholdWithReason` |
| AUR-152-31 | AUR-152 | Justificativa obrigatória | Cliente aprovável e conta própria | R$ 20.000,01, motivo ausente ou vazio | Recusa sem empréstimo e sem crédito | 422 | `shouldRequireReasonForLoansAboveTwentyThousand` |
| AUR-152-32 | AUR-152 | Credenciais incorretas | Cliente e conta exclusivos | E-mail incorreto ou senha incorreta | Recusa com mensagem de credenciais, sem efeitos | 422 | `shouldRejectLoanWithIncorrectCredentials` |
| AUR-152-33 | AUR-152 | E-mail de outro cliente | Dois clientes exclusivos | E-mail do segundo cliente com token e conta do primeiro | Recusa sem empréstimo e sem crédito | 422 | `shouldRejectLoanWithAnotherCustomersEmail` |
| AUR-152-34 | AUR-152 | E-mail ausente | Cliente autenticado e conta própria | Corpo sem `email` | Erro de validação no campo `email`, sem efeitos | 400 | `shouldRejectLoanWhenEmailIsMissing` |
| AUR-152-35 | AUR-152 | Senha ausente | Cliente autenticado e conta própria | Corpo sem `senha` | Recusa da confirmação de credenciais, sem efeitos | 422 | `shouldRejectLoanWhenPasswordIsMissing` |
| AUR-152-36 | AUR-152 | Crédito em poupança própria | Cliente aprovável e conta poupança ativa | R$ 10.000,00 em 12x | Contratação criada para a conta poupança escolhida | 201 | `shouldContractLoanToOwnSavingsAccount` |
| AUR-152-37 | AUR-152 | Conta inexistente | Cliente autenticado | `contaId=Long.MAX_VALUE` | Conta não encontrada; nenhum empréstimo ou crédito | 404 | `shouldRejectLoanForNonexistentAccount` |
| AUR-152-38 | AUR-152 | Conta de outro cliente | Dois clientes com contas próprias | Primeiro cliente informa a conta do segundo | Acesso negado e nenhum crédito na conta alheia | 403 | `shouldRejectLoanForAnotherCustomersAccount` |
| AUR-152-39 | AUR-150/AUR-152 | Política de crédito na contratação | Cliente com renda de R$ 5.000,00 | R$ 10.000,00 em 1x | Simulação reprovada e contratação recusada sem efeitos | 422 | `shouldRejectLoanWhenCreditPolicyIsNotSatisfied` |
| AUR-152-40 | AUR-152 | Cronograma mensal | Contratação fixada em 31/01/2027 às 12h | R$ 10.000,00 em 3x | Vencimentos em 28/02, 31/03 e 30/04; parcelas sequenciais, iguais e em aberto | 201/200 | `shouldGenerateMonthlyInstallmentsAfterContract` |
| AUR-153-41 | AUR-152/AUR-153 | Contratação nas fronteiras de horário | Cliente aprovável, conta própria e relógio fixo | 07:59:59; 08:00:00; 18:59:59; 19:00:00 | Permitida dentro de `[08:00,19:00)`; bloqueada fora, sem alteração de saldo ou registros | 201/422 | `shouldRespectBusinessHoursWhenContractingLoan` |

### Contratos e divergências da Etapa 3

- O status inicial retornado é `ATIVO`, representação técnica do empréstimo em andamento descrito pela AUR-152.
- O DTO aceita conta corrente e poupança; ambas são válidas quando próprias e `ATIVA`.
- O POST de contratação e o GET de detalhe retornam `EmprestimoResponse` e compartilham
  `loan-response-schema.json`. A listagem usa `loan-list-schema.json`, que referencia o mesmo schema para cada item.
  O cronograma usa `loan-installments-schema.json`.
- A AUR-152 exige confirmação de e-mail e senha. O serviço consultado valida somente o e-mail e ignora completamente
  `senha`; o DTO também não marca esse campo como obrigatório. Os cenários de senha preservam a expectativa da User
  Story e devem revelar o defeito quando executados contra a API.
- A AUR-152 exige motivo para valores superiores a R$ 20.000,00, mas o serviço apenas armazena o texto recebido e não
  recusa motivo ausente ou vazio. O cenário AUR-152-31 preserva o critério de aceite.
- Não existe operação pública para bloquear ou encerrar uma conta. Por isso, o estado de conta inativa não foi criado
  artificialmente e não faz parte desta etapa.
- A aplicação não disponibiliza exclusão de empréstimos. Cada cenário que altera estado utiliza um cliente exclusivo.
- Na linha de base e durante esta implementação, a API permaneceu indisponível em `localhost:8080`. Assim, os
  resultados funcionais da Etapa 3 ainda não foram confirmados e nenhum resultado foi inventado.

## Organização técnica

- Pacote base único: `br.com.miguelalves.aurora_bank_api_automation`.
- Entidades, helpers e configuração HTTP reutilizável ficam em `src/main/java`.
- `BaseTest` e classes de teste permanecem em `src/test/java` por dependerem do ciclo de vida do TestNG.
- `ApiRequestSpecification` centraliza URL base, Content-Type, Accept e leitura decimal como `BigDecimal`.
- A suíte permanece sequencial e restaura o relógio em `@AfterMethod(alwaysRun = true)`.
