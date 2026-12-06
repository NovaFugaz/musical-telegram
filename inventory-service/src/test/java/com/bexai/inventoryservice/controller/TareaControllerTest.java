package com.bexai.inventoryservice.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.bexai.inventoryservice.dto.TareaAccionRequest;
import com.bexai.inventoryservice.dto.TareaResponse;
import com.bexai.inventoryservice.enums.AccionTarea;
import com.bexai.inventoryservice.enums.TipoTarea;
import com.bexai.inventoryservice.exception.GlobalExceptionHandler;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.service.TareaService;

@ExtendWith(MockitoExtension.class)
class TareaControllerTest {

    @Mock private TareaService tareaService;
    @InjectMocks private TareaController tareaController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(tareaController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private TareaResponse tarea(Long id, boolean completada) {
        return TareaResponse.builder()
                .id(id)
                .operadorCodigo("OP-1001")
                .titulo("Conteo Diario Pasillo 04")
                .detalle("12 SKUs pendientes de validación física")
                .accion(AccionTarea.CONTINUAR)
                .tipo(TipoTarea.CONTEO)
                .sucursalId(1L)
                .pasillo("B-04")
                .completada(completada)
                .build();
    }

    @Test
    void listar_PorOperadorCodigo_Retorna200ConCamposNuevos() throws Exception {
        when(tareaService.listar("OP-1001", null)).thenReturn(List.of(tarea(1L, false)));

        mockMvc.perform(get("/api/tareas").param("operadorCodigo", "OP-1001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].operadorCodigo").value("OP-1001"))
                .andExpect(jsonPath("$[0].accion").value("CONTINUAR"))
                .andExpect(jsonPath("$[0].tipo").value("CONTEO"))
                .andExpect(jsonPath("$[0].pasillo").value("B-04"))
                .andExpect(jsonPath("$[0].completada").value(false));
    }

    @Test
    void listar_RutaSinPrefijoApi_TambienFunciona_ComoLlegaDesdeElGateway() throws Exception {
        when(tareaService.listar("OP-1001", null)).thenReturn(List.of(tarea(1L, false)));

        mockMvc.perform(get("/tareas").param("operadorCodigo", "OP-1001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));
    }

    @Test
    void listar_SinParametros_UsaElOperadorAutenticado() throws Exception {
        when(tareaService.listar("OP-1004", null)).thenReturn(List.of(tarea(2L, true)));

        mockMvc.perform(get("/api/tareas").principal(() -> "OP-1004"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].completada").value(true));

        verify(tareaService).listar("OP-1004", null);
    }

    @Test
    void listar_PorSucursal_NoUsaElPrincipal() throws Exception {
        when(tareaService.listar(null, 2L)).thenReturn(List.of());

        mockMvc.perform(get("/api/tareas").param("sucursalId", "2").principal(() -> "OP-1004"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        verify(tareaService).listar(null, 2L);
    }

    @Test
    void listar_SinParametrosNiPrincipal_ListaTodo() throws Exception {
        when(tareaService.listar(null, null)).thenReturn(List.of(tarea(1L, false), tarea(2L, true)));

        mockMvc.perform(get("/api/tareas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void completar_Existente_Retorna200ConCompletadaTrue() throws Exception {
        when(tareaService.completar(5L)).thenReturn(tarea(5L, true));

        mockMvc.perform(patch("/api/tareas/5/completar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.completada").value(true));

        verify(tareaService).completar(5L);
    }

    @Test
    void completar_RutaSinPrefijoApi_TambienFunciona() throws Exception {
        when(tareaService.completar(5L)).thenReturn(tarea(5L, true));

        mockMvc.perform(patch("/tareas/5/completar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completada").value(true));
    }

    @Test
    void completar_NoExiste_Retorna404() throws Exception {
        when(tareaService.completar(99L))
                .thenThrow(new RecursoNoEncontradoException("Tarea no encontrada: 99"));

        mockMvc.perform(patch("/api/tareas/99/completar"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Tarea no encontrada: 99"));
    }

    @Test
    void completar_IdNoNumerico_Retorna400() throws Exception {
        mockMvc.perform(patch("/api/tareas/abc/completar"))
                .andExpect(status().is4xxClientError());

        verifyNoInteractions(tareaService);
    }

    @Test
    void actualizarAccion_Valida_Retorna200() throws Exception {
        when(tareaService.actualizarAccion(eq(5L), any(TareaAccionRequest.class)))
                .thenReturn(tarea(5L, false));

        mockMvc.perform(patch("/api/tareas/5/accion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accion\":\"CONTINUAR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accion").value("CONTINUAR"));

        ArgumentCaptor<TareaAccionRequest> captor = ArgumentCaptor.forClass(TareaAccionRequest.class);
        verify(tareaService).actualizarAccion(eq(5L), captor.capture());
        assertEquals(AccionTarea.CONTINUAR, captor.getValue().getAccion());
    }

    @Test
    void actualizarAccion_SinAccion_Retorna400DeValidacion() throws Exception {
        mockMvc.perform(patch("/api/tareas/5/accion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Error de validación en la petición"))
                .andExpect(jsonPath("$.details[0]").value("La acción es obligatoria"));

        verifyNoInteractions(tareaService);
    }

    @Test
    void actualizarAccion_ValorDeEnumInvalido_Retorna400() throws Exception {
        mockMvc.perform(patch("/api/tareas/5/accion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accion\":\"VOLAR\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Cuerpo de la petición inválido o mal formado"));

        verifyNoInteractions(tareaService);
    }

    @Test
    void actualizarAccion_TareaNoExiste_Retorna404() throws Exception {
        when(tareaService.actualizarAccion(eq(99L), any(TareaAccionRequest.class)))
                .thenThrow(new RecursoNoEncontradoException("Tarea no encontrada: 99"));

        mockMvc.perform(patch("/api/tareas/99/accion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accion\":\"REVISAR\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Tarea no encontrada: 99"));
    }
}