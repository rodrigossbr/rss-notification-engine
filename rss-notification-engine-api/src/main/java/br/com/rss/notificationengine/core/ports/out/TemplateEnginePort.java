package br.com.rss.notificationengine.core.ports.out;

import java.util.List;
import java.util.Map;

public interface TemplateEnginePort {

    String render(String templateContent, Map<String, Object> params, boolean html);

    List<String> extractVariables(String templateContent);

    void validateSyntax(String templateContent);
}
