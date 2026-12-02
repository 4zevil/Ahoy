(() => {
    const { getSession, setSession, request, buildQuery, esc, money, dateTime } = AhoyApi;

    let categoriasCache = [];
    let currentView = 'vitrine';
    let cartCount = 0;

    const $ = (id) => document.getElementById(id);

    function toast(msg, isError = false) {
        const el = document.createElement('div');
        el.className = `toast ${isError ? 'toast-err' : 'toast-ok'}`;
        el.textContent = msg;
        $('toastContainer').appendChild(el);
        setTimeout(() => el.remove(), 4200);
    }

    function badgeStatus(status) {
        const map = {
            ATIVA: 'badge-ok', ATIVO: 'badge-ok', APROVADO: 'badge-ok', ENTREGUE: 'badge-ok', PROCEDENTE: 'badge-ok',
            PENDENTE: 'badge-warn', EM_ANALISE: 'badge-warn', ENVIADO: 'badge-info', INATIVO: 'badge-warn',
            SUSPENSA: 'badge-danger', SUSPENSO: 'badge-danger', CANCELADO: 'badge-danger', RECUSADO: 'badge-danger',
            ESTORNADO: 'badge-warn', IMPROCEDENTE: 'badge-danger'
        };
        return `<span class="badge ${map[status] || ''}">${esc(status)}</span>`;
    }

    function openModal(title, htmlContent) {
        $('modalTitle').textContent = title;
        $('modalBody').innerHTML = htmlContent;
        $('modalBackdrop').classList.remove('hidden');
    }

    function closeModal() {
        $('modalBackdrop').classList.add('hidden');
        $('modalBody').innerHTML = '';
    }

    function extractEndereco(form) {
        const fd = new FormData(form);
        return {
            logradouro: fd.get('logradouro'),
            numero: fd.get('numero'),
            complemento: fd.get('complemento'),
            bairro: fd.get('bairro'),
            cidade: fd.get('cidade'),
            uf: fd.get('uf'),
            cep: fd.get('cep')
        };
    }

    function renderNavigation() {
        const s = getSession();
        const nav = $('navLinks');
        const userArea = $('userArea');

        const links = [{ id: 'vitrine', label: 'Vitrine' }];
        if (!s) {
            links.push({ id: 'auth', label: 'Entrar / Cadastrar' });
        } else if (s.perfil === 'CLIENTE') {
            links.push({ id: 'carrinho', label: `Carrinho (${cartCount})` });
            links.push({ id: 'pedidos', label: 'Meus Pedidos' });
            links.push({ id: 'enderecos', label: 'Endereços' });
            links.push({ id: 'minhas-denuncias', label: 'Denúncias' });
        } else if (s.perfil === 'VENDEDOR') {
            links.push({ id: 'vendedor-produtos', label: 'Meus Produtos' });
            links.push({ id: 'vendedor-vendas', label: 'Vendas' });
            links.push({ id: 'vendedor-banco', label: 'Dados Bancários' });
        } else if (s.perfil === 'ADMIN') {
            links.push({ id: 'admin-denuncias', label: 'Denúncias' });
            links.push({ id: 'admin-moderacao', label: 'Moderação' });
            links.push({ id: 'admin-categorias', label: 'Categorias' });
            links.push({ id: 'admin-pedidos', label: 'Pedidos' });
            if (s.nivelAcesso === 'MASTER') {
                links.push({ id: 'admin-admins', label: 'Administradores' });
            }
        }

        nav.innerHTML = links.map(l =>
            `<button type="button" class="nav-btn ${currentView === l.id ? 'active' : ''}" data-view="${l.id}">${esc(l.label)}</button>`
        ).join('');

        if (!s) {
            userArea.innerHTML = '';
        } else {
            const extra = s.perfil === 'ADMIN'
                ? ` (${s.nivelAcesso})`
                : (s.perfil === 'CLIENTE' ? ` • Saldo: ${money(s.saldo ?? 0)}` : (s.nomeLoja ? ` • ${s.nomeLoja}` : ''));
            userArea.innerHTML = `
                <span class="user-pill">${esc(s.nome)} • ${esc(s.perfil)}${esc(extra)}</span>
                <button type="button" class="nav-btn" id="btnAlterarSenha">Senha</button>
                <button type="button" class="nav-btn" id="btnLogout">Sair</button>
            `;
            $('btnAlterarSenha').onclick = abrirModalAlterarSenha;
            $('btnLogout').onclick = fazerLogout;
        }

        nav.querySelectorAll('[data-view]').forEach(btn => {
            btn.onclick = () => showView(btn.dataset.view);
        });
    }

    async function showView(viewId) {
        currentView = viewId;
        document.querySelectorAll('.view').forEach(v => v.classList.add('hidden'));
        const target = $(`view-${viewId}`);
        if (target) target.classList.remove('hidden');
        renderNavigation();

        const loaders = {
            vitrine: carregarVitrine,
            carrinho: carregarCarrinhoECheckout,
            pedidos: carregarPedidosCliente,
            enderecos: carregarEnderecosCliente,
            'minhas-denuncias': carregarMinhasDenuncias,
            'vendedor-produtos': carregarProdutosVendedor,
            'vendedor-vendas': carregarVendasVendedor,
            'vendedor-banco': carregarDadosBancariosVendedor,
            'admin-denuncias': carregarDenunciasAdmin,
            'admin-moderacao': carregarModeracaoAdmin,
            'admin-categorias': carregarCategoriasAdmin,
            'admin-pedidos': carregarPedidosAdmin
        };
        if (loaders[viewId]) {
            try {
                await loaders[viewId]();
            } catch (e) {
                toast(e.message, true);
            }
        }
    }

    async function atualizarBadgeCarrinho() {
        const s = getSession();
        if (!s || s.perfil !== 'CLIENTE') {
            cartCount = 0;
            renderNavigation();
            return;
        }
        try {
            const c = await request('/api/cliente/carrinho');
            cartCount = (c.itens || []).reduce((acc, i) => acc + i.quantidade, 0);
            if (c.saldoDisponivel !== undefined && c.saldoDisponivel !== null) {
                setSession({ ...s, saldo: c.saldoDisponivel });
            }
        } catch {
            cartCount = 0;
        }
        renderNavigation();
    }

    // ==================== VITRINE ====================
    async function carregarCategoriasPublicas() {
        categoriasCache = await request('/api/categorias');
        const sel = $('buscaCategoria');
        const val = sel.value;
        sel.innerHTML = '<option value="">Todas as categorias</option>' +
            categoriasCache.map(c => `<option value="${c.id}">${esc(c.nome)}</option>`).join('');
        sel.value = val;
    }

    async function carregarVitrine() {
        await carregarCategoriasPublicas();
        const qs = buildQuery({
            termo: $('buscaTermo').value,
            categoriaId: $('buscaCategoria').value,
            precoMin: $('buscaPrecoMin').value,
            precoMax: $('buscaPrecoMax').value,
            apenasEmEstoque: $('buscaEmEstoque').checked ? 'true' : ''
        });
        const produtos = await request(`/api/produtos${qs}`);
        const grid = $('produtosGrid');
        if (!produtos.length) {
            grid.innerHTML = '<div class="card">Nenhum produto foi encontrado para os critérios informados.</div>';
            return;
        }
        grid.innerHTML = produtos.map(renderCardProdutoVitrine).join('');
        grid.querySelectorAll('[data-detalhe]').forEach(b => b.onclick = () => abrirDetalheProduto(b.dataset.detalhe));
        grid.querySelectorAll('[data-add]').forEach(b => b.onclick = () => adicionarAoCarrinho(b.dataset.add, 1));
    }

    function renderCardProdutoVitrine(p) {
        const estrelas = p.totalAvaliacoes > 0
            ? `⭐ ${Number(p.mediaAvaliacoes).toFixed(1)} (${p.totalAvaliacoes})`
            : 'Sem avaliações';
        return `
            <article class="product-card">
                <img class="product-img" src="${esc(p.fotoUrl)}" alt="${esc(p.nome)}" onerror="this.onerror=null;this.src='/img/placeholder.svg'">
                <div class="product-body">
                    <div class="btn-row">
                        <span class="badge badge-info">${esc(p.categoriaNome)}</span>
                        <span class="muted">${estrelas}</span>
                    </div>
                    <h3 class="product-title">${esc(p.nome)}</h3>
                    <div class="muted">Loja: ${esc(p.nomeLoja)} • Estoque: ${p.estoque}</div>
                    <div class="product-price">${money(p.preco)}</div>
                    <div class="product-actions">
                        <button type="button" class="btn btn-outline" data-detalhe="${p.id}">Detalhes</button>
                        <button type="button" class="btn btn-primary" data-add="${p.id}" ${p.estoque === 0 ? 'disabled' : ''}>
                            ${p.estoque === 0 ? 'Esgotado' : '+ Carrinho'}
                        </button>
                    </div>
                </div>
            </article>
        `;
    }

    async function abrirDetalheProduto(id) {
        try {
            const det = await request(`/api/produtos/${id}`);
            const p = det.produto;
            const s = getSession();
            const podeComprar = !s || s.perfil === 'CLIENTE';
            const avals = det.avaliacoes.length
                ? det.avaliacoes.map(a => `
                    <div class="card">
                        <strong>${'★'.repeat(a.nota)}${'☆'.repeat(5 - a.nota)}</strong> — ${esc(a.autorNome)}
                        <div class="muted">${dateTime(a.dataHora)}</div>
                        <p style="margin:6px 0 0">${esc(a.comentario || 'Sem comentário.')}</p>
                    </div>`).join('')
                : '<p class="muted">Ainda não há avaliações para este produto.</p>';

            const rels = det.relacionados.length
                ? `<div class="products-grid">${det.relacionados.map(r => `
                    <div class="card">
                        <strong>${esc(r.nome)}</strong>
                        <div class="product-price">${money(r.preco)}</div>
                        <button type="button" class="btn btn-xs btn-outline" data-detalhe-rel="${r.id}">Ver</button>
                    </div>`).join('')}</div>`
                : '<p class="muted">Sem recomendações relacionadas no momento.</p>';

            openModal(p.nome, `
                <div class="stack">
                    <div class="split-2">
                        <img src="${esc(p.fotoUrl)}" alt="${esc(p.nome)}" style="width:100%;border-radius:10px;max-height:260px;object-fit:cover" onerror="this.onerror=null;this.src='/img/placeholder.svg'">
                        <div class="stack">
                            <span class="badge badge-info">${esc(p.categoriaNome)}</span>
                            <div class="product-price">${money(p.preco)}</div>
                            <p>${esc(p.descricao)}</p>
                            <div class="muted">Vendedor: <strong>${esc(p.nomeLoja)}</strong> • Disponível: <strong>${p.estoque}</strong> un.</div>
                            ${podeComprar ? `
                                <div class="btn-row">
                                    <input type="number" id="detQtd" value="1" min="1" max="${Math.max(1, p.estoque)}" style="width:90px">
                                    <button type="button" class="btn btn-primary" id="btnDetAdd" ${p.estoque === 0 ? 'disabled' : ''}>Adicionar ao Carrinho</button>
                                </div>` : ''}
                            ${s?.perfil === 'CLIENTE' ? `
                                <div class="btn-row">
                                    <button type="button" class="btn btn-xs btn-outline" id="btnDenunciarProd">Denunciar Anúncio</button>
                                    <button type="button" class="btn btn-xs btn-outline" id="btnDenunciarVend">Denunciar Vendedor</button>
                                </div>` : ''}
                        </div>
                    </div>
                    <hr>
                    <h4>Avaliações (${p.totalAvaliacoes})</h4>
                    <div class="stack">${avals}</div>
                    <h4>Você também pode gostar</h4>
                    ${rels}
                </div>
            `);

            if ($('btnDetAdd')) {
                $('btnDetAdd').onclick = async () => {
                    const qtd = Number($('detQtd').value || 1);
                    await adicionarAoCarrinho(p.id, qtd);
                    closeModal();
                };
            }
            if ($('btnDenunciarProd')) {
                $('btnDenunciarProd').onclick = () => abrirModalDenuncia('PRODUTO', p.id, p.nome);
            }
            if ($('btnDenunciarVend')) {
                $('btnDenunciarVend').onclick = () => abrirModalDenuncia('VENDEDOR', p.vendedorId, p.nomeLoja);
            }
            $('modalBody').querySelectorAll('[data-detalhe-rel]').forEach(b => {
                b.onclick = () => abrirDetalheProduto(b.dataset.detalheRel);
            });
        } catch (e) {
            toast(e.message, true);
        }
    }

    async function adicionarAoCarrinho(produtoId, quantidade) {
        const s = getSession();
        if (!s) {
            toast('Faça login como cliente para adicionar itens ao carrinho (RN02).', true);
            showView('auth');
            return;
        }
        if (s.perfil !== 'CLIENTE') {
            toast('Apenas contas de Cliente podem usar o carrinho.', true);
            return;
        }
        try {
            await request('/api/cliente/carrinho/itens', {
                method: 'POST',
                body: { produtoId: Number(produtoId), quantidade: Number(quantidade) }
            });
            await atualizarBadgeCarrinho();
            toast('Produto adicionado ao carrinho!');
        } catch (e) {
            toast(e.message, true);
        }
    }

    // ==================== AUTH ====================
    function switchAuthTab(tabName) {
        document.querySelectorAll('#authTabs .tab').forEach(t =>
            t.classList.toggle('active', t.dataset.authTab === tabName));
        document.querySelectorAll('.auth-panel').forEach(p =>
            p.classList.toggle('hidden', p.dataset.panel !== tabName));
        $('authFeedback').classList.add('hidden');
    }

    function showAuthFeedback(html, type = 'alert-ok') {
        const box = $('authFeedback');
        box.className = `alert ${type}`;
        box.innerHTML = html;
        box.classList.remove('hidden');
    }

    async function executarAtivacao(token) {
        try {
            const res = await request(`/api/auth/ativar?token=${encodeURIComponent(token)}`);
            showAuthFeedback(esc(res.mensagem), 'alert-ok');
            toast(res.mensagem);
            switchAuthTab('login');
            showAuthFeedback(esc(res.mensagem), 'alert-ok');
        } catch (e) {
            showAuthFeedback(esc(e.message), 'alert-danger');
        }
    }

    async function fazerLogout() {
        try {
            await request('/api/auth/logout', { method: 'POST' });
        } catch {
            // ignora erro caso token já tenha expirado
        }
        setSession(null);
        await atualizarBadgeCarrinho();
        toast('Sessão encerrada.');
        showView('vitrine');
    }

    function abrirModalAlterarSenha() {
        openModal('Alterar Senha', `
            <form id="formAltSenha" class="form-grid">
                <label>Senha atual *<input type="password" name="senhaAtual" required></label>
                <label>Nova senha * (mín. 6, letra + número)<input type="password" name="novaSenha" required></label>
                <label>Confirmar nova senha *<input type="password" name="confirmacaoNovaSenha" required></label>
                <button type="submit" class="btn btn-primary">Salvar nova senha</button>
            </form>
        `);
        $('formAltSenha').onsubmit = async (ev) => {
            ev.preventDefault();
            const fd = new FormData(ev.target);
            try {
                const r = await request('/api/auth/alterar-senha', {
                    method: 'POST',
                    body: Object.fromEntries(fd.entries())
                });
                toast(r.mensagem);
                closeModal();
            } catch (e) {
                toast(e.message, true);
            }
        };
    }

    // ==================== CLIENTE: CARRINHO & CHECKOUT ====================
    async function carregarCarrinhoECheckout() {
        const [carrinho, enderecos] = await Promise.all([
            request('/api/cliente/carrinho'),
            request('/api/cliente/enderecos')
        ]);
        cartCount = (carrinho.itens || []).reduce((acc, i) => acc + i.quantidade, 0);
        const sessaoAtual = getSession();
        if (sessaoAtual && carrinho.saldoDisponivel !== undefined && carrinho.saldoDisponivel !== null) {
            setSession({ ...sessaoAtual, saldo: carrinho.saldoDisponivel });
        }
        renderNavigation();

        const container = $('carrinhoConteudo');
        if (!carrinho.itens.length) {
            container.innerHTML = `
                <div class="card stack">
                    <div>Saldo disponível na conta: <strong>${money(carrinho.saldoDisponivel)}</strong></div>
                    <div>Seu carrinho está vazio. Explore a vitrine para adicionar produtos!</div>
                </div>
            `;
            return;
        }

        const itensHtml = carrinho.itens.map(item => `
            <div class="cart-item">
                <img src="${esc(item.fotoUrl)}" alt="${esc(item.nomeProduto)}" onerror="this.onerror=null;this.src='/img/placeholder.svg'">
                <div>
                    <strong>${esc(item.nomeProduto)}</strong>
                    <div class="muted">Unitário: ${money(item.precoUnitario)} • Estoque: ${item.estoqueDisponivel}</div>
                    ${item.disponivel ? '' : `<div class="badge badge-danger">${esc(item.motivoIndisponibilidade)}</div>`}
                </div>
                <div class="btn-row">
                    <button type="button" class="btn btn-xs btn-ghost" data-cart-dec="${item.produtoId}" data-qtd="${item.quantidade}">-</button>
                    <strong>${item.quantidade}</strong>
                    <button type="button" class="btn btn-xs btn-ghost" data-cart-inc="${item.produtoId}" data-qtd="${item.quantidade}">+</button>
                    <span style="min-width:90px;text-align:right"><strong>${money(item.subtotal)}</strong></span>
                    <button type="button" class="btn btn-xs btn-danger" data-cart-rem="${item.produtoId}">Remover</button>
                </div>
            </div>
        `).join('');

        const endOptions = enderecos.length
            ? enderecos.map(e => `<option value="${e.id}">${esc(e.formatado)}</option>`).join('')
            : '<option value="">Nenhum endereço cadastrado</option>';

        const saldoRestante = Number(carrinho.saldoDisponivel || 0) - Number(carrinho.valorTotal || 0);
        const alertaSaldoHtml = carrinho.saldoSuficiente
            ? ''
            : `<div id="alertaSaldoInsuficiente" class="alert alert-danger" role="status" aria-live="polite" tabindex="-1">
                    ⚠️ Saldo insuficiente na conta. Disponível: <strong>${money(carrinho.saldoDisponivel)}</strong>;
                    total do pedido: <strong>${money(carrinho.valorTotal)}</strong>
                    (faltam <strong>${money(Math.abs(saldoRestante))}</strong>). Reduza ou remova itens para continuar.
               </div>`;

        container.innerHTML = `
            <div class="card">
                <h3>Itens no carrinho</h3>
                ${carrinho.possuiIndisponiveis ? '<div class="alert alert-danger">Há itens indisponíveis ou acima do estoque. Ajuste ou remova antes de finalizar.</div>' : ''}
                ${alertaSaldoHtml}
                ${itensHtml}
                <div class="stack" style="margin-top:16px;gap:6px">
                    <div class="section-header" style="margin:0">
                        <span>Saldo disponível na conta</span>
                        <strong>${money(carrinho.saldoDisponivel)}</strong>
                    </div>
                    <div class="section-header" style="margin:0">
                        <span>Total do pedido</span>
                        <strong class="product-price">${money(carrinho.valorTotal)}</strong>
                    </div>
                    <div class="section-header" style="margin:0">
                        <span>${carrinho.saldoSuficiente ? 'Saldo após a compra' : 'Valor excedente ao saldo'}</span>
                        <strong style="color:${carrinho.saldoSuficiente ? 'var(--success)' : 'var(--danger)'}">
                            ${money(Math.abs(saldoRestante))}
                        </strong>
                    </div>
                </div>
            </div>
            <form id="formCheckout" class="card form-grid" aria-labelledby="tituloCheckout">
                <h3 id="tituloCheckout">Finalizar Compra (UC003)</h3>
                <label for="chkEndereco">Endereço de entrega *
                    <select name="enderecoId" id="chkEndereco" required>${endOptions}</select>
                </label>
                ${!enderecos.length ? '<button type="button" class="btn btn-outline" id="btnIrEnderecos">Cadastrar endereço agora</button>' : ''}
                <label for="chkTipoPagamento">Forma de pagamento *
                    <select name="tipoPagamento" id="chkTipoPagamento">
                        <option value="CARTAO">Cartão de Crédito</option>
                        <option value="PIX">PIX</option>
                        <option value="BOLETO">Boleto Bancário</option>
                    </select>
                </label>
                <div id="boxCartao" class="stack">
                    <label for="cardNumero">Número do cartão *
                        <input type="text" id="cardNumero" name="numeroCartao" autocomplete="cc-number" inputmode="numeric" placeholder="Somente dígitos (Luhn válido)">
                    </label>
                    <label for="cardTitular">Titular * <span class="muted">(Dica de teste: use "RECUSADO" para simular recusa)</span>
                        <input type="text" id="cardTitular" name="titularCartao" autocomplete="cc-name" placeholder="NOME NO CARTÃO">
                    </label>
                    <div class="grid-2">
                        <label for="cardValidade">Validade (MM/AA) *
                            <input type="text" id="cardValidade" name="validadeCartao" autocomplete="cc-exp" placeholder="12/28">
                        </label>
                        <label for="cardCvv">CVV * (não armazenado)
                            <input type="password" id="cardCvv" name="cvvCartao" autocomplete="cc-csc" inputmode="numeric" maxlength="4" placeholder="123">
                        </label>
                    </div>
                </div>
                <label for="chkSenha">Confirme sua senha para aprovar a compra *
                    <input type="password" id="chkSenha" name="senhaConfirmacao" autocomplete="current-password" required placeholder="Sua senha de login">
                </label>
                ${!carrinho.saldoSuficiente ? '<div class="alert alert-danger" role="status">⚠️ Compra bloqueada: o valor do pedido excede o saldo disponível na conta.</div>' : ''}
                <button type="submit" class="btn btn-primary btn-block" ${carrinho.possuiIndisponiveis || !enderecos.length ? 'disabled' : ''}>
                    Confirmar e Pagar ${money(carrinho.valorTotal)}
                </button>
            </form>
        `;

        container.querySelectorAll('[data-cart-dec]').forEach(b =>
            b.onclick = () => atualizarQtdCarrinho(b.dataset.cartDec, Number(b.dataset.qtd) - 1));
        container.querySelectorAll('[data-cart-inc]').forEach(b =>
            b.onclick = () => atualizarQtdCarrinho(b.dataset.cartInc, Number(b.dataset.qtd) + 1));
        container.querySelectorAll('[data-cart-rem]').forEach(b =>
            b.onclick = () => removerItemCarrinho(b.dataset.cartRem));

        if ($('btnIrEnderecos')) $('btnIrEnderecos').onclick = () => showView('enderecos');

        $('chkTipoPagamento').onchange = (ev) => {
            $('boxCartao').classList.toggle('hidden', ev.target.value !== 'CARTAO');
        };

        $('formCheckout').onsubmit = async (ev) => {
            ev.preventDefault();
            if (!carrinho.saldoSuficiente) {
                toast(`Saldo insuficiente na conta (${money(carrinho.saldoDisponivel)}).`, true);
                $('alertaSaldoInsuficiente')?.focus();
                return;
            }
            const tipoPagamento = $('chkTipoPagamento').value;
            const payload = {
                enderecoId: Number($('chkEndereco').value),
                tipoPagamento,
                senhaConfirmacao: $('chkSenha').value,
                cartao: tipoPagamento === 'CARTAO' ? {
                    numero: $('cardNumero').value,
                    titular: $('cardTitular').value,
                    validade: $('cardValidade').value,
                    cvv: $('cardCvv').value
                } : null
            };
            try {
                const pedido = await request('/api/cliente/pedidos', { method: 'POST', body: payload });
                await atualizarBadgeCarrinho();
                toast(`Pedido #${pedido.id} aprovado com sucesso!`);
                if (pedido.notaFiscal) {
                    abrirModalNotaFiscal(pedido.notaFiscal);
                }
                showView('pedidos');
            } catch (e) {
                toast(e.message, true);
            }
        };
    }

    async function atualizarQtdCarrinho(produtoId, quantidade) {
        try {
            await request(`/api/cliente/carrinho/itens/${produtoId}`, {
                method: 'PATCH',
                body: { quantidade }
            });
            await carregarCarrinhoECheckout();
        } catch (e) {
            toast(e.message, true);
        }
    }

    async function removerItemCarrinho(produtoId) {
        try {
            await request(`/api/cliente/carrinho/itens/${produtoId}`, { method: 'DELETE' });
            await carregarCarrinhoECheckout();
        } catch (e) {
            toast(e.message, true);
        }
    }

    // ==================== CLIENTE: PEDIDOS, NF, AVALIAÇÃO, ENDEREÇOS, DENÚNCIAS ====================
    function abrirModalNotaFiscal(nf) {
        openModal(`Nota Fiscal ${nf.numero}`, `
            <div class="stack">
                <div class="nf-box">${esc(nf.textoFormatado)}</div>
                <button type="button" class="btn btn-outline" onclick="window.print()">Imprimir Nota Fiscal</button>
            </div>
        `);
    }

    async function carregarPedidosCliente() {
        const pedidos = await request('/api/cliente/pedidos');
        const lista = $('pedidosLista');
        if (!pedidos.length) {
            lista.innerHTML = '<div class="card">Você ainda não realizou nenhum pedido.</div>';
            return;
        }
        lista.innerHTML = pedidos.map(p => `
            <div class="card stack">
                <div class="section-header" style="margin:0">
                    <div>
                        <strong>Pedido #${p.id}</strong> — ${dateTime(p.dataHora)}
                        <div class="muted">${esc(p.enderecoEntregaFormatado)}</div>
                    </div>
                    <div class="btn-row">
                        ${badgeStatus(p.status)}
                        ${badgeStatus(p.statusPagamento)}
                        <strong>${money(p.valorTotal)}</strong>
                    </div>
                </div>
                <div class="muted">${esc(p.detalhesPagamento)}</div>
                <div>
                    ${p.itens.map(i => `
                        <div class="btn-row" style="justify-content:space-between;padding:4px 0;border-bottom:1px solid var(--border)">
                            <span>${esc(i.nomeProduto)} x${i.quantidade} (${esc(i.nomeLoja)})</span>
                            <div class="btn-row">
                                <span>${money(i.subtotal)}</span>
                                ${p.status === 'ENTREGUE' ? `<button type="button" class="btn btn-xs btn-outline" data-avaliar="${p.id}|${i.produtoId}|${esc(i.nomeProduto)}">Avaliar</button>` : ''}
                            </div>
                        </div>`).join('')}
                </div>
                <div class="btn-row">
                    ${p.status !== 'CANCELADO' && p.statusPagamento === 'APROVADO'
                        ? `<button type="button" class="btn btn-outline" data-nf="${p.id}">Ver Nota Fiscal</button>` : ''}
                    ${p.status === 'PENDENTE' || p.status === 'APROVADO'
                        ? `<button type="button" class="btn btn-danger" data-cancelar="${p.id}">Cancelar Pedido</button>` : ''}
                </div>
            </div>
        `).join('');

        lista.querySelectorAll('[data-nf]').forEach(b => b.onclick = async () => {
            try {
                const nf = await request(`/api/cliente/pedidos/${b.dataset.nf}/nota-fiscal`);
                abrirModalNotaFiscal(nf);
            } catch (e) { toast(e.message, true); }
        });

        lista.querySelectorAll('[data-cancelar]').forEach(b => b.onclick = async () => {
            if (!confirm('Confirma o cancelamento do pedido com estorno e reposição de estoque?')) return;
            try {
                await request(`/api/cliente/pedidos/${b.dataset.cancelar}/cancelar`, { method: 'POST' });
                await atualizarBadgeCarrinho();
                toast('Pedido cancelado e saldo estornado para sua conta.');
                await carregarPedidosCliente();
            } catch (e) { toast(e.message, true); }
        });

        lista.querySelectorAll('[data-avaliar]').forEach(b => {
            const [pedidoId, produtoId, nomeProduto] = b.dataset.avaliar.split('|');
            b.onclick = () => abrirModalAvaliacao(pedidoId, produtoId, nomeProduto);
        });
    }

    function abrirModalAvaliacao(pedidoId, produtoId, nomeProduto) {
        openModal(`Avaliar: ${nomeProduto}`, `
            <form id="formAvaliacao" class="form-grid">
                <label>Nota (1 a 5) *
                    <select name="nota">
                        <option value="5">5 - Excelente</option>
                        <option value="4">4 - Muito bom</option>
                        <option value="3">3 - Regular</option>
                        <option value="2">2 - Ruim</option>
                        <option value="1">1 - Péssimo</option>
                    </select>
                </label>
                <label>Comentário<textarea name="comentario" rows="3" placeholder="Conte sua experiência com o produto..."></textarea></label>
                <button type="submit" class="btn btn-primary">Enviar Avaliação</button>
            </form>
        `);
        $('formAvaliacao').onsubmit = async (ev) => {
            ev.preventDefault();
            const fd = new FormData(ev.target);
            try {
                await request('/api/cliente/avaliacoes', {
                    method: 'POST',
                    body: {
                        pedidoId: Number(pedidoId),
                        produtoId: Number(produtoId),
                        nota: Number(fd.get('nota')),
                        comentario: fd.get('comentario')
                    }
                });
                toast('Avaliação registrada!');
                closeModal();
            } catch (e) { toast(e.message, true); }
        };
    }

    async function carregarEnderecosCliente() {
        const enderecos = await request('/api/cliente/enderecos');
        const lista = $('enderecosLista');
        if (!enderecos.length) {
            lista.innerHTML = '<div class="card">Nenhum endereço cadastrado.</div>';
            return;
        }
        lista.innerHTML = enderecos.map(e => `
            <div class="card btn-row" style="justify-content:space-between">
                <span>${esc(e.formatado)}</span>
                <button type="button" class="btn btn-xs btn-danger" data-del-end="${e.id}">Excluir</button>
            </div>
        `).join('');
        lista.querySelectorAll('[data-del-end]').forEach(b => b.onclick = async () => {
            try {
                await request(`/api/cliente/enderecos/${b.dataset.delEnd}`, { method: 'DELETE' });
                toast('Endereço removido.');
                await carregarEnderecosCliente();
            } catch (e) { toast(e.message, true); }
        });
    }

    function abrirModalDenuncia(tipoAlvo, alvoId, alvoNome) {
        openModal(`Denunciar ${tipoAlvo === 'PRODUTO' ? 'Anúncio' : 'Vendedor'}: ${alvoNome}`, `
            <form id="formDenuncia" class="form-grid">
                <label>Motivo *
                    <select name="motivo" required>
                        <option value="Produto enganoso">Produto enganoso</option>
                        <option value="Suspeita de fraude">Suspeita de fraude</option>
                        <option value="Produto nocivo ou proibido">Produto nocivo ou proibido</option>
                        <option value="Comportamento abusivo">Comportamento abusivo</option>
                    </select>
                </label>
                <label>Descrição detalhada *<textarea name="descricao" rows="4" required placeholder="Descreva o problema encontrado..."></textarea></label>
                <button type="submit" class="btn btn-danger">Registrar Denúncia</button>
            </form>
        `);
        $('formDenuncia').onsubmit = async (ev) => {
            ev.preventDefault();
            const fd = new FormData(ev.target);
            try {
                const res = await request('/api/cliente/denuncias', {
                    method: 'POST',
                    body: {
                        tipoAlvo,
                        alvoId: Number(alvoId),
                        motivo: fd.get('motivo'),
                        descricao: fd.get('descricao')
                    }
                });
                const msg = res.jaExistiaEmAberto
                    ? `Já existia denúncia em aberto: protocolo ${res.protocolo}`
                    : `Denúncia registrada! Protocolo: ${res.protocolo}`;
                toast(msg);
                closeModal();
            } catch (e) { toast(e.message, true); }
        };
    }

    async function carregarMinhasDenuncias() {
        const lista = await request('/api/cliente/denuncias');
        const el = $('minhasDenunciasLista');
        if (!lista.length) {
            el.innerHTML = '<div class="card">Você ainda não registrou denúncias.</div>';
            return;
        }
        el.innerHTML = lista.map(d => `
            <div class="card stack">
                <div class="btn-row" style="justify-content:space-between">
                    <strong>${esc(d.protocolo)} — ${esc(d.tipoAlvo)}: ${esc(d.alvoNome)}</strong>
                    ${badgeStatus(d.status)}
                </div>
                <div class="muted">${esc(d.motivo)} • ${dateTime(d.dataHora)}</div>
                <p style="margin:0">${esc(d.descricao)}</p>
            </div>
        `).join('');
    }

    // ==================== VENDEDOR ====================
    async function carregarProdutosVendedor() {
        const [banco, produtos] = await Promise.all([
            request('/api/vendedor/dados-bancarios'),
            request('/api/vendedor/produtos')
        ]);
        const alerta = $('vendedorAlertaBancario');
        if (!banco.validado) {
            alerta.textContent = 'Valide seus dados bancários na aba "Dados Bancários" antes de publicar novos anúncios (UC019).';
            alerta.classList.remove('hidden');
        } else {
            alerta.classList.add('hidden');
        }

        const grid = $('vendedorProdutosLista');
        if (!produtos.length) {
            grid.innerHTML = '<div class="card">Você ainda não cadastrou produtos. Clique em "+ Novo Produto".</div>';
            return;
        }
        grid.innerHTML = produtos.map(p => `
            <article class="product-card">
                <img class="product-img" src="${esc(p.fotoUrl)}" alt="${esc(p.nome)}" onerror="this.onerror=null;this.src='/img/placeholder.svg'">
                <div class="product-body">
                    <div class="btn-row" style="justify-content:space-between">
                        <span class="badge badge-info">${esc(p.categoriaNome)}</span>
                        ${badgeStatus(p.status)}
                    </div>
                    <h3 class="product-title">${esc(p.nome)}</h3>
                    <div class="product-price">${money(p.preco)}</div>
                    <div class="muted">Estoque: ${p.estoque}</div>
                    ${p.motivoSuspensao ? `<div class="alert alert-danger" style="margin:4px 0">Motivo: ${esc(p.motivoSuspensao)}</div>` : ''}
                    <div class="product-actions">
                        ${p.status !== 'SUSPENSO' ? `<button type="button" class="btn btn-xs btn-outline" data-edit-prod="${p.id}">Editar</button>` : ''}
                        ${p.status === 'ATIVO' ? `<button type="button" class="btn btn-xs btn-warn" data-desat-prod="${p.id}">Desativar</button>` : ''}
                        ${p.status === 'INATIVO' ? `<button type="button" class="btn btn-xs btn-success" data-reat-prod="${p.id}">Reativar</button>` : ''}
                        <button type="button" class="btn btn-xs btn-danger" data-del-prod="${p.id}">Excluir</button>
                    </div>
                </div>
            </article>
        `).join('');

        const map = new Map(produtos.map(p => [String(p.id), p]));
        grid.querySelectorAll('[data-edit-prod]').forEach(b => b.onclick = () => abrirModalProdutoVendedor(map.get(b.dataset.editProd)));
        grid.querySelectorAll('[data-desat-prod]').forEach(b => b.onclick = () => acaoProdutoVendedor(b.dataset.desatProd, 'desativar'));
        grid.querySelectorAll('[data-reat-prod]').forEach(b => b.onclick = () => acaoProdutoVendedor(b.dataset.reatProd, 'reativar'));
        grid.querySelectorAll('[data-del-prod]').forEach(b => b.onclick = () => excluirProdutoVendedor(b.dataset.delProd));
    }

    async function acaoProdutoVendedor(id, acao) {
        try {
            await request(`/api/vendedor/produtos/${id}/${acao}`, { method: 'PATCH' });
            toast(`Produto ${acao === 'desativar' ? 'desativado' : 'reativado'}.`);
            await carregarProdutosVendedor();
        } catch (e) { toast(e.message, true); }
    }

    async function excluirProdutoVendedor(id) {
        if (!confirm('Confirma a exclusão definitiva deste anúncio?')) return;
        try {
            await request(`/api/vendedor/produtos/${id}`, { method: 'DELETE' });
            toast('Produto excluído.');
            await carregarProdutosVendedor();
        } catch (e) { toast(e.message, true); }
    }

    async function abrirModalProdutoVendedor(produto = null) {
        await carregarCategoriasPublicas();
        const catOpts = categoriasCache.map(c =>
            `<option value="${c.id}" ${produto?.categoriaId === c.id ? 'selected' : ''}>${esc(c.nome)}</option>`
        ).join('');

        openModal(produto ? 'Editar Produto' : 'Novo Produto', `
            <form id="formProdutoVend" class="form-grid">
                <label>Nome *<input type="text" name="nome" required value="${esc(produto?.nome || '')}"></label>
                <label>Descrição *<textarea name="descricao" rows="3" required>${esc(produto?.descricao || '')}</textarea></label>
                <div class="grid-3">
                    <label>Preço (R$) *<input type="number" name="preco" step="0.01" min="0.01" required value="${produto?.preco ?? ''}"></label>
                    <label>Estoque *<input type="number" name="estoque" min="0" required value="${produto?.estoque ?? 1}"></label>
                    <label>Categoria *<select name="categoriaId" required>${catOpts}</select></label>
                </div>
                <label>URL da Foto * (ou envie um arquivo abaixo)
                    <input type="text" name="fotoUrl" id="prodFotoUrl" required value="${esc(produto?.fotoUrl || '/img/placeholder.svg')}">
                </label>
                <label>Enviar imagem do computador (PNG, JPG, WEBP até 5 MB)
                    <input type="file" id="prodFotoFile" accept="image/png,image/jpeg,image/webp">
                </label>
                <button type="submit" class="btn btn-primary">${produto ? 'Salvar Alterações' : 'Publicar Produto'}</button>
            </form>
        `);

        $('prodFotoFile').onchange = async (ev) => {
            const file = ev.target.files?.[0];
            if (!file) return;
            const fd = new FormData();
            fd.append('arquivo', file);
            try {
                const res = await request('/api/uploads/imagem', { method: 'POST', body: fd });
                $('prodFotoUrl').value = res.url;
                toast('Imagem enviada com sucesso!');
            } catch (e) { toast(e.message, true); }
        };

        $('formProdutoVend').onsubmit = async (ev) => {
            ev.preventDefault();
            const fd = new FormData(ev.target);
            const body = {
                nome: fd.get('nome'),
                descricao: fd.get('descricao'),
                preco: Number(fd.get('preco')),
                estoque: Number(fd.get('estoque')),
                fotoUrl: fd.get('fotoUrl'),
                categoriaId: Number(fd.get('categoriaId'))
            };
            try {
                if (produto) {
                    await request(`/api/vendedor/produtos/${produto.id}`, { method: 'PUT', body });
                    toast('Produto atualizado!');
                } else {
                    await request('/api/vendedor/produtos', { method: 'POST', body });
                    toast('Produto publicado!');
                }
                closeModal();
                await carregarProdutosVendedor();
            } catch (e) { toast(e.message, true); }
        };
    }

    async function carregarVendasVendedor() {
        const produtos = await request('/api/vendedor/produtos');
        const sel = $('filtroVendaProduto');
        const atual = sel.value;
        sel.innerHTML = '<option value="">Todos</option>' + produtos.map(p => `<option value="${p.id}">${esc(p.nome)}</option>`).join('');
        sel.value = atual;

        const fd = new FormData($('formFiltroVendas'));
        const qs = buildQuery(Object.fromEntries(fd.entries()));
        const res = await request(`/api/vendedor/vendas${qs}`);

        const alerta = $('vendedorVendasAlerta');
        if (res.alertaDadosBancarios) {
            alerta.textContent = res.alertaDadosBancarios;
            alerta.classList.remove('hidden');
        } else {
            alerta.classList.add('hidden');
        }

        $('vendedorVendasStats').innerHTML = `
            <div class="stat-card"><div class="stat-label">Total do período filtrado</div><div class="stat-value">${money(res.totalPeriodo)}</div></div>
            <div class="stat-card"><div class="stat-label">Saldo acumulado recebido</div><div class="stat-value">${money(res.saldoRecebido)}</div></div>
            <div class="stat-card"><div class="stat-label">Itens vendidos</div><div class="stat-value">${res.vendas.length}</div></div>
        `;

        const tbl = $('vendedorVendasTabela');
        if (!res.vendas.length) {
            tbl.innerHTML = '<p class="muted">Nenhuma venda foi encontrada para os filtros selecionados.</p>';
            return;
        }
        tbl.innerHTML = `
            <table>
                <thead><tr><th>Pedido</th><th>Data</th><th>Produto</th><th>Cliente</th><th>Qtd</th><th>Subtotal</th><th>Status</th><th>Ação</th></tr></thead>
                <tbody>
                    ${res.vendas.map(v => `
                        <tr>
                            <td>#${v.pedidoId}</td>
                            <td>${dateTime(v.dataHora)}</td>
                            <td>${esc(v.nomeProduto)}</td>
                            <td>${esc(v.compradorNome)}</td>
                            <td>${v.quantidade}</td>
                            <td>${money(v.subtotal)}</td>
                            <td>${badgeStatus(v.statusPedido)}</td>
                            <td>${v.statusPedido === 'APROVADO' || v.statusPedido === 'ENVIADO'
                                ? `<button type="button" class="btn btn-xs btn-outline" data-avancar-vend="${v.pedidoId}">Avançar</button>`
                                : '-'}</td>
                        </tr>`).join('')}
                </tbody>
            </table>
        `;
        tbl.querySelectorAll('[data-avancar-vend]').forEach(b => b.onclick = async () => {
            try {
                await request(`/api/vendedor/pedidos/${b.dataset.avancarVend}/avancar`, { method: 'PATCH' });
                toast('Status do pedido atualizado.');
                await carregarVendasVendedor();
            } catch (e) { toast(e.message, true); }
        });
    }

    async function carregarDadosBancariosVendedor() {
        const b = await request('/api/vendedor/dados-bancarios');
        $('dadosBancariosResumo').innerHTML = `
            <h3>Status da conta bancária</h3>
            <p>${b.validado ? '<span class="badge badge-ok">VALIDADA</span>' : '<span class="badge badge-warn">PENDENTE DE VALIDAÇÃO</span>'}</p>
            <p><strong>Banco:</strong> ${esc(b.banco || '-')}</p>
            <p><strong>Agência:</strong> ${esc(b.agencia || '-')}</p>
            <p><strong>Conta (mascarada):</strong> ${esc(b.contaMascarada || '-')}</p>
            <p><strong>Saldo recebido:</strong> ${money(b.saldoRecebido)}</p>
        `;
    }

    // ==================== ADMIN ====================
    async function carregarDenunciasAdmin() {
        const fd = new FormData($('formFiltroDenuncias'));
        const qs = buildQuery(Object.fromEntries(fd.entries()));
        const lista = await request(`/api/admin/denuncias${qs}`);
        const el = $('adminDenunciasLista');
        if (!lista.length) {
            el.innerHTML = '<div class="card">Nenhuma denúncia encontrada para os filtros selecionados.</div>';
            return;
        }
        el.innerHTML = lista.map(d => {
            const emAnalise = d.status === 'EM_ANALISE';
            const suspensaGuardada = d.status === 'PROCEDENTE';
            const etiquetaLeitura = emAnalise
                ? (d.lida ? '<span class="badge badge-info">Lida</span>' : '<span class="badge badge-warn">Não lida</span>')
                : '<span class="badge badge-danger">Suspensão guardada</span>';
            return `
            <div class="card stack">
                <div class="btn-row" style="justify-content:space-between">
                    <strong>${esc(d.protocolo)} — ${esc(d.tipoAlvo)}: ${esc(d.alvoNome)} (#${d.alvoId})</strong>
                    <div class="btn-row">
                        ${etiquetaLeitura}
                        ${badgeStatus(d.status)}
                    </div>
                </div>
                <div class="muted">Denunciante: ${esc(d.denuncianteNome)} • Motivo: ${esc(d.motivo)} • ${dateTime(d.dataHora)}</div>
                ${emAnalise && !d.lida
                    ? '<p class="muted" style="margin:0">Leia a denúncia antes de decidir entre deixar passar ou suspender.</p>'
                    : `<p style="margin:0">${esc(d.descricao)}</p>`}
                ${suspensaGuardada
                    ? `<div class="muted">${d.alvoSuspenso ? 'Situação do alvo: suspenso (guardado para eventual reversão).' : 'Situação do alvo: reativado.'}</div>`
                    : ''}
                <div class="btn-row">
                    <button type="button" class="btn btn-xs ${emAnalise && !d.lida ? 'btn-primary' : 'btn-outline'}" data-ler-den="${d.id}">
                        ${emAnalise && !d.lida ? 'Ler denúncia' : 'Ler detalhes'}
                    </button>
                    ${emAnalise && d.lida ? `
                        <button type="button" class="btn btn-xs btn-ghost" data-passar-den="${d.id}">Deixar passar</button>
                        <button type="button" class="btn btn-xs btn-danger" data-susp-den="${d.id}">
                            Suspender ${d.tipoAlvo === 'PRODUTO' ? 'Anúncio' : 'Conta'}
                        </button>
                    ` : ''}
                    ${suspensaGuardada ? `
                        <button type="button" class="btn btn-xs btn-success" data-reverter-den="${d.id}">
                            Voltar atrás (Reativar)
                        </button>
                    ` : ''}
                </div>
            </div>`;
        }).join('');

        const map = new Map(lista.map(d => [String(d.id), d]));
        el.querySelectorAll('[data-ler-den]').forEach(b => {
            b.onclick = () => abrirModalLeituraDenuncia(b.dataset.lerDen);
        });
        el.querySelectorAll('[data-passar-den]').forEach(b => {
            b.onclick = () => deixarPassarDenuncia(b.dataset.passarDen);
        });
        el.querySelectorAll('[data-susp-den]').forEach(b => {
            const d = map.get(b.dataset.suspDen);
            b.onclick = () => abrirModalSuspensaoPorDenuncia(d);
        });
        el.querySelectorAll('[data-reverter-den]').forEach(b => {
            b.onclick = () => reverterDecisaoDenuncia(b.dataset.reverterDen);
        });
    }

    async function abrirModalLeituraDenuncia(id) {
        try {
            const d = await request(`/api/admin/denuncias/${id}/ler`, { method: 'PATCH' });
            const emAnalise = d.status === 'EM_ANALISE';
            const suspensaGuardada = d.status === 'PROCEDENTE';
            openModal(`Denúncia ${d.protocolo}`, `
                <div class="stack">
                    <div class="btn-row" style="justify-content:space-between">
                        <strong>${esc(d.tipoAlvo)}: ${esc(d.alvoNome)} (#${d.alvoId})</strong>
                        ${badgeStatus(d.status)}
                    </div>
                    <div class="muted">Denunciante: ${esc(d.denuncianteNome)} • ${dateTime(d.dataHora)}</div>
                    <div><strong>Motivo:</strong> ${esc(d.motivo)}</div>
                    <div class="card" style="background:var(--surface-alt)">
                        <strong>Descrição da denúncia</strong>
                        <p style="margin:6px 0 0;white-space:pre-wrap">${esc(d.descricao)}</p>
                    </div>
                    <div class="btn-row">
                        ${emAnalise ? `
                            <button type="button" class="btn btn-ghost" id="btnModalPassarDen">Deixar passar</button>
                            <button type="button" class="btn btn-danger" id="btnModalSuspDen">
                                Suspender ${d.tipoAlvo === 'PRODUTO' ? 'Anúncio' : 'Conta'}
                            </button>
                        ` : ''}
                        ${suspensaGuardada ? `
                            <button type="button" class="btn btn-success" id="btnModalReverterDen">
                                Voltar atrás (Reativar)
                            </button>
                        ` : ''}
                    </div>
                </div>
            `);
            if ($('btnModalPassarDen')) {
                $('btnModalPassarDen').onclick = () => deixarPassarDenuncia(d.id);
            }
            if ($('btnModalSuspDen')) {
                $('btnModalSuspDen').onclick = () => abrirModalSuspensaoPorDenuncia(d);
            }
            if ($('btnModalReverterDen')) {
                $('btnModalReverterDen').onclick = () => reverterDecisaoDenuncia(d.id);
            }
            await carregarDenunciasAdmin();
        } catch (e) { toast(e.message, true); }
    }

    async function deixarPassarDenuncia(id) {
        try {
            await request(`/api/admin/denuncias/${id}/deixar-passar`, { method: 'POST' });
            closeModal();
            toast('Denúncia deixada passar e removida.');
            await carregarDenunciasAdmin();
        } catch (e) { toast(e.message, true); }
    }

    function abrirModalSuspensaoPorDenuncia(d) {
        openModal(`Suspender ${d.tipoAlvo === 'PRODUTO' ? 'Anúncio' : 'Conta'}: ${d.alvoNome}`, `
            <form id="formSuspDen" class="form-grid" aria-labelledby="modalTitle">
                <label for="inputMotivoSuspDen">Motivo obrigatório (RN15) *
                    <textarea id="inputMotivoSuspDen" name="motivo" rows="3" required placeholder="Descreva a justificativa da suspensão..."></textarea>
                </label>
                <button type="submit" class="btn btn-danger">Confirmar Suspensão</button>
            </form>
        `);
        $('formSuspDen').onsubmit = async (ev) => {
            ev.preventDefault();
            const motivo = new FormData(ev.target).get('motivo');
            try {
                await request(`/api/admin/denuncias/${d.id}/suspender`, { method: 'POST', body: { motivo } });
                toast('Suspensão aplicada e denúncia mantida guardada.');
                closeModal();
                await carregarDenunciasAdmin();
            } catch (e) { toast(e.message, true); }
        };
    }

    async function reverterDecisaoDenuncia(id) {
        try {
            await request(`/api/admin/denuncias/${id}/reverter`, { method: 'POST' });
            closeModal();
            toast('Decisão revertida: alvo reativado e denúncia retornou para análise.');
            await carregarDenunciasAdmin();
        } catch (e) { toast(e.message, true); }
    }

    function abrirModalSuspensao(tipo, id, nome, onSuccess) {
        openModal(`Suspender ${tipo === 'produto' ? 'Anúncio' : 'Conta'}: ${nome}`, `
            <form id="formSusp" class="form-grid">
                <label>Motivo obrigatório (RN15) *<textarea name="motivo" rows="3" required placeholder="Descreva a justificativa da suspensão..."></textarea></label>
                <button type="submit" class="btn btn-danger">Confirmar Suspensão</button>
            </form>
        `);
        $('formSusp').onsubmit = async (ev) => {
            ev.preventDefault();
            const motivo = new FormData(ev.target).get('motivo');
            const endpoint = tipo === 'produto'
                ? `/api/admin/produtos/${id}/suspender`
                : `/api/admin/usuarios/${id}/suspender`;
            try {
                await request(endpoint, { method: 'POST', body: { motivo } });
                toast('Suspensão aplicada com sucesso.');
                closeModal();
                if (onSuccess) await onSuccess();
            } catch (e) { toast(e.message, true); }
        };
    }

    function abrirModalAjustarSaldo(id, nome, saldoAtual) {
        openModal(`Ajustar Saldo: ${nome}`, `
            <form id="formSaldoCliente" class="form-grid" aria-labelledby="modalTitle">
                <label for="inputSaldoCliente">Saldo disponível (R$) *
                    <input id="inputSaldoCliente" type="number" name="saldo" step="0.01" min="0" required value="${esc(saldoAtual)}">
                </label>
                <button type="submit" class="btn btn-primary">Salvar saldo</button>
            </form>
        `);
        $('formSaldoCliente').onsubmit = async (ev) => {
            ev.preventDefault();
            const saldo = Number(new FormData(ev.target).get('saldo'));
            try {
                await request(`/api/admin/usuarios/${id}/saldo`, { method: 'PATCH', body: { saldo } });
                toast('Saldo do cliente atualizado com sucesso.');
                closeModal();
                await carregarModeracaoAdmin();
            } catch (e) { toast(e.message, true); }
        };
    }

    async function carregarModeracaoAdmin() {
        const [usuarios, produtos] = await Promise.all([
            request('/api/admin/usuarios'),
            request('/api/admin/produtos')
        ]);

        $('adminUsuariosTabela').innerHTML = `
            <div tabindex="0" role="region" aria-label="Usuários cadastrados" class="table-wrap">
                <table>
                    <thead>
                        <tr>
                            <th scope="col">ID</th>
                            <th scope="col">Nome</th>
                            <th scope="col">E-mail</th>
                            <th scope="col">Perfil</th>
                            <th scope="col">Saldo</th>
                            <th scope="col">Status</th>
                            <th scope="col">Ação</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${usuarios.map(u => `
                            <tr>
                                <td>#${u.id}</td>
                                <td>${esc(u.nome)}${u.nomeLoja ? ` (${esc(u.nomeLoja)})` : ''}</td>
                                <td>${esc(u.email)}</td>
                                <td>${esc(u.perfil)}${u.nivelAcesso ? ` (${esc(u.nivelAcesso)})` : ''}</td>
                                <td>${u.perfil === 'CLIENTE' ? money(u.saldo) : '-'}</td>
                                <td>${badgeStatus(u.status)}</td>
                                <td>
                                    <div class="btn-row">
                                        ${u.perfil === 'CLIENTE'
                                            ? `<button type="button" class="btn btn-xs btn-outline" data-saldo-u="${u.id}|${esc(u.nome)}|${u.saldo ?? 0}">Saldo</button>`
                                            : ''}
                                        ${u.status !== 'SUSPENSA'
                                            ? `<button type="button" class="btn btn-xs btn-danger" data-susp-u="${u.id}|${esc(u.nome)}">Suspender</button>`
                                            : `<button type="button" class="btn btn-xs btn-success" data-reat-u="${u.id}">Reativar</button>`}
                                    </div>
                                </td>
                            </tr>`).join('')}
                    </tbody>
                </table>
            </div>
        `;

        $('adminProdutosTabela').innerHTML = `
            <table>
                <thead><tr><th>ID</th><th>Produto</th><th>Loja</th><th>Preço</th><th>Status</th><th>Ação</th></tr></thead>
                <tbody>
                    ${produtos.map(p => `
                        <tr>
                            <td>#${p.id}</td>
                            <td>${esc(p.nome)}</td>
                            <td>${esc(p.nomeLoja)}</td>
                            <td>${money(p.preco)}</td>
                            <td>${badgeStatus(p.status)}</td>
                            <td>
                                ${p.status !== 'SUSPENSO'
                                    ? `<button type="button" class="btn btn-xs btn-danger" data-susp-p="${p.id}|${esc(p.nome)}">Suspender</button>`
                                    : `<button type="button" class="btn btn-xs btn-success" data-reat-p="${p.id}">Reativar</button>`}
                            </td>
                        </tr>`).join('')}
                </tbody>
            </table>
        `;

        $('adminUsuariosTabela').querySelectorAll('[data-saldo-u]').forEach(b => {
            const [id, nome, saldoAtual] = b.dataset.saldoU.split('|');
            b.onclick = () => abrirModalAjustarSaldo(id, nome, saldoAtual);
        });
        $('adminUsuariosTabela').querySelectorAll('[data-susp-u]').forEach(b => {
            const [id, nome] = b.dataset.suspU.split('|');
            b.onclick = () => abrirModalSuspensao('usuario', id, nome, carregarModeracaoAdmin);
        });
        $('adminUsuariosTabela').querySelectorAll('[data-reat-u]').forEach(b => b.onclick = async () => {
            try {
                await request(`/api/admin/usuarios/${b.dataset.reatU}/reativar`, { method: 'POST' });
                toast('Conta reativada.');
                await carregarModeracaoAdmin();
            } catch (e) { toast(e.message, true); }
        });
        $('adminProdutosTabela').querySelectorAll('[data-susp-p]').forEach(b => {
            const [id, nome] = b.dataset.suspP.split('|');
            b.onclick = () => abrirModalSuspensao('produto', id, nome, carregarModeracaoAdmin);
        });
        $('adminProdutosTabela').querySelectorAll('[data-reat-p]').forEach(b => b.onclick = async () => {
            try {
                await request(`/api/admin/produtos/${b.dataset.reatP}/reativar`, { method: 'POST' });
                toast('Anúncio reativado.');
                await carregarModeracaoAdmin();
            } catch (e) { toast(e.message, true); }
        });
    }

    async function carregarCategoriasAdmin() {
        const cats = await request('/api/admin/categorias');
        const lista = $('adminCategoriasLista');
        lista.innerHTML = cats.map(c => `
            <div class="card btn-row" style="justify-content:space-between">
                <div>
                    <strong>${esc(c.nome)}</strong> ${c.ativa ? badgeStatus('ATIVA') : badgeStatus('INATIVO')}
                    <div class="muted">${esc(c.descricao)}</div>
                </div>
                <div class="btn-row">
                    <button type="button" class="btn btn-xs btn-outline" data-edit-cat="${c.id}|${esc(c.nome)}|${esc(c.descricao || '')}">Editar</button>
                    <button type="button" class="btn btn-xs ${c.ativa ? 'btn-warn' : 'btn-success'}" data-toggle-cat="${c.id}|${c.ativa ? 'desativar' : 'ativar'}">
                        ${c.ativa ? 'Desativar' : 'Ativar'}
                    </button>
                </div>
            </div>
        `).join('');

        lista.querySelectorAll('[data-edit-cat]').forEach(b => {
            const [id, nome, descricao] = b.dataset.editCat.split('|');
            b.onclick = () => {
                $('categoriaEditId').value = id;
                $('categoriaNome').value = nome;
                $('categoriaDescricao').value = descricao;
                $('tituloFormCategoria').textContent = `Editar Categoria #${id}`;
                $('btnCancelarCategoria').classList.remove('hidden');
            };
        });
        lista.querySelectorAll('[data-toggle-cat]').forEach(b => {
            const [id, acao] = b.dataset.toggleCat.split('|');
            b.onclick = async () => {
                try {
                    await request(`/api/admin/categorias/${id}/${acao}`, { method: 'PATCH' });
                    toast('Categoria atualizada.');
                    await carregarCategoriasAdmin();
                } catch (e) { toast(e.message, true); }
            };
        });
    }

    async function carregarPedidosAdmin() {
        const pedidos = await request('/api/admin/pedidos');
        const el = $('adminPedidosLista');
        if (!pedidos.length) {
            el.innerHTML = '<div class="card">Nenhum pedido registrado na plataforma.</div>';
            return;
        }
        el.innerHTML = pedidos.map(p => `
            <div class="card btn-row" style="justify-content:space-between">
                <div>
                    <strong>Pedido #${p.id}</strong> — ${dateTime(p.dataHora)} • ${money(p.valorTotal)}
                    <div class="muted">${esc(p.detalhesPagamento)}</div>
                </div>
                <div class="btn-row">
                    ${badgeStatus(p.status)}
                    ${p.status === 'PENDENTE' || p.status === 'APROVADO' || p.status === 'ENVIADO'
                        ? `<button type="button" class="btn btn-xs btn-primary" data-avancar-adm="${p.id}">Avançar Status</button>`
                        : ''}
                </div>
            </div>
        `).join('');
        el.querySelectorAll('[data-avancar-adm]').forEach(b => b.onclick = async () => {
            try {
                await request(`/api/admin/pedidos/${b.dataset.avancarAdm}/avancar`, { method: 'PATCH' });
                toast('Status do pedido avançado.');
                await carregarPedidosAdmin();
            } catch (e) { toast(e.message, true); }
        });
    }

    // ==================== BINDING GLOBAL ====================
    function bindEvents() {
        $('btnHome').onclick = () => showView('vitrine');
        $('modalClose').onclick = closeModal;
        $('modalBackdrop').onclick = (ev) => { if (ev.target === $('modalBackdrop')) closeModal(); };

        $('formBusca').onsubmit = (ev) => { ev.preventDefault(); carregarVitrine(); };
        $('btnLimparBusca').onclick = () => {
            $('formBusca').reset();
            carregarVitrine();
        };

        document.querySelectorAll('#authTabs .tab').forEach(tab => {
            tab.onclick = () => switchAuthTab(tab.dataset.authTab);
        });

        document.querySelectorAll('[data-demo]').forEach(btn => {
            btn.onclick = () => {
                const [email, senha] = btn.dataset.demo.split('|');
                $('formLogin').email.value = email;
                $('formLogin').senha.value = senha;
            };
        });

        $('formLogin').onsubmit = async (ev) => {
            ev.preventDefault();
            const fd = new FormData(ev.target);
            try {
                const session = await request('/api/auth/login', {
                    method: 'POST',
                    body: Object.fromEntries(fd.entries())
                });
                setSession(session);
                await atualizarBadgeCarrinho();
                toast(`Bem-vindo(a), ${session.nome}!`);
                if (session.perfil === 'VENDEDOR') showView('vendedor-produtos');
                else if (session.perfil === 'ADMIN') showView('admin-denuncias');
                else showView('vitrine');
            } catch (e) {
                showAuthFeedback(esc(e.message), 'alert-danger');
            }
        };

        $('formCadCliente').onsubmit = async (ev) => {
            ev.preventDefault();
            const fd = new FormData(ev.target);
            const body = {
                nome: fd.get('nome'),
                email: fd.get('email'),
                cpf: fd.get('cpf'),
                telefone: fd.get('telefone'),
                senha: fd.get('senha'),
                confirmacaoSenha: fd.get('confirmacaoSenha'),
                endereco: extractEndereco(ev.target)
            };
            try {
                const res = await request('/api/auth/cadastro/cliente', { method: 'POST', body });
                ev.target.reset();
                showAuthFeedback(`
                    ${esc(res.mensagem)}<br>
                    <button type="button" class="btn btn-xs btn-success" id="btnSimularAtivacao" style="margin-top:8px">
                        Confirmar e-mail agora (Link simulado)
                    </button>
                `, 'alert-ok');
                $('btnSimularAtivacao').onclick = () => executarAtivacao(res.tokenAtivacao);
            } catch (e) { showAuthFeedback(esc(e.message), 'alert-danger'); }
        };

        $('formCadVendedor').onsubmit = async (ev) => {
            ev.preventDefault();
            const fd = new FormData(ev.target);
            const body = {
                nome: fd.get('nome'),
                nomeLoja: fd.get('nomeLoja'),
                email: fd.get('email'),
                cpf: fd.get('cpf'),
                telefone: fd.get('telefone'),
                senha: fd.get('senha'),
                confirmacaoSenha: fd.get('confirmacaoSenha'),
                endereco: extractEndereco(ev.target)
            };
            try {
                const res = await request('/api/auth/cadastro/vendedor', { method: 'POST', body });
                ev.target.reset();
                showAuthFeedback(`
                    ${esc(res.mensagem)}<br>
                    <button type="button" class="btn btn-xs btn-success" id="btnSimularAtivacaoVend" style="margin-top:8px">
                        Confirmar e-mail agora (Link simulado)
                    </button>
                `, 'alert-ok');
                $('btnSimularAtivacaoVend').onclick = () => executarAtivacao(res.tokenAtivacao);
            } catch (e) { showAuthFeedback(esc(e.message), 'alert-danger'); }
        };

        $('formReenviar').onsubmit = async (ev) => {
            ev.preventDefault();
            const email = new FormData(ev.target).get('email');
            try {
                const res = await request('/api/auth/reenviar-ativacao', { method: 'POST', body: { email } });
                showAuthFeedback(`
                    ${esc(res.mensagem)} Token: <code>${esc(res.tokenAtivacao)}</code><br>
                    <button type="button" class="btn btn-xs btn-success" id="btnAtivarReenvio" style="margin-top:8px">Ativar agora</button>
                `, 'alert-ok');
                $('btnAtivarReenvio').onclick = () => executarAtivacao(res.tokenAtivacao);
            } catch (e) { showAuthFeedback(esc(e.message), 'alert-danger'); }
        };

        $('formAtivarAdmin').onsubmit = async (ev) => {
            ev.preventDefault();
            const fd = new FormData(ev.target);
            try {
                const res = await request('/api/auth/ativar-admin', {
                    method: 'POST',
                    body: Object.fromEntries(fd.entries())
                });
                ev.target.reset();
                switchAuthTab('login');
                showAuthFeedback(esc(res.mensagem), 'alert-ok');
            } catch (e) { showAuthFeedback(esc(e.message), 'alert-danger'); }
        };

        $('btnLimparCarrinho').onclick = async () => {
            try {
                await request('/api/cliente/carrinho', { method: 'DELETE' });
                await carregarCarrinhoECheckout();
                toast('Carrinho esvaziado.');
            } catch (e) { toast(e.message, true); }
        };

        $('formNovoEndereco').onsubmit = async (ev) => {
            ev.preventDefault();
            try {
                await request('/api/cliente/enderecos', { method: 'POST', body: extractEndereco(ev.target) });
                ev.target.reset();
                toast('Endereço salvo!');
                await carregarEnderecosCliente();
            } catch (e) { toast(e.message, true); }
        };

        $('btnNovoProduto').onclick = () => abrirModalProdutoVendedor(null);
        $('formFiltroVendas').onsubmit = (ev) => { ev.preventDefault(); carregarVendasVendedor(); };

        $('formDadosBancarios').onsubmit = async (ev) => {
            ev.preventDefault();
            const fd = new FormData(ev.target);
            try {
                await request('/api/vendedor/dados-bancarios', {
                    method: 'PUT',
                    body: Object.fromEntries(fd.entries())
                });
                toast('Dados bancários validados com sucesso!');
                await carregarDadosBancariosVendedor();
            } catch (e) { toast(e.message, true); }
        };

        $('formFiltroDenuncias').onsubmit = (ev) => { ev.preventDefault(); carregarDenunciasAdmin(); };

        $('formCategoria').onsubmit = async (ev) => {
            ev.preventDefault();
            const id = $('categoriaEditId').value;
            const body = { nome: $('categoriaNome').value, descricao: $('categoriaDescricao').value };
            try {
                if (id) {
                    await request(`/api/admin/categorias/${id}`, { method: 'PUT', body });
                    toast('Categoria atualizada!');
                } else {
                    await request('/api/admin/categorias', { method: 'POST', body });
                    toast('Categoria criada!');
                }
                resetFormCategoria();
                await carregarCategoriasAdmin();
            } catch (e) { toast(e.message, true); }
        };

        $('btnCancelarCategoria').onclick = resetFormCategoria;

        $('formNovoAdmin').onsubmit = async (ev) => {
            ev.preventDefault();
            const fd = new FormData(ev.target);
            try {
                const res = await request('/api/admin/administradores', {
                    method: 'POST',
                    body: Object.fromEntries(fd.entries())
                });
                ev.target.reset();
                $('novoAdminResultado').innerHTML = `
                    <div class="alert alert-ok">${esc(res.mensagem)}</div>
                    <p><strong>Token:</strong> <code>${esc(res.tokenAtivacao)}</code></p>
                    <p><strong>Link:</strong> <code>${esc(res.linkAtivacaoSimulado)}</code></p>
                `;
            } catch (e) { toast(e.message, true); }
        };

        window.addEventListener('ahoy:session-expired', () => {
            toast('Sua sessão expirou ou foi suspensa. Faça login novamente.', true);
            showView('auth');
        });
    }

    function resetFormCategoria() {
        $('formCategoria').reset();
        $('categoriaEditId').value = '';
        $('tituloFormCategoria').textContent = 'Nova Categoria';
        $('btnCancelarCategoria').classList.add('hidden');
    }

    async function init() {
        bindEvents();
        await atualizarBadgeCarrinho();
        const params = new URLSearchParams(window.location.search);
        if (params.get('ativarAdmin')) {
            await showView('auth');
            switchAuthTab('ativarAdmin');
            $('inputTokenAdmin').value = params.get('ativarAdmin');
        } else if (params.get('token')) {
            await showView('auth');
            await executarAtivacao(params.get('token'));
        } else {
            await showView('vitrine');
        }
    }

    init();
})();
