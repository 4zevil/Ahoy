const AhoyApi = (() => {
    const STORAGE_KEY = 'ahoy_session_v1';

    function getSession() {
        try {
            const raw = localStorage.getItem(STORAGE_KEY);
            return raw ? JSON.parse(raw) : null;
        } catch {
            return null;
        }
    }

    function setSession(session) {
        if (session) {
            localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
        } else {
            localStorage.removeItem(STORAGE_KEY);
        }
    }

    async function request(path, options = {}) {
        const session = getSession();
        const headers = { ...(options.headers || {}) };
        if (session?.token) {
            headers['Authorization'] = `Bearer ${session.token}`;
        }
        const isFormData = options.body instanceof FormData;
        if (options.body && !isFormData && !headers['Content-Type']) {
            headers['Content-Type'] = 'application/json';
        }

        const resp = await fetch(path, {
            method: options.method || 'GET',
            headers,
            body: options.body && !isFormData && typeof options.body !== 'string'
                ? JSON.stringify(options.body)
                : options.body
        });

        if (resp.status === 204) {
            return null;
        }

        const text = await resp.text();
        let data = null;
        try {
            data = text ? JSON.parse(text) : null;
        } catch {
            data = { erro: text || 'Erro inesperado na resposta do servidor.' };
        }

        if (!resp.ok) {
            if (resp.status === 401 && !path.startsWith('/api/auth/login') && !path.startsWith('/api/cliente/pedidos')) {
                // Sessão expirada ou revogada
                if (getSession()) {
                    setSession(null);
                    window.dispatchEvent(new CustomEvent('ahoy:session-expired'));
                }
            }
            const err = new Error(data?.erro || `Erro HTTP ${resp.status}`);
            err.status = resp.status;
            err.detalhes = data?.detalhes || [];
            throw err;
        }
        return data;
    }

    function buildQuery(params) {
        const qs = new URLSearchParams();
        Object.entries(params || {}).forEach(([k, v]) => {
            if (v !== null && v !== undefined && String(v).trim() !== '') {
                qs.append(k, String(v).trim());
            }
        });
        const str = qs.toString();
        return str ? `?${str}` : '';
    }

    function esc(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function money(val) {
        const num = Number(val || 0);
        return num.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
    }

    function dateTime(iso) {
        if (!iso) return '-';
        return new Date(iso).toLocaleString('pt-BR');
    }

    return {
        getSession,
        setSession,
        request,
        buildQuery,
        esc,
        money,
        dateTime
    };
})();
