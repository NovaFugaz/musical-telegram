package com.bexai.reportservice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bexai.reportservice.exception.ReglaNegocioException;
import com.bexai.reportservice.repository.ReporteRepository;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.bexai.reportservice.dto.ArchivoReporte;
import com.bexai.reportservice.dto.BalanceAnioVsMesResponse;
import com.bexai.reportservice.dto.CapacidadCentroResponse;
import com.bexai.reportservice.dto.DatosReporte;
import com.bexai.reportservice.dto.ReporteGerencialSummaryResponse;
import com.bexai.reportservice.dto.ReporteItemTiendaResponse;
import com.bexai.reportservice.enums.NivelOcupacion;

@ExtendWith(MockitoExtension.class)
public class ReporteExportServiceTest {
    @Mock
    private ReporteRepository reporteRepository;

    @Mock
    private ReporteGerencialService reporteService;

    @InjectMocks
    private ReporteExportService exportService;

    // reporte fromato pdf (error)
    @Test
    void exportar_ConFormatoInvalido_LanzaReglaNegocioException() {
        String mensajeEsperado = "Formato inválido (solo se admite xlsx)";

        ReglaNegocioException conPdf = assertThrows(ReglaNegocioException.class,
                () -> exportService.exportar("pdf"));
        assertEquals(mensajeEsperado, conPdf.getMessage());

        ReglaNegocioException conNulo = assertThrows(ReglaNegocioException.class,
                () -> exportService.exportar(null));
        assertEquals(mensajeEsperado, conNulo.getMessage());

        ReglaNegocioException enBlanco = assertThrows(ReglaNegocioException.class,
                () -> exportService.exportar("   "));
        assertEquals(mensajeEsperado, enBlanco.getMessage());
        verifyNoInteractions(reporteRepository, reporteService);
    }

    // reporte fromato xlsx
    @Test
    void exportar_ConFormatoXlsx_GeneraExcelConLasCuatroHojas() throws Exception {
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

        ArchivoReporte archivo = exportService.exportar("xlsx");

        String nombreEsperado = "reporte-gerencial-"
                + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".xlsx";
        assertEquals(nombreEsperado, archivo.getNombre());
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                archivo.getContentType());
        assertNotNull(archivo.getContenido());
        assertTrue(archivo.getContenido().length > 0);

        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(archivo.getContenido()))) {
            assertEquals(4, libro.getNumberOfSheets());
            assertEquals("Resumen", libro.getSheetName(0));
            assertEquals("Capacidad centros", libro.getSheetName(1));
            assertEquals("Tiendas", libro.getSheetName(2));
            assertEquals("Balance año vs mes", libro.getSheetName(3));

            Sheet resumen = libro.getSheet("Resumen");
            assertEquals("Indicador", resumen.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Sucursales", resumen.getRow(1).getCell(0).getStringCellValue());
            assertEquals(2.0, resumen.getRow(1).getCell(1).getNumericCellValue(), 0.001);
            assertEquals("Valor del inventario (CLP)", resumen.getRow(4).getCell(0).getStringCellValue());
            assertEquals(250000.5, resumen.getRow(4).getCell(1).getNumericCellValue(), 0.001);

            Sheet centros = libro.getSheet("Capacidad centros");
            assertEquals("Bodega Central", centros.getRow(1).getCell(0).getStringCellValue());
            assertEquals(95.0, centros.getRow(1).getCell(6).getNumericCellValue(), 0.001);
            assertEquals("CRITICA", centros.getRow(1).getCell(7).getStringCellValue());

            Sheet tiendas = libro.getSheet("Tiendas");
            assertEquals("Bodega Central", tiendas.getRow(1).getCell(0).getStringCellValue());
            assertEquals(2500000.0, tiendas.getRow(1).getCell(4).getNumericCellValue(), 0.001);

            Sheet balance = libro.getSheet("Balance año vs mes");
            assertEquals("Año 2026", balance.getRow(0).getCell(1).getStringCellValue());
            assertEquals("Noviembre", balance.getRow(0).getCell(2).getStringCellValue());
            assertEquals("Conteos realizados", balance.getRow(1).getCell(0).getStringCellValue());
            assertEquals(48.0, balance.getRow(1).getCell(1).getNumericCellValue(), 0.001);
            assertEquals(6.0, balance.getRow(1).getCell(2).getNumericCellValue(), 0.001);
            assertEquals(12.5, balance.getRow(6).getCell(2).getNumericCellValue(), 0.001);
        }
        verify(reporteRepository, times(1)).cargarDatos();
        verify(reporteService, times(1)).summary(datos);
        verify(reporteService, times(1)).capacidadCentros(datos);
        verify(reporteService, times(1)).tiendas(datos);
        verify(reporteService, times(1)).balance(datos);
    }

}
