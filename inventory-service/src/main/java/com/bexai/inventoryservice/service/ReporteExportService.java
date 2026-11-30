package com.bexai.inventoryservice.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;

import com.bexai.inventoryservice.dto.ArchivoReporte;
import com.bexai.inventoryservice.dto.BalanceAnioVsMesResponse;
import com.bexai.inventoryservice.dto.CapacidadCentroResponse;
import com.bexai.inventoryservice.dto.DatosReporte;
import com.bexai.inventoryservice.dto.ReporteGerencialSummaryResponse;
import com.bexai.inventoryservice.dto.ReporteItemTiendaResponse;
import com.bexai.inventoryservice.dto.SeccionReporte;
import com.bexai.inventoryservice.repository.ReporteRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReporteExportService {

    private static final String PDF_CONTENT_TYPE = "application/pdf";
    private static final String TITULO_REPORTE = "Reporte gerencial de inventario";

    private final ReporteRepository reporteRepository;
    private final ReporteGerencialService reporteService;
    private final PdfGeneradorReporte pdfGenerador;

    public ArchivoReporte exportarPdf() {
        DatosReporte datos = reporteRepository.cargarDatos();
        ReporteGerencialSummaryResponse resumen = reporteService.summary(datos);

        List<SeccionReporte> secciones = armarSecciones(
                resumen,
                reporteService.capacidadCentros(datos),
                reporteService.tiendas(datos),
                reporteService.balance(datos));

        LocalDateTime generadoEn = (resumen.getGeneradoEn() != null) ? resumen.getGeneradoEn() : LocalDateTime.now();
        String nombre = "reporte-gerencial-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".pdf";
        log.info("Exportando reporte gerencial: {}", nombre);

        return ArchivoReporte.builder()
                .nombre(nombre)
                .contentType(PDF_CONTENT_TYPE)
                .contenido(pdfGenerador.generar(TITULO_REPORTE, generadoEn, secciones))
                .build();
    }

    private List<SeccionReporte> armarSecciones(
            ReporteGerencialSummaryResponse r,
            List<CapacidadCentroResponse> capacidad,
            List<ReporteItemTiendaResponse> tiendas,
            BalanceAnioVsMesResponse b) {

        SeccionReporte resumen = SeccionReporte.builder()
                .titulo("Resumen")
                .encabezados(new String[] { "Indicador", "Valor" })
                .filas(List.of(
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
                        new Object[] { "Merma valorizada del mes (CLP)", r.getMermaValorizadaMes() }))
                .build();

        SeccionReporte centros = SeccionReporte.builder()
                .titulo("Capacidad centros")
                .encabezados(new String[] { "Sucursal", "Ciudad", "SKUs", "Unidades", "Ubicaciones", "Capacidad",
                        "Ocupación %", "Nivel" })
                .filas(capacidad.stream().map(c -> new Object[] {
                        c.getNombreSucursal(), c.getCiudad(), c.getSkusDistintos(), c.getUnidadesAlmacenadas(),
                        c.getUbicacionesOcupadas(), c.getCapacidadMaximaUnidades(), c.getPorcentajeOcupacion(),
                        c.getNivel()
                }).toList())
                .build();

        SeccionReporte porTienda = SeccionReporte.builder()
                .titulo("Tiendas")
                .encabezados(new String[] { "Sucursal", "Región", "SKUs", "Unidades", "Valor inventario (CLP)",
                        "En quiebre", "Bajo mínimo", "Solic. pendientes", "Merma mes (CLP)" })
                .filas(tiendas.stream().map(t -> new Object[] {
                        t.getNombreSucursal(), t.getRegion(), t.getSkusRegistrados(), t.getUnidadesTotales(),
                        t.getValorInventario(), t.getSkusEnQuiebre(), t.getSkusBajoMinimo(),
                        t.getSolicitudesPendientes(), t.getMermaValorizadaMes()
                }).toList())
                .build();

        SeccionReporte balance = SeccionReporte.builder()
                .titulo("Balance año vs mes")
                .encabezados(new String[] { "Métrica", "Año " + b.getAnio(), capitalizar(b.getNombreMes()) })
                .filas(List.of(
                        new Object[] { "Conteos realizados", b.getConteosAnio(), b.getConteosMes() },
                        new Object[] { "Merma (unidades)", b.getMermaUnidadesAnio(), b.getMermaUnidadesMes() },
                        new Object[] { "Merma valorizada (CLP)", b.getMermaValorizadaAnio(), b.getMermaValorizadaMes() },
                        new Object[] { "Alertas emitidas", b.getAlertasAnio(), b.getAlertasMes() },
                        new Object[] { "Solicitudes de reposición", b.getSolicitudesAnio(), b.getSolicitudesMes() },
                        new Object[] { "Merma del mes sobre el año (%)", "", b.getPorcentajeMermaMesSobreAnio() }))
                .build();

        return List.of(resumen, centros, porTienda, balance);
    }

    private String capitalizar(String texto) {
        return (texto == null || texto.isEmpty()) ? "" : Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
