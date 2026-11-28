package com.bexai.reportservice.client;

import java.time.LocalDateTime;

import lombok.Data;

@Data
public class InventoryConteoDto {
    private Long id;
    private String sku;
    private Integer diferencia;
    private Long sucursalId;
    private LocalDateTime fechaHora;
}
