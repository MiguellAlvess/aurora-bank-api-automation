package br.com.miguelalves.aurora_bank_api_automation.entity;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LoanRequest {

    @JsonProperty("contaId")
    private Long accountId;

    @JsonProperty("valor")
    private BigDecimal amount;

    @JsonProperty("parcelas")
    private Integer installments;

    @JsonProperty("email")
    private String email;

    @JsonProperty("senha")
    private String password;

    @JsonProperty("motivo")
    private String reason;
}
