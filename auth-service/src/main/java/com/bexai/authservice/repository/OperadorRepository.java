package com.bexai.authservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bexai.authservice.enums.Rol;
import com.bexai.authservice.model.Operador;

@Repository
public interface OperadorRepository extends JpaRepository<Operador, Long> {
    Optional<Operador> findByCodigo(String codigo);
    Optional<Operador> findByCodigoIgnoreCase(String codigo);
    boolean existsByCodigo(String codigo);
    boolean existsByCodigoIgnoreCase(String codigo);
    List<Operador> findAllByOrderByCodigoAsc();
    List<Operador> findBySucursalIdOrderByCodigoAsc(Long sucursalId);
    List<Operador> findByRolOrderByCodigoAsc(Rol rol);
    List<Operador> findBySucursalIdAndRolOrderByCodigoAsc(Long sucursalId, Rol rol);
}
