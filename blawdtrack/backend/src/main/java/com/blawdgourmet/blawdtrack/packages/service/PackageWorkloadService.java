package com.blawdgourmet.blawdtrack.packages.service;

import java.util.List;

import com.blawdgourmet.blawdtrack.packages.dto.PackageWorkloadEntry;
import com.blawdgourmet.blawdtrack.packages.dto.PackageWorkloadFilter;

/** Listado resumido de paquetes por mensajero para analizar su carga de trabajo (HU-020). */
public interface PackageWorkloadService {

    List<PackageWorkloadEntry> list(PackageWorkloadFilter filter);
}
