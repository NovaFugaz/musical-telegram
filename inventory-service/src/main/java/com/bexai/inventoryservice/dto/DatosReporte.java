package com.bexai.inventoryservice.dto;

import java.util.List;

import com.bexai.inventoryservice.model.Alerta;
import com.bexai.inventoryservice.model.ConteoFisico;
import com.bexai.inventoryservice.model.InventarioSucursal;
import com.bexai.inventoryservice.model.Producto;
import com.bexai.inventoryservice.model.SolicitudReposicion;
import com.bexai.inventoryservice.model.Sucursal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatosReporte {
    private List<Sucursal> sucursales;
    private List<Producto> productos;
    private List<InventarioSucursal> stock;
    private List<Alerta> alertas;
    private List<ConteoFisico> conteos;
    private List<SolicitudReposicion> solicitudes;
}
