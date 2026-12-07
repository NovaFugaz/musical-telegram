package com.bexai.authservice.dto;

import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PinResetRequest {

    @Pattern(regexp = "^$|^\\d{4,6}$", message = "El PIN debe tener entre 4 y 6 dígitos")
    private String nuevoPin;
}
