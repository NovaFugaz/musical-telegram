package com.bexai.reportservice.dto;

import java.util.List;

import com.bexai.reportservice.client.CatalogProductoDto;
import com.bexai.reportservice.client.CatalogSucursalDto;
import com.bexai.reportservice.client.InventoryAlertaDto;
import com.bexai.reportservice.client.InventoryConteoDto;
import com.bexai.reportservice.client.InventorySolicitudDto;
import com.bexai.reportservice.client.InventoryStockDto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatosReporte {
    private List<CatalogSucursalDto> sucursales;
    private List<CatalogProductoDto> productos;
    private List<InventoryStockDto> stock;
    private List<InventoryAlertaDto> alertas;
    private List<InventoryConteoDto> conteos;
    private List<InventorySolicitudDto> solicitudes;
}
