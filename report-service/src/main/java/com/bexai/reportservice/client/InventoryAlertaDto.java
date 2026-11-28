package com.bexai.reportservice.client;

import java.time.LocalDateTime;

import lombok.Data;

@Data
public class InventoryAlertaDto {
    private String id;
    private String sku;
    private String severidad;
    private LocalDateTime fechaHora;
    private Boolean atendida;
}
