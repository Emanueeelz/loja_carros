const el = id => document.getElementById(id);
const tokenAdmin = sessionStorage.getItem("garagem_token");
const lista = el("lista-admin");
const listaTestDrives = el("lista-test-drives-admin");
const formulario = el("form-carro");
const modal = el("modal-carro");
const modalConfirmacao = el("modal-confirmacao-admin");
const salvar = el("salvar-carro");
const miniaturas = el("lista-fotos-modal");

let carrosAdmin = [], testDrivesAdmin = [], galeria = [];
let nomesClientesAdmin = new Map();
let idEmEdicao = null, galeriaAlterada = false, versaoModal = 0;
let salvando = false, confirmando = false, acaoPendente = null;
let carregandoVeiculos = false, carregandoVisitas = false, visitasCarregadas = false;

const capasCards = new Set();

const campos = [
    "marca", "modelo", "anoFabricacao", "anoModelo", "cor",
    "quilometragem", "combustivel", "transmissao", "preco",
    "descricao", "situacao"
];

const nomesStatus = {
    CONFIRMADO: "Confirmado",
    CANCELADO: "Cancelado",
    REALIZADO: "Realizado"
};

// Funções compartilhadas

function possuiPerfilAdmin(token) {
    try {
        const dados = JSON.parse(atob(token.split(".")[1]
            .replace(/-/g, "+").replace(/_/g, "/")));

        return dados.perfil === "ADMIN" && dados.exp > Date.now() / 1000;
    } catch {
        return false;
    }
}

function mostrarMensagem(texto = "", tipo = "erro", destino = "mensagem-admin") {
    el(destino).textContent = texto;
    el(destino).className = `mensagem-admin ${tipo}`;
}

async function requisitar(url, opcoes = {}, foto = false) {
    const resposta = await fetch(url, {
        ...opcoes,
        headers: { Authorization: `Bearer ${tokenAdmin}`, ...opcoes.headers }
    });

    const erros = {
        400: "Confira os dados e a quantidade de fotografias.",
        401: "Sessão expirada. Entre novamente.",
        403: "Sua conta não possui permissão para esta operação.",
        409: "A operação não está mais disponível. Atualize a lista.",
        413: "Fotografias grandes demais. Máximo de 5 MB por foto."
    };

    if (resposta.status === 401) sessionStorage.removeItem("garagem_token");

    if (!resposta.ok) {
        throw new Error(erros[resposta.status]
            || `Não foi possível concluir a operação (${resposta.status}).`);
    }

    if (foto) return resposta.blob();
    return resposta.status === 204 ? null : resposta.json();
}

function carregamento(texto = "") {
    return window.criarVelocimetro(texto, "admin-carga");
}

function botao(texto, classe, acao) {
    const elemento = document.createElement("button");
    elemento.type = "button";
    elemento.className = classe;
    elemento.textContent = texto;
    elemento.onclick = acao;
    return elemento;
}

function avisoVazio(texto) {
    const aviso = document.createElement("p");
    aviso.className = "admin-vazio";
    aviso.textContent = texto;
    return aviso;
}

function nomeVeiculo(carro) {
    return `${carro.marca} ${carro.modelo}`;
}

function nomeVeiculoAdmin(id) {
    const carro = carrosAdmin.find(c => c.id === id);
    return carro ? nomeVeiculo(carro) : `Veículo #${id}`;
}

function formatarPreco(valor) {
    return Number(valor).toLocaleString("pt-BR", {
        style: "currency", currency: "BRL"
    });
}

function formatarDataTestDrive(dataHora) {
    const [data, hora] = dataHora.split("T");
    return `${data.split("-").reverse().join("/")} às ${hora.slice(0, 5)}`;
}

// Navegação e indicadores

function selecionarAba(veiculos) {
    el("secao-veiculos-admin").hidden = !veiculos;
    el("secao-test-drives-admin").hidden = veiculos;

    el("aba-veiculos").setAttribute("aria-pressed", String(veiculos));
    el("aba-test-drives").setAttribute("aria-pressed", String(!veiculos));
}

function atualizarIndicadores() {
    el("indicador-veiculos").textContent = carrosAdmin.length;
    el("indicador-disponiveis").textContent =
        carrosAdmin.filter(c => c.situacao === "DISPONIVEL").length;

    if (visitasCarregadas) {
        el("indicador-confirmados").textContent =
            testDrivesAdmin.filter(a => a.status === "CONFIRMADO").length;

        el("indicador-realizados").textContent =
            testDrivesAdmin.filter(a => a.status === "REALIZADO").length;
    }
}

// Fotografias

async function carregarArquivoFoto(id, indice) {
    const blob = await requisitar(`/adm/carros/${id}/fotos/${indice}`, {}, true);
    const tipo = blob.type || "image/jpeg";
    const extensao = tipo.includes("png") ? "png" : tipo.includes("webp") ? "webp" : "jpg";

    return new File([blob], `foto-${indice}.${extensao}`, { type: tipo });
}

function liberarGaleria() {
    galeria.forEach(foto => URL.revokeObjectURL(foto.url));
    galeria = [];
}

function adicionarFoto(arquivo) {
    galeria.push({ arquivo, url: URL.createObjectURL(arquivo) });
}

function preencherCapa(area, carro, card) {
    area.textContent = "Imagem indisponível";

    if (!carro.quantidadeFotos) return;

    area.replaceChildren(carregamento());

    carregarArquivoFoto(carro.id, 0).then(arquivo => {
        if (!card.isConnected) return;

        const url = URL.createObjectURL(arquivo);
        capasCards.add(url);

        const img = document.createElement("img");
        img.alt = nomeVeiculo(carro);
        img.src = url;

        img.onerror = () => {
            area.textContent = "Imagem indisponível";
        };

        area.replaceChildren(img);
    }).catch(() => {
        area.textContent = "Imagem indisponível";
    });
}

// Veículos

function criarCardVeiculo(carro) {
    const card = document.createElement("article");
    card.className = "admin-veiculo";
    card.tabIndex = 0;
    card.dataset.nome = nomeVeiculo(carro).toLowerCase();
    card.dataset.situacao = carro.situacao;
    card.setAttribute("aria-label", `Editar ${nomeVeiculo(carro)}`);

    card.innerHTML = `
        <div class="admin-veiculo-imagem"></div>
        <div class="admin-veiculo-corpo">
            <div><h3></h3><p></p><strong></strong></div>
            <div>
                <span class="admin-situacao"></span>
                <div class="admin-veiculo-acoes"></div>
            </div>
        </div>
    `;

    card.querySelector("h3").textContent = nomeVeiculo(carro);
    card.querySelector("p").textContent =
        `${carro.anoModelo} · ${carro.quantidadeFotos || 0} foto(s)`;
    card.querySelector("strong").textContent = formatarPreco(carro.preco);

    const status = card.querySelector(".admin-situacao");
    status.classList.add(carro.situacao.toLowerCase());
    status.textContent = carro.situacao;

    card.onclick = e => {
        if (!e.target.closest("button")) abrirEdicao(carro);
    };

    card.onkeydown = e => {
        if (e.target === card && ["Enter", " "].includes(e.key)) {
            e.preventDefault();
            abrirEdicao(carro);
        }
    };

    const editar = botao("Ver / Editar", "botao-secundario", () => abrirEdicao(carro));
    const desativar = botao("Desativar", "botao-excluir", () => desativarCarro(carro));

    desativar.disabled = carro.situacao === "INATIVO";
    card.querySelector(".admin-veiculo-acoes").append(editar, desativar);

    lista.append(card);
    preencherCapa(card.querySelector(".admin-veiculo-imagem"), carro, card);
}

function filtrarVeiculos() {
    if (carregandoVeiculos) return;

    const busca = el("buscar-veiculo").value.trim().toLowerCase();
    const situacao = el("filtro-situacao-veiculo").value;
    let total = 0;

    lista.querySelectorAll(".admin-veiculo").forEach(card => {
        card.hidden = !card.dataset.nome.includes(busca)
            || Boolean(situacao && card.dataset.situacao !== situacao);

        if (!card.hidden) total++;
    });

    lista.querySelector(".admin-vazio")?.remove();
    if (!total) lista.append(avisoVazio("Nenhum veículo encontrado."));

    el("total-carros").textContent =
        `${total} de ${carrosAdmin.length} veículos cadastrados`;
}

async function carregarVeiculosAdmin() {
    if (carregandoVeiculos) return false;
    carregandoVeiculos = true;

    el("atualizar-lista").disabled = true;
    el("novo-carro").disabled = true;
    mostrarMensagem();

    capasCards.forEach(url => URL.revokeObjectURL(url));
    capasCards.clear();
    lista.replaceChildren(carregamento("Carregando veículos..."));

    try {
        carrosAdmin = await requisitar("/adm/carros");
        carrosAdmin.sort((a, b) => b.id - a.id);

        lista.replaceChildren();
        carrosAdmin.forEach(criarCardVeiculo);

        atualizarIndicadores();
        preencherFiltroVeiculos();

        if (visitasCarregadas) mostrarTestDrivesAdmin();

        carregandoVeiculos = false;
        filtrarVeiculos();
        return true;

    } catch (erro) {
        lista.replaceChildren(avisoVazio("Não foi possível carregar os veículos."));
        el("total-carros").textContent = "Consulta indisponível";
        mostrarMensagem(erro.message);
        return false;

    } finally {
        carregandoVeiculos = false;
        el("atualizar-lista").disabled = false;
        el("novo-carro").disabled = false;
    }
}

// Galeria do formulário

function desenharGaleria() {
    miniaturas.replaceChildren();
    el("contador-fotos").textContent = `${galeria.length} de 5 fotos`;

    if (!galeria.length) {
        miniaturas.append(avisoVazio("Nenhuma fotografia selecionada."));
        return;
    }

    galeria.forEach((foto, indice) => {
        const quadro = document.createElement("div");
        quadro.className = `admin-miniatura${indice === 0 ? " capa" : ""}`;

        const img = document.createElement("img");
        img.src = foto.url;
        img.alt = `Fotografia ${indice + 1} do veículo`;

        const acoes = document.createElement("div");
        acoes.className = "admin-miniatura-botoes";

        if (indice === 0) {
            const capa = document.createElement("span");
            capa.className = "capa-label";
            capa.textContent = "CAPA";
            acoes.append(capa);
        } else {
            acoes.append(botao("Definir capa", "", () => {
                galeria.unshift(galeria.splice(indice, 1)[0]);
                galeriaAlterada = true;
                desenharGaleria();
            }));
        }

        const remover = botao("Remover", "", () => {
            URL.revokeObjectURL(galeria[indice].url);
            galeria.splice(indice, 1);
            galeriaAlterada = true;
            desenharGaleria();
        });

        remover.setAttribute("aria-label", `Remover fotografia ${indice + 1}`);

        acoes.append(remover);
        quadro.append(img, acoes);
        miniaturas.append(quadro);
    });
}

formulario.elements.namedItem("fotos").onchange = evento => {
    const arquivos = Array.from(evento.target.files);
    evento.target.value = "";

    if (galeria.length + arquivos.length > 5) {
        return mostrarMensagem("O limite é de 5 fotografias.", "erro", "mensagem-form");
    }

    if (arquivos.some(f => f.size > 5 * 1024 * 1024
        || !["image/jpeg", "image/png", "image/webp"].includes(f.type))) {
        return mostrarMensagem("Use fotos JPG, PNG ou WebP de até 5 MB.", "erro", "mensagem-form");
    }

    arquivos.forEach(adicionarFoto);
    if (arquivos.length) galeriaAlterada = true;

    mostrarMensagem("", "erro", "mensagem-form");
    desenharGaleria();
};

// Cadastro e edição

function abrirModal(carro = null) {
    if (salvando || modal.open || confirmando) return false;

    versaoModal++;
    formulario.reset();
    liberarGaleria();
    galeriaAlterada = false;
    idEmEdicao = carro?.id ?? null;

    el("titulo-form").textContent = carro
        ? `Editar ${nomeVeiculo(carro)}` : "Cadastrar veículo";

    salvar.textContent = carro ? "Salvar alterações" : "Cadastrar veículo";
    salvar.disabled = Boolean(carro);
    el("campos-veiculo").disabled = Boolean(carro);

    mostrarMensagem("", "erro", "mensagem-form");

    if (carro) {
        campos.forEach(nome => {
            formulario.elements.namedItem(nome).value = carro[nome] ?? "";
        });
    }

    desenharGaleria();
    modal.showModal();
    modal.scrollTop = 0;
    return true;
}

async function abrirEdicao(carro) {
    if (!abrirModal(carro)) return;

    const versao = versaoModal;
    miniaturas.replaceChildren(carregamento("Carregando fotografias..."));

    try {
        const arquivos = await Promise.all(
            Array.from({ length: carro.quantidadeFotos || 0 },
                (_, i) => carregarArquivoFoto(carro.id, i))
        );

        if (versao !== versaoModal || !modal.open) return;

        arquivos.forEach(adicionarFoto);
        desenharGaleria();

        el("campos-veiculo").disabled = false;
        salvar.disabled = false;

    } catch (erro) {
        if (versao !== versaoModal || !modal.open) return;

        miniaturas.replaceChildren(avisoVazio("Erro ao carregar fotografias."));
        mostrarMensagem("Não foi possível abrir a galeria. Tente novamente.",
            "erro", "mensagem-form");
    }
}

function obterDadosFormulario() {
    const numericos = ["anoFabricacao", "anoModelo", "quilometragem"];

    return Object.fromEntries(campos.map(nome => {
        const valor = formulario.elements.namedItem(nome).value.trim();
        return [nome, numericos.includes(nome) ? Number(valor) : valor];
    }));
}

function montarEnvioFotos() {
    const dados = new FormData();
    galeria.forEach(foto => dados.append("fotos", foto.arquivo));
    return dados;
}

function bloquearFormulario(bloquear) {
    salvar.disabled = bloquear;
    el("campos-veiculo").disabled = bloquear;
    el("fechar-modal").disabled = bloquear;
    el("cancelar-edicao").disabled = bloquear;
}

formulario.onsubmit = async evento => {
    evento.preventDefault();

    if (salvando || salvar.disabled || !formulario.reportValidity()) return;

    const editando = idEmEdicao !== null;

    if ((!editando || galeriaAlterada) && (galeria.length < 3 || galeria.length > 5)) {
        return mostrarMensagem("Para salvar a galeria, deixe de 3 a 5 fotografias.",
            "erro", "mensagem-form");
    }

    const dados = obterDadosFormulario();
    const textoOriginal = salvar.textContent;
    let dadosSalvos = false;

    salvando = true;
    bloquearFormulario(true);
    salvar.replaceChildren(carregamento("Salvando..."));
    mostrarMensagem("", "erro", "mensagem-form");

    try {
        if (!editando) {
            const envio = montarEnvioFotos();
            envio.append("dados", new Blob([JSON.stringify(dados)], {
                type: "application/json"
            }));

            await requisitar("/carros", { method: "POST", body: envio });

        } else {
            await requisitar(`/carros/${idEmEdicao}`, {
                method: "PUT",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify(dados)
            });

            dadosSalvos = true;

            if (galeriaAlterada) {
                await requisitar(`/carros/${idEmEdicao}/fotos`, {
                    method: "PUT", body: montarEnvioFotos()
                });
            }
        }

        modal.close();

        const atualizado = await carregarVeiculosAdmin();
        const texto = editando
            ? "Veículo atualizado com sucesso!"
            : "Veículo cadastrado com sucesso!";

        mostrarMensagem(atualizado ? texto : `${texto} Atualize a lista.`,
            atualizado ? "sucesso" : "erro");

    } catch (erro) {
        mostrarMensagem(dadosSalvos
            ? `Dados salvos, mas houve um erro nas fotos. ${erro.message}`
            : erro.message, "erro", "mensagem-form");

    } finally {
        salvando = false;
        bloquearFormulario(false);
        salvar.textContent = textoOriginal;
    }
};

// Test-drives

function preencherFiltroVeiculos() {
    const seletor = el("filtro-carro-test-drive");
    const selecionado = seletor.value;

    const ids = new Set([
        ...carrosAdmin.map(c => c.id),
        ...testDrivesAdmin.map(a => a.carroId)
    ]);

    seletor.replaceChildren(new Option("Todos os veículos", ""));

    [...ids].sort((a, b) => a - b).forEach(id => {
        seletor.add(new Option(nomeVeiculoAdmin(id), String(id)));
    });

    seletor.value = ids.has(Number(selecionado)) ? selecionado : "";
}

function mostrarTestDrivesAdmin() {
    if (!visitasCarregadas || carregandoVisitas) return;

    const data = el("filtro-data-test-drive").value;
    const carroId = el("filtro-carro-test-drive").value;
    const status = el("filtro-status-test-drive").value;

    const filtrados = testDrivesAdmin.filter(a =>
        (!data || a.dataHora.startsWith(data)) &&
        (!carroId || String(a.carroId) === carroId) &&
        (!status || a.status === status)
    );

    listaTestDrives.replaceChildren();

    if (!filtrados.length) {
        listaTestDrives.append(avisoVazio("Nenhum agendamento encontrado."));
        return;
    }

    filtrados.forEach(a => {
        const card = document.createElement("article");
        card.className = "card-agendamento";

        card.innerHTML = `
            <div>
                <div class="agendamento-cabecalho">
                    <h2></h2><span class="status-agendamento"></span>
                </div>
                <div class="agendamento-informacoes"><p></p><p></p></div>
            </div>
            <div class="admin-acoes"></div>
        `;

        card.querySelector("h2").textContent = nomeVeiculoAdmin(a.carroId);

        const situacao = card.querySelector(".status-agendamento");
        situacao.classList.add(a.status.toLowerCase());
        situacao.textContent = nomesStatus[a.status] || a.status;

        const [cliente, dataVisita] = card.querySelectorAll(".agendamento-informacoes p");

        cliente.textContent = `Cliente: ${nomesClientesAdmin.get(a.usuarioId) || `Usuário #${a.usuarioId}`}`;
        dataVisita.textContent = `Data: ${formatarDataTestDrive(a.dataHora)}`;

        if (a.status === "CONFIRMADO") {
            const inicio = new Date(a.dataHora).getTime();
            const acoes = card.querySelector(".admin-acoes");

            if (inicio + 30 * 60000 <= Date.now()) {
                acoes.append(botao("Marcar como realizado", "botao-secundario",
                    () => confirmarTestDrive(a, true)));
            } else if (inicio > Date.now()) {
                acoes.append(botao("Cancelar agendamento", "botao-excluir",
                    () => confirmarTestDrive(a, false)));
            }
        }

        listaTestDrives.append(card);
    });
}

async function carregarTestDrivesAdmin() {
    if (carregandoVisitas) return false;

    carregandoVisitas = true;
    el("atualizar-test-drives").disabled = true;
    mostrarMensagem("", "", "mensagem-test-drives-admin");
    listaTestDrives.replaceChildren(carregamento("Carregando test-drives..."));

    try {
        const [agendamentos, usuarios] = await Promise.all([
            requisitar("/test-drives"),
            requisitar("/usuarios").catch(() => [])
        ]);

        testDrivesAdmin = agendamentos.sort((a, b) => b.dataHora.localeCompare(a.dataHora));
        nomesClientesAdmin = new Map(usuarios.map(u => [u.id, u.nome]));

        visitasCarregadas = true;
        carregandoVisitas = false;

        preencherFiltroVeiculos();
        mostrarTestDrivesAdmin();
        atualizarIndicadores();

        return true;

    } catch (erro) {
        visitasCarregadas = false;
        listaTestDrives.replaceChildren(avisoVazio("Não foi possível carregar os agendamentos."));
        mostrarMensagem(erro.message, "erro", "mensagem-test-drives-admin");
        return false;

    } finally {
        carregandoVisitas = false;
        el("atualizar-test-drives").disabled = false;
    }
}

// Modal de confirmação

function abrirConfirmacao(acao) {
    if (confirmando || salvando || modalConfirmacao.open) return;

    acaoPendente = acao;

    el("titulo-confirmacao-admin").textContent = acao.titulo;
    el("texto-confirmacao-admin").textContent = acao.descricao;
    el("alvo-confirmacao-admin").textContent = acao.alvo;
    el("erro-confirmacao-admin").textContent = "";

    el("icone-confirmacao-admin").classList.toggle("perigo", acao.perigo);

    const confirmar = el("confirmar-acao-admin");
    confirmar.className = acao.perigo ? "botao-excluir" : "botao-admin";
    confirmar.textContent = acao.botao;

    modalConfirmacao.showModal();
    el("voltar-confirmacao-admin").focus();
}

function desativarCarro(carro) {
    abrirConfirmacao({
        titulo: "Desativar veículo?",
        descricao: "O veículo deixará de aparecer no catálogo.",
        alvo: nomeVeiculo(carro),
        botao: "Desativar",
        perigo: true,
        url: `/carros/${carro.id}`,
        metodo: "DELETE",
        sucesso: "Veículo desativado com sucesso!",
        atualizar: carregarVeiculosAdmin,
        destino: "mensagem-admin"
    });
}

function confirmarTestDrive(a, realizado) {
    abrirConfirmacao({
        titulo: realizado ? "Confirmar realização?" : "Cancelar test-drive?",
        descricao: realizado
            ? "O test-drive será marcado como realizado."
            : "O horário será liberado para outros clientes.",
        alvo: `${nomeVeiculoAdmin(a.carroId)} · ${formatarDataTestDrive(a.dataHora)}`,
        botao: realizado ? "Confirmar" : "Cancelar visita",
        perigo: !realizado,
        url: `/test-drives/${a.id}/${realizado ? "realizar" : "cancelar"}`,
        metodo: "PATCH",
        sucesso: realizado
            ? "Test-drive marcado como realizado!"
            : "Agendamento cancelado com sucesso!",
        atualizar: carregarTestDrivesAdmin,
        destino: "mensagem-test-drives-admin"
    });
}

el("confirmar-acao-admin").onclick = async () => {
    if (confirmando || !acaoPendente) return;

    const acao = acaoPendente;
    const confirmar = el("confirmar-acao-admin");
    const voltar = el("voltar-confirmacao-admin");

    confirmando = true;
    confirmar.disabled = voltar.disabled = true;

    confirmar.replaceChildren(carregamento("Processando..."));
    el("erro-confirmacao-admin").textContent = "";

    try {
        await requisitar(acao.url, { method: acao.metodo });
        modalConfirmacao.close();

        const atualizado = await acao.atualizar();

        mostrarMensagem(atualizado ? acao.sucesso : `${acao.sucesso} Atualize a lista.`,
            atualizado ? "sucesso" : "erro", acao.destino);

    } catch (erro) {
        el("erro-confirmacao-admin").textContent = erro.message;

    } finally {
        confirmando = false;
        confirmar.disabled = voltar.disabled = false;
        confirmar.textContent = acao.botao;
    }
};

// Eventos e inicialização

el("aba-veiculos").onclick = () => selecionarAba(true);
el("aba-test-drives").onclick = () => selecionarAba(false);

el("buscar-veiculo").oninput = filtrarVeiculos;
el("filtro-situacao-veiculo").onchange = filtrarVeiculos;

el("novo-carro").onclick = () => abrirModal();
el("atualizar-lista").onclick = carregarVeiculosAdmin;
el("atualizar-test-drives").onclick = carregarTestDrivesAdmin;

el("filtros-test-drives-admin").onchange = mostrarTestDrivesAdmin;
el("filtros-test-drives-admin").onreset = () => setTimeout(mostrarTestDrivesAdmin, 0);

el("fechar-modal").onclick = el("cancelar-edicao").onclick = () => {
    if (!salvando) modal.close();
};

modal.oncancel = evento => {
    if (salvando) evento.preventDefault();
};

modal.onclose = () => {
    if (!modal.open) {
        versaoModal++;
        liberarGaleria();
    }
};

el("voltar-confirmacao-admin").onclick = () => {
    if (!confirmando) modalConfirmacao.close();
};

modalConfirmacao.oncancel = evento => {
    if (confirmando) evento.preventDefault();
};

modalConfirmacao.onclose = () => {
    if (!modalConfirmacao.open) acaoPendente = null;
};

el("botao-sair").onclick = () => {
    sessionStorage.removeItem("garagem_token");
    window.location.href = "/login.html";
};

if (!possuiPerfilAdmin(tokenAdmin)) {
    el("aviso-acesso").hidden = false;
    el("aviso-acesso").textContent =
        "Acesso restrito. Entre com uma conta de administrador.";
} else {
    el("painel-admin").hidden = false;
    carregarVeiculosAdmin().then(() => carregarTestDrivesAdmin());
}
