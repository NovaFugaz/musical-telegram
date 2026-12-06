package com.bexai.inventoryservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricasJornadaResponse {
    private Integer contados;
    private Integer revision;
    private Integer incongruencia;
    private Integer pasillosOk;
    private Integer pasillosTotal;
}