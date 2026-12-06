package com.bexai.inventoryservice.dto;

import com.bexai.inventoryservice.enums.NivelOcupacion;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CapacidadCentroResponse {
    private Long sucursalId;
    private String nombreSucursal;
    private String ciudad;
    private String region;
    private Integer skusDistintos;
    private Long unidadesAlmacenadas;
    private Long ubicacionesOcupadas;
    private Long capacidadMaximaUnidades;
    private Double porcentajeOcupacion;
    private NivelOcupacion nivel;
    private String estado;
}
