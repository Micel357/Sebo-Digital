package com.sebo.caixavoz.despesa;

import com.sebo.caixavoz.persistence.DespesaEntity;
import com.sebo.caixavoz.persistence.DespesaJpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DespesaUseCases {
    private final TransacaoRegistroDespesa transaction;
    private final DespesaJpaRepository repository;

    public DespesaUseCases(TransacaoRegistroDespesa transaction, DespesaJpaRepository repository) {
        this.transaction = transaction;
        this.repository = repository;
    }

    public ResultadoRegistroDespesa registrar(String idempotencyKey, DespesaComando command) {
        UUID key = IdempotencyKeys.parse(idempotencyKey);
        String fingerprint = fingerprint(command);
        try {
            return transaction.gravarOuReaproveitar(key, fingerprint, command);
        } catch (DataIntegrityViolationException duplicateRace) {
            return transaction.buscarRepeticao(key, fingerprint).orElseThrow(() -> duplicateRace);
        }
    }

    @Transactional(readOnly = true)
    public Optional<DespesaRecibo> buscarRepeticao(String idempotencyKey, DespesaComando command) {
        UUID key = IdempotencyKeys.parse(idempotencyKey);
        String requestFingerprint = fingerprint(command);
        return transaction.buscarRepeticao(key, requestFingerprint).map(ResultadoRegistroDespesa::recibo);
    }

    @Transactional(readOnly = true)
    public List<DespesaRecibo> consultar(CategoriaDespesa categoria) {
        List<DespesaEntity> entities = categoria == null
                ? repository.findAllByOrderByCreatedAtDesc()
                : repository.findByCategoryOrderByCreatedAtDesc(categoria);
        return entities.stream()
                .map(entity -> new DespesaRecibo(UUID.fromString(entity.getId()), entity.getDescription(),
                        entity.getCategory(), entity.getAmountCents(), entity.getCreatedAt()))
                .toList();
    }

    private String fingerprint(DespesaComando command) {
        String canonical = command.descricao() + "\u0000" + command.categoria().name()
                + "\u0000" + command.valorCentavos();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }
}
