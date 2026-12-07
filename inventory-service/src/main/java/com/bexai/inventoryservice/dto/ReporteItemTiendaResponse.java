package com.bexai.inventoryservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReporteItemTiendaResponse {
    private Long sucursalId;
    private String nombreSucursal;
    private String ciudad;
    private String region;
    private Integer skusRegistrados;
    private Long unidadesTotales;
    private Double valorInventario;
    private Integer skusEnQuiebre;
    private Integer skusBajoMinimo;
    private Integer solicitudesPendientes;
    private Double mermaValorizadaMes;
    private Integer cantidadMermas;
    private Double porcentajeDescalce;
    private Double montoDescalce;
}
