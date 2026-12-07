package com.bexai.authservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SolicitudRecuperacionRequest {

    @NotBlank(message = "El código de operador es obligatorio")
    @Size(max = 20)
    private String operadorCodigo;

    @NotBlank(message = "El nombre del operador es obligatorio")
    @Size(max = 100)
    private String nombreOperador;

    @Size(max = 300)
    private String mensaje;
}
