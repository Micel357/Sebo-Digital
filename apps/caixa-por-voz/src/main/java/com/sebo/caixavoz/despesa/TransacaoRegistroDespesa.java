package com.sebo.caixavoz.despesa;

import com.sebo.caixavoz.persistence.DespesaEntity;
import com.sebo.caixavoz.persistence.DespesaJpaRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransacaoRegistroDespesa {
    private final DespesaJpaRepository repository;

    public TransacaoRegistroDespesa(DespesaJpaRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public ResultadoRegistroDespesa gravarOuReaproveitar(UUID requestKey, String fingerprint,
            DespesaComando command) {
        Optional<DespesaEntity> anterior = repository.findByRequestKey(requestKey.toString());
        if (anterior.isPresent()) {
            return reaproveitar(anterior.get(), fingerprint);
        }

        DespesaEntity entity = new DespesaEntity(
                UUID.randomUUID().toString(),
                requestKey.toString(),
                fingerprint,
                command.descricao(),
                command.categoria(),
                command.valorCentavos(),
                Instant.now().truncatedTo(ChronoUnit.MICROS));
        DespesaEntity salvo = repository.saveAndFlush(entity);
        return new ResultadoRegistroDespesa(recibo(salvo), false);
    }

    @Transactional(readOnly = true)
    public Optional<ResultadoRegistroDespesa> buscarRepeticao(UUID requestKey, String fingerprint) {
        return repository.findByRequestKey(requestKey.toString())
                .map(entity -> reaproveitar(entity, fingerprint));
    }

    private ResultadoRegistroDespesa reaproveitar(DespesaEntity entity, String fingerprint) {
        if (!entity.getRequestFingerprint().equals(fingerprint)) {
            throw new IdempotencyConflictException();
        }
        return new ResultadoRegistroDespesa(recibo(entity), true);
    }

    private DespesaRecibo recibo(DespesaEntity entity) {
        return new DespesaRecibo(UUID.fromString(entity.getId()), entity.getDescription(),
                entity.getCategory(), entity.getAmountCents(), entity.getCreatedAt());
    }
}
