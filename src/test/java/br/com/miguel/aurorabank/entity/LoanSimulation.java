package br.com.miguel.aurorabank.entity;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LoanSimulation {

    @JsonProperty("valor")
    private BigDecimal amount;

    @JsonProperty("parcelas")
    private Integer installments;
}
