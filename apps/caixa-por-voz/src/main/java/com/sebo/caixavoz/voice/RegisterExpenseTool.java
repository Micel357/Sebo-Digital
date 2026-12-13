package com.sebo.caixavoz.voice;

import com.sebo.caixavoz.despesa.DespesaComando;
import java.util.Optional;
import org.springframework.ai.tool.annotation.Tool;

public class RegisterExpenseTool {
    public record Proposta(String idempotencyKey, DespesaComando command) { }

    private final String idempotencyKey;
    private final DespesaComando validatedCommand;
    private boolean acceptingProposal = true;
    private boolean proposalRequested;

    public RegisterExpenseTool(String idempotencyKey, DespesaComando validatedCommand) {
        this.idempotencyKey = idempotencyKey;
        this.validatedCommand = validatedCommand;
    }

    @Tool(description = "Solicita o registro da despesa validada pelo servidor. Esta ferramenta apenas captura uma proposta em memória; ela não grava nem confirma uma despesa.")
    public synchronized String solicitarRegistroDespesa() {
        if (!acceptingProposal) {
            return "PROPOSTA_EXPIRADA; nenhuma despesa foi registrada por esta ferramenta.";
        }
        proposalRequested = true;
        return "PROPOSTA_CAPTURADA; o servidor ainda precisa confirmar e persistir a despesa.";
    }

    /** Fecha a janela e entrega a proposta somente após retorno normal do assistente. */
    public synchronized Optional<Proposta> confirmarAposRetornoNormal() {
        acceptingProposal = false;
        if (!proposalRequested) {
            return Optional.empty();
        }
        return Optional.of(new Proposta(idempotencyKey, validatedCommand));
    }

    /** Fecha e descarta propostas após timeout, cancelamento ou erro do assistente. */
    public synchronized void descartar() {
        acceptingProposal = false;
        proposalRequested = false;
    }
}
