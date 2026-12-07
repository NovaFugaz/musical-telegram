package com.bexai.inventoryservice.dto;

import com.bexai.inventoryservice.enums.UnidadMedida;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProductoRequest {

    @NotBlank(message = "El SKU es obligatorio")
    @Size(max = 50, message = "El SKU no puede superar los 50 caracteres")
    private String sku;

    @Pattern(regexp = "^$|^(\\d{8}|\\d{13}|[A-Za-z0-9\\-_]{4,50})$",
            message = "El EAN-13 o código QR debe tener 8 o 13 dígitos, o entre 4 y 50 caracteres")
    private String ean13;

    @NotBlank(message = "El nombre del producto es obligatorio")
    @Size(max = 150, message = "El nombre no puede superar los 150 caracteres")
    private String nombre;

    @Size(max = 500, message = "La descripción no puede superar los 500 caracteres")
    private String descripcion;

    private UnidadMedida unidadMedida;

    @PositiveOrZero(message = "El valor no puede ser negativo")
    private Double valor;

    @PositiveOrZero(message = "El stock mínimo no puede ser negativo")
    private Integer stockMinimo;

    private Boolean activo;
    private Long sucursalId;

    @PositiveOrZero(message = "El stock de tienda no puede ser negativo")
    private Integer stockTienda;

    @Size(max = 20, message = "El pasillo no puede superar los 20 caracteres")
    private String pasillo;

    @Size(max = 20, message = "El estante no puede superar los 20 caracteres")
    private String estante;

    @Size(max = 20, message = "El nivel no puede superar los 20 caracteres")
    private String nivel;

    @Size(max = 30, message = "La zona no puede superar los 30 caracteres")
    private String zona;
}
