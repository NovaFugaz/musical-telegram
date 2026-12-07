package com.bexai.inventoryservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BalanceAnioVsMesResponse {

    private Integer anio;
    private Integer mes;
    private String nombreMes;
    private Integer conteosAnio;
    private Integer conteosMes;
    private Long mermaUnidadesAnio;
    private Long mermaUnidadesMes;
    private Double mermaValorizadaAnio;
    private Double mermaValorizadaMes;
    private Double mesAnteriorValorStock;
    private Integer alertasAnio;
    private Integer alertasMes;
    private Integer solicitudesAnio;
    private Integer solicitudesMes;
    private Double porcentajeMermaMesSobreAnio;
    private Double variacionAnioPorcentaje;
}
