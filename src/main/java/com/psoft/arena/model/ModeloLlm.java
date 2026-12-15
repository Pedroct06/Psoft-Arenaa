package com.psoft.arena.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "modelos_llm")
public class ModeloLlm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String nome;

    @Column(nullable = false, length = 2048)
    private String urlApi;

    @Column(nullable = false, length = 4096)
    private String chaveApiCriptografada;

    protected ModeloLlm() {
    }

    public ModeloLlm(String nome, String urlApi, String chaveApiCriptografada) {
        this.nome = nome;
        this.urlApi = urlApi;
        this.chaveApiCriptografada = chaveApiCriptografada;
    }

    public void editar(String nome, String urlApi, String chaveApiCriptografada) {
        this.nome = nome;
        this.urlApi = urlApi;
        if (chaveApiCriptografada != null) {
            this.chaveApiCriptografada = chaveApiCriptografada;
        }
    }

    public ConfiguracaoLlm comoConfiguracaoLlm() {
        return new ConfiguracaoLlm(nome, urlApi, chaveApiCriptografada);
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getUrlApi() {
        return urlApi;
    }
}
