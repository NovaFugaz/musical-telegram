package com.bexai.inventoryservice.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bexai.inventoryservice.dto.DatosReporte;
import com.bexai.inventoryservice.model.Alerta;
import com.bexai.inventoryservice.model.ConteoFisico;
import com.bexai.inventoryservice.model.InventarioSucursal;
import com.bexai.inventoryservice.model.Producto;
import com.bexai.inventoryservice.model.SolicitudReposicion;
import com.bexai.inventoryservice.model.Sucursal;

@ExtendWith(MockitoExtension.class)
class ReporteRepositoryTest {

    @Mock
    private SucursalRepository sucursalRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private InventarioSucursalRepository inventarioSucursalRepository;

    @Mock
    private AlertaRepository alertaRepository;

    @Mock
    private ConteoFisicoRepository conteoFisicoRepository;

    @Mock
    private SolicitudReposicionRepository solicitudReposicionRepository;

    @InjectMocks
    private ReporteRepository reporteRepository;

    @Test
    void cargarDatos_ConRepositoriosLocales_JuntaTodosLosDatos() {
        when(sucursalRepository.findAll()).thenReturn(List.of(sucursal(1L), sucursal(2L)));
        when(productoRepository.findByActivoTrue()).thenReturn(List.of(producto("SKU-1"), producto("SKU-2")));
        when(inventarioSucursalRepository.findAll()).thenReturn(List.of(
                stock("SKU-1", 1L), stock("SKU-2", 1L), stock("SKU-1", 2L)));
        when(conteoFisicoRepository.findAll()).thenReturn(List.of(conteo("SKU-1", 1L), conteo("SKU-2", 2L)));
        when(solicitudReposicionRepository.findAll()).thenReturn(List.of(solicitud("SKU-1", 1L)));
        when(alertaRepository.findAll()).thenReturn(List.of(new Alerta()));

        DatosReporte datos = reporteRepository.cargarDatos();

        assertEquals(2, datos.getSucursales().size());
        assertEquals(2, datos.getProductos().size());
        assertEquals(3, datos.getStock().size());
        assertEquals(2, datos.getConteos().size());
        assertEquals(1, datos.getSolicitudes().size());
        assertEquals(1, datos.getAlertas().size());

        verify(sucursalRepository, times(1)).findAll();
        verify(productoRepository, times(1)).findByActivoTrue();
        verify(inventarioSucursalRepository, times(1)).findAll();
        verify(alertaRepository, times(1)).findAll();
        verify(conteoFisicoRepository, times(1)).findAll();
        verify(solicitudReposicionRepository, times(1)).findAll();
    }

    @Test
    void cargarDatos_ConRespuestasNulas_RetornaListasVaciasSinFallar() {
        when(sucursalRepository.findAll()).thenReturn(List.of(sucursal(1L)));
        when(productoRepository.findByActivoTrue()).thenReturn(null);
        when(inventarioSucursalRepository.findAll()).thenReturn(null);
        when(alertaRepository.findAll()).thenReturn(null);
        when(conteoFisicoRepository.findAll()).thenReturn(null);
        when(solicitudReposicionRepository.findAll()).thenReturn(null);

        DatosReporte datos = reporteRepository.cargarDatos();

        assertEquals(1, datos.getSucursales().size());
        assertTrue(datos.getProductos().isEmpty());
        assertTrue(datos.getStock().isEmpty());
        assertTrue(datos.getConteos().isEmpty());
        assertTrue(datos.getSolicitudes().isEmpty());
        assertTrue(datos.getAlertas().isEmpty());
    }

    private Sucursal sucursal(Long id) {
        Sucursal s = new Sucursal();
        s.setIdSucursal(id);
        return s;
    }

    private Producto producto(String sku) {
        Producto p = new Producto();
        p.setSku(sku);
        return p;
    }

    private InventarioSucursal stock(String sku, Long sucursalId) {
        InventarioSucursal s = new InventarioSucursal();
        s.setSku(sku);
        s.setSucursalId(sucursalId);
        return s;
    }

    private ConteoFisico conteo(String sku, Long sucursalId) {
        ConteoFisico c = new ConteoFisico();
        c.setSku(sku);
        c.setSucursalId(sucursalId);
        return c;
    }

    private SolicitudReposicion solicitud(String sku, Long sucursalId) {
        SolicitudReposicion s = new SolicitudReposicion();
        s.setSku(sku);
        s.setSucursalId(sucursalId);
        return s;
    }
}
