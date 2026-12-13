package com.sebo.service;

public final class ValidadorCPF {
    private ValidadorCPF() {
    }

    public static boolean validarCPF(String cpf) {
        try {
            normalizarCPF(cpf);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public static String normalizarCPF(String cpf) {
        if (cpf == null || (!cpf.matches("[0-9]{11}")
                && !cpf.matches("[0-9]{3}\\.[0-9]{3}\\.[0-9]{3}-[0-9]{2}"))) {
            throw new IllegalArgumentException("CPF inválido");
        }
        String digitos = cpf.replace(".", "").replace("-", "");
        if (digitos.matches("([0-9])\\1{10}")
                || digito(digitos, 9) != digitos.charAt(9) - '0'
                || digito(digitos, 10) != digitos.charAt(10) - '0') {
            throw new IllegalArgumentException("CPF inválido");
        }
        return digitos;
    }

    private static int digito(String cpf, int quantidade) {
        int soma = 0;
        for (int i = 0; i < quantidade; i++) {
            soma += (cpf.charAt(i) - '0') * (quantidade + 1 - i);
        }
        int resto = (soma * 10) % 11;
        return resto == 10 ? 0 : resto;
    }

    public static String formatarCPF(String cpf) {
        String digitos = normalizarCPF(cpf);
        return digitos.substring(0, 3) + "." + digitos.substring(3, 6) + "."
                + digitos.substring(6, 9) + "-" + digitos.substring(9);
    }
}
