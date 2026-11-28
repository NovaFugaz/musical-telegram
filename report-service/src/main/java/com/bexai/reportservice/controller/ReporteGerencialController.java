package com.bexai.reportservice.controller;

import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bexai.reportservice.dto.ArchivoReporte;
import com.bexai.reportservice.dto.BalanceAnioVsMesResponse;
import com.bexai.reportservice.dto.CapacidadCentroResponse;
import com.bexai.reportservice.dto.ReporteGerencialSummaryResponse;
import com.bexai.reportservice.dto.ReporteItemTiendaResponse;
import com.bexai.reportservice.service.ReporteExportService;
import com.bexai.reportservice.service.ReporteGerencialService;

import lombok.RequiredArgsConstructor;

@RestController 
@RequestMapping({"/api/reportes/gerencial", "/reportes/gerencial"})
@PreAuthorize("hasRole('GERENCIA')")
@RequiredArgsConstructor
public class ReporteGerencialController {

    private final ReporteGerencialService reporteService;
    private final ReporteExportService exportService;

    // general
    @GetMapping("/summary")
    public ResponseEntity<ReporteGerencialSummaryResponse> summary() {
        return ResponseEntity.ok(reporteService.summary());
    }

    // sucursales capacidad
    @GetMapping("/capacidad-centros")
    public ResponseEntity<List<CapacidadCentroResponse>> capacidadCentros() {
        return ResponseEntity.ok(reporteService.capacidadCentros());
    }

    // resumen por tienda
    @GetMapping("/tiendas")
    public ResponseEntity<List<ReporteItemTiendaResponse>> tiendas() {
        return ResponseEntity.ok(reporteService.tiendas());
    }

    // balacen año y mes actual
    @GetMapping("/balance")
    public ResponseEntity<BalanceAnioVsMesResponse> balance() {
        return ResponseEntity.ok(reporteService.balance());
    }

    // reporte en excel
    @GetMapping("/exportar")
    public ResponseEntity<byte[]> exportar(@RequestParam(defaultValue = "xlsx") String formato) {
        ArchivoReporte archivo = exportService.exportar(formato);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(archivo.getNombre()).build().toString())
                .contentType(MediaType.parseMediaType(archivo.getContentType()))
                .body(archivo.getContenido());
    }
}
