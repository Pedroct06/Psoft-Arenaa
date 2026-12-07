package com.psoft.arena.atividade;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.psoft.arena.model.*;
import com.psoft.arena.repository.*;
import com.psoft.arena.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:us6;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "arena.llm.chave-mestra=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
class AtividadeIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired TurmaRepository turmas;
    @Autowired ProblemaRepository problemas;
    @Autowired EstrategiaRepository estrategias;
    @Autowired AtividadeRepository atividades;
    @Autowired ModeloLlmRepository modelos;
    @Autowired AtividadeService service;
    @org.springframework.boot.test.mock.mockito.SpyBean CriptografiaService criptografia;
    Turma turma;
    Problema problema;
    Estrategia estrategia;
    ModeloLlm modelo;
    ObjectNode body;

    @BeforeEach void preparar() {
        turma = turmas.save(new Turma("Psoft", UUID.randomUUID().toString(), "2026.2", "Professor"));
        problema = problemas.save(new Problema("Problema", "Descrição", "RF", "RP"));
        estrategia = estrategias.save(new Estrategia("Estratégia", TipoEstrategia.CODE_SMELLS, "Descrição", "Avalie"));
        modelo = modelos.save(new ModeloLlm("modelo", "https://api.exemplo.com/v1",
                criptografia.criptografar("segredo-de-teste")));
        body = mapper.createObjectNode();
        body.put("titulo", "Atividade").put("descricao", "Resolva")
            .put("prazoSubmissao", "2026-12-10T23:59:00-03:00")
            .put("codigoTurma", turma.getCodigo()).put("problemaId", problema.getId())
            .put("estrategiaId", estrategia.getId()).put("modeloPadraoId", modelo.getId());
    }

    private MvcResult criar() throws Exception {
        return mvc.perform(post("/atividades").contentType(MediaType.APPLICATION_JSON)
            .content(body.toString())).andExpect(status().isCreated()).andReturn();
    }

    private long id(MvcResult resultado) throws Exception {
        return mapper.readTree(resultado.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test void criaAbertaProtegeChaveEMarcaProblema() throws Exception {
        MvcResult resultado = criar();
        var json = mapper.readTree(resultado.getResponse().getContentAsString());
        assertEquals("ABERTA", json.get("status").asText());
        assertEquals("modelo", json.get("nomeModelo").asText());
        assertFalse(resultado.getResponse().getContentAsString().contains("segredo-de-teste"));
        assertFalse(json.has("chaveApiCriptografada"));
        String cifrada = modelos.findById(modelo.getId()).orElseThrow()
                .comoConfiguracaoLlm().getChaveApiCriptografada();
        assertNotEquals("segredo-de-teste", cifrada);
        assertEquals("segredo-de-teste", criptografia.descriptografar(cifrada));
        assertTrue(problemas.findById(problema.getId()).orElseThrow().isUtilizado());
        mvc.perform(get("/atividades/" + id(resultado))).andExpect(status().isOk())
            .andExpect(jsonPath("$.nomeModelo").value("modelo"));
        mvc.perform(get("/atividades")).andExpect(status().isOk());
    }

    @Test void cadastraModeloSemExporChaveNaResposta() throws Exception {
        ObjectNode request = mapper.createObjectNode();
        request.put("nome", "outro-modelo");
        request.put("urlApi", "https://api.outro.com/v1");
        request.put("chaveApi", "outra-chave-secreta");

        MvcResult resultado = mvc.perform(post("/modelos-llm")
                .contentType(MediaType.APPLICATION_JSON).content(request.toString()))
                .andExpect(status().isCreated()).andReturn();

        String resposta = resultado.getResponse().getContentAsString();
        assertFalse(resposta.contains("outra-chave-secreta"));
        assertFalse(resposta.contains("chaveApi"));
        assertEquals("outro-modelo", mapper.readTree(resposta).get("nome").asText());
    }

    @Test void rejeitaTurmaEncerrada() throws Exception {
        turma.encerrar();
        turmas.save(turma);
        mvc.perform(post("/atividades").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
            .andExpect(status().isConflict());
        assertFalse(problemas.findById(problema.getId()).orElseThrow().isUtilizado());
    }

    @Test void rejeitaProblemaInativo() throws Exception {
        problema.desativar();
        problemas.save(problema);
        mvc.perform(post("/atividades").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
            .andExpect(status().isConflict());
    }

    @Test void rejeitaEstrategiaInexistente() throws Exception {
        body.put("estrategiaId", Long.MAX_VALUE);
        mvc.perform(post("/atividades").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
            .andExpect(status().isNotFound());
    }

    @Test void rejeitaTurmaInexistente() throws Exception {
        body.put("codigoTurma", "inexistente");
        mvc.perform(post("/atividades").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
            .andExpect(status().isNotFound());
    }

    @Test void rejeitaProblemaInexistente() throws Exception {
        body.put("problemaId", Long.MAX_VALUE);
        mvc.perform(post("/atividades").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
            .andExpect(status().isNotFound());
    }

    @Test void rejeitaModeloInexistente() throws Exception {
        body.put("modeloPadraoId", Long.MAX_VALUE);
        mvc.perform(post("/atividades").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
            .andExpect(status().isNotFound());
    }

    @Test void encerraEBloqueiaNovasSubmissoes() throws Exception {
        long id = id(criar());
        assertTrue(service.garantirAtividadeAberta(id).isAberta());
        mvc.perform(patch("/atividades/" + id + "/encerrar")).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CONCLUIDA"));
        assertThrows(com.psoft.arena.exception.ConflitoException.class,
                () -> service.garantirAtividadeAberta(id));
    }

    @Test void rejeitaCamposAusentes() throws Exception {
        body.remove("modeloPadraoId");
        mvc.perform(post("/atividades").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
            .andExpect(status().isBadRequest());
    }

    @Test void rejeitaUrlInsegura() throws Exception {
        ObjectNode request = mapper.createObjectNode();
        request.put("nome", "modelo-inseguro");
        request.put("urlApi", "http://api.exemplo.com");
        request.put("chaveApi", "segredo");
        mvc.perform(post("/modelos-llm").contentType(MediaType.APPLICATION_JSON)
                .content(request.toString()))
            .andExpect(status().isBadRequest());
    }

    @Test void falhaPosteriorAoUsoDoProblemaDesfazMarcacao() throws Exception {
        body.put("modeloPadraoId", Long.MAX_VALUE);
        var dto = mapper.treeToValue(body, com.psoft.arena.dto.AtividadeRequestDTO.class);
        long antes = atividades.count();
        assertThrows(com.psoft.arena.exception.RecursoNaoEncontradoException.class,
                () -> service.cadastrar(dto));
        assertEquals(antes, atividades.count());
        assertFalse(problemas.findById(problema.getId()).orElseThrow().isUtilizado());
    }

    @Test void criptografiaUsaIvAleatorioEDetectaAlteracao() {
        String a = criptografia.criptografar("segredo");
        String b = criptografia.criptografar("segredo");
        assertNotEquals(a, b);
        byte[] bytes = java.util.Base64.getDecoder().decode(a);
        bytes[bytes.length - 1] ^= 1;
        assertThrows(IllegalStateException.class,
            () -> criptografia.descriptografar(java.util.Base64.getEncoder().encodeToString(bytes)));
    }


    @Test void associaModeloAdicionalERetornaNaConsulta() throws Exception {
        long atividadeId = id(criar());
        ModeloLlm adicional = modelos.save(new ModeloLlm(
                "modelo-adicional",
                "https://api.adicional.com/v1",
                criptografia.criptografar("chave-adicional")));

        mvc.perform(post("/atividades/" + atividadeId + "/modelos-llm/" + adicional.getId()))
                .andExpect(status().isNoContent());

        MvcResult consulta = mvc.perform(get("/atividades/" + atividadeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modeloPadraoId").value(modelo.getId()))
                .andExpect(jsonPath("$.modelosAdicionais.length()").value(1))
                .andExpect(jsonPath("$.modelosAdicionais[0].id").value(adicional.getId()))
                .andExpect(jsonPath("$.modelosAdicionais[0].nome").value("modelo-adicional"))
                .andReturn();

        assertFalse(consulta.getResponse().getContentAsString().contains("chave-adicional"));
    }

    @Test void rejeitaAssociarModeloPadraoComoAdicional() throws Exception {
        long atividadeId = id(criar());

        mvc.perform(post("/atividades/" + atividadeId + "/modelos-llm/" + modelo.getId()))
                .andExpect(status().isConflict());
    }

    @Test void rejeitaAssociarOMesmoModeloAdicionalDuasVezes() throws Exception {
        long atividadeId = id(criar());
        ModeloLlm adicional = modelos.save(new ModeloLlm(
                "modelo-adicional",
                "https://api.adicional.com/v1",
                criptografia.criptografar("chave-adicional")));

        mvc.perform(post("/atividades/" + atividadeId + "/modelos-llm/" + adicional.getId()))
                .andExpect(status().isNoContent());
        mvc.perform(post("/atividades/" + atividadeId + "/modelos-llm/" + adicional.getId()))
                .andExpect(status().isConflict());

        mvc.perform(get("/atividades/" + atividadeId))
                .andExpect(jsonPath("$.modelosAdicionais.length()").value(1));
    }

    @Test void removerModeloQueNaoEstaAssociadoRetorna404() throws Exception {
        long atividadeId = id(criar());

        mvc.perform(delete("/atividades/" + atividadeId + "/modelos-llm/" + modelo.getId()))
                .andExpect(status().isNotFound());
    }

    @Test void removeAssociacaoSemExcluirCadastroGlobal() throws Exception {
        long atividadeId = id(criar());
        ModeloLlm adicional = modelos.save(new ModeloLlm(
                "modelo-adicional",
                "https://api.adicional.com/v1",
                criptografia.criptografar("chave-adicional")));

        mvc.perform(post("/atividades/" + atividadeId + "/modelos-llm/" + adicional.getId()))
                .andExpect(status().isNoContent());

        mvc.perform(delete("/atividades/" + atividadeId + "/modelos-llm/" + adicional.getId()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/atividades/" + atividadeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modelosAdicionais.length()").value(0));

        mvc.perform(get("/modelos-llm/" + adicional.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("modelo-adicional"));
    }

    @Test void impedeExcluirModeloPadraoEmUso() throws Exception {
        criar();

        mvc.perform(delete("/modelos-llm/" + modelo.getId()))
                .andExpect(status().isConflict());
    }

    @Test void impedeExcluirModeloAdicionalEmUso() throws Exception {
        long atividadeId = id(criar());
        ModeloLlm adicional = modelos.save(new ModeloLlm(
                "modelo-adicional",
                "https://api.adicional.com/v1",
                criptografia.criptografar("chave-adicional")));

        mvc.perform(post("/atividades/" + atividadeId + "/modelos-llm/" + adicional.getId()))
                .andExpect(status().isNoContent());

        mvc.perform(delete("/modelos-llm/" + adicional.getId()))
                .andExpect(status().isConflict());
    }



    @Test void editaModeloPreservandoChaveQuandoNaoEnviada() throws Exception {
        ObjectNode request = mapper.createObjectNode();
        request.put("nome", "modelo-editado");
        request.put("urlApi", "https://api.editada.com/v1");

        mvc.perform(put("/modelos-llm/" + modelo.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(request.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("modelo-editado"));

        ModeloLlm atualizado = modelos.findById(modelo.getId()).orElseThrow();
        String chave = atualizado.comoConfiguracaoLlm().getChaveApiCriptografada();

        assertEquals("segredo-de-teste", criptografia.descriptografar(chave));
    }

    @Test void editaModeloSubstituindoChave() throws Exception {
        ObjectNode request = mapper.createObjectNode();
        request.put("nome", "modelo-com-nova-chave");
        request.put("urlApi", "https://api.nova.com/v1");
        request.put("chaveApi", "nova-chave-secreta");

        MvcResult resultado = mvc.perform(put("/modelos-llm/" + modelo.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(request.toString()))
                .andExpect(status().isOk())
                .andReturn();

        assertFalse(resultado.getResponse().getContentAsString().contains("nova-chave-secreta"));

        ModeloLlm atualizado = modelos.findById(modelo.getId()).orElseThrow();
        String chave = atualizado.comoConfiguracaoLlm().getChaveApiCriptografada();

        assertEquals("nova-chave-secreta", criptografia.descriptografar(chave));
    }

    @Test void listaEConsultaModelosSemExporCredenciais() throws Exception {
        MvcResult lista = mvc.perform(get("/modelos-llm"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").exists())
                .andReturn();

        assertFalse(lista.getResponse().getContentAsString().contains("chaveApi"));
        assertFalse(lista.getResponse().getContentAsString().contains("segredo-de-teste"));

        MvcResult consulta = mvc.perform(get("/modelos-llm/" + modelo.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("modelo"))
                .andReturn();

        assertFalse(consulta.getResponse().getContentAsString().contains("chaveApi"));
        assertFalse(consulta.getResponse().getContentAsString().contains("segredo-de-teste"));
    }

    @Test void removeModeloSemVinculos() throws Exception {
        ModeloLlm independente = modelos.save(new ModeloLlm(
                "modelo-independente",
                "https://api.independente.com/v1",
                criptografia.criptografar("chave-independente")));

        mvc.perform(delete("/modelos-llm/" + independente.getId()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/modelos-llm/" + independente.getId()))
                .andExpect(status().isNotFound());
    }

}
