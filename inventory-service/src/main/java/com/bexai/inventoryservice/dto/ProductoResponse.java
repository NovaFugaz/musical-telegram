package com.bexai.inventoryservice.dto;

import com.bexai.inventoryservice.enums.UnidadMedida;
import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data 
@Builder 
@NoArgsConstructor
@AllArgsConstructor 
public class ProductoResponse {

    private String sku;
    private String ean13;
    private String nombre;
    private String descripcion;
    private UnidadMedida unidadMedida;
    private Double valor;
    private Integer stockMinimo;
    private Boolean activo;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long sucursalId;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer stockTienda;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String pasillo;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String estante;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String nivel;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String zona;
}
