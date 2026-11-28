package com.bexai.reportservice.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bexai.reportservice.client.CatalogClient;
import com.bexai.reportservice.client.CatalogPageDto;
import com.bexai.reportservice.client.CatalogProductoDto;
import com.bexai.reportservice.client.CatalogSucursalDto;
import com.bexai.reportservice.client.InventoryAlertaDto;
import com.bexai.reportservice.client.InventoryClient;
import com.bexai.reportservice.client.InventoryConteoDto;
import com.bexai.reportservice.client.InventorySolicitudDto;
import com.bexai.reportservice.client.InventoryStockDto;
import com.bexai.reportservice.dto.DatosReporte;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;

import org.mockito.InOrder;

import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
class ReporteRepositoryTest {

    @Mock
    private CatalogClient catalogClient;

    @Mock
    private InventoryClient inventoryClient;

    @InjectMocks
    private ReporteRepository reporteRepository;

    @Test
    void cargarDatos_ConDosSucursales_JuntaLosDatosDeTodas() {
        when(catalogClient.listarSucursales()).thenReturn(List.of(sucursal(1L), sucursal(2L)));

        CatalogPageDto<CatalogProductoDto> pagina = new CatalogPageDto<>();
        pagina.setContent(List.of(producto("SKU-1"), producto("SKU-2")));
        pagina.setTotalPages(1);
        when(catalogClient.listarProductos("", 0, 100)).thenReturn(pagina);

        when(inventoryClient.listarStock(1L)).thenReturn(List.of(stock("SKU-1", 1L), stock("SKU-2", 1L)));
        when(inventoryClient.listarConteos(1L)).thenReturn(List.of(conteo("SKU-1", 1L)));
        when(inventoryClient.listarSolicitudes(1L)).thenReturn(List.of(solicitud("SKU-1", 1L)));
        when(inventoryClient.listarStock(2L)).thenReturn(List.of(stock("SKU-1", 2L)));
        when(inventoryClient.listarConteos(2L)).thenReturn(List.of(conteo("SKU-2", 2L)));
        when(inventoryClient.listarSolicitudes(2L)).thenReturn(List.of());
        when(inventoryClient.listarAlertas()).thenReturn(List.of(new InventoryAlertaDto()));
       
        DatosReporte datos = reporteRepository.cargarDatos();
        assertEquals(2, datos.getSucursales().size());
        assertEquals(2, datos.getProductos().size());
        assertEquals(3, datos.getStock().size());      
        assertEquals(2, datos.getConteos().size());   
        assertEquals(1, datos.getSolicitudes().size());  
        assertEquals(1, datos.getAlertas().size());

        verify(inventoryClient, times(1)).listarStock(1L);
        verify(inventoryClient, times(1)).listarStock(2L);
        verify(inventoryClient, times(1)).listarConteos(1L);
        verify(inventoryClient, times(1)).listarConteos(2L);
        verify(inventoryClient, times(1)).listarSolicitudes(1L);
        verify(inventoryClient, times(1)).listarSolicitudes(2L);
        verify(inventoryClient, times(1)).listarAlertas();
        verify(catalogClient, times(1)).listarSucursales();
        verify(catalogClient, times(1)).listarProductos("", 0, 100);
    }

    private CatalogSucursalDto sucursal(Long id) {
        CatalogSucursalDto s = new CatalogSucursalDto();
        s.setIdSucursal(id);
        return s;
    }

    private CatalogProductoDto producto(String sku) {
        CatalogProductoDto p = new CatalogProductoDto();
        p.setSku(sku);
        return p;
    }

    private InventoryStockDto stock(String sku, Long sucursalId) {
        InventoryStockDto s = new InventoryStockDto();
        s.setSku(sku);
        s.setSucursalId(sucursalId);
        return s;
    }

    private InventoryConteoDto conteo(String sku, Long sucursalId) {
        InventoryConteoDto c = new InventoryConteoDto();
        c.setSku(sku);
        c.setSucursalId(sucursalId);
        return c;
    }

    private InventorySolicitudDto solicitud(String sku, Long sucursalId) {
        InventorySolicitudDto s = new InventorySolicitudDto();
        s.setSku(sku);
        s.setSucursalId(sucursalId);
        return s;
    }

    @SafeVarargs
    private CatalogPageDto<CatalogProductoDto> paginaDe(int totalPaginas, CatalogProductoDto... productos) {
        CatalogPageDto<CatalogProductoDto> pagina = new CatalogPageDto<>();
        pagina.setContent(List.of(productos));
        pagina.setTotalPages(totalPaginas);
        return pagina;
    }

    @Test
    void cargarDatos_ConProductosEnTresPaginas_RecorreTodasLasPaginas() {
        when(catalogClient.listarSucursales()).thenReturn(List.of());
        when(inventoryClient.listarAlertas()).thenReturn(List.of());

        when(catalogClient.listarProductos("", 0, 100))
                .thenReturn(paginaDe(3, producto("SKU-1"), producto("SKU-2")));
        when(catalogClient.listarProductos("", 1, 100))
                .thenReturn(paginaDe(3, producto("SKU-3"), producto("SKU-4")));
        when(catalogClient.listarProductos("", 2, 100))
                .thenReturn(paginaDe(3, producto("SKU-5")));

        DatosReporte datos = reporteRepository.cargarDatos();

        assertEquals(5, datos.getProductos().size());
        assertEquals("SKU-1", datos.getProductos().get(0).getSku());
        assertEquals("SKU-3", datos.getProductos().get(2).getSku());
        assertEquals("SKU-5", datos.getProductos().get(4).getSku());

        InOrder orden = inOrder(catalogClient);
        orden.verify(catalogClient).listarProductos("", 0, 100);
        orden.verify(catalogClient).listarProductos("", 1, 100);
        orden.verify(catalogClient).listarProductos("", 2, 100);
        verify(catalogClient, never()).listarProductos("", 3, 100);
    }

    @Test
    void cargarDatos_ConRespuestasNulas_RetornaListasVaciasSinFallar() {
        when(catalogClient.listarSucursales()).thenReturn(List.of(sucursal(1L)));
        when(catalogClient.listarProductos("", 0, 100)).thenReturn(null);  
        when(inventoryClient.listarStock(1L)).thenReturn(null);
        when(inventoryClient.listarConteos(1L)).thenReturn(null);
        when(inventoryClient.listarSolicitudes(1L)).thenReturn(null);
        when(inventoryClient.listarAlertas()).thenReturn(null);

        DatosReporte datos = reporteRepository.cargarDatos();

        assertEquals(1, datos.getSucursales().size());
        assertTrue(datos.getProductos().isEmpty());
        assertTrue(datos.getStock().isEmpty());
        assertTrue(datos.getConteos().isEmpty());
        assertTrue(datos.getSolicitudes().isEmpty());
        assertTrue(datos.getAlertas().isEmpty());

        verify(catalogClient, times(1)).listarProductos("", 0, 100);
        verify(catalogClient, never()).listarProductos("", 1, 100);
    }

}
