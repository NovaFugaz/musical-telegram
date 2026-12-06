package com.bexai.inventoryservice.controller;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.bexai.inventoryservice.dto.AlertaResponse;
import com.bexai.inventoryservice.enums.SeveridadAlerta;
import com.bexai.inventoryservice.exception.GlobalExceptionHandler;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.service.AlertaService;

@ExtendWith(MockitoExtension.class)
class AlertaControllerTest {

    @Mock
    private AlertaService alertaService;

    @InjectMocks
    private AlertaController alertaController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(alertaController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listar_IncluyeFechaYHora() throws Exception {
        AlertaResponse alerta = AlertaResponse.builder()
                .id("ALT-001")
                .tituloAlerta("QUIEBRE ACTIVO")
                .sku("SKU-3361284")
                .severidad(SeveridadAlerta.QUIEBRE_CRITICO)
                .fecha("2026-12-04")
                .hora("15:00:00")
                .fechaIso("2026-12-04")
                .horaIso("15:00:00")
                .atendida(false)
                .build();
        when(alertaService.listar(null)).thenReturn(List.of(alerta));

        mockMvc.perform(get("/api/alertas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("ALT-001"))
                .andExpect(jsonPath("$[0].fecha").value("2026-12-04"))
                .andExpect(jsonPath("$[0].hora").value("15:00:00"))
                .andExpect(jsonPath("$[0].fechaIso").value("2026-12-04"));
    }

    @Test
    void eliminar_Existente_Retorna204() throws Exception {
        mockMvc.perform(delete("/api/alertas/ALT-001"))
                .andExpect(status().isNoContent());
        verify(alertaService).eliminar("ALT-001");
    }

    @Test
    void eliminar_NoExiste_Retorna404() throws Exception {
        doThrow(new RecursoNoEncontradoException("Alerta no encontrada: ALT-XXX"))
                .when(alertaService).eliminar("ALT-XXX");

        mockMvc.perform(delete("/api/alertas/ALT-XXX"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Alerta no encontrada: ALT-XXX"));
    }
}