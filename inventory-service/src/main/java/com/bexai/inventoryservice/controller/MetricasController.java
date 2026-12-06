package com.bexai.inventoryservice.controller;

import java.security.Principal;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bexai.inventoryservice.dto.MetricasJornadaResponse;
import com.bexai.inventoryservice.service.MetricasJornadaService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping({"/api/metricas", "/metricas"})
@RequiredArgsConstructor
public class MetricasController {

    private final MetricasJornadaService metricasService;

    @GetMapping("/jornada")
    public ResponseEntity<MetricasJornadaResponse> propias(Principal principal) {
        return ResponseEntity.ok(metricasService.obtener(principal.getName()));
    }

    @GetMapping("/jornada/{operadorCodigo}")
    public ResponseEntity<MetricasJornadaResponse> porOperador(@PathVariable String operadorCodigo) {
        return ResponseEntity.ok(metricasService.obtener(operadorCodigo));
    }
}