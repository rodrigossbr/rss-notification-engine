package br.com.rss.notificationengine.core.ports.out;

import br.com.rss.notificationengine.core.domain.Template;
import br.com.rss.notificationengine.core.domain.TemplateSearchFilter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;
import java.util.UUID;

public interface TemplateRepositoryPort {

    Template save(Template template);

    Optional<Template> findById(UUID id);

    Optional<Template> findByTemplateKey(String templateKey);

    boolean existsByTemplateKey(String templateKey);

    Page<Template> search(TemplateSearchFilter filter, Pageable pageable);

    void deleteByTemplateKey(String templateKey);
}
