package com.bexai.inventoryservice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bexai.inventoryservice.dto.AlertaRequest;
import com.bexai.inventoryservice.dto.AlertaResponse;
import com.bexai.inventoryservice.enums.SeveridadAlerta;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.model.Alerta;
import com.bexai.inventoryservice.repository.AlertaRepository;
import com.bexai.inventoryservice.repository.ProductoRepository;

@ExtendWith(MockitoExtension.class)
class AlertaServiceFechaYEliminarTest {

    @Mock
    private AlertaRepository alertaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @InjectMocks
    private AlertaService alertaService;

    @Test
    void emitir_GeneraFechaYHoraEnServidor() {
        AlertaRequest request = new AlertaRequest();
        request.setTituloAlerta("QUIEBRE ACTIVO");
        request.setSku("SKU-3361284");
        request.setEan13("7805541299831");
        request.setNombreProducto("Disco de Corte");
        request.setStockActual(0);
        request.setStockRequerido(25);
        request.setSeveridad(SeveridadAlerta.QUIEBRE_CRITICO);

        when(alertaRepository.save(any(Alerta.class))).thenAnswer(i -> i.getArgument(0));

        AlertaResponse response = alertaService.emitir(request);

        assertTrue(response.getFecha().matches("\\d{4}-\\d{2}-\\d{2}"));
        assertTrue(response.getHora().matches("\\d{2}:\\d{2}:\\d{2}"));
        assertEquals(response.getFecha(), response.getFechaIso());
        assertEquals(response.getHora(), response.getHoraIso());
    }

    @Test
    void listar_ConvierteFechaHoraAFechaYHora() {
        Alerta alerta = new Alerta("ALT-001", "QUIEBRE", "SKU-1", "123", "Prod",
                0, 10, "Pasillo 1", SeveridadAlerta.QUIEBRE_CRITICO,
                LocalDateTime.of(2026, 12, 4, 15, 0, 0), false);
        when(alertaRepository.findAllByOrderByFechaHoraDesc()).thenReturn(List.of(alerta));

        AlertaResponse response = alertaService.listar(null).get(0);

        assertEquals("2026-12-04", response.getFecha());
        assertEquals("15:00:00", response.getHora());
    }

    @Test
    void eliminar_Existente_BorraLaAlerta() {
        Alerta alerta = new Alerta("ALT-001", "QUIEBRE", "SKU-1", "123", "Prod",
                0, 10, "Pasillo 1", SeveridadAlerta.QUIEBRE_CRITICO, LocalDateTime.now(), false);
        when(alertaRepository.findById("ALT-001")).thenReturn(Optional.of(alerta));

        alertaService.eliminar("ALT-001");

        verify(alertaRepository).delete(alerta);
    }

    @Test
    void eliminar_NoExiste_Lanza404YNoBorra() {
        when(alertaRepository.findById("ALT-XXX")).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> alertaService.eliminar("ALT-XXX"));
        verify(alertaRepository, never()).delete(any(Alerta.class));
    }
}