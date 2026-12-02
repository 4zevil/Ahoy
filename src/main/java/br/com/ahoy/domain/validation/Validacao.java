package br.com.ahoy.domain.validation;

import java.time.YearMonth;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validações reutilizáveis de domínio (DRY) baseadas no protótipo original e nas RNs.
 */
public final class Validacao {
    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    private static final Pattern VALIDADE_CARTAO = Pattern.compile("^(0[1-9]|1[0-2])/(\\d{2}|\\d{4})$");
    private static final Set<String> UFS_VALIDAS = Set.of(
            "AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT", "MS",
            "MG", "PA", "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC",
            "SP", "SE", "TO"
    );

    private Validacao() {
    }

    public static boolean vazio(String s) {
        return s == null || s.trim().isEmpty();
    }

    public static String soDigitos(String s) {
        return s == null ? "" : s.replaceAll("\\D", "");
    }

    public static boolean emailValido(String email) {
        return !vazio(email) && EMAIL.matcher(email.trim()).matches();
    }

    public static boolean cpfValido(String cpf) {
        String d = soDigitos(cpf);
        if (d.length() != 11 || d.chars().distinct().count() == 1) {
            return false;
        }
        return digitoCpf(d, 9) == d.charAt(9) - '0' && digitoCpf(d, 10) == d.charAt(10) - '0';
    }

    private static int digitoCpf(String d, int n) {
        int soma = 0;
        for (int i = 0; i < n; i++) {
            soma += (d.charAt(i) - '0') * (n + 1 - i);
        }
        int r = (soma * 10) % 11;
        return r == 10 ? 0 : r;
    }

    public static boolean cnpjValido(String cnpj) {
        String d = soDigitos(cnpj);
        if (d.length() != 14 || d.chars().distinct().count() == 1) {
            return false;
        }
        int[] p1 = {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
        int[] p2 = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
        return digitoCnpj(d, p1) == d.charAt(12) - '0' && digitoCnpj(d, p2) == d.charAt(13) - '0';
    }

    private static int digitoCnpj(String d, int[] pesos) {
        int soma = 0;
        for (int i = 0; i < pesos.length; i++) {
            soma += (d.charAt(i) - '0') * pesos[i];
        }
        int r = soma % 11;
        return r < 2 ? 0 : 11 - r;
    }

    public static boolean cpfOuCnpjValido(String documento) {
        return cpfValido(documento) || cnpjValido(documento);
    }

    public static boolean telefoneValido(String telefone) {
        String d = soDigitos(telefone);
        return d.length() >= 10 && d.length() <= 11;
    }

    public static boolean cepValido(String cep) {
        return soDigitos(cep).length() == 8;
    }

    public static boolean ufValida(String uf) {
        return !vazio(uf) && UFS_VALIDAS.contains(uf.trim().toUpperCase());
    }

    /** Política mínima de senha: 6+ caracteres, ao menos uma letra e um número. */
    public static boolean senhaForte(String senha) {
        if (senha == null || senha.length() < 6) {
            return false;
        }
        boolean temLetra = false;
        boolean temDigito = false;
        for (char c : senha.toCharArray()) {
            if (Character.isLetter(c)) temLetra = true;
            if (Character.isDigit(c)) temDigito = true;
        }
        return temLetra && temDigito;
    }

    /** Algoritmo de Luhn (UC017). */
    public static boolean luhn(String numero) {
        String d = soDigitos(numero);
        if (d.length() < 13 || d.length() > 19) {
            return false;
        }
        int soma = 0;
        boolean dobrar = false;
        for (int i = d.length() - 1; i >= 0; i--) {
            int n = d.charAt(i) - '0';
            if (dobrar) {
                n *= 2;
                if (n > 9) n -= 9;
            }
            soma += n;
            dobrar = !dobrar;
        }
        return soma % 10 == 0;
    }

    public static boolean validadeCartaoNaoVencida(String validade) {
        if (vazio(validade)) {
            return false;
        }
        String v = validade.trim();
        if (!VALIDADE_CARTAO.matcher(v).matches()) {
            return false;
        }
        String[] partes = v.split("/");
        int mes = Integer.parseInt(partes[0]);
        int ano = Integer.parseInt(partes[1]);
        if (ano < 100) {
            ano += 2000;
        }
        YearMonth ym = YearMonth.of(ano, mes);
        return !ym.isBefore(YearMonth.now());
    }

    public static boolean cvvValido(String cvv) {
        String d = soDigitos(cvv);
        return d.length() == 3 || d.length() == 4;
    }

    public static String detectarBandeira(String numero) {
        String d = soDigitos(numero);
        if (d.startsWith("4")) return "Visa";
        if (d.matches("^(5[1-5]|222[1-9]|22[3-9]\\d|2[3-6]\\d{2}|27[01]\\d|2720).*")) return "Mastercard";
        if (d.startsWith("34") || d.startsWith("37")) return "American Express";
        if (d.matches("^(4011|4312|4389|4514|4576|5041|5066|5067|509|6277|6362|6363|650|6516|6550).*")) return "Elo";
        if (d.startsWith("6062")) return "Hipercard";
        return "Outra";
    }
}
