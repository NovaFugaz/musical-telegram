package com.bexai.inventoryservice.controller;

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

import com.bexai.inventoryservice.dto.ArchivoReporte;
import com.bexai.inventoryservice.dto.BalanceAnioVsMesResponse;
import com.bexai.inventoryservice.dto.CapacidadCentroResponse;
import com.bexai.inventoryservice.dto.ReporteGerencialSummaryResponse;
import com.bexai.inventoryservice.dto.ReporteItemTiendaResponse;
import com.bexai.inventoryservice.service.ReporteExportService;
import com.bexai.inventoryservice.service.ReporteGerencialService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping({"/api/reportes/gerencial", "/reportes/gerencial"})
@PreAuthorize("hasRole('GERENCIA')")
@RequiredArgsConstructor
public class ReporteGerencialController {

    private final ReporteGerencialService reporteService;
    private final ReporteExportService exportService;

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

    // balance año y mes actual
    @GetMapping("/balance")
    public ResponseEntity<BalanceAnioVsMesResponse> balance() {
        return ResponseEntity.ok(reporteService.balance());
    }

    // reporte en pdf
    @GetMapping("/exportar/pdf")
    public ResponseEntity<byte[]> exportarPdf() {
        ArchivoReporte archivo = exportService.exportarPdf();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(archivo.getNombre()).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.parseMediaType(archivo.getContentType()))
                .body(archivo.getContenido());
    }

    // resumen
    @GetMapping("/summary")
    public ResponseEntity<ReporteGerencialSummaryResponse> summary(
            @RequestParam(required = false) Long sucursalId) {
        return ResponseEntity.ok(sucursalId == null
                ? reporteService.summary()
                : reporteService.summary(sucursalId));
    }
}
