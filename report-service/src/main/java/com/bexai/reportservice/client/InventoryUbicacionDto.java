package com.bexai.reportservice.client;

import lombok.Data;

@Data
public class InventoryUbicacionDto {
    private String zona;
    private String pasillo;
    private String estante;
    private String nivel;
}
