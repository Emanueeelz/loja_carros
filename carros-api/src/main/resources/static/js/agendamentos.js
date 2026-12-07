const agendaEl = id => document.getElementById(id);
const mensagemAgendamentos = agendaEl("mensagem-agendamentos");
const modalCancelamento = agendaEl("modal-cancelamento");

let cancelando = false, selecionado = null;

function mostrarMensagemAgendamentos(texto = "", tipo = "") {
    mensagemAgendamentos.textContent = texto;
    mensagemAgendamentos.className = tipo;
}

function criarCarregamento(texto) {
    return window.criarVelocimetro(texto, "agenda-carga");
}

// Sessão

function obterSessaoCliente() {
    const token = sessionStorage.getItem("garagem_token");
    const dados = obterDadosToken(token);

    if (!dados) {
        sessionStorage.removeItem("garagem_token");

        mostrarMensagemAgendamentos(
            "Entre com sua conta para consultar seus agendamentos. "
        );

        const link = document.createElement("a");
        link.href = "/login.html";
        link.textContent = "Fazer login";
        mensagemAgendamentos.append(link);
        return null;
    }

    if (dados.perfil !== "CLIENTE") {
        mostrarMensagemAgendamentos(
            "Esta página está disponível apenas para clientes.", "erro"
        );
        return null;
    }

    return token;
}

// Datas e veículos

function formatarDataAgendamento(dataHora) {
    return new Date(dataHora).toLocaleDateString("pt-BR", {
        day: "2-digit", month: "2-digit", year: "numeric"
    });
}

function formatarHorarioAgendamento(dataHora) {
    const inicio = new Date(dataHora);
    const fim = new Date(inicio.getTime() + 30 * 60000);

    const formatar = data => data.toLocaleTimeString("pt-BR", {
        hour: "2-digit", minute: "2-digit"
    });

    return `${formatar(inicio)} – ${formatar(fim)}`;
}

function visitaFutura(a) {
    return a.status === "CONFIRMADO" && new Date(a.dataHora) > new Date();
}

function nomeVeiculo(a, carro) {
    return carro ? `${carro.marca} ${carro.modelo}` : `Veículo #${a.carroId}`;
}

async function buscarVeiculo(id) {
    try {
        const resposta = await fetch(`/carros/${id}`);
        return resposta.ok ? await resposta.json() : null;
    } catch (erro) {
        console.error(erro);
        return null;
    }
}

function preencherFoto(area, a, carro) {
    area.textContent = "Imagem indisponível";

    if (!carro || (!carro.fotoPrincipal && !carro.quantidadeFotos)) return;

    const imagem = document.createElement("img");
    imagem.alt = nomeVeiculo(a, carro);
    imagem.loading = "lazy";

    imagem.onerror = () => {
        area.textContent = "Imagem indisponível";
    };

    imagem.src = `/carros/${a.carroId}/foto`;
    area.replaceChildren(imagem);
}

// Resumo e cartões

function atualizarContadores(agendamentos) {
    const contadores = {
        CONFIRMADO: "total-confirmados",
        REALIZADO: "total-realizados",
        CANCELADO: "total-cancelados"
    };

    Object.entries(contadores).forEach(([status, id]) => {
        agendaEl(id).textContent =
            agendamentos.filter(a => a.status === status).length;
    });

    agendaEl("agenda-resumo").hidden = false;
}

function criarCartaoAgendamento(a, carro, futuro) {
    const cartao = document.createElement("article");
    cartao.className = futuro
        ? "card-agendamento"
        : "card-agendamento agenda-historico";

    cartao.innerHTML = `
        <div class="agenda-visual"></div>
        <div class="agenda-dados"><h3></h3><p></p></div>
        <div class="agenda-acoes"><span class="status-agendamento"></span></div>
    `;

    cartao.querySelector("h3").textContent = nomeVeiculo(a, carro);
    cartao.querySelector(".agenda-dados p").textContent =
        `${formatarDataAgendamento(a.dataHora)} · ${formatarHorarioAgendamento(a.dataHora)}`;

    const nomes = {
        CONFIRMADO: "Confirmado",
        CANCELADO: "Cancelado",
        REALIZADO: "Realizado"
    };

    const status = cartao.querySelector(".status-agendamento");
    status.className = `status-agendamento ${a.status.toLowerCase()}`;
    status.textContent = nomes[a.status] || a.status;

    const visual = cartao.querySelector(".agenda-visual");

    if (futuro) {
        visual.className = "agenda-foto";
        preencherFoto(visual, a, carro);

        if (carro) {
            const link = document.createElement("a");
            link.href = `/detalhes.html?id=${a.carroId}`;
            link.textContent = "Ver veículo";
            cartao.querySelector(".agenda-dados").append(link);
        }

        const botao = document.createElement("button");
        botao.type = "button";
        botao.className = "botao-cancelar-agendamento";
        botao.textContent = "Cancelar agendamento";
        botao.onclick = () => abrirCancelamento(a, carro);

        cartao.querySelector(".agenda-acoes").append(botao);
    } else {
        visual.innerHTML = `
            <svg class="agenda-icone" viewBox="0 0 24 24" aria-hidden="true">
                <rect x="3" y="5" width="18" height="16" rx="2"/>
                <path d="M16 3v4M8 3v4M3 10h18m-12 5 2 2 4-4"/>
            </svg>
        `;
    }

    return cartao;
}

// Listagem

function limparLista() {
    agendaEl("agenda-resumo").hidden = true;
    agendaEl("grupo-proximos").hidden = true;
    agendaEl("grupo-historico").hidden = true;

    agendaEl("proximos-agendamentos").replaceChildren();
    agendaEl("historico-agendamentos").replaceChildren();
}

async function carregarAgendamentos() {
    limparLista();

    const token = obterSessaoCliente();
    if (!token) return false;

    mostrarMensagemAgendamentos();
    mensagemAgendamentos.append(
        criarCarregamento("Carregando seus agendamentos...")
    );

    try {
        const resposta = await fetch("/test-drives/me", {
            headers: { Authorization: `Bearer ${token}` }
        });

        if (resposta.status === 401) {
            sessionStorage.removeItem("garagem_token");
            obterSessaoCliente();
            return false;
        }

        if (!resposta.ok) throw new Error("Erro ao consultar agendamentos.");

        const agendamentos = await resposta.json();
        const ids = [...new Set(agendamentos.map(a => a.carroId))];

        const veiculos = new Map(await Promise.all(
            ids.map(async id => [id, await buscarVeiculo(id)])
        ));

        const proximos = agendamentos.filter(visitaFutura);
        const historico = agendamentos.filter(a => !proximos.includes(a));

        proximos.sort((a, b) => new Date(a.dataHora) - new Date(b.dataHora));
        historico.sort((a, b) => new Date(b.dataHora) - new Date(a.dataHora));

        for (const a of proximos) {
            agendaEl("proximos-agendamentos").append(
                criarCartaoAgendamento(a, veiculos.get(a.carroId), true)
            );
        }

        for (const a of historico) {
            agendaEl("historico-agendamentos").append(
                criarCartaoAgendamento(a, veiculos.get(a.carroId), false)
            );
        }

        if (!proximos.length) {
            const aviso = document.createElement("p");
            aviso.className = "agenda-vazio";
            aviso.textContent = "Você não possui próximas visitas.";
            agendaEl("proximos-agendamentos").append(aviso);
        }

        atualizarContadores(agendamentos);
        agendaEl("grupo-proximos").hidden = false;
        agendaEl("grupo-historico").hidden = !historico.length;

        mostrarMensagemAgendamentos();
        return true;

    } catch (erro) {
        mostrarMensagemAgendamentos(
            "Não foi possível carregar os agendamentos.", "erro"
        );
        console.error(erro);
        return false;
    }
}

// Modal de cancelamento

function estadoCancelamento(estado) {
    ["confirmacao", "carregando", "sucesso"].forEach(nome => {
        agendaEl(`cancelamento-${nome}`).hidden = nome !== estado;
    });

    agendaEl("fechar-cancelamento").disabled = estado === "carregando";

    if (estado === "confirmacao") {
        modalCancelamento.setAttribute("aria-labelledby", "titulo-cancelamento");
        modalCancelamento.removeAttribute("aria-label");
    } else {
        modalCancelamento.removeAttribute("aria-labelledby");
        modalCancelamento.setAttribute("aria-label",
            estado === "sucesso" ? "Agendamento cancelado" : "Cancelando agendamento");
    }
}

function abrirCancelamento(a, carro) {
    if (cancelando || modalCancelamento.open) return;

    selecionado = a;

    agendaEl("cancelar-veiculo").textContent = nomeVeiculo(a, carro);
    agendaEl("cancelar-data").textContent = formatarDataAgendamento(a.dataHora);
    agendaEl("cancelar-horario").textContent = formatarHorarioAgendamento(a.dataHora);
    agendaEl("erro-cancelamento").textContent = "";
    agendaEl("confirmar-cancelamento").disabled = false;

    preencherFoto(agendaEl("cancelar-foto"), a, carro);
    estadoCancelamento("confirmacao");

    modalCancelamento.showModal();
    agendaEl("manter-visita").focus();
}

function fecharCancelamento() {
    if (cancelando) return;

    modalCancelamento.close();
    selecionado = null;
}

["fechar-cancelamento", "manter-visita", "concluir-cancelamento"]
    .forEach(id => agendaEl(id).onclick = fecharCancelamento);

modalCancelamento.onclick = evento => {
    if (evento.target === modalCancelamento) fecharCancelamento();
};

modalCancelamento.oncancel = evento => {
    evento.preventDefault();
    fecharCancelamento();
};

// Confirmar cancelamento

async function cancelarAgendamento() {
    if (cancelando || !selecionado) return;

    const token = obterSessaoCliente();
    const erroModal = agendaEl("erro-cancelamento");
    const confirmar = agendaEl("confirmar-cancelamento");

    if (!token) {
        erroModal.textContent = "Sua sessão não está disponível. Faça login novamente.";
        confirmar.disabled = true;
        return;
    }

    cancelando = true;
    confirmar.disabled = true;
    erroModal.textContent = "";

    agendaEl("cancelamento-carregando").replaceChildren(
        criarCarregamento("Cancelando agendamento...")
    );

    estadoCancelamento("carregando");

    let sucesso = false;
    let podeTentarNovamente = true;

    try {
        const resposta = await fetch(`/test-drives/${selecionado.id}/cancelar`, {
            method: "PATCH",
            headers: { Authorization: `Bearer ${token}` }
        });

        switch (resposta.status) {
            case 204: {
                sucesso = true;
                const atualizado = await carregarAgendamentos();

                if (atualizado) {
                    mostrarMensagemAgendamentos(
                        "Agendamento cancelado com sucesso!", "sucesso"
                    );
                }

                agendaEl("cancelamento-sucesso").querySelector("p").textContent =
                    atualizado
                        ? "Sua visita foi cancelada com sucesso. Consulte os detalhes no histórico."
                        : "Sua visita foi cancelada. Atualize a página para consultar o histórico.";

                break;
            }

            case 401:
                sessionStorage.removeItem("garagem_token");
                limparLista();
                obterSessaoCliente();
                erroModal.textContent = "Sua sessão expirou. Faça login novamente.";
                podeTentarNovamente = false;
                break;

            case 403:
                erroModal.textContent = "Você não tem permissão para cancelar este agendamento.";
                podeTentarNovamente = false;
                break;

            case 409:
                await carregarAgendamentos();
                erroModal.textContent = "Este agendamento não pode mais ser cancelado.";
                podeTentarNovamente = false;
                break;

            default:
                throw new Error("Erro ao cancelar agendamento.");
        }

    } catch (erro) {
        erroModal.textContent =
            "Não foi possível confirmar o cancelamento. Tente novamente.";
        console.error(erro);

    } finally {
        cancelando = false;
        confirmar.disabled = sucesso || !podeTentarNovamente;

        estadoCancelamento(sucesso ? "sucesso" : "confirmacao");
        agendaEl(sucesso ? "concluir-cancelamento" : "manter-visita").focus();
    }
}

agendaEl("confirmar-cancelamento").onclick = cancelarAgendamento;

carregarAgendamentos();
