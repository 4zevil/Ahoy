package br.com.ahoy.service;

import br.com.ahoy.domain.model.Categoria;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.dto.CatalogoDtos;
import br.com.ahoy.dto.DtoMapper;
import br.com.ahoy.repository.CategoriaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Serviço para consulta pública e gestão administrativa de categorias de produtos.
 */
@Service
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final SharedLookupService sharedLookupService;

    public CategoriaService(CategoriaRepository categoriaRepository,
                            SharedLookupService sharedLookupService) {
        this.categoriaRepository = categoriaRepository;
        this.sharedLookupService = sharedLookupService;
    }

    @Transactional(readOnly = true)
    public List<CatalogoDtos.CategoriaResponse> listarAtivas() {
        return categoriaRepository.findByAtivaTrueOrderByNomeAsc().stream()
                .map(DtoMapper::toCategoriaResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CatalogoDtos.CategoriaResponse> listarTodas() {
        return categoriaRepository.findAllByOrderByNomeAsc().stream()
                .map(DtoMapper::toCategoriaResponse)
                .toList();
    }

    @Transactional
    public CatalogoDtos.CategoriaResponse criar(CatalogoDtos.CategoriaRequest req) {
        String nome = req.nome() == null ? "" : req.nome().trim();
        if (categoriaRepository.existsByNomeIgnoreCase(nome)) {
            throw new RegraDeNegocioException(
                    "Já existe uma categoria cadastrada com este nome.", HttpStatus.CONFLICT);
        }
        Categoria categoria = new Categoria(nome, req.descricao());
        return DtoMapper.toCategoriaResponse(categoriaRepository.save(categoria));
    }

    @Transactional
    public CatalogoDtos.CategoriaResponse atualizar(Long id, CatalogoDtos.CategoriaRequest req) {
        Categoria categoria = sharedLookupService.obterCategoria(id);
        String nome = req.nome() == null ? "" : req.nome().trim();
        if (!categoria.getNome().equalsIgnoreCase(nome)
                && categoriaRepository.existsByNomeIgnoreCase(nome)) {
            throw new RegraDeNegocioException(
                    "Já existe outra categoria cadastrada com este nome.", HttpStatus.CONFLICT);
        }
        categoria.atualizar(nome, req.descricao());
        return DtoMapper.toCategoriaResponse(categoriaRepository.save(categoria));
    }

    @Transactional
    public CatalogoDtos.CategoriaResponse ativar(Long id) {
        Categoria categoria = sharedLookupService.obterCategoria(id);
        categoria.ativar();
        return DtoMapper.toCategoriaResponse(categoriaRepository.save(categoria));
    }

    @Transactional
    public CatalogoDtos.CategoriaResponse desativar(Long id) {
        Categoria categoria = sharedLookupService.obterCategoria(id);
        categoria.desativar();
        return DtoMapper.toCategoriaResponse(categoriaRepository.save(categoria));
    }
}
