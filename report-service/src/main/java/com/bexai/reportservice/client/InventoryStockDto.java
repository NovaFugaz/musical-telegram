package com.bexai.reportservice.client;

import lombok.Data;

@Data
public class InventoryStockDto {
    private Long id;
    private String sku;
    private Long sucursalId;
    private Integer stockTienda;
    private InventoryUbicacionDto ubicacion;
}
