package com.bexai.reportservice.client;

import lombok.Data;

@Data 
public class CatalogSucursalDto {
    private Long idSucursal;
    private String nombreSucursal;
    private String ciudad;
    private String region;
}
