package com.psoft.arena.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ModeloLlmRequestDTO {

    @NotBlank(message = "Nome do modelo não pode ser nulo ou vazio.")
    @Size(max = 255, message = "Nome do modelo deve ter no máximo 255 caracteres.")
    private String nome;

    @NotBlank(message = "URL da API não pode ser nula ou vazia.")
    @Size(max = 2048, message = "URL da API deve ter no máximo 2048 caracteres.")
    private String urlApi;

    @Size(max = 2048, message = "Chave da API deve ter no máximo 2048 caracteres.")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String chaveApi;

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getUrlApi() { return urlApi; }
    public void setUrlApi(String urlApi) { this.urlApi = urlApi; }
    public String getChaveApi() { return chaveApi; }
    public void setChaveApi(String chaveApi) { this.chaveApi = chaveApi; }

    @Override
    public String toString() {
        return "ModeloLlmRequestDTO[chaveApi=OCULTA]";
    }
}
