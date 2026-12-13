package com.sebo.caixavoz.voice;

import com.sebo.caixavoz.despesa.DespesaComando;
import com.sebo.caixavoz.despesa.DespesaRecibo;
import com.sebo.caixavoz.despesa.DespesaUseCases;
import com.sebo.caixavoz.despesa.IdempotencyConflictException;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.ai.tool.annotation.Tool;

public class RegisterExpenseTool {
    private final DespesaUseCases useCases;
    private final String idempotencyKey;
    private final DespesaComando validatedCommand;
    private final AtomicReference<DespesaRecibo> persistedReceipt = new AtomicReference<>();
    private final AtomicReference<RuntimeException> failure = new AtomicReference<>();

    public RegisterExpenseTool(DespesaUseCases useCases, String idempotencyKey,
            DespesaComando validatedCommand) {
        this.useCases = useCases;
        this.idempotencyKey = idempotencyKey;
        this.validatedCommand = validatedCommand;
    }

    @Tool(description = "Registra uma despesa já validada pelo servidor. Não invente nem altere campos; execute esta ferramenta apenas para confirmar a gravação solicitada.")
    public DespesaRecibo registrarDespesaValidada() {
        try {
            DespesaRecibo receipt = useCases.registrar(idempotencyKey, validatedCommand).recibo();
            persistedReceipt.compareAndSet(null, receipt);
            return receipt;
        } catch (RuntimeException e) {
            failure.compareAndSet(null, e);
            throw e;
        }
    }

    public DespesaRecibo persistedReceipt() { return persistedReceipt.get(); }
    public RuntimeException failure() { return failure.get(); }
}
