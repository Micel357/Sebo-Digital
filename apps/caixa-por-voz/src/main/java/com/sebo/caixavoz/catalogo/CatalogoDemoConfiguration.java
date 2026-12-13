package com.sebo.caixavoz.catalogo;

import com.sebo.models.Funcionario;
import com.sebo.models.Livro;
import com.sebo.service.FuncionarioService;
import com.sebo.service.LivroService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Acervo fictício local, separado dos seletores de IA em todos os perfis. */
@Configuration
@Profile("demo | test | real")
public class CatalogoDemoConfiguration {
    @Bean
    LivroService livroServiceDemo() throws Exception {
        FuncionarioService funcionarios = new FuncionarioService();
        Funcionario funcionaria = new Funcionario("Demonstração Sebo", "11144477735", "Atendente");
        funcionarios.adicionarFuncionario(funcionaria);

        LivroService livros = new LivroService(funcionarios);
        livros.adicionarLivro(new Livro("Dom Casmurro", 1899, "Machado de Assis", "Bom", funcionaria.getCodigo()));
        livros.adicionarLivro(new Livro("Dom Casmurro", 1899, "Machado de Assis", "Regular", funcionaria.getCodigo()));
        return livros;
    }
}
