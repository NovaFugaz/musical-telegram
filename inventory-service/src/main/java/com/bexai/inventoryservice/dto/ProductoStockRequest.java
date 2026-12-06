package com.bexai.inventoryservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

@Data 
public class ProductoStockRequest {

    @NotNull(message = "El id de la sucursal es obligatorio")
    private Long sucursalId;

    @NotNull(message = "El nuevo stock es obligatorio")
    @PositiveOrZero(message = "El stock no puede ser negativo")
    private Integer nuevoStock;
}
