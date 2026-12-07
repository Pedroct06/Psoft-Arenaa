package com.psoft.arena.service;

import com.psoft.arena.dto.FeedbackRequestDTO;
import com.psoft.arena.dto.FeedbackResponseDTO;
import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.ConflitoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.Atividade;
import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.Estudante;
import com.psoft.arena.model.Feedback;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.model.Turma;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.EstudanteRepository;
import com.psoft.arena.repository.FeedbackRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import com.psoft.arena.repository.TurmaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// US19: feedback do estudante sobre a avaliação da sua submissão
@Service
public class FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final SubmissaoRepository submissaoRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final EstudanteRepository estudanteRepository;
    private final TurmaRepository turmaRepository;
    private final AtividadeRepository atividadeRepository;

    public FeedbackService(
            FeedbackRepository feedbackRepository,
            SubmissaoRepository submissaoRepository,
            AvaliacaoRepository avaliacaoRepository,
            EstudanteRepository estudanteRepository,
            TurmaRepository turmaRepository,
            AtividadeRepository atividadeRepository) {
        this.feedbackRepository = feedbackRepository;
        this.submissaoRepository = submissaoRepository;
        this.avaliacaoRepository = avaliacaoRepository;
        this.estudanteRepository = estudanteRepository;
        this.turmaRepository = turmaRepository;
        this.atividadeRepository = atividadeRepository;
    }

    @Transactional
    public FeedbackResponseDTO enviar(Long atividadeId, Long submissaoId, Long estudanteId, FeedbackRequestDTO dto) {
        Submissao submissao = buscarSubmissaoDoEstudante(atividadeId, submissaoId, estudanteId);
        if (!submissao.resultadoDisponivel()) {
            throw new ConflitoException(
                    "O feedback só pode ser enviado depois que a avaliação da submissão for concluída.");
        }
        Avaliacao avaliacao = avaliacaoRepository.findBySubmissaoId(submissaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Avaliação da submissão não encontrada."));

        Feedback feedback = feedbackRepository.save(new Feedback(
                avaliacao.getId(), submissaoId, atividadeId, estudanteId,
                dto.comentario().trim(), dto.concorda()));

        return montar(feedback, estudanteRepository.findById(estudanteId).orElse(null));
    }

    @Transactional(readOnly = true)
    public List<FeedbackResponseDTO> listarDaSubmissao(Long atividadeId, Long submissaoId, Long estudanteId) {
        buscarSubmissaoDoEstudante(atividadeId, submissaoId, estudanteId);
        Estudante estudante = estudanteRepository.findById(estudanteId).orElse(null);

        return feedbackRepository.findBySubmissaoIdOrderByDataHoraDescIdDesc(submissaoId).stream()
                .map(f -> montar(f, estudante))
                .toList();
    }

    // O atividadeId é opcional: sem ele, vêm os feedbacks de todas as atividades da turma
    @Transactional(readOnly = true)
    public List<FeedbackResponseDTO> listarDaTurma(Long turmaId, String professor, Long atividadeId) {
        Turma turma = turmaRepository.findById(turmaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Turma com ID " + turmaId + " não encontrada."));
        if (!turma.ehResponsavel(professor)) {
            throw new AcessoNegadoException("O professor não é responsável por esta turma.");
        }

        List<Long> atividades = atividadeRepository.findByTurmaIdOrderByPrazoSubmissaoAscIdAsc(turmaId).stream()
                .map(Atividade::getId)
                .toList();
        if (atividadeId != null) {
            if (!atividades.contains(atividadeId)) {
                throw new RecursoNaoEncontradoException(
                        "Atividade com ID " + atividadeId + " não encontrada nesta turma.");
            }
            atividades = List.of(atividadeId);
        }
        if (atividades.isEmpty()) {
            return List.of();
        }

        List<Feedback> feedbacks = feedbackRepository.findByAtividadeIdInOrderByDataHoraDescIdDesc(atividades);
        Map<Long, Estudante> estudantes = estudanteRepository
                .findAllById(feedbacks.stream().map(Feedback::getEstudanteId).distinct().toList()).stream()
                .collect(Collectors.toMap(Estudante::getId, Function.identity()));

        return feedbacks.stream()
                .map(f -> montar(f, estudantes.get(f.getEstudanteId())))
                .toList();
    }

    // Submissão de outro estudante responde como não encontrada
    private Submissao buscarSubmissaoDoEstudante(Long atividadeId, Long submissaoId, Long estudanteId) {
        return submissaoRepository.findByIdAndEstudanteIdAndAtividadeId(submissaoId, estudanteId, atividadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Submissão não encontrada para este estudante e atividade."));
    }

    private FeedbackResponseDTO montar(Feedback feedback, Estudante estudante) {
        return new FeedbackResponseDTO(
                feedback.getId(),
                feedback.getAvaliacaoId(),
                feedback.getSubmissaoId(),
                feedback.getAtividadeId(),
                feedback.getEstudanteId(),
                estudante == null ? null : estudante.getNome(),
                estudante == null ? null : estudante.getMatricula(),
                feedback.getComentario(),
                feedback.isConcorda(),
                feedback.getDataHora());
    }
}
