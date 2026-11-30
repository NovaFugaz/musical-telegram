package com.bexai.inventoryservice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bexai.inventoryservice.dto.ArchivoReporte;
import com.bexai.inventoryservice.dto.BalanceAnioVsMesResponse;
import com.bexai.inventoryservice.dto.CapacidadCentroResponse;
import com.bexai.inventoryservice.dto.DatosReporte;
import com.bexai.inventoryservice.dto.ReporteGerencialSummaryResponse;
import com.bexai.inventoryservice.dto.ReporteItemTiendaResponse;
import com.bexai.inventoryservice.enums.NivelOcupacion;
import com.bexai.inventoryservice.repository.ReporteRepository;

@ExtendWith(MockitoExtension.class)
class ReporteExportServiceTest {

    @Mock
    private ReporteRepository reporteRepository;

    @Mock
    private ReporteGerencialService reporteService;

    private ReporteExportService exportService;

    @BeforeEach
    void setUp() {
        // generador real: valida que el PDF se genere de verdad
        exportService = new ReporteExportService(reporteRepository, reporteService, new PdfGeneradorReporte());
    }

    // reporte pdf con datos
    @Test
    void exportarPdf_ConDatos_GeneraPdfValido() {
        DatosReporte datos = DatosReporte.builder().build();
        when(reporteRepository.cargarDatos()).thenReturn(datos);

        when(reporteService.summary(datos)).thenReturn(ReporteGerencialSummaryResponse.builder()
                .totalSucursales(2)
                .totalProductosActivos(10)
                .unidadesTotales(150L)
                .valorInventarioTotal(250000.5)
                .skusEnQuiebre(1)
                .skusBajoMinimo(2)
                .alertasActivas(3)
                .alertasCriticas(1)
                .solicitudesPendientes(4)
                .solicitudesUrgentes(1)
                .mermaValorizadaMes(5000.0)
                .build());

        when(reporteService.capacidadCentros(datos)).thenReturn(List.of(CapacidadCentroResponse.builder()
                .sucursalId(1L)
                .nombreSucursal("Bodega Central")
                .ciudad("Santiago")
                .region("Metropolitana")
                .skusDistintos(40)
                .unidadesAlmacenadas(190L)
                .ubicacionesOcupadas(12L)
                .capacidadMaximaUnidades(200L)
                .porcentajeOcupacion(95.0)
                .nivel(NivelOcupacion.CRITICA)
                .build()));

        when(reporteService.tiendas(datos)).thenReturn(List.of(ReporteItemTiendaResponse.builder()
                .sucursalId(1L)
                .nombreSucursal("Bodega Central")
                .ciudad("Santiago")
                .region("Metropolitana")
                .skusRegistrados(40)
                .unidadesTotales(190L)
                .valorInventario(2500000.0)
                .skusEnQuiebre(3)
                .skusBajoMinimo(5)
                .solicitudesPendientes(4)
                .mermaValorizadaMes(12000.5)
                .build()));

        when(reporteService.balance(datos)).thenReturn(BalanceAnioVsMesResponse.builder()
                .anio(2026)
                .mes(11)
                .nombreMes("noviembre")
                .conteosAnio(48)
                .conteosMes(6)
                .mermaUnidadesAnio(120L)
                .mermaUnidadesMes(15L)
                .mermaValorizadaAnio(480000.0)
                .mermaValorizadaMes(60000.0)
                .alertasAnio(75)
                .alertasMes(9)
                .solicitudesAnio(40)
                .solicitudesMes(5)
                .porcentajeMermaMesSobreAnio(12.5)
                .build());

        ArchivoReporte archivo = exportService.exportarPdf();

        String nombreEsperado = "reporte-gerencial-"
                + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".pdf";
        assertEquals(nombreEsperado, archivo.getNombre());
        assertEquals("application/pdf", archivo.getContentType());
        assertNotNull(archivo.getContenido());
        assertTrue(archivo.getContenido().length > 0);

        // todo PDF válido empieza con la firma %PDF-
        String cabecera = new String(archivo.getContenido(), 0, 5, StandardCharsets.US_ASCII);
        assertEquals("%PDF-", cabecera);

        verify(reporteRepository, times(1)).cargarDatos();
        verify(reporteService, times(1)).summary(datos);
        verify(reporteService, times(1)).capacidadCentros(datos);
        verify(reporteService, times(1)).tiendas(datos);
        verify(reporteService, times(1)).balance(datos);
    }

    // sin sucursales ni tiendas el pdf igual se genera
    @Test
    void exportarPdf_SinFilasEnTablas_GeneraPdfConSeccionesVacias() {
        DatosReporte datos = DatosReporte.builder().build();
        when(reporteRepository.cargarDatos()).thenReturn(datos);
        when(reporteService.summary(datos)).thenReturn(ReporteGerencialSummaryResponse.builder().build());
        when(reporteService.capacidadCentros(datos)).thenReturn(List.of());
        when(reporteService.tiendas(datos)).thenReturn(List.of());
        when(reporteService.balance(datos)).thenReturn(BalanceAnioVsMesResponse.builder().build());

        ArchivoReporte archivo = exportService.exportarPdf();

        assertEquals("application/pdf", archivo.getContentType());
        assertTrue(archivo.getContenido().length > 0);
    }
}
