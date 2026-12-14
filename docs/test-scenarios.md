# Cenários de teste — Etapa 1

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
