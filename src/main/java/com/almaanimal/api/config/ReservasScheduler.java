package com.almaanimal.api.config;

import com.almaanimal.api.repository.BoletaRepository;
import com.almaanimal.api.service.BoletaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Configuration
@EnableScheduling
public class ReservasScheduler {
    private static final Logger log = LoggerFactory.getLogger(ReservasScheduler.class);
    private final BoletaRepository repo;
    private final BoletaService service;
    public ReservasScheduler(BoletaRepository repo, BoletaService service) {
        this.repo = repo;
        this.service = service;
    }

    @Scheduled(initialDelay = 60000, fixedDelay = 60000)
    public void liberarReservas() {
        LocalDateTime ahora = LocalDateTime.now(ZoneId.of("America/Santiago"));
        for (Long id : repo.buscarReservasVencidas(ahora, PageRequest.of(0, 100))) {
            try {
                if (service.expirarReserva(id, ahora)) log.info("Reserva vencida: {}", id);
            } catch (RuntimeException ex) {
                log.error("No se pudo liberar la reserva {}", id, ex);
            }
        }
    }
}
