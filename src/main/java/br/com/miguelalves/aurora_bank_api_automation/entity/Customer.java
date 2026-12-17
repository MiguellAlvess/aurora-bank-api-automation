package br.com.miguelalves.aurora_bank_api_automation.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class Customer {

    @JsonIgnore
    private Long id;

    @JsonProperty("nome")
    private String name;

    @JsonProperty("cpf")
    private String cpf;

    @JsonProperty("email")
    private String email;

    @JsonProperty("dataNascimento")
    private LocalDate birthDate;

    @JsonProperty("rendaMensal")
    private BigDecimal monthlyIncome;

    @JsonProperty("senha")
    private String password;
}
