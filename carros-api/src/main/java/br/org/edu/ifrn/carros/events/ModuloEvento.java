package br.org.edu.ifrn.carros.events;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public record ModuloEvento(
        String eventoId,
        String modulo,
        String acao,
        Long entidadeId,
        String descricao,
        String ocorridoEm,
        Long usuarioId
) {
    public ModuloEvento(String eventoId, String modulo, String acao,
                        Long entidadeId, String descricao, String ocorridoEm) {
        this(eventoId, modulo, acao, entidadeId, descricao,
                ocorridoEm, identificarUsuario(acao, entidadeId));
    }

    static Long usuarioAtual() {
        var autenticacao = SecurityContextHolder.getContext().getAuthentication();

        if (autenticacao instanceof JwtAuthenticationToken jwt
                && jwt.isAuthenticated()) {
            try {
                return Long.valueOf(jwt.getToken().getSubject());
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        return null;
    }

    private static Long identificarUsuario(String acao, Long entidadeId) {
        Long usuarioId = usuarioAtual();

        if (usuarioId == null && "USUARIO_CRIADO".equals(acao)) {
            return entidadeId;
        }
        return usuarioId;
    }
}