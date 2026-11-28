package com.bexai.reportservice.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.bexai.reportservice.client.CatalogClient;
import com.bexai.reportservice.client.CatalogPageDto;
import com.bexai.reportservice.client.CatalogProductoDto;
import com.bexai.reportservice.client.CatalogSucursalDto;
import com.bexai.reportservice.client.InventoryClient;
import com.bexai.reportservice.client.InventoryConteoDto;
import com.bexai.reportservice.client.InventorySolicitudDto;
import com.bexai.reportservice.client.InventoryStockDto;
import com.bexai.reportservice.dto.DatosReporte;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Repository 
@RequiredArgsConstructor 
@Slf4j
public class ReporteRepository {

    private static final int TAMANO_PAGINA = 100;

    private final CatalogClient catalogClient;
    private final InventoryClient inventoryClient;

    public DatosReporte cargarDatos() {
        List<CatalogSucursalDto> sucursales = vacioSiNulo(catalogClient.listarSucursales());

        List<InventoryStockDto> stock = new ArrayList<>();
        List<InventoryConteoDto> conteos = new ArrayList<>();
        List<InventorySolicitudDto> solicitudes = new ArrayList<>();

        for (CatalogSucursalDto sucursal : sucursales) {
            Long id = sucursal.getIdSucursal();
            stock.addAll(vacioSiNulo(inventoryClient.listarStock(id)));
            conteos.addAll(vacioSiNulo(inventoryClient.listarConteos(id)));
            solicitudes.addAll(vacioSiNulo(inventoryClient.listarSolicitudes(id)));
        }

        DatosReporte datos = DatosReporte.builder()
                .sucursales(sucursales)
                .productos(listarProductosActivos())
                .stock(stock)
                .alertas(vacioSiNulo(inventoryClient.listarAlertas()))
                .conteos(conteos)
                .solicitudes(solicitudes)
                .build();

        log.debug("Datos de reporte cargados: {} sucursales, {} productos, {} filas de stock",
                datos.getSucursales().size(), datos.getProductos().size(), datos.getStock().size());
        return datos;
    }

    private List<CatalogProductoDto> listarProductosActivos() {
        List<CatalogProductoDto> productos = new ArrayList<>();
        int pagina = 0;
        int totalPaginas = 1;

        while (pagina < totalPaginas) {
            CatalogPageDto<CatalogProductoDto> resultado = catalogClient.listarProductos("", pagina, TAMANO_PAGINA);
            if (resultado == null || resultado.getContent() == null) {
                break;
            }
            productos.addAll(resultado.getContent());
            totalPaginas = resultado.getTotalPages();
            pagina++;
        }
        return productos;
    }

    private <T> List<T> vacioSiNulo(List<T> lista) {
        return (lista == null) ? List.of() : lista;
    }
}
