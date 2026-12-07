package com.bexai.authservice.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SolicitudRecuperacionResponse {
    private Long id;
    private String operadorCodigo;
    private String nombreOperador;
    private String mensaje;
    private String fechaHora;
    private LocalDateTime fechaCreacion;
    private Boolean atendida;
    private String nuevoPinGenerado;
}
