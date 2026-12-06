package com.bexai.inventoryservice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bexai.inventoryservice.dto.SolicitudEstadoRequest;
import com.bexai.inventoryservice.dto.SolicitudResponse;
import com.bexai.inventoryservice.dto.SolicitudUpdateRequest;
import com.bexai.inventoryservice.exception.EstadoInvalidoException;
import com.bexai.inventoryservice.exception.RecursoNoEncontradoException;
import com.bexai.inventoryservice.model.SolicitudReposicion;
import com.bexai.inventoryservice.repository.SolicitudReposicionRepository;

@ExtendWith(MockitoExtension.class)
class SolicitudReposicionServiceTest {

    @Mock private SolicitudReposicionRepository repo;
    @InjectMocks private SolicitudReposicionService service;

    private SolicitudReposicion solicitud(String estado) {
        SolicitudReposicion s = new SolicitudReposicion();
        s.setId(3L); s.setSku("SKU-1"); s.setNombreProducto("Producto"); s.setCantidad(10);
        s.setDestino("Bodega Central"); s.setPrioridad("Normal"); s.setEstado(estado);
        s.setFechaIso(LocalDateTime.now()); s.setSucursalId(1L);
        return s;
    }

    private SolicitudEstadoRequest estado(String e) {
        SolicitudEstadoRequest r = new SolicitudEstadoRequest();
        r.setEstado(e);
        return r;
    }

    @Test
    void actualizar_Pendiente_EditaCampos() {
        SolicitudReposicion s = solicitud("Pendiente");
        when(repo.findById(3L)).thenReturn(Optional.of(s));
        when(repo.save(s)).thenReturn(s);
        SolicitudUpdateRequest r = new SolicitudUpdateRequest();
        r.setCantidad(50); r.setDestino("Proveedor Directo"); r.setPrioridad("Urgente"); r.setObservacion("obs");

        SolicitudResponse res = service.actualizar(3L, r);

        assertEquals(50, res.getCantidad());
        assertEquals("Urgente", res.getPrioridad());
    }

    @Test
    void actualizar_NoPendiente_Lanza409() {
        when(repo.findById(3L)).thenReturn(Optional.of(solicitud("Aprobada")));
        assertThrows(EstadoInvalidoException.class, () -> service.actualizar(3L, new SolicitudUpdateRequest()));
        verify(repo, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void actualizar_NoExiste_Lanza404() {
        when(repo.findById(9L)).thenReturn(Optional.empty());
        assertThrows(RecursoNoEncontradoException.class, () -> service.actualizar(9L, new SolicitudUpdateRequest()));
    }

    @Test
    void estado_TransicionesValidas() {
        SolicitudReposicion s = solicitud("Pendiente");
        when(repo.findById(3L)).thenReturn(Optional.of(s));
        when(repo.save(s)).thenReturn(s);
        assertEquals("Aprobada", service.actualizarEstado(3L, estado("Aprobada")).getEstado());
        assertEquals("En Tránsito", service.actualizarEstado(3L, estado("En Tránsito")).getEstado());
    }

    @Test
    void estado_AprobadaACancelada_Ok() {
        SolicitudReposicion s = solicitud("Aprobada");
        when(repo.findById(3L)).thenReturn(Optional.of(s));
        when(repo.save(s)).thenReturn(s);
        assertEquals("Cancelada", service.actualizarEstado(3L, estado("Cancelada")).getEstado());
    }

    @Test
    void estado_TransicionInvalida_Lanza409() {
        when(repo.findById(3L)).thenReturn(Optional.of(solicitud("Pendiente")));
        assertThrows(EstadoInvalidoException.class, () -> service.actualizarEstado(3L, estado("En Tránsito")));
        when(repo.findById(4L)).thenReturn(Optional.of(solicitud("Cancelada")));
        assertThrows(EstadoInvalidoException.class, () -> service.actualizarEstado(4L, estado("Aprobada")));
    }

    @Test
    void eliminar_Pendiente_Borra_NoPendiente_409() {
        SolicitudReposicion s = solicitud("Pendiente");
        when(repo.findById(3L)).thenReturn(Optional.of(s));
        service.eliminar(3L);
        verify(repo).delete(s);

        when(repo.findById(4L)).thenReturn(Optional.of(solicitud("En Tránsito")));
        assertThrows(EstadoInvalidoException.class, () -> service.eliminar(4L));
    }
}