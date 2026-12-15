package com.psoft.arena.model.estado;

import com.psoft.arena.model.StatusSubmissao;

public class EstadoFalha implements EstadoSubmissao {

    @Override
    public StatusSubmissao status() {
        return StatusSubmissao.FALHA;
    }

    @Override
    public EstadoSubmissao enfileirar() {
        return new EstadoEmFila();
    }
}
