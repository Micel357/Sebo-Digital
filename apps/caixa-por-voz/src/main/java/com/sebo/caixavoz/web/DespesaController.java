package com.sebo.caixavoz.web;

import com.sebo.caixavoz.despesa.CategoriaDespesa;
import com.sebo.caixavoz.despesa.DespesaRecibo;
import com.sebo.caixavoz.despesa.DespesaUseCases;
import com.sebo.caixavoz.despesa.ResultadoRegistroDespesa;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/despesas")
public class DespesaController {
    private final DespesaUseCases useCases;

    public DespesaController(DespesaUseCases useCases) {
        this.useCases = useCases;
    }

    @PostMapping
    public ResponseEntity<DespesaResponse> registrar(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody RegistrarDespesaRequest request) {
        ResultadoRegistroDespesa result = useCases.registrar(idempotencyKey, request.toCommand());
        DespesaResponse response = DespesaResponse.from(result.recibo(), result.repetida());
        if (result.repetida()) {
            return ResponseEntity.ok(response);
        }
        return ResponseEntity.status(201).body(response);
    }

    @GetMapping
    public List<DespesaResponse> consultar(@RequestParam(required = false) String categoria) {
        CategoriaDespesa filter = categoria == null ? null : CategoriaDespesa.parse(categoria);
        return useCases.consultar(filter).stream().map(receipt -> DespesaResponse.from(receipt, false)).toList();
    }
}
