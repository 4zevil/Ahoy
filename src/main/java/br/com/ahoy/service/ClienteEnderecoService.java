package br.com.ahoy.service;

import br.com.ahoy.domain.model.Cliente;
import br.com.ahoy.domain.model.Endereco;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.dto.AuthDtos;
import br.com.ahoy.dto.DtoMapper;
import br.com.ahoy.repository.EnderecoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Gerencia os endereços de entrega do cliente autenticado (RF17 / UC003).
 */
@Service
public class ClienteEnderecoService {

    private final SharedLookupService sharedLookupService;
    private final EnderecoRepository enderecoRepository;

    public ClienteEnderecoService(SharedLookupService sharedLookupService,
                                  EnderecoRepository enderecoRepository) {
        this.sharedLookupService = sharedLookupService;
        this.enderecoRepository = enderecoRepository;
    }

    @Transactional(readOnly = true)
    public List<AuthDtos.EnderecoResponse> listarEnderecos() {
        Cliente cliente = sharedLookupService.obterClienteAutenticado();
        return enderecoRepository.findByClienteIdOrderByIdDesc(cliente.getId())
                .stream()
                .map(DtoMapper::toEnderecoResponse)
                .toList();
    }

    @Transactional
    public AuthDtos.EnderecoResponse cadastrarEndereco(AuthDtos.EnderecoRequest req) {
        Cliente cliente = sharedLookupService.obterClienteAutenticado();
        Endereco endereco = new Endereco(
                req.logradouro(),
                req.numero(),
                req.complemento(),
                req.bairro(),
                req.cidade(),
                req.uf(),
                req.cep()
        );
        cliente.cadastrarEndereco(endereco);
        Endereco salvo = enderecoRepository.save(endereco);
        return DtoMapper.toEnderecoResponse(salvo);
    }

    @Transactional
    public void removerEndereco(Long enderecoId) {
        Cliente cliente = sharedLookupService.obterClienteAutenticado();
        Endereco endereco = enderecoRepository.findByIdAndClienteId(enderecoId, cliente.getId())
                .orElseThrow(() -> new RegraDeNegocioException("Endereço não encontrado.", HttpStatus.NOT_FOUND));
        enderecoRepository.delete(endereco);
    }
}
