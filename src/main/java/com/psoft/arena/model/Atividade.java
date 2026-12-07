package com.psoft.arena.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
public class Atividade {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String titulo;

    @Column(nullable = false, length = 4000)
    private String descricao;

    @Column(nullable = false)
    private OffsetDateTime prazoSubmissao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusAtividade status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "turma_id", nullable = false)
    private Turma turma;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "problema_id", nullable = false)
    private Problema problema;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "estrategia_id", nullable = false)
    private Estrategia estrategia;

    // Ficou para as atividades criadas antes da US18, que não têm modeloPadrao.
    // Nas novas, quem vale é o modeloPadrao (ver getConfiguracaoLlm).
    @Embedded
    private ConfiguracaoLlm configuracaoLlm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "modelo_padrao_id")
    private ModeloLlm modeloPadrao;

    @ManyToMany
    @JoinTable(
            name = "atividade_modelos_adicionais",
            joinColumns = @JoinColumn(name = "atividade_id"),
            inverseJoinColumns = @JoinColumn(name = "modelo_llm_id"),
            uniqueConstraints = @UniqueConstraint(
                    columnNames = {"atividade_id", "modelo_llm_id"}))
    private Set<ModeloLlm> modelosAdicionais = new LinkedHashSet<>();

    protected Atividade() {
    }

    public Atividade(String titulo, String descricao, OffsetDateTime prazoSubmissao,
                     Turma turma, Problema problema, Estrategia estrategia,
                     ConfiguracaoLlm configuracaoLlm) {
        this.titulo = titulo;
        this.descricao = descricao;
        this.prazoSubmissao = prazoSubmissao;
        this.turma = turma;
        this.problema = problema;
        this.estrategia = estrategia;
        this.configuracaoLlm = configuracaoLlm;
        this.status = StatusAtividade.ABERTA;
    }

    public Atividade(String titulo, String descricao, OffsetDateTime prazoSubmissao,
                     Turma turma, Problema problema, Estrategia estrategia,
                     ModeloLlm modeloPadrao) {
        this(titulo, descricao, prazoSubmissao, turma, problema, estrategia,
                modeloPadrao.comoConfiguracaoLlm());
        this.modeloPadrao = modeloPadrao;
    }

    // só aceita submissão se estiver aberta e o prazo não tiver vencido.
    public boolean aceitaSubmissoes(OffsetDateTime agora) {
        return isAberta() && !agora.isAfter(prazoSubmissao);
    }

    public void encerrar() {
        status = StatusAtividade.CONCLUIDA;
    }

    public boolean ehModeloPadrao(Long modeloId) {
        return modeloPadrao != null && modeloPadrao.getId().equals(modeloId);
    }

    public boolean possuiModeloAdicional(Long modeloId) {
        return modelosAdicionais.stream().anyMatch(modelo -> modelo.getId().equals(modeloId));
    }

    public void adicionarModeloAdicional(ModeloLlm modelo) {
        if (ehModeloPadrao(modelo.getId())) {
            throw new IllegalArgumentException("O modelo padrão já está associado à atividade.");
        }
        modelosAdicionais.add(modelo);
    }

    public void removerModeloAdicional(Long modeloId) {
        boolean removido = modelosAdicionais.removeIf(modelo -> modelo.getId().equals(modeloId));
        if (!removido) {
            throw new IllegalArgumentException("Modelo adicional não está associado à atividade.");
        }
    }

    public boolean isAberta() {
        return status == StatusAtividade.ABERTA;
    }

    public boolean isConcluida() {
        return status == StatusAtividade.CONCLUIDA;
    }

    public Long getId() { return id; }
    public String getTitulo() { return titulo; }
    public String getDescricao() { return descricao; }
    public OffsetDateTime getPrazoSubmissao() { return prazoSubmissao; }
    public StatusAtividade getStatus() { return status; }
    public Turma getTurma() { return turma; }
    public Problema getProblema() { return problema; }
    public Estrategia getEstrategia() { return estrategia; }
    public ModeloLlm getModeloPadrao() { return modeloPadrao; }

    public ConfiguracaoLlm getConfiguracaoLlm() {
        return modeloPadrao != null ? modeloPadrao.comoConfiguracaoLlm() : configuracaoLlm;
    }

    public Set<ModeloLlm> getModelosAdicionais() {
        return Set.copyOf(modelosAdicionais);
    }

    public List<ConfiguracaoLlm> getModelosAvaliacao() {
        List<ConfiguracaoLlm> modelos = new ArrayList<>();
        modelos.add(getConfiguracaoLlm());
        modelosAdicionais.stream()
                .filter(modelo -> modeloPadrao == null
                        || !modelo.getId().equals(modeloPadrao.getId()))
                .map(ModeloLlm::comoConfiguracaoLlm)
                .forEach(modelos::add);
        return List.copyOf(modelos);
    }
}
