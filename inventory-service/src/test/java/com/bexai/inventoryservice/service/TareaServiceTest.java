package com.bexai.inventoryservice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bexai.inventoryservice.dto.TareaAccionRequest;
import com.bexai.inventoryservice.dto.TareaResponse;
import com.bexai.inventoryservice.enums.AccionTarea;
import com.bexai.inventoryservice.enums.TipoTarea;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.model.Tarea;
import com.bexai.inventoryservice.repository.TareaRepository;

@ExtendWith(MockitoExtension.class)
class TareaServiceTest {

    @Mock private TareaRepository tareaRepository;
    @InjectMocks private TareaService tareaService;

    private Tarea tarea(Long id, String operador, String pasillo, boolean completada) {
        Tarea t = new Tarea();
        t.setId(id);
        t.setOperadorCodigo(operador);
        t.setTitulo("Conteo Diario Pasillo 04");
        t.setDetalle("12 SKUs pendientes de validación física");
        t.setAccion(AccionTarea.INICIAR);
        t.setTipo(TipoTarea.CONTEO);
        t.setSucursalId(1L);
        t.setPasillo(pasillo);
        t.setCompletada(completada);
        return t;
    }

    //  listar 

    @Test
    void listar_PorOperador_TrimeaCodigo_YMapeaTodosLosCampos() {
        when(tareaRepository.findByOperadorCodigoOrderByIdAsc("OP-1001"))
                .thenReturn(List.of(tarea(1L, "OP-1001", "B-04", false)));

        List<TareaResponse> r = tareaService.listar("  OP-1001  ", null);

        assertEquals(1, r.size());
        TareaResponse t = r.get(0);
        assertEquals(1L, t.getId());
        assertEquals("OP-1001", t.getOperadorCodigo());
        assertEquals("Conteo Diario Pasillo 04", t.getTitulo());
        assertEquals(AccionTarea.INICIAR, t.getAccion());
        assertEquals(TipoTarea.CONTEO, t.getTipo());
        assertEquals(1L, t.getSucursalId());
        assertEquals("B-04", t.getPasillo());
        assertFalse(t.isCompletada());
    }

    @Test
    void listar_Operador_TienePrioridadSobreSucursal() {
        when(tareaRepository.findByOperadorCodigoOrderByIdAsc("OP-1001")).thenReturn(List.of());

        tareaService.listar("OP-1001", 2L);

        verify(tareaRepository, never()).findBySucursalIdOrderByIdAsc(any());
        verify(tareaRepository, never()).findAll();
    }

    @Test
    void listar_OperadorEnBlanco_UsaSucursal() {
        when(tareaRepository.findBySucursalIdOrderByIdAsc(2L))
                .thenReturn(List.of(tarea(7L, "OP-1005", "B-02", false)));

        List<TareaResponse> r = tareaService.listar("   ", 2L);

        assertEquals(1, r.size());
        assertEquals("OP-1005", r.get(0).getOperadorCodigo());
        verify(tareaRepository, never()).findByOperadorCodigoOrderByIdAsc(any());
    }

    @Test
    void listar_SinFiltros_DevuelveTodas() {
        when(tareaRepository.findAll()).thenReturn(List.of(
                tarea(1L, "OP-1001", "B-04", false),
                tarea(2L, "OP-1004", "A-12", true)));

        List<TareaResponse> r = tareaService.listar(null, null);

        assertEquals(2, r.size());
        assertTrue(r.get(1).isCompletada());
    }

    @Test
    void listar_OperadorSinTareas_DevuelveListaVacia() {
        when(tareaRepository.findByOperadorCodigoOrderByIdAsc("OP-1002")).thenReturn(List.of());

        assertTrue(tareaService.listar("OP-1002", null).isEmpty());
    }

    //  actualizarAccion 

    @Test
    void actualizarAccion_CambiaLaAccion_YGuarda() {
        when(tareaRepository.findById(5L)).thenReturn(Optional.of(tarea(5L, "OP-1001", "B-04", false)));
        when(tareaRepository.save(any(Tarea.class))).thenAnswer(i -> i.getArgument(0));

        TareaAccionRequest req = new TareaAccionRequest();
        req.setAccion(AccionTarea.CONTINUAR);

        TareaResponse r = tareaService.actualizarAccion(5L, req);

        assertEquals(AccionTarea.CONTINUAR, r.getAccion());
        ArgumentCaptor<Tarea> captor = ArgumentCaptor.forClass(Tarea.class);
        verify(tareaRepository).save(captor.capture());
        assertEquals(AccionTarea.CONTINUAR, captor.getValue().getAccion());
    }

    @Test
    void actualizarAccion_NoExiste_Lanza404_YNoGuarda() {
        when(tareaRepository.findById(99L)).thenReturn(Optional.empty());

        TareaAccionRequest req = new TareaAccionRequest();
        req.setAccion(AccionTarea.CONTINUAR);

        RecursoNoEncontradoException ex = assertThrows(RecursoNoEncontradoException.class,
                () -> tareaService.actualizarAccion(99L, req));

        assertEquals("Tarea no encontrada: 99", ex.getMessage());
        verify(tareaRepository, never()).save(any());
    }

    @Test
    void completar_MarcaCompletada_YGuarda() {
        Tarea pendiente = tarea(5L, "OP-1001", "B-04", false);
        when(tareaRepository.findById(5L)).thenReturn(Optional.of(pendiente));
        when(tareaRepository.save(any(Tarea.class))).thenAnswer(i -> i.getArgument(0));

        TareaResponse r = tareaService.completar(5L);

        assertTrue(r.isCompletada());
        assertEquals(5L, r.getId());
        ArgumentCaptor<Tarea> captor = ArgumentCaptor.forClass(Tarea.class);
        verify(tareaRepository).save(captor.capture());
        assertTrue(captor.getValue().isCompletada());
    }

    @Test
    void completar_NoCambiaLosDemasCampos() {
        when(tareaRepository.findById(5L)).thenReturn(Optional.of(tarea(5L, "OP-1001", "B-04", false)));
        when(tareaRepository.save(any(Tarea.class))).thenAnswer(i -> i.getArgument(0));

        TareaResponse r = tareaService.completar(5L);

        assertEquals("OP-1001", r.getOperadorCodigo());
        assertEquals("B-04", r.getPasillo());
        assertEquals(AccionTarea.INICIAR, r.getAccion());
        assertEquals(TipoTarea.CONTEO, r.getTipo());
    }

    @Test
    void completar_YaCompletada_EsIdempotente() {
        when(tareaRepository.findById(5L)).thenReturn(Optional.of(tarea(5L, "OP-1001", "B-04", true)));
        when(tareaRepository.save(any(Tarea.class))).thenAnswer(i -> i.getArgument(0));

        TareaResponse r = tareaService.completar(5L);

        assertTrue(r.isCompletada());
    }

    @Test
    void completar_NoExiste_Lanza404_YNoGuarda() {
        when(tareaRepository.findById(99L)).thenReturn(Optional.empty());

        RecursoNoEncontradoException ex = assertThrows(RecursoNoEncontradoException.class,
                () -> tareaService.completar(99L));

        assertEquals("Tarea no encontrada: 99", ex.getMessage());
        verify(tareaRepository, never()).save(any());
    }
}