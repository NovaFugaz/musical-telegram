package com.bexai.reportservice.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import com.bexai.reportservice.dto.ArchivoReporte;
import com.bexai.reportservice.dto.BalanceAnioVsMesResponse;
import com.bexai.reportservice.dto.CapacidadCentroResponse;
import com.bexai.reportservice.dto.ReporteGerencialSummaryResponse;
import com.bexai.reportservice.dto.ReporteItemTiendaResponse;
import com.bexai.reportservice.exception.ReglaNegocioException;
import com.bexai.reportservice.dto.DatosReporte;
import com.bexai.reportservice.repository.ReporteRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReporteExportService {

    private static final String XLSX_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final ReporteRepository reporteRepository;
    private final ReporteGerencialService reporteService;

    private record Seccion(String titulo, String[] encabezados, List<Object[]> filas) {
    }

    public ArchivoReporte exportar(String formato) {
        String fmt = (formato == null) ? "" : formato.trim().toLowerCase();
        if (!fmt.equals("xlsx")) {
            throw new ReglaNegocioException("Formato inválido (solo se admite xlsx)");
        }
        DatosReporte datos = reporteRepository.cargarDatos();
        List<Seccion> secciones = armarSecciones(
                reporteService.summary(datos),
                reporteService.capacidadCentros(datos),
                reporteService.tiendas(datos),
                reporteService.balance(datos));

        String nombre = "reporte-gerencial-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".xlsx";
        log.info("Exportando reporte gerencial: {}", nombre);

        return ArchivoReporte.builder()
                .nombre(nombre)
                .contentType(XLSX_CONTENT_TYPE)
                .contenido(generarXlsx(secciones))
                .build();
    }

    private List<Seccion> armarSecciones(
            ReporteGerencialSummaryResponse r,
            List<CapacidadCentroResponse> capacidad,
            List<ReporteItemTiendaResponse> tiendas,
            BalanceAnioVsMesResponse b) {

        Seccion resumen = new Seccion("Resumen", new String[] { "Indicador", "Valor" }, List.of(
                new Object[] { "Sucursales", r.getTotalSucursales() },
                new Object[] { "Productos activos", r.getTotalProductosActivos() },
                new Object[] { "Unidades en stock", r.getUnidadesTotales() },
                new Object[] { "Valor del inventario (CLP)", r.getValorInventarioTotal() },
                new Object[] { "SKUs en quiebre", r.getSkusEnQuiebre() },
                new Object[] { "SKUs bajo mínimo", r.getSkusBajoMinimo() },
                new Object[] { "Alertas activas", r.getAlertasActivas() },
                new Object[] { "Alertas críticas activas", r.getAlertasCriticas() },
                new Object[] { "Solicitudes pendientes", r.getSolicitudesPendientes() },
                new Object[] { "Solicitudes urgentes pendientes", r.getSolicitudesUrgentes() },
                new Object[] { "Merma valorizada del mes (CLP)", r.getMermaValorizadaMes() }));

        Seccion centros = new Seccion("Capacidad centros",
                new String[] { "Sucursal", "Ciudad", "SKUs", "Unidades", "Ubicaciones", "Capacidad", "Ocupación %", "Nivel" },
                capacidad.stream().map(c -> new Object[] {
                        c.getNombreSucursal(), c.getCiudad(), c.getSkusDistintos(), c.getUnidadesAlmacenadas(),
                        c.getUbicacionesOcupadas(), c.getCapacidadMaximaUnidades(), c.getPorcentajeOcupacion(), c.getNivel()
                }).toList());

        Seccion porTienda = new Seccion("Tiendas",
                new String[] { "Sucursal", "Región", "SKUs", "Unidades", "Valor inventario (CLP)", "En quiebre", "Bajo mínimo",
                        "Solic. pendientes", "Merma mes (CLP)" },
                tiendas.stream().map(t -> new Object[] {
                        t.getNombreSucursal(), t.getRegion(), t.getSkusRegistrados(), t.getUnidadesTotales(),
                        t.getValorInventario(), t.getSkusEnQuiebre(), t.getSkusBajoMinimo(),
                        t.getSolicitudesPendientes(), t.getMermaValorizadaMes()
                }).toList());

        Seccion balance = new Seccion("Balance año vs mes",
                new String[] { "Métrica", "Año " + b.getAnio(), capitalizar(b.getNombreMes()) },
                List.of(
                        new Object[] { "Conteos realizados", b.getConteosAnio(), b.getConteosMes() },
                        new Object[] { "Merma (unidades)", b.getMermaUnidadesAnio(), b.getMermaUnidadesMes() },
                        new Object[] { "Merma valorizada (CLP)", b.getMermaValorizadaAnio(), b.getMermaValorizadaMes() },
                        new Object[] { "Alertas emitidas", b.getAlertasAnio(), b.getAlertasMes() },
                        new Object[] { "Solicitudes de reposición", b.getSolicitudesAnio(), b.getSolicitudesMes() },
                        new Object[] { "Merma del mes sobre el año (%)", "", b.getPorcentajeMermaMesSobreAnio() }));

        return List.of(resumen, centros, porTienda, balance);
    }

	// excel
    private byte[] generarXlsx(List<Seccion> secciones) {
        try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            DataFormat formato = libro.createDataFormat();

            org.apache.poi.ss.usermodel.Font negrita = libro.createFont();
            negrita.setBold(true);

            CellStyle estiloHeader = libro.createCellStyle();
            estiloHeader.setFont(negrita);
            estiloHeader.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            estiloHeader.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            CellStyle estiloEntero = libro.createCellStyle();
            estiloEntero.setDataFormat(formato.getFormat("#,##0"));

            CellStyle estiloDecimal = libro.createCellStyle();
            estiloDecimal.setDataFormat(formato.getFormat("#,##0.00"));

            for (Seccion s : secciones) {
                Sheet hoja = libro.createSheet(s.titulo());
                escribirEncabezado(hoja, estiloHeader, s.encabezados());

                int idx = 1;
                for (Object[] fila : s.filas()) {
                    escribirFila(hoja, idx++, fila, estiloEntero, estiloDecimal);
                }

                hoja.createFreezePane(0, 1);
                for (int i = 0; i < s.encabezados().length; i++) {
                    hoja.setColumnWidth(i, 24 * 256);
                }
            }

            libro.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el archivo Excel", e);
        }
    }

    private void escribirEncabezado(Sheet hoja, CellStyle estilo, String[] encabezados) {
        Row fila = hoja.createRow(0);
        for (int i = 0; i < encabezados.length; i++) {
            Cell celda = fila.createCell(i);
            celda.setCellValue(encabezados[i]);
            celda.setCellStyle(estilo);
        }
    }

    private void escribirFila(Sheet hoja, int indice, Object[] valores, CellStyle estiloEntero, CellStyle estiloDecimal) {
        Row fila = hoja.createRow(indice);
        for (int i = 0; i < valores.length; i++) {
            Cell celda = fila.createCell(i);
            Object valor = valores[i];

            if (valor instanceof Double || valor instanceof Float) {
                celda.setCellValue(((Number) valor).doubleValue());
                celda.setCellStyle(estiloDecimal);
            } else if (valor instanceof Number numero) {
                celda.setCellValue(numero.doubleValue());
                celda.setCellStyle(estiloEntero);
            } else {
                celda.setCellValue(valor == null ? "" : valor.toString());
            }
        }
    }

    private String capitalizar(String texto) {
        return (texto == null || texto.isEmpty()) ? "" : Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}