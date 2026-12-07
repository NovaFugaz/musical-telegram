package com.bexai.authservice.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bexai.authservice.model.SolicitudRecuperacion;

@Repository
public interface SolicitudRecuperacionRepository extends JpaRepository<SolicitudRecuperacion, Long> {
    List<SolicitudRecuperacion> findAllByOrderByFechaHoraDesc();
    List<SolicitudRecuperacion> findByAtendidaOrderByFechaHoraDesc(Boolean atendida);
}
