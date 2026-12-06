package com.bexai.inventoryservice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bexai.inventoryservice.dto.ConteoRequest;
import com.bexai.inventoryservice.dto.ConteoResponse;
import com.bexai.inventoryservice.dto.ProductoStockRequest;
import com.bexai.inventoryservice.exception.EstadoInvalidoException;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.exception.ReglaNegocioException;
import com.bexai.inventoryservice.model.ConteoFisico;
import com.bexai.inventoryservice.repository.ConteoFisicoRepository;
import com.bexai.inventoryservice.repository.ProductoRepository;

@ExtendWith(MockitoExtension.class)
class ConteoFisicoServiceTest {

    @Mock private ConteoFisicoRepository conteoRepository;
    @Mock private ProductoRepository productoRepository;
    @Mock private ProductoService productoService;
    @InjectMocks private ConteoFisicoService conteoService;

    private ConteoRequest request() {
        ConteoRequest r = new ConteoRequest();
        r.setSku("SKU-7704219");
        r.setStockTeorico(24);
        r.setConteoFisico(21);
        r.setMotivo("Merma / Daño");
        r.setSucursalId(1L);
        return r;
    }

    private ConteoFisico conteo(String estado, int diferencia) {
        ConteoFisico c = new ConteoFisico();
        c.setId(5L);
        c.setSku("SKU-7704219");
        c.setStockTeorico(24);
        c.setConteoFisico(24 + diferencia);
        c.setDiferencia(diferencia);
        c.setSucursalId(1L);
        c.setFechaHora(LocalDateTime.now());
        c.setEstado(estado);
        return c;
    }

    @Test
    void registrar_CalculaDiferencia_QuedaPendiente_YNoTocaStock() {
        when(productoRepository.existsBySkuIgnoreCase("SKU-7704219")).thenReturn(true);
        when(conteoRepository.save(any(ConteoFisico.class))).thenAnswer(i -> {
            ConteoFisico c = i.getArgument(0);
            c.setId(10L);
            return c;
        });

        ConteoResponse r = conteoService.registrar(request(), "OP-1001");

        assertEquals(10L, r.getId());
        assertEquals(-3, r.getDiferencia());
        assertEquals("Pendiente", r.getEstado());
        assertEquals("OP-1001", r.getOperadorCodigo());
        verifyNoInteractions(productoService);
    }

    @Test
    void registrar_SkuInexistente_Lanza404() {
        when(productoRepository.existsBySkuIgnoreCase("SKU-7704219")).thenReturn(false);
        assertThrows(RecursoNoEncontradoException.class, () -> conteoService.registrar(request(), "OP-1001"));
        verify(conteoRepository, never()).save(any());
    }

    @Test
    void registrar_FechaInvalida_Lanza400() {
        when(productoRepository.existsBySkuIgnoreCase("SKU-7704219")).thenReturn(true);
        ConteoRequest r = request();
        r.setFechaIso("no-es-fecha");
        assertThrows(ReglaNegocioException.class, () -> conteoService.registrar(r, "OP-1001"));
    }

    @Test
    void aprobar_Pendiente_ActualizaStockYMarcaAprobado() {
        ConteoFisico c = conteo("Pendiente", -3);
        when(conteoRepository.findById(5L)).thenReturn(Optional.of(c));
        when(conteoRepository.save(c)).thenReturn(c);

        ConteoResponse r = conteoService.aprobar(5L);

        ArgumentCaptor<ProductoStockRequest> cap = ArgumentCaptor.forClass(ProductoStockRequest.class);
        verify(productoService).actualizarStock(eq("SKU-7704219"), cap.capture());
        assertEquals(21, cap.getValue().getNuevoStock());
        assertEquals(1L, cap.getValue().getSucursalId());
        assertEquals("Aprobado", r.getEstado());
    }

    @Test
    void aprobar_YaAprobado_Lanza409() {
        when(conteoRepository.findById(5L)).thenReturn(Optional.of(conteo("Aprobado", -3)));
        assertThrows(EstadoInvalidoException.class, () -> conteoService.aprobar(5L));
        verifyNoInteractions(productoService);
    }

    @Test
    void aprobar_NoExiste_Lanza404() {
        when(conteoRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(RecursoNoEncontradoException.class, () -> conteoService.aprobar(99L));
    }

    @Test
    void rechazar_Pendiente_NoTocaStock() {
        ConteoFisico c = conteo("Pendiente", -3);
        when(conteoRepository.findById(5L)).thenReturn(Optional.of(c));
        when(conteoRepository.save(c)).thenReturn(c);

        assertEquals("Rechazado", conteoService.rechazar(5L).getEstado());
        verifyNoInteractions(productoService);
    }

    @Test
    void rechazar_NoPendiente_Lanza409() {
        when(conteoRepository.findById(5L)).thenReturn(Optional.of(conteo("Rechazado", -3)));
        assertThrows(EstadoInvalidoException.class, () -> conteoService.rechazar(5L));
    }

    @Test
    void eliminar_Pendiente_Borra_YNoPendiente_Lanza409() {
        ConteoFisico pendiente = conteo("Pendiente", -3);
        when(conteoRepository.findById(5L)).thenReturn(Optional.of(pendiente));
        conteoService.eliminar(5L);
        verify(conteoRepository).delete(pendiente);

        when(conteoRepository.findById(6L)).thenReturn(Optional.of(conteo("Aprobado", -3)));
        assertThrows(EstadoInvalidoException.class, () -> conteoService.eliminar(6L));
    }

    @Test
    void listar_ConEstado_DevuelveSoloDescalces() {
        when(conteoRepository.findBySucursalIdAndEstadoOrderByFechaHoraDesc(1L, "Pendiente"))
                .thenReturn(List.of(conteo("Pendiente", -3), conteo("Pendiente", 0)));
        assertEquals(1, conteoService.listar(1L, "pendiente", null).size());
    }

    @Test
    void listar_EstadoInvalido_Lanza400() {
        assertThrows(ReglaNegocioException.class, () -> conteoService.listar(1L, "xyz", null));
    }
}