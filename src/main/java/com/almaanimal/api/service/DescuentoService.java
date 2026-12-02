package com.almaanimal.api.service;

import com.almaanimal.api.dto.DescuentoRequest;
import com.almaanimal.api.dto.DescuentoResponse;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.exception.ResourceNotFoundException;
import com.almaanimal.api.model.Descuento;
import com.almaanimal.api.repository.DescuentoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Locale;

@Service
public class DescuentoService {
    private final DescuentoRepository repo;
    public DescuentoService(DescuentoRepository repo) { this.repo = repo; }

    @Transactional(readOnly = true)
    public List<DescuentoResponse> listar() {
        return repo.findAll().stream().map(DescuentoResponse::from).toList();
    }

    @Transactional
    public DescuentoResponse crear(DescuentoRequest r) {
        Descuento d = new Descuento();
        aplicar(d, r);
        return DescuentoResponse.from(repo.saveAndFlush(d));
    }

    @Transactional
    public DescuentoResponse actualizar(Long id, DescuentoRequest r) {
        Descuento d = buscar(id);
        aplicar(d, r);
        return DescuentoResponse.from(repo.saveAndFlush(d));
    }

    @Transactional
    public void desactivar(Long id) {
        Descuento d = buscar(id);
        d.setActivo(false);
    }

    private Descuento buscar(Long id) {
        return repo.findById(id).orElseThrow(() ->
                new ResourceNotFoundException("Cupón no encontrado: " + id));
    }

    private void aplicar(Descuento d, DescuentoRequest r) {
        String codigo = r.codigo().trim().toUpperCase(Locale.ROOT);
        if (r.fechaInicio() != null && r.fechaFin() != null
                && !r.fechaFin().isAfter(r.fechaInicio())) {
            throw new BusinessException("La fecha final debe ser posterior a la inicial",
                    HttpStatus.BAD_REQUEST);
        }
        if (repo.findByCodigo(codigo).filter(otro -> !otro.getId().equals(d.getId())).isPresent()) {
            throw new BusinessException("El código de cupón ya existe", HttpStatus.CONFLICT);
        }
        d.setCodigo(codigo);
        d.setPorcentaje(r.porcentaje());
        d.setActivo(r.activo());
        d.setFechaInicio(r.fechaInicio());
        d.setFechaFin(r.fechaFin());
    }
}
