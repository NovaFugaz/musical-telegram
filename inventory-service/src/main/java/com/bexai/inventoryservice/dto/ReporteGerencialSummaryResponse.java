package com.bexai.inventoryservice.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReporteGerencialSummaryResponse {
    private Integer totalSucursales;
    private Integer totalProductosActivos;
    private Long unidadesTotales;
    private Double valorInventarioTotal;
    private Integer skusEnQuiebre;
    private Integer skusBajoMinimo;
    private Integer alertasActivas;
    private Integer alertasCriticas;
    private Integer solicitudesPendientes;
    private Integer solicitudesUrgentes;
    private Double mermaValorizadaMes;
    private LocalDateTime generadoEn;

    private Long capacidadRedTotales;
    private Double porcentajeOcupacionRed;
    private Double porcentajeCuadratura;
    private Double variacionCuadratura;
    private Double metaCuadratura;
}
