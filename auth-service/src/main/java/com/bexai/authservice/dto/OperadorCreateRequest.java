package com.bexai.authservice.dto;

import com.bexai.authservice.enums.Rol;
import com.bexai.authservice.enums.Turno;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperadorCreateRequest {

    @NotBlank(message = "El código es obligatorio")
    @Pattern(regexp = "^[A-Z]{2}-\\d{4}$", message = "El código debe tener formato OP-XXXX (ej. OP-2001)")
    private String codigo;

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100)
    private String nombre;

    @NotBlank(message = "El PIN es obligatorio")
    @Pattern(regexp = "^\\d{4,6}$", message = "El PIN debe tener entre 4 y 6 dígitos")
    private String pin;

    @NotNull(message = "El rol es obligatorio")
    private Rol rol;

    @NotNull(message = "La sucursal es obligatoria")
    @Positive(message = "El id de sucursal debe ser positivo")
    private Long sucursalId;

    @NotNull(message = "El turno es obligatorio")
    private Turno turno;
}
