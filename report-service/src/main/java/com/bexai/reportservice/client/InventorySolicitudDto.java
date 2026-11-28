package com.bexai.reportservice.client;

import java.time.LocalDateTime;

import lombok.Data;

@Data
public class InventorySolicitudDto {
    private Long id;
    private String sku;
    private String prioridad;
    private String estado;
    private Long sucursalId;
    private LocalDateTime fechaHora;
}
