package com.bexai.inventoryservice.dto;

import com.bexai.inventoryservice.enums.AccionTarea;
import com.bexai.inventoryservice.enums.TipoTarea;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TareaRequest {

    @Size(max = 20)
    private String operadorCodigo;

    @NotBlank(message = "El título de la tarea es obligatorio")
    @Size(max = 150)
    private String titulo;

    @Size(max = 500)
    private String detalle;

    private AccionTarea accion;

    @NotNull(message = "El tipo de tarea es obligatorio")
    private TipoTarea tipo;

    private Long sucursalId;

    @Size(max = 20)
    private String pasillo;
}
