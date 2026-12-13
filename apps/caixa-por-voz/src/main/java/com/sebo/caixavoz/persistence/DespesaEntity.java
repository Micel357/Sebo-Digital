package com.sebo.caixavoz.persistence;

import com.sebo.caixavoz.despesa.CategoriaDespesa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "operational_expenses", uniqueConstraints = {
        @UniqueConstraint(name = "uk_operational_expenses_request_key", columnNames = "request_key")
})
public class DespesaEntity {
    @Id
    @Column(name = "id", length = 36, nullable = false, updatable = false)
    private String id;

    @Column(name = "request_key", length = 36, nullable = false, updatable = false)
    private String requestKey;

    @Column(name = "request_fingerprint", length = 64, nullable = false, updatable = false)
    private String requestFingerprint;

    @Column(name = "description", length = 180, nullable = false, updatable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 32, nullable = false, updatable = false)
    private CategoriaDespesa category;

    @Column(name = "amount_cents", nullable = false, updatable = false)
    private long amountCents;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected DespesaEntity() {
    }

    public DespesaEntity(String id, String requestKey, String requestFingerprint, String description,
            CategoriaDespesa category, long amountCents, Instant createdAt) {
        this.id = id;
        this.requestKey = requestKey;
        this.requestFingerprint = requestFingerprint;
        this.description = description;
        this.category = category;
        this.amountCents = amountCents;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getRequestKey() { return requestKey; }
    public String getRequestFingerprint() { return requestFingerprint; }
    public String getDescription() { return description; }
    public CategoriaDespesa getCategory() { return category; }
    public long getAmountCents() { return amountCents; }
    public Instant getCreatedAt() { return createdAt; }
}
