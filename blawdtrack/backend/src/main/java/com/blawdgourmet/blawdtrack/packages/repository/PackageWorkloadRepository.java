package com.blawdgourmet.blawdtrack.packages.repository;

import java.util.List;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.blawdgourmet.blawdtrack.packages.model.DeliveryPackage;

/** Consulta de paquetes para el listado de carga por mensajero (HU-020), cargando mensajero y artículos en bloque. */
public interface PackageWorkloadRepository
        extends JpaRepository<DeliveryPackage, Long>, JpaSpecificationExecutor<DeliveryPackage> {

    @Override
    @EntityGraph(attributePaths = {"assignedCourier", "assignedCourier.user", "items"})
    List<DeliveryPackage> findAll(Specification<DeliveryPackage> spec);
}
