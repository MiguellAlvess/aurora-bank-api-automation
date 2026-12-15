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
