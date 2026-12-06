package com.bexai.inventoryservice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.bexai.inventoryservice.dto.BalanceAnioVsMesResponse;
import com.bexai.inventoryservice.dto.CapacidadCentroResponse;
import com.bexai.inventoryservice.dto.DatosReporte;
import com.bexai.inventoryservice.dto.ReporteGerencialSummaryResponse;
import com.bexai.inventoryservice.dto.ReporteItemTiendaResponse;
import com.bexai.inventoryservice.enums.NivelOcupacion;
import com.bexai.inventoryservice.enums.SeveridadAlerta;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.model.Alerta;
import com.bexai.inventoryservice.model.ConteoFisico;
import com.bexai.inventoryservice.model.InventarioSucursal;
import com.bexai.inventoryservice.model.Producto;
import com.bexai.inventoryservice.model.SolicitudReposicion;
import com.bexai.inventoryservice.model.Sucursal;
import com.bexai.inventoryservice.model.Ubicacion;
import com.bexai.inventoryservice.repository.ReporteRepository;

@ExtendWith(MockitoExtension.class)
class ReporteGerencialServiceTest {

    @Mock
    private ReporteRepository reporteRepository;

    @InjectMocks
    private ReporteGerencialService reporteService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(reporteService, "capacidadPorDefecto", 200L);
    }

    @Test
    void summary_ConDatosVariados_CalculaTodosLosIndicadores() {
        LocalDateTime ahora = LocalDateTime.now();

        DatosReporte datos = DatosReporte.builder()
                .sucursales(List.of(sucursal(1L, "Bodega Central"), sucursal(2L, "Sucursal Valparaíso")))
                .productos(List.of(
                        producto("SKU-1", 1000.0, 10),
                        producto("SKU-2", 500.0, 5)))
                .stock(List.of(
                        stock("SKU-1", 1L, 20),
                        stock("SKU-2", 1L, 0),
                        stock("SKU-1", 2L, 4)))
                .alertas(List.of(
                        alerta(SeveridadAlerta.QUIEBRE_CRITICO, false),
                        alerta(SeveridadAlerta.STOCK_CRITICO_INMINENTE, null),
                        alerta(SeveridadAlerta.ADVERTENCIA_PREVENTIVA, false),
                        alerta(SeveridadAlerta.QUIEBRE_CRITICO, true)))
                .solicitudes(List.of(
                        solicitud("Pendiente", "Urgente"),
                        solicitud("pendiente", "Normal"),
                        solicitud("Completada", "Urgente")))
                .conteos(List.of(
                        conteo("SKU-1", -3, ahora),
                        conteo("SKU-2", -2, ahora),
                        conteo("SKU-1", 5, ahora),
                        conteo("SKU-1", -10, ahora.minusYears(1))))
                .build();

        when(reporteRepository.cargarDatos()).thenReturn(datos);

        ReporteGerencialSummaryResponse r = reporteService.summary();
        assertEquals(2, r.getTotalSucursales());
        assertEquals(2, r.getTotalProductosActivos());
        assertEquals(24L, r.getUnidadesTotales());
        assertEquals(24000.0, r.getValorInventarioTotal(), 0.001);
        assertEquals(1, r.getSkusEnQuiebre());
        assertEquals(1, r.getSkusBajoMinimo());
        assertEquals(3, r.getAlertasActivas());
        assertEquals(2, r.getAlertasCriticas());
        assertEquals(2, r.getSolicitudesPendientes());
        assertEquals(1, r.getSolicitudesUrgentes());
        assertEquals(4000.0, r.getMermaValorizadaMes(), 0.001);
        assertNotNull(r.getGeneradoEn());
        verify(reporteRepository, times(1)).cargarDatos();
    }

    private Sucursal sucursal(Long id, String nombre) {
        Sucursal s = new Sucursal();
        s.setIdSucursal(id);
        s.setNombreSucursal(nombre);
        return s;
    }

    private Producto producto(String sku, double valor, int stockMinimo) {
        Producto p = new Producto();
        p.setSku(sku);
        p.setValor(valor);
        p.setStockMinimo(stockMinimo);
        return p;
    }

    private InventarioSucursal stock(String sku, Long sucursalId, Integer cantidad) {
        InventarioSucursal s = new InventarioSucursal();
        s.setSku(sku);
        s.setSucursalId(sucursalId);
        s.setStockTienda(cantidad);
        return s;
    }

    private Alerta alerta(SeveridadAlerta severidad, Boolean atendida) {
        Alerta a = new Alerta();
        a.setSeveridad(severidad);
        a.setAtendida(atendida);
        return a;
    }

    private SolicitudReposicion solicitud(String estado, String prioridad) {
        SolicitudReposicion s = new SolicitudReposicion();
        s.setEstado(estado);
        s.setPrioridad(prioridad);
        return s;
    }

    private ConteoFisico conteo(String sku, Integer diferencia, LocalDateTime fecha) {
        ConteoFisico c = new ConteoFisico();
        c.setSku(sku);
        c.setDiferencia(diferencia);
        c.setFechaHora(fecha);
        return c;
    }

    private Ubicacion ubicacion(String zona, String pasillo, String estante, String nivel) {
        Ubicacion u = new Ubicacion();
        u.setZona(zona);
        u.setPasillo(pasillo);
        u.setEstante(estante);
        u.setNivel(nivel);
        return u;
    }

    private InventarioSucursal stockEn(String sku, Long sucursalId, Integer cantidad, Ubicacion ubicacion) {
        InventarioSucursal s = stock(sku, sucursalId, cantidad);
        s.setUbicacion(ubicacion);
        return s;
    }

    private SolicitudReposicion solicitudEn(Long sucursalId, String estado) {
        SolicitudReposicion s = solicitud(estado, "Normal");
        s.setSucursalId(sucursalId);
        return s;
    }

    private ConteoFisico conteoEn(Long sucursalId, String sku, Integer diferencia, LocalDateTime fecha) {
        ConteoFisico c = conteo(sku, diferencia, fecha);
        c.setSucursalId(sucursalId);
        return c;
    }

    private Alerta alertaConFecha(LocalDateTime fecha) {
        Alerta a = alerta(SeveridadAlerta.ADVERTENCIA_PREVENTIVA, false);
        a.setFechaHora(fecha);
        return a;
    }

    private SolicitudReposicion solicitudConFecha(LocalDateTime fecha) {
        SolicitudReposicion s = solicitud("Pendiente", "Normal");
        s.setFechaIso(fecha);
        return s;
    }

    // generar resumen
    @Test
    void summary_SinDatos_RetornaTodosLosIndicadoresEnCero() {
        DatosReporte datos = DatosReporte.builder()
                .sucursales(List.of())
                .productos(List.of())
                .stock(List.of())
                .alertas(List.of())
                .conteos(List.of())
                .solicitudes(List.of())
                .build();

        when(reporteRepository.cargarDatos()).thenReturn(datos);

        ReporteGerencialSummaryResponse r = reporteService.summary();

        assertEquals(0, r.getTotalSucursales());
        assertEquals(0, r.getTotalProductosActivos());
        assertEquals(0L, r.getUnidadesTotales());
        assertEquals(0.0, r.getValorInventarioTotal(), 0.001);
        assertEquals(0, r.getSkusEnQuiebre());
        assertEquals(0, r.getSkusBajoMinimo());
        assertEquals(0, r.getAlertasActivas());
        assertEquals(0, r.getAlertasCriticas());
        assertEquals(0, r.getSolicitudesPendientes());
        assertEquals(0, r.getSolicitudesUrgentes());
        assertEquals(0.0, r.getMermaValorizadaMes(), 0.001);
        assertNotNull(r.getGeneradoEn());

        verify(reporteRepository, times(1)).cargarDatos();
    }

    // SKU desconocido
    @Test
    void summary_ConSkuFueraDelCatalogo_ContabilizaUnidadesPeroValorCero() {
        DatosReporte datos = DatosReporte.builder()
                .sucursales(List.of(sucursal(1L, "Bodega Central")))
                .productos(List.of(producto("SKU-1", 1000.0, 10)))
                .stock(List.of(
                        stock("SKU-FANTASMA", 1L, 8),
                        stock("SKU-1", 1L, 3),
                        stock("SKU-OTRO", 1L, 0)))
                .alertas(List.of())
                .solicitudes(List.of())
                .conteos(List.of(
                        conteo("SKU-FANTASMA", -5, LocalDateTime.now()))) // merma de un SKU sin valor
                .build();

        when(reporteRepository.cargarDatos()).thenReturn(datos);

        ReporteGerencialSummaryResponse r = reporteService.summary();

        assertEquals(11L, r.getUnidadesTotales());
        assertEquals(3000.0, r.getValorInventarioTotal(), 0.001);
        assertEquals(1, r.getSkusEnQuiebre());
        assertEquals(1, r.getSkusBajoMinimo());
        assertEquals(0.0, r.getMermaValorizadaMes(), 0.001);
        verify(reporteRepository, times(1)).cargarDatos();
    }

    // stock y capacidad centros
    @Test
    void capacidadCentros_CalculaOcupacionNivelUbicacionesYOrdena() {
        Ubicacion ubicacionA = ubicacion("A", "1", "1", "1");
        Ubicacion ubicacionB = ubicacion("B", "2", "2", "2");

        DatosReporte datos = DatosReporte.builder()
                .sucursales(List.of(
                        sucursal(3L, "Sucursal Concepción"),
                        sucursal(1L, "Bodega Central"),
                        sucursal(2L, "Sucursal Valparaíso")))
                .stock(List.of(
                        stockEn("SKU-1", 1L, 100, ubicacionA),
                        stockEn("SKU-2", 1L, 90, ubicacionA),
                        stockEn("SKU-3", 1L, 0, ubicacionB),
                        stockEn("SKU-1", 2L, 160, ubicacionB),
                        stockEn("SKU-1", 3L, 50, null)))
                .productos(List.of())
                .alertas(List.of())
                .conteos(List.of())
                .solicitudes(List.of())
                .build();
        List<CapacidadCentroResponse> resultado = reporteService.capacidadCentros(datos);

        assertEquals(3, resultado.size());

        CapacidadCentroResponse critico = resultado.get(0);
        assertEquals(1L, critico.getSucursalId());
        assertEquals(3, critico.getSkusDistintos());
        assertEquals(190L, critico.getUnidadesAlmacenadas());
        assertEquals(1L, critico.getUbicacionesOcupadas());
        assertEquals(200L, critico.getCapacidadMaximaUnidades());
        assertEquals(95.0, critico.getPorcentajeOcupacion(), 0.001);
        assertEquals(NivelOcupacion.CRITICA, critico.getNivel());

        CapacidadCentroResponse alto = resultado.get(1);
        assertEquals(2L, alto.getSucursalId());
        assertEquals(80.0, alto.getPorcentajeOcupacion(), 0.001);
        assertEquals(NivelOcupacion.ALTA, alto.getNivel());

        CapacidadCentroResponse normal = resultado.get(2);
        assertEquals(3L, normal.getSucursalId());
        assertEquals(0L, normal.getUbicacionesOcupadas());
        assertEquals(25.0, normal.getPorcentajeOcupacion(), 0.001);
        assertEquals(NivelOcupacion.NORMAL, normal.getNivel());

        verifyNoInteractions(reporteRepository);
    }

    // capacidad en 0 no produce una división por 0
    @Test
    void capacidadCentros_ConCapacidadCero_PorcentajeCeroYNivelNormal() {
        ReflectionTestUtils.setField(reporteService, "capacidadPorDefecto", 0L);

        DatosReporte datos = DatosReporte.builder()
                .sucursales(List.of(sucursal(1L, "Bodega Central")))
                .stock(List.of(
                        stockEn("SKU-1", 1L, 50, ubicacion("A", "1", "1", "1"))))
                .productos(List.of())
                .alertas(List.of())
                .conteos(List.of())
                .solicitudes(List.of())
                .build();
        List<CapacidadCentroResponse> resultado = reporteService.capacidadCentros(datos);
        assertEquals(1, resultado.size());

        CapacidadCentroResponse centro = resultado.get(0);
        assertEquals(50L, centro.getUnidadesAlmacenadas());
        assertEquals(1L, centro.getUbicacionesOcupadas());
        assertEquals(0L, centro.getCapacidadMaximaUnidades());
        assertEquals(0.0, centro.getPorcentajeOcupacion(), 0.001);
        assertEquals(NivelOcupacion.NORMAL, centro.getNivel());
        verifyNoInteractions(reporteRepository);
    }

    // cada tienda calcula con sus datos
    @Test
    void tiendas_CalculaIndicadoresPorSucursalYOrdenaPorValor() {
        LocalDateTime ahora = LocalDateTime.now();

        DatosReporte datos = DatosReporte.builder()
                .sucursales(List.of(sucursal(2L, "Sucursal Valparaíso"), sucursal(1L, "Bodega Central")))
                .productos(List.of(
                        producto("SKU-1", 1000.0, 10),
                        producto("SKU-2", 500.0, 5),
                        producto("SKU-3", 200.0, 10)))
                .stock(List.of(
                        // Sucursal 1
                        stock("SKU-1", 1L, 20),
                        stock("SKU-2", 1L, 0),
                        stock("SKU-3", 1L, 4),
                        // Sucursal 2
                        stock("SKU-1", 2L, 5)))
                .solicitudes(List.of(
                        solicitudEn(1L, "Pendiente"),
                        solicitudEn(1L, "pendiente"),
                        solicitudEn(1L, "Completada"),
                        solicitudEn(2L, "Pendiente")))
                .conteos(List.of(
                        conteoEn(1L, "SKU-1", -3, ahora),
                        conteoEn(1L, "SKU-2", 4, ahora),
                        conteoEn(1L, "SKU-1", -10, ahora.minusYears(1)),
                        conteoEn(2L, "SKU-2", -2, ahora)))
                .alertas(List.of())
                .build();
        List<ReporteItemTiendaResponse> resultado = reporteService.tiendas(datos);
        assertEquals(2, resultado.size());

        ReporteItemTiendaResponse central = resultado.get(0);
        assertEquals(1L, central.getSucursalId());
        assertEquals("Bodega Central", central.getNombreSucursal());
        assertEquals(3, central.getSkusRegistrados());
        assertEquals(24L, central.getUnidadesTotales());
        assertEquals(20800.0, central.getValorInventario(), 0.001);
        assertEquals(1, central.getSkusEnQuiebre());
        assertEquals(1, central.getSkusBajoMinimo());
        assertEquals(2, central.getSolicitudesPendientes());
        assertEquals(3000.0, central.getMermaValorizadaMes(), 0.001);

        ReporteItemTiendaResponse valparaiso = resultado.get(1);
        assertEquals(2L, valparaiso.getSucursalId());
        assertEquals(1, valparaiso.getSkusRegistrados());
        assertEquals(5L, valparaiso.getUnidadesTotales());
        assertEquals(5000.0, valparaiso.getValorInventario(), 0.001);
        assertEquals(0, valparaiso.getSkusEnQuiebre());
        assertEquals(1, valparaiso.getSkusBajoMinimo());
        assertEquals(1, valparaiso.getSolicitudesPendientes());
        assertEquals(1000.0, valparaiso.getMermaValorizadaMes(), 0.001);

        verifyNoInteractions(reporteRepository);
    }

    // balance
    @Test
    void balance_SeparaAnioYMesYCalculaPorcentajeDeMerma() {
        LocalDate hoy = LocalDate.now();
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime otroMes = LocalDateTime.of(hoy.getYear(), hoy.getMonthValue() == 1 ? 2 : 1, 15, 10, 0);
        LocalDateTime anioPasado = ahora.minusYears(1);

        DatosReporte datos = DatosReporte.builder()
                .sucursales(List.of())
                .productos(List.of(
                        producto("SKU-1", 1000.0, 10),
                        producto("SKU-2", 500.0, 5)))
                .stock(List.of())
                .conteos(List.of(
                        conteo("SKU-1", -3, ahora),
                        conteo("SKU-2", -2, ahora),
                        conteo("SKU-1", 4, ahora),
                        conteo("SKU-1", -10, otroMes),
                        conteo("SKU-1", -50, anioPasado),
                        conteo("SKU-1", -7, null)))
                .alertas(List.of(
                        alertaConFecha(ahora),
                        alertaConFecha(ahora),
                        alertaConFecha(otroMes),
                        alertaConFecha(anioPasado)))
                .solicitudes(List.of(
                        solicitudConFecha(ahora),
                        solicitudConFecha(otroMes),
                        solicitudConFecha(otroMes),
                        solicitudConFecha(anioPasado)))
                .build();
        BalanceAnioVsMesResponse b = reporteService.balance(datos);

        assertEquals(hoy.getYear(), b.getAnio());
        assertEquals(hoy.getMonthValue(), b.getMes());
        assertEquals(hoy.getMonth().getDisplayName(TextStyle.FULL, Locale.of("es", "CL")), b.getNombreMes());

        assertEquals(4, b.getConteosAnio());
        assertEquals(3, b.getConteosMes());
        assertEquals(15L, b.getMermaUnidadesAnio());
        assertEquals(5L, b.getMermaUnidadesMes());
        assertEquals(14000.0, b.getMermaValorizadaAnio(), 0.001);
        assertEquals(4000.0, b.getMermaValorizadaMes(), 0.001);

        assertEquals(3, b.getAlertasAnio());
        assertEquals(2, b.getAlertasMes());
        assertEquals(3, b.getSolicitudesAnio());
        assertEquals(1, b.getSolicitudesMes());

        assertEquals(28.6, b.getPorcentajeMermaMesSobreAnio(), 0.001);
        verifyNoInteractions(reporteRepository);
    }

    // balance sin merma en el año
    @Test
    void balance_SinMermaEnElAnio_PorcentajeCeroYSinDivisionPorCero() {
        LocalDateTime ahora = LocalDateTime.now();

        DatosReporte datos = DatosReporte.builder()
                .sucursales(List.of())
                .productos(List.of(producto("SKU-1", 1000.0, 10)))
                .stock(List.of())
                .conteos(List.of(
                        conteo("SKU-1", 4, ahora),
                        conteo("SKU-1", 0, ahora)))
                .alertas(List.of())
                .solicitudes(List.of())
                .build();

        BalanceAnioVsMesResponse b = reporteService.balance(datos);

        assertEquals(2, b.getConteosAnio());
        assertEquals(2, b.getConteosMes());
        assertEquals(0L, b.getMermaUnidadesAnio());
        assertEquals(0L, b.getMermaUnidadesMes());
        assertEquals(0.0, b.getMermaValorizadaAnio(), 0.001);
        assertEquals(0.0, b.getMermaValorizadaMes(), 0.001);
        assertEquals(0.0, b.getPorcentajeMermaMesSobreAnio(), 0.001);

        verifyNoInteractions(reporteRepository);
    }

    @Test
    void summary_CalculaCapacidadOcupacionYCuadratura() {
        LocalDateTime ahora = LocalDateTime.now();
        Sucursal s1 = new Sucursal(); s1.setIdSucursal(1L);
        Sucursal s2 = new Sucursal(); s2.setIdSucursal(2L);
        ReflectionTestUtils.setField(reporteService, "metaCuadratura", 99.0);
        DatosReporte datos = DatosReporte.builder()
                .sucursales(List.of(s1, s2)).productos(List.of())
                .stock(List.of(stock("SKU-1", 1L, 100), stock("SKU-1", 2L, 50)))
                .alertas(List.of())
                .conteos(List.of(conteo("SKU-1", 0, ahora), conteo("SKU-1", 0, ahora),
                        conteo("SKU-1", 0, ahora), conteo("SKU-1", -2, ahora)))
                .solicitudes(List.of()).build();
        when(reporteRepository.cargarDatos()).thenReturn(datos);

        ReporteGerencialSummaryResponse r = reporteService.summary();

        assertEquals(400L, r.getCapacidadRedTotales());
        assertEquals(37.5, r.getPorcentajeOcupacionRed());
        assertEquals(75.0, r.getPorcentajeCuadratura());
        assertEquals(99.0, r.getMetaCuadratura());
    }

    @Test
    void summary_SucursalInexistente_Lanza404() {
        Sucursal s1 = new Sucursal(); s1.setIdSucursal(1L);
        DatosReporte datos = DatosReporte.builder()
                .sucursales(List.of(s1)).productos(List.of()).stock(List.of())
                .alertas(List.of()).conteos(List.of()).solicitudes(List.of()).build();
        when(reporteRepository.cargarDatos()).thenReturn(datos);
        assertThrows(RecursoNoEncontradoException.class, () -> reporteService.summary(99L));
    }

    @Test
    void capacidadCentros_AgregaEstadoSegunPorcentaje() {
        Sucursal s1 = new Sucursal(); s1.setIdSucursal(1L);
        DatosReporte datos = DatosReporte.builder()
                .sucursales(List.of(s1)).productos(List.of())
                .stock(List.of(stock("SKU-1", 1L, 190)))   // 190/200 = 95 %
                .alertas(List.of()).conteos(List.of()).solicitudes(List.of()).build();

        assertEquals("CRITICO", reporteService.capacidadCentros(datos).get(0).getEstado());
    }
}
