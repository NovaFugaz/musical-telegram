package com.bexai.reportservice.client;

import lombok.Data;

@Data
public class CatalogProductoDto {
    private String sku;
    private String ean13;
    private String nombre;
    private Double valor;
    private Integer stockMinimo;
    private Boolean activo;
}
