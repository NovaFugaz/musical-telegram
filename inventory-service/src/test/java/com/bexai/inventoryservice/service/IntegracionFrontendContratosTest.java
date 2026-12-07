package com.bexai.inventoryservice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.bexai.inventoryservice.dto.AlertaRequest;
import com.bexai.inventoryservice.dto.BalanceAnioVsMesResponse;
import com.bexai.inventoryservice.dto.ConteoResponse;
import com.bexai.inventoryservice.dto.DatosReporte;
import com.bexai.inventoryservice.dto.ProductoRequest;
import com.bexai.inventoryservice.dto.ProductoResponse;
import com.bexai.inventoryservice.dto.ProductoStockRequest;
import com.bexai.inventoryservice.dto.ReporteItemTiendaResponse;
import com.bexai.inventoryservice.dto.SolicitudEstadoRequest;
import com.bexai.inventoryservice.enums.AccionTarea;
import com.bexai.inventoryservice.enums.SeveridadAlerta;
import com.bexai.inventoryservice.enums.TipoTarea;
import com.bexai.inventoryservice.enums.Turno;
import com.bexai.inventoryservice.enums.UnidadMedida;
import com.bexai.inventoryservice.model.Alerta;
import com.bexai.inventoryservice.model.ConteoFisico;
import com.bexai.inventoryservice.model.InventarioSucursal;
import com.bexai.inventoryservice.model.Jornada;
import com.bexai.inventoryservice.model.Producto;
import com.bexai.inventoryservice.model.SolicitudReposicion;
import com.bexai.inventoryservice.model.Sucursal;
import com.bexai.inventoryservice.model.Tarea;
import com.bexai.inventoryservice.model.Ubicacion;
import com.bexai.inventoryservice.repository.AlertaRepository;
import com.bexai.inventoryservice.repository.ConteoFisicoRepository;
import com.bexai.inventoryservice.repository.InventarioSucursalRepository;
import com.bexai.inventoryservice.repository.JornadaRepository;
import com.bexai.inventoryservice.repository.ProductoRepository;
import com.bexai.inventoryservice.repository.ReporteRepository;
import com.bexai.inventoryservice.repository.SolicitudReposicionRepository;
import com.bexai.inventoryservice.repository.SucursalRepository;
import com.bexai.inventoryservice.repository.TareaRepository;

@ExtendWith(MockitoExtension.class)
class IntegracionFrontendContratosTest {

    @Mock private ProductoRepository productoRepository;
    @Mock private InventarioSucursalRepository inventarioRepository;
    @Mock private SucursalRepository sucursalRepository;
    @Mock private ConteoFisicoRepository conteoRepository;
    @Mock private AlertaRepository alertaRepository;
    @Mock private TareaRepository tareaRepository;
    @Mock private JornadaRepository jornadaRepository;
    @Mock private SolicitudReposicionRepository solicitudRepository;
    @Mock private ReporteRepository reporteRepository;

    @Test
    void productoService_CrearConQrYSinOpcionales_AsignaDefaultsYRegistraConteoEnActualizarStock() {
        ProductoService service = new ProductoService(
                productoRepository, inventarioRepository, sucursalRepository, conteoRepository, alertaRepository);

        ProductoRequest req = new ProductoRequest();
        req.setSku("QR-PROD-01");
        req.setEan13("");
        req.setNombre("Producto Escaneado QR");

        when(productoRepository.save(any(Producto.class))).thenAnswer(i -> i.getArgument(0));
        ProductoResponse creado = service.crear(req);

        assertEquals(UnidadMedida.UN, creado.getUnidadMedida());
        assertEquals(0.0, creado.getValor());
        assertEquals(5, creado.getStockMinimo());

        Producto prod = new Producto(1L, "QR-PROD-01", "QR-PROD-01", "Prod QR", null, UnidadMedida.UN, 5000.0, 5, true);
        InventarioSucursal inv = new InventarioSucursal(1L, "QR-PROD-01", 1L, 10, new Ubicacion("Principal", "B-04", "1", "1"));
        when(productoRepository.findBySkuIgnoreCase("QR-PROD-01")).thenReturn(Optional.of(prod));
        when(sucursalRepository.existsById(1L)).thenReturn(true);
        when(inventarioRepository.findBySkuIgnoreCaseAndSucursalId("QR-PROD-01", 1L)).thenReturn(Optional.of(inv));
        when(inventarioRepository.save(any(InventarioSucursal.class))).thenAnswer(i -> i.getArgument(0));
        when(alertaRepository.existsBySkuIgnoreCaseAndAtendidaFalse("QR-PROD-01")).thenReturn(false);

        ProductoStockRequest stockReq = new ProductoStockRequest();
        stockReq.setSucursalId(1L);
        stockReq.setNuevoStock(0);

        service.actualizarStock("QR-PROD-01", stockReq, "OP-1001");

        ArgumentCaptor<ConteoFisico> conteoCaptor = ArgumentCaptor.forClass(ConteoFisico.class);
        verify(conteoRepository).save(conteoCaptor.capture());
        assertEquals(-10, conteoCaptor.getValue().getDiferencia());
        assertEquals("OP-1001", conteoCaptor.getValue().getOperadorCodigo());

        ArgumentCaptor<Alerta> alertaCaptor = ArgumentCaptor.forClass(Alerta.class);
        verify(alertaRepository).save(alertaCaptor.capture());
        assertEquals(SeveridadAlerta.QUIEBRE_CRITICO, alertaCaptor.getValue().getSeveridad());
    }

    @Test
    void alertaService_EmitirConEanVacio_EnriqueceYAsignaTareaAlOperadorConMenosCarga() {
        AlertaService alertaService = new AlertaService(
                alertaRepository, productoRepository, tareaRepository, jornadaRepository, inventarioRepository);

        Producto prod = new Producto(1L, "SKU-3361284", "7805541299831", "Disco Norton", null, UnidadMedida.CJ, 12500.0, 25, true);
        when(productoRepository.buscarPorCodigo("SKU-3361284")).thenReturn(Optional.of(prod));
        when(alertaRepository.save(any(Alerta.class))).thenAnswer(i -> i.getArgument(0));
        when(tareaRepository.existsByTituloIgnoreCaseAndCompletadaFalse(any())).thenReturn(false);

        Jornada j1 = new Jornada(1L, "OP-1001", 1L, Turno.TARDE, LocalDateTime.now(), null);
        Jornada j2 = new Jornada(2L, "OP-1004", 1L, Turno.MANANA, LocalDateTime.now(), null);
        when(jornadaRepository.findBySucursalIdAndFechaFinIsNull(1L)).thenReturn(List.of(j1, j2));

        Tarea tExistente = new Tarea(1L, "OP-1001", "Conteo", "det", AccionTarea.INICIAR, TipoTarea.CONTEO, 1L, "B-04", false);
        when(tareaRepository.findBySucursalIdOrderByIdAsc(1L)).thenReturn(List.of(tExistente));
        when(inventarioRepository.findBySkuIgnoreCaseAndSucursalId("SKU-3361284", 1L))
                .thenReturn(Optional.of(new InventarioSucursal(1L, "SKU-3361284", 1L, 0, new Ubicacion("Principal", "B-02", "2", "1"))));

        AlertaRequest req = new AlertaRequest();
        req.setTituloAlerta("QUIEBRE ACTIVO DECLARADO");
        req.setSku("SKU-3361284");
        req.setEan13("");
        req.setNombreProducto("Disco Norton");
        req.setStockActual(0);
        req.setStockRequerido(25);
        req.setSeveridad(SeveridadAlerta.QUIEBRE_CRITICO);
        req.setSucursalId(1L);

        var resp = alertaService.emitir(req);
        assertEquals("7805541299831", resp.getEan13());

        ArgumentCaptor<Tarea> tareaCaptor = ArgumentCaptor.forClass(Tarea.class);
        verify(tareaRepository).save(tareaCaptor.capture());
        assertEquals("OP-1004", tareaCaptor.getValue().getOperadorCodigo());
        assertEquals(TipoTarea.RECONTEO, tareaCaptor.getValue().getTipo());
        assertEquals("B-02", tareaCaptor.getValue().getPasillo());
    }

    @Test
    void conteoService_ListarSinEstado_DevuelveSoloPendientesConDescalceYPasillo() {
        ProductoService prodSvc = new ProductoService(productoRepository, inventarioRepository, sucursalRepository, conteoRepository, alertaRepository);
        ConteoFisicoService conteoService = new ConteoFisicoService(conteoRepository, productoRepository, prodSvc, inventarioRepository);

        ConteoFisico c1 = new ConteoFisico(1L, "SKU-7704219", 24, 21, -3, "Merma", "OP-1001", 1L, LocalDateTime.now(), "Pendiente");
        ConteoFisico c2 = new ConteoFisico(2L, "SKU-7704219", 24, 24, 0, "OK", "OP-1001", 1L, LocalDateTime.now(), "Pendiente");
        when(conteoRepository.findBySucursalIdAndEstadoOrderByFechaHoraDesc(1L, "Pendiente")).thenReturn(List.of(c1, c2));
        when(inventarioRepository.findBySkuIgnoreCaseAndSucursalId("SKU-7704219", 1L))
                .thenReturn(Optional.of(new InventarioSucursal(1L, "SKU-7704219", 1L, 24, new Ubicacion("Principal", "B-04", "3", "2"))));

        List<ConteoResponse> res = conteoService.listarPorSucursal(1L);
        assertEquals(1, res.size());
        assertEquals("B-04", res.get(0).getPasillo());
    }

    @Test
    void solicitudReposicion_EnTransitoACompletada_SumaStockRecibido() {
        SolicitudReposicionService service = new SolicitudReposicionService(solicitudRepository, inventarioRepository);
        SolicitudReposicion sol = new SolicitudReposicion(
                5L, "SKU-8841920", "Taladro", 15, "Proveedor Directo", "Normal", "obs", "En Tránsito", LocalDateTime.now(), 1L);
        InventarioSucursal inv = new InventarioSucursal(1L, "SKU-8841920", 1L, 3, new Ubicacion("Principal", "A-12", "1", "1"));

        when(solicitudRepository.findById(5L)).thenReturn(Optional.of(sol));
        when(solicitudRepository.save(sol)).thenReturn(sol);
        when(inventarioRepository.findBySkuIgnoreCaseAndSucursalId("SKU-8841920", 1L)).thenReturn(Optional.of(inv));

        SolicitudEstadoRequest estadoReq = new SolicitudEstadoRequest();
        estadoReq.setEstado("Completada");
        service.actualizarEstado(5L, estadoReq);

        assertEquals(18, inv.getStockTienda());
        verify(inventarioRepository).save(inv);
    }

    @Test
    void reporteGerencial_TiendasYBalance_IncluyenNuevosCamposDeFrontend() {
        ReporteGerencialService service = new ReporteGerencialService(reporteRepository);
        ReflectionTestUtils.setField(service, "capacidadPorDefecto", 200L);

        LocalDateTime ahora = LocalDateTime.now();
        Sucursal s1 = new Sucursal();
        s1.setIdSucursal(1L);
        s1.setNombreSucursal("CD Pudahuel");

        Producto p1 = new Producto(1L, "SKU-1", "1234567890123", "Prod", null, UnidadMedida.UN, 1000.0, 5, true);
        InventarioSucursal st = new InventarioSucursal(1L, "SKU-1", 1L, 20, null);
        ConteoFisico cMes = new ConteoFisico(1L, "SKU-1", 20, 17, -3, "Merma", "OP-1001", 1L, ahora, "Pendiente");
        ConteoFisico cMesPrev = new ConteoFisico(2L, "SKU-1", 20, 18, -2, "Merma", "OP-1001", 1L, ahora.minusMonths(1), "Aprobado");
        ConteoFisico cAnioPrev = new ConteoFisico(3L, "SKU-1", 20, 16, -4, "Merma", "OP-1001", 1L, ahora.minusYears(1), "Aprobado");

        DatosReporte datos = DatosReporte.builder()
                .sucursales(List.of(s1))
                .productos(List.of(p1))
                .stock(List.of(st))
                .conteos(List.of(cMes, cMesPrev, cAnioPrev))
                .alertas(List.of())
                .solicitudes(List.of())
                .build();

        ReporteItemTiendaResponse tienda = service.tiendas(datos).get(0);
        assertEquals(3, tienda.getCantidadMermas());
        assertEquals(3000.0, tienda.getMontoDescalce());
        assertEquals(15.0, tienda.getPorcentajeDescalce());

        BalanceAnioVsMesResponse balance = service.balance(datos);
        assertEquals(2000.0, balance.getMesAnteriorValorStock());
        assertNotNull(balance.getVariacionAnioPorcentaje());
    }
}
