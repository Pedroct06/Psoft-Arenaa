package com.psoft.arena.dto;

import com.psoft.arena.model.ModeloLlm;

public class ModeloLlmResponseDTO {

    private final Long id;
    private final String nome;
    private final String urlApi;

    public ModeloLlmResponseDTO(ModeloLlm modelo) {
        this.id = modelo.getId();
        this.nome = modelo.getNome();
        this.urlApi = modelo.getUrlApi();
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getUrlApi() { return urlApi; }
}
