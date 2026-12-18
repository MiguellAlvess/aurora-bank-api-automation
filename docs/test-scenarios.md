# Cenários de teste

## AUR-153 — Disponibilidade de horário

Os cenários abaixo cobrem somente o endpoint `GET /api/emprestimos/horario` da User Story AUR-153.

| ID         | User Story | Cenário                     | Precondição                              | Entrada                | Resultado esperado                                           | Status HTTP | Método automatizado                                      |
| ---------- | ---------- | --------------------------- | ---------------------------------------- | ---------------------- | ------------------------------------------------------------ | ----------- | -------------------------------------------------------- |
| AUR-153-01 | AUR-153    | Antes da abertura           | Cliente autenticado e relógio controlado | 07:59:59               | `permitido=false`, janela 08:00–19:00 e mensagem de bloqueio | 200         | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-153-02 | AUR-153    | Horário exato de abertura   | Cliente autenticado e relógio controlado | 08:00:00               | `permitido=true`, janela 08:00–19:00 e mensagem ausente      | 200         | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-153-03 | AUR-153    | Durante o expediente        | Cliente autenticado e relógio controlado | 12:00:00               | `permitido=true`, janela 08:00–19:00 e mensagem ausente      | 200         | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-153-04 | AUR-153    | Último segundo permitido    | Cliente autenticado e relógio controlado | 18:59:59               | `permitido=true`, janela 08:00–19:00 e mensagem ausente      | 200         | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-153-05 | AUR-153    | Horário exato de fechamento | Cliente autenticado e relógio controlado | 19:00:00               | `permitido=false`, janela 08:00–19:00 e mensagem de bloqueio | 200         | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-153-06 | AUR-153    | Após o fechamento           | Cliente autenticado e relógio controlado | 20:00:00               | `permitido=false`, janela 08:00–19:00 e mensagem de bloqueio | 200         | `shouldReturnExpectedPermissionAccordingToBusinessHours` |
| AUR-153-07 | AUR-153    | Consulta sem token          | Nenhum cabeçalho de autenticação         | Sem token              | Requisição rejeitada com mensagem de autenticação necessária | 401         | `shouldRejectRequestWithoutToken`                        |
| AUR-153-08 | AUR-153    | Consulta com token inválido | Cabeçalho de autenticação presente       | `Bearer invalid-token` | Requisição rejeitada com mensagem de autenticação necessária | 401         | `shouldRejectRequestWithInvalidToken`                    |

Em todos os casos de sucesso HTTP 200, o teste também valida o JSON Schema e a coerência de `agora` com o relógio
fixado. O relógio é restaurado ao final de cada cenário parametrizado.

## AUR-150 e AUR-151 — Política de crédito e simulação

| ID         | User Story      | Cenário                           | Precondição                                                      | Entrada                                                                           | Resultado esperado                                                                        | Status HTTP | Método automatizado                                |
| ---------- | --------------- | --------------------------------- | ---------------------------------------------------------------- | --------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------- | ----------- | -------------------------------------------------- |
| AUR-151-09 | AUR-151         | Simulação aprovada                | Cliente com renda de R$ 10.000,00                                | R$ 10.000,00 em 12x                                                               | Aprovação; parcela R$ 957,25; total R$ 11.487,00; taxa 0,022; limite R$ 2.000,00          | 200         | `shouldApproveLoanSimulation`                      |
| AUR-151-10 | AUR-150/AUR-151 | Reprovação financeira             | Cliente com renda de R$ 5.000,00                                 | R$ 10.000,00 em 12x                                                               | Reprovação com motivo de comprometimento acima de 20%; demais dados financeiros presentes | 200         | `shouldRejectSimulationWhenIncomeLimitIsExceeded`  |
| AUR-150-11 | AUR-150         | Tabela Price                      | Cliente com renda de R$ 1.000.000,00                             | R$ 1.000,00/1x; R$ 10.000,00/12x; R$ 20.000,00/24x; R$ 100.000,00/48x             | Parcela e total iguais ao cálculo independente                                            | 200         | `shouldCalculateInstallmentsUsingPriceTable`       |
| AUR-150-12 | AUR-150         | Fronteiras válidas de valor       | Cliente com renda de R$ 1.000.000,00                             | R$ 1.000,00; R$ 1.000,01; R$ 99.999,99; R$ 100.000,00 em 48x                      | Valores aceitos e refletidos na resposta                                                  | 200         | `shouldAcceptValidLoanAmountBoundaries`            |
| AUR-150-13 | AUR-150         | Valores inválidos                 | Cliente autenticado                                              | R$ 999,99; R$ 100.000,01; zero; -R$ 0,01                                          | Validação do limite mínimo ou máximo no campo `valor`                                     | 400         | `shouldRejectInvalidLoanAmount`                    |
| AUR-150-14 | AUR-150         | Fronteiras válidas de parcelas    | Cliente com renda de R$ 1.000.000,00                             | 1, 2, 47 e 48 parcelas para R$ 1.000,00                                           | Quantidades aceitas e refletidas na resposta                                              | 200         | `shouldAcceptValidInstallmentBoundaries`           |
| AUR-150-15 | AUR-150         | Quantidades inválidas de parcelas | Cliente autenticado                                              | 0 e 49 parcelas                                                                   | Validação dos limites no campo `parcelas`                                                 | 400         | `shouldRejectInvalidInstallmentCount`              |
| AUR-150-16 | AUR-150         | Faixas de comprometimento         | Clientes sem empréstimos                                         | Rendas R$ 5.000,00; R$ 14.999,99; R$ 15.000,00; R$ 15.000,01; R$ 20.000,00        | Percentual 0,20 até R$ 15.000,00 e 0,50 acima; `parcelaMaxima` coerente                   | 200         | `shouldApplyCorrectIncomeCommitmentLimit`          |
| AUR-150-17 | AUR-150         | Transição da faixa de renda       | Clientes exclusivos                                              | Mesma simulação de R$ 60.000,00/24x para rendas R$ 15.000,00 e R$ 15.000,01       | Reprovada na faixa de 20% e aprovada na faixa de 50%                                      | 200         | `shouldChangeApprovalOnlyAboveHighIncomeThreshold` |
| AUR-150-18 | AUR-150         | Limite exato por centavo          | Clientes sem empréstimos                                         | Rendas R$ 5.110,05; R$ 5.110,00; R$ 5.109,95 para R$ 1.000,00/1x                  | Aprovada abaixo e no limite de R$ 1.022,00; reprovada um centavo acima                    | 200         | `shouldRespectExactCommitmentLimit`                |
| AUR-150-19 | AUR-150         | Comprometimento acumulado         | Cliente exclusivo, com ou sem empréstimo ativo de R$ 1.000,00/1x | Nova simulação de R$ 1.000,00/1x; rendas R$ 5.110,00, R$ 10.220,00 e R$ 10.219,95 | Sem empréstimo: aprovada; soma no limite: aprovada; soma um centavo acima: reprovada      | 200         | `shouldConsiderExistingLoansInIncomeCommitment`    |
| AUR-151-20 | AUR-151         | Campos obrigatórios e tipos       | Cliente autenticado                                              | Campos ausentes, nulos, incompatíveis, parcelas fracionárias e corpo vazio        | Requisição rejeitada com mensagem e campo correspondentes ao contrato                     | 400         | `shouldRejectInvalidRequiredFields`                |
| AUR-153-21 | AUR-151/AUR-153 | Simulação fora do horário         | Cliente aprovável e relógio controlado                           | 07:59:59 e 20:00:00                                                               | Simulação disponível e aprovada independentemente da janela de contratação                | 200         | `shouldAllowSimulationOutsideBusinessHours`        |
| AUR-151-22 | AUR-151         | Integridade após simular          | Cliente e conta exclusivos, sem empréstimos                      | Simulação aprovada e reprovada de R$ 1.000,00/1x                                  | Saldo inalterado e lista de empréstimos vazia                                             | 200         | `shouldNotChangeAccountBalanceOrCreateLoan`        |
| AUR-151-23 | AUR-151         | Simulação sem token               | Nenhuma autenticação                                             | R$ 10.000,00 em 12x                                                               | Requisição rejeitada com mensagem de autenticação necessária                              | 401         | `shouldRejectSimulationWithoutToken`               |
| AUR-151-24 | AUR-151         | Simulação com token inválido      | JWT inválido                                                     | R$ 10.000,00 em 12x                                                               | Requisição rejeitada com mensagem de autenticação necessária                              | 401         | `shouldRejectSimulationWithInvalidToken`           |

### Cálculo independente

A parcela esperada é calculada no teste pela fórmula Price
`PMT = P × i × (1 + i)^n / ((1 + i)^n - 1)`, com taxa `i = 0,022`, `MathContext.DECIMAL128` nos cálculos
intermediários e `RoundingMode.HALF_UP` somente ao final, em duas casas. O total multiplica a parcela já arredondada
pelo número de parcelas. Os resultados independentes são:

|         Valor | Parcelas |     Parcela |         Total |
| ------------: | -------: | ----------: | ------------: |
|   R$ 1.000,00 |        1 | R$ 1.022,00 |   R$ 1.022,00 |
|  R$ 10.000,00 |       12 |   R$ 957,25 |  R$ 11.487,00 |
|  R$ 20.000,00 |       24 | R$ 1.081,53 |  R$ 25.956,72 |
| R$ 100.000,00 |       48 | R$ 3.394,27 | R$ 162.924,96 |

O exemplo de R$ 10.000,00 em 12x do README original coincide com o cálculo independente.

### Divergências e limitações

- A AUR-150 determina que empréstimos em andamento sejam somados ao comprometimento. A implementação consultada
  não busca empréstimos existentes ao simular e compara apenas a nova parcela com `parcelaMaxima`. A expectativa do
  cenário AUR-150-19 permanece fundamentada no critério de aceite.
- O texto de suporte ao relógio lista a simulação entre os recursos afetados pelo horário, mas a AUR-153 afirma que
  simular continua disponível a qualquer hora. O cenário AUR-153-21 prioriza o critério de aceite.
- A API não disponibiliza exclusão dos registros auxiliares. O isolamento é garantido com um cliente exclusivo em
  cada cenário que altera estado.
## AUR-152 — Contratação de empréstimos

| ID         | User Story      | Cenário                               | Precondição                                                   | Entrada                                                 | Resultado esperado                                                                       | Status HTTP | Método automatizado                                       |
| ---------- | --------------- | ------------------------------------- | ------------------------------------------------------------- | ------------------------------------------------------- | ---------------------------------------------------------------------------------------- | ----------- | --------------------------------------------------------- |
| AUR-153-25 | AUR-153         | Um segundo após a abertura            | Cliente autenticado e relógio fixo                            | 08:00:01                                                | Consulta informa `permitido=true`                                                        | 200         | `shouldReturnExpectedPermissionAccordingToBusinessHours`  |
| AUR-153-26 | AUR-153         | Um segundo após o fechamento          | Cliente autenticado e relógio fixo                            | 19:00:01                                                | Consulta informa `permitido=false` e mensagem de bloqueio                                | 200         | `shouldReturnExpectedPermissionAccordingToBusinessHours`  |
| AUR-152-27 | AUR-152         | Contratação convencional e crédito    | Cliente com renda de R$ 100.000,00 e conta corrente sem saldo | R$ 10.000,00 em 12x, sem motivo                         | Empréstimo `ATIVO`, saldo acrescido em R$ 10.000,00, lista e detalhe consistentes        | 201         | `shouldContractLoanWithValidDataAndCreditSelectedAccount` |
| AUR-152-28 | AUR-152         | Contratação acima de R$ 20.000,00     | Cliente aprovável e conta própria                             | R$ 25.000,00 em 48x, motivo “Reforma da residência”     | Contratação criada com motivo persistido                                                 | 201         | `shouldContractLoanAboveTwentyThousandWithReason`         |
| AUR-152-29 | AUR-152         | Limite sem justificativa              | Cliente aprovável e conta própria                             | R$ 20.000,00 em 48x, sem motivo                         | Contratação aceita porque o valor não ultrapassa o limite                                | 201         | `shouldAcceptLoanOfExactlyTwentyThousandWithoutReason`    |
| AUR-152-30 | AUR-152         | Primeiro centavo com justificativa    | Cliente aprovável e conta própria                             | R$ 20.000,01 em 48x, motivo válido                      | Contratação aceita e motivo persistido                                                   | 201         | `shouldAcceptLoanImmediatelyAboveThresholdWithReason`     |
| AUR-152-31 | AUR-152         | Justificativa obrigatória             | Cliente aprovável e conta própria                             | R$ 20.000,01, motivo ausente ou vazio                   | Recusa sem empréstimo e sem crédito                                                      | 422         | `shouldRequireReasonForLoansAboveTwentyThousand`          |
| AUR-152-32 | AUR-152         | Credenciais incorretas                | Cliente e conta exclusivos                                    | E-mail incorreto ou senha incorreta                     | Recusa com mensagem de credenciais, sem efeitos                                          | 422         | `shouldRejectLoanWithIncorrectCredentials`                |
| AUR-152-33 | AUR-152         | E-mail de outro cliente               | Dois clientes exclusivos                                      | E-mail do segundo cliente com token e conta do primeiro | Recusa sem empréstimo e sem crédito                                                      | 422         | `shouldRejectLoanWithAnotherCustomersEmail`               |
| AUR-152-34 | AUR-152         | E-mail ausente                        | Cliente autenticado e conta própria                           | Corpo sem `email`                                       | Erro de validação no campo `email`, sem efeitos                                          | 400         | `shouldRejectLoanWhenEmailIsMissing`                      |
| AUR-152-35 | AUR-152         | Senha ausente                         | Cliente autenticado e conta própria                           | Corpo sem `senha`                                       | Recusa da confirmação de credenciais, sem efeitos                                        | 422         | `shouldRejectLoanWhenPasswordIsMissing`                   |
| AUR-152-36 | AUR-152         | Crédito em poupança própria           | Cliente aprovável e conta poupança ativa                      | R$ 10.000,00 em 12x                                     | Contratação criada para a conta poupança escolhida                                       | 201         | `shouldContractLoanToOwnSavingsAccount`                   |
| AUR-152-37 | AUR-152         | Conta inexistente                     | Cliente autenticado                                           | `contaId=Long.MAX_VALUE`                                | Conta não encontrada; nenhum empréstimo ou crédito                                       | 404         | `shouldRejectLoanForNonexistentAccount`                   |
| AUR-152-38 | AUR-152         | Conta de outro cliente                | Dois clientes com contas próprias                             | Primeiro cliente informa a conta do segundo             | Acesso negado e nenhum crédito na conta alheia                                           | 403         | `shouldRejectLoanForAnotherCustomersAccount`              |
| AUR-152-39 | AUR-150/AUR-152 | Política de crédito na contratação    | Cliente com renda de R$ 5.000,00                              | R$ 10.000,00 em 1x                                      | Simulação reprovada e contratação recusada sem efeitos                                   | 422         | `shouldRejectLoanWhenCreditPolicyIsNotSatisfied`          |
| AUR-152-40 | AUR-152         | Cronograma mensal                     | Contratação fixada em 31/01/2027 às 12h                       | R$ 10.000,00 em 3x                                      | Vencimentos em 28/02, 31/03 e 30/04; parcelas sequenciais, iguais e em aberto            | 201/200     | `shouldGenerateMonthlyInstallmentsAfterContract`          |
| AUR-153-41 | AUR-152/AUR-153 | Contratação nas fronteiras de horário | Cliente aprovável, conta própria e relógio fixo               | 07:59:59; 08:00:00; 18:59:59; 19:00:00                  | Permitida dentro de `[08:00,19:00)`; bloqueada fora, sem alteração de saldo ou registros | 201/422     | `shouldRespectBusinessHoursWhenContractingLoan`           |

### Contratos e divergências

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
  artificialmente e não foi coberto.
- A aplicação não disponibiliza exclusão de empréstimos. Cada cenário que altera estado utiliza um cliente exclusivo.

## AUR-154 e AUR-155 — Pagamento e antecipação de parcelas

| ID         | User Story      | Cenário                                     | Precondição                                                  | Entrada                                             | Resultado esperado                                              | Status HTTP | Método automatizado                                      |
| ---------- | --------------- | ------------------------------------------- | ------------------------------------------------------------ | --------------------------------------------------- | --------------------------------------------------------------- | ----------- | -------------------------------------------------------- |
| AUR-154-42 | AUR-154         | Pagamento normal no vencimento ou em atraso | Empréstimo de R$ 1.000,00/1x e saldo acima da parcela        | 15/02/2027 e 20/02/2027                             | Débito de R$ 1.022,00, parcela paga e não antecipada            | 200         | `shouldPayInstallmentOnOrAfterDueDate`                   |
| AUR-154-43 | AUR-154         | Fronteira de saldo                          | Parcela contratada de R$ 1.022,00                            | Saldos R$ 1.022,01; R$ 1.022,00; R$ 1.021,99        | Dois pagamentos aceitos e saldo inferior recusado sem efeitos   | 200/422     | `shouldRespectAvailableBalanceWhenPayingInstallment`     |
| AUR-154-44 | AUR-154         | Pagamento duplicado                         | Parcela previamente paga                                     | Segunda chamada para a mesma parcela                | Recusa sem segundo débito; valor e data originais preservados   | 422         | `shouldRejectAlreadyPaidInstallment`                     |
| AUR-154-45 | AUR-154         | Pagamento pela conta de recebimento         | Conta corrente creditada pela contratação e saldo suficiente | `contaId` da conta corrente                         | Pagamento permitido e débito exato                              | 200         | `shouldPayInstallmentUsingLoanDestinationAccount`        |
| AUR-154-46 | AUR-154         | Conta de pagamento inexistente              | Empréstimo próprio em aberto                                 | `contaId=Long.MAX_VALUE`                            | Conta não encontrada e parcela em aberto                        | 404         | `shouldRejectPaymentUsingNonexistentAccount`             |
| AUR-154-47 | AUR-154         | Conta de pagamento de outro cliente         | Dois clientes e conta alheia com saldo                       | Conta do segundo cliente                            | Acesso negado, sem débito ou pagamento                          | 403         | `shouldRejectPaymentUsingAnotherCustomersAccount`        |
| AUR-154-48 | AUR-154         | Número de parcela inválido                  | Empréstimo com três parcelas                                 | Parcelas 0 e 4                                      | Parcela não encontrada e cronograma inalterado                  | 404         | `shouldRejectPaymentForNonexistentInstallment`           |
| AUR-154-49 | AUR-154         | Empréstimo inexistente                      | Conta própria válida                                         | `id=Long.MAX_VALUE`                                 | Empréstimo não encontrado, sem pagamento                        | 404         | `shouldRejectPaymentForNonexistentLoan`                  |
| AUR-154-50 | AUR-154         | Empréstimo de outro cliente                 | Cliente autenticado com conta própria                        | ID de empréstimo alheio                             | Acesso negado e saldo inalterado                                | 403         | `shouldRejectPaymentForAnotherCustomersLoan`             |
| AUR-154-51 | AUR-154         | Pagamento não autenticado                   | Empréstimo, parcela e conta válidos                          | Token ausente ou inválido                           | Requisição rejeitada e parcela em aberto                        | 401         | `shouldRejectUnauthenticatedPayment`                     |
| AUR-154-52 | AUR-153/AUR-154 | Pagamento fora do horário comercial         | Contratação feita às 10h                                     | Pagamento às 20h                                    | Pagamento disponível e não antecipado                           | 200         | `shouldAllowPaymentOutsideBusinessHours`                 |
| AUR-154-53 | AUR-154         | Quitação                                    | Empréstimo de R$ 1.000,00 em 2x                              | Pagamento sucessivo das duas parcelas               | Após a primeira permanece `ATIVO`; após a última fica `QUITADO` | 200         | `shouldSettleLoanAfterLastInstallmentPayment`            |
| AUR-154-54 | AUR-150/AUR-154 | Liberação de renda após quitação            | Renda R$ 10.219,95 e empréstimo ativo de R$ 1.000,00/1x      | Mesma simulação antes e depois de quitar            | Reprovada antes e aprovada depois da quitação                   | 200         | `shouldReleaseIncomeCommitmentAfterLoanSettlement`       |
| AUR-155-55 | AUR-155         | Antecipação por meses restantes             | Terceira parcela com vencimento em 15/04/2027                | Pagamento com 1, 2 e 3 meses de antecedência        | Desconto independente, débito exato e `antecipada=true`         | 200         | `shouldCalculatePrepaymentBasedOnMonthsRemaining`        |
| AUR-155-56 | AUR-155         | Transição para antecipação                  | Terceira parcela vence em 15/04/2027                         | Pagamento em 16/03 e 15/03                          | Menos de um mês é normal; exatamente um mês é antecipação       | 200         | `shouldDistinguishNormalPaymentFromPrepayment`           |
| AUR-155-57 | AUR-155         | Saldo da antecipação                        | Antecipação de dois meses calculada                          | Saldo exato e um centavo abaixo do valor descontado | Saldo exato aceito; saldo inferior recusado sem efeitos         | 200/422     | `shouldUseDiscountedAmountWhenCheckingPrepaymentBalance` |
| AUR-155-58 | AUR-155         | Antecipação repetida                        | Parcela antecipada e paga                                    | Segunda chamada para a mesma parcela                | Recusa sem novo débito; valor, data e indicador preservados     | 422         | `shouldRejectRepeatedPrepayment`                         |

### Cálculos financeiros

O pagamento normal utiliza como expectativa o valor contratado pela Tabela Price com taxa mensal de `0,022`,
`MathContext.DECIMAL128` nos cálculos intermediários e `RoundingMode.HALF_UP` em duas casas. Para R$ 1.000,00 em
uma parcela, o valor contratado é R$ 1.022,00.

A antecipação é calculada independentemente por
`valor antecipado = valor da parcela / (1 + 0,022) ^ meses`, com o mesmo contexto e arredondamento somente ao final.
O exemplo do README original de R$ 957,25 antecipado por três meses resulta matematicamente em R$ 896,75.

### Divergências e limitações

- O serviço original recalcula pagamentos normais com taxa de `0,044`, resultando em valor diferente da parcela
  contratada a `0,022`. A AUR-154 exige o valor contratado; as asserções preservam esse resultado esperado.
- O serviço usa meses completos de `ChronoUnit.MONTHS` entre a data atual e o vencimento. Os testes usam o mesmo dia
  do mês para tornar um, dois e três meses inequívocos, além da fronteira de menos de um mês.
- O cenário de liberação de renda após quitação depende do comprometimento acumulado. Como a implementação não soma
  empréstimos ativos, a simulação anterior à quitação tende a revelar a divergência da AUR-150 já registrada.
- Não existe endpoint para excluir pagamentos ou empréstimos. Cada fluxo utiliza cliente e contas exclusivos.
- Conta bloqueada ou encerrada não é testada porque a API não oferece operação suportada para preparar esse estado.

## AUR-156 — Acompanhamento de empréstimos e parcelas

| ID         | User Story      | Endpoint                             | Cenário                        | Precondição                                           | Dados relevantes                  | Resultado esperado                                                              | Status HTTP | Método automatizado                                  |
| ---------- | --------------- | ------------------------------------ | ------------------------------ | ----------------------------------------------------- | --------------------------------- | ------------------------------------------------------------------------------- | ----------- | ---------------------------------------------------- |
| AUR-156-59 | AUR-156         | `GET /api/emprestimos`               | Lista vazia                    | Cliente exclusivo sem empréstimos                     | Sem registros preparados          | Array vazio e schema válido                                                     | 200         | `shouldReturnEmptyLoanListForCustomerWithoutLoans`   |
| AUR-156-60 | AUR-156         | `GET /api/emprestimos`               | Um empréstimo                  | Cliente com empréstimo conhecido                      | R$ 1.000,00 em 12x                | ID, conta, valor, parcelas, status, quantidade paga e data correspondem à massa | 200         | `shouldListPreparedCustomerLoan`                     |
| AUR-156-61 | AUR-156         | `GET /api/emprestimos`               | Múltiplos empréstimos          | Cliente com renda suficiente                          | Três contratos em datas distintas | Todos os IDs preparados são retornados                                          | 200         | `shouldListAllCustomerLoans`                         |
| AUR-156-62 | AUR-156         | `GET /api/emprestimos`               | Ordenação cronológica          | Contratos criados fora da ordem das datas 10, 15 e 20 | Relógio controlado, sem `sleep`   | Ordem das datas 20, 15 e 10, sem ordenar a resposta no teste                    | 200         | `shouldListLoansFromNewestToOldest`                  |
| AUR-156-63 | AUR-156         | `GET /api/emprestimos`               | Isolamento entre clientes      | Clientes A e B com empréstimos próprios               | Tokens e IDs exclusivos           | Cada lista contém somente o empréstimo do cliente autenticado                   | 200         | `shouldOnlyListAuthenticatedCustomerLoans`           |
| AUR-156-64 | AUR-156         | `GET /api/emprestimos`               | Autenticação inválida          | Nenhum token ou JWT inválido                          | Dois casos parametrizados         | Requisição recusada com mensagem de autenticação                                | 401         | `shouldRejectUnauthenticatedLoanList`                |
| AUR-156-65 | AUR-156         | `GET /api/emprestimos/{id}`          | Empréstimo ativo               | Contrato de R$ 1.000,00 em 3x                         | Taxa 0,022 e Tabela Price         | Detalhe completo, status `ATIVO` e zero parcelas pagas                          | 200         | `shouldReturnActiveLoanDetails`                      |
| AUR-156-66 | AUR-156         | `GET /api/emprestimos/{id}`          | Parcialmente pago              | Primeira de três parcelas paga                        | Uma parcela paga                  | Status `ATIVO` e `parcelasPagas=1`                                              | 200         | `shouldReturnPartiallyPaidLoanDetails`               |
| AUR-156-67 | AUR-156         | `GET /api/emprestimos/{id}`          | Empréstimo quitado             | Duas parcelas pagas                                   | Todas as parcelas pagas           | Status `QUITADO` e `parcelasPagas=2`                                            | 200         | `shouldReturnSettledLoanDetails`                     |
| AUR-156-68 | AUR-156         | `GET /api/emprestimos/{id}`          | Empréstimo inexistente         | Cliente autenticado                                   | `id=Long.MAX_VALUE`               | Recurso não encontrado com mensagem contratual                                  | 404         | `shouldReturnNotFoundForNonexistentLoan`             |
| AUR-156-69 | AUR-156         | `GET /api/emprestimos/{id}`          | Empréstimo alheio              | Cliente B usa o ID do cliente A                       | ID válido de outro cliente        | Acesso negado sem dados financeiros                                             | 403         | `shouldRejectAccessToAnotherCustomersLoan`           |
| AUR-156-70 | AUR-156         | Lista e detalhe                      | Consistência entre contratos   | Empréstimo conhecido                                  | Campos de mesma semântica         | Valor, parcelas, status e quantidade paga são iguais                            | 200         | `shouldKeepLoanListAndDetailsConsistent`             |
| AUR-156-71 | AUR-156         | `GET /api/emprestimos/{id}`          | Autenticação inválida          | ID válido                                             | Nenhum token ou JWT inválido      | Requisição recusada antes de expor o empréstimo                                 | 401         | `shouldRejectUnauthenticatedLoanSearch`              |
| AUR-153-72 | AUR-153/AUR-156 | Três endpoints GET                   | Consultas às 20h               | Empréstimo preparado dentro do horário                | Relógio às 20:00                  | Lista, detalhe e parcelas continuam disponíveis                                 | 200         | `shouldAllowLoanQueriesOutsideBusinessHours`         |
| AUR-156-73 | AUR-156         | `GET /api/emprestimos/{id}/parcelas` | Cronograma completo            | Empréstimo em três parcelas                           | Contratação em 15/01/2027         | Três parcelas sequenciais, vencimentos mensais, valores e estados corretos      | 200         | `shouldListLoanInstallments`                         |
| AUR-156-74 | AUR-156         | Parcelas com e sem `pagas`           | Filtros por situação           | Uma parcela normal paga, uma antecipada e uma aberta  | Sem filtro, `true` e `false`      | Todos os números corretos; antecipada incluída entre as pagas                   | 200         | `shouldFilterPaidAndOpenInstallments`                |
| AUR-156-75 | AUR-156         | `?pagas=true`                        | Nenhuma parcela paga           | Empréstimo recém-contratado                           | Filtro verdadeiro                 | Array vazio e schema válido                                                     | 200         | `shouldReturnEmptyPaidFilterWhenLoanHasNoPayments`   |
| AUR-156-76 | AUR-156         | `?pagas=false`                       | Nenhuma parcela aberta         | Empréstimo quitado                                    | Filtro falso                      | Array vazio e schema válido                                                     | 200         | `shouldReturnEmptyOpenFilterWhenLoanIsSettled`       |
| AUR-156-77 | AUR-156         | `GET /api/emprestimos/{id}/parcelas` | Empréstimo inexistente         | Cliente autenticado                                   | `id=Long.MAX_VALUE`               | Recurso não encontrado com mensagem contratual                                  | 404         | `shouldReturnNotFoundForNonexistentLoanInstallments` |
| AUR-156-78 | AUR-156         | `?pagas=true`                        | Informações de pagamentos      | Uma parcela normal e uma antecipada                   | Pagamentos em 15/02/2027          | Data, valor efetivo e indicador de antecipação persistidos                      | 200         | `shouldReturnNormalAndPrepaidInstallmentInformation` |
| AUR-156-79 | AUR-156         | `?pagas=false`                       | Valor atual de pagamento       | Parcela no vencimento, vencida ou dois meses futura   | Três casos parametrizados         | Meses, tipo e valor exato de pagamento ou antecipação                           | 200         | `shouldReturnCurrentInstallmentPaymentAmount`        |
| AUR-156-80 | AUR-156         | `?pagas=false`                       | Atualização pelo relógio       | Mesma parcela consultada em janeiro e março           | Três e um mês restantes           | Valor antecipado é recalculado para a data atual                                | 200         | `shouldUpdateOpenInstallmentAmountWhenClockChanges`  |
| AUR-156-81 | AUR-156         | Três endpoints GET                   | Ausência de efeitos colaterais | Empréstimo com três parcelas abertas                  | Consultas repetidas               | Saldo, parcelas, quantidade e status permanecem inalterados                     | 200         | `shouldNotChangeFinancialDataWhenQueryingLoans`      |
| AUR-156-82 | AUR-156         | Parcelas com e sem `pagas`           | Acesso a parcelas alheias      | Cliente B usa empréstimo de A                         | Sem filtro, `true` e `false`      | Todos os acessos são negados sem dados financeiros                              | 403         | `shouldRejectAccessToAnotherCustomersInstallments`   |
| AUR-156-83 | AUR-156         | `GET /api/emprestimos/{id}/parcelas` | Autenticação inválida          | Empréstimo válido                                     | Nenhum token ou JWT inválido      | Requisição recusada com mensagem de autenticação                                | 401         | `shouldRejectUnauthenticatedInstallmentList`         |

### Contratos, reutilização e divergências

- `GET /api/emprestimos` e `GET /api/emprestimos/{id}/parcelas` retornam arrays diretamente. O detalhe retorna
  `EmprestimoResponse`, sem objeto externo de paginação.
- `loan-list-schema.json` referencia `loan-response-schema.json`; `loan-installments-schema.json` referencia
  `installment-schema.json`. Os mesmos schemas validam listas vazias e filtros, sem duplicação por cenário.
- A User Story exige ordenação pela recência da contratação, enquanto o repositório original consulta por ID
  decrescente. O cenário controla datas distintas e preserva a expectativa cronológica do requisito.
- O valor normal exibido para uma parcela em aberto utiliza internamente a taxa de fatura de 4,4%. Os testes esperam
  o valor contratado a 2,2%, conforme AUR-154, e devem revelar a divergência tanto no pagamento quanto na consulta.
- A API não oferece limpeza de empréstimos ou pagamentos. Cada cenário usa clientes exclusivos e a suíte permanece
  sequencial por causa do relógio global.

## Resultados de execução e limitações do ambiente

- A API estava indisponível em `localhost:8080` na última validação.
- A suíte completa descobriu 136 casos: 126 falharam por conexão recusada e 10 foram ignorados após falhas de
  preparação.
- A compilação dos escopos `main` e `test` foi concluída com sucesso.
- Nenhum cenário funcional é apresentado como aprovado sem uma execução contra a aplicação disponível.
