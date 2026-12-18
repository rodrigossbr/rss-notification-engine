package br.com.rss.notificationengine.adapters.out.template;

import br.com.rss.notificationengine.core.exception.TemplateProcessingException;
import br.com.rss.notificationengine.core.ports.out.TemplateEnginePort;
import freemarker.core.HTMLOutputFormat;
import freemarker.core.PlainTextOutputFormat;
import freemarker.core.TemplateClassResolver;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import freemarker.template.TemplateExceptionHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class FreeMarkerTemplateEngineAdapter implements TemplateEnginePort {

    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\$\\{\\s*([a-zA-Z_][a-zA-Z0-9_]*)(?:[^}]*)\\}");

    private final Configuration htmlConfig;
    private final Configuration plainConfig;

    public FreeMarkerTemplateEngineAdapter() {
        this.htmlConfig = createConfiguration(true);
        this.plainConfig = createConfiguration(false);
    }

    @Override
    public String render(String templateContent, Map<String, Object> params, boolean html) {
        if (templateContent == null) {
            return null;
        }
        Configuration cfg = html ? htmlConfig : plainConfig;
        try {
            Template template = new Template("inline-template", new StringReader(templateContent), cfg);
            StringWriter writer = new StringWriter();
            template.process(params == null ? Map.of() : params, writer);
            return writer.toString();
        } catch (IOException | TemplateException ex) {
            throw new TemplateProcessingException("Erro ao renderizar template: " + ex.getMessage(), ex);
        }
    }

    @Override
    public List<String> extractVariables(String templateContent) {
        if (templateContent == null || templateContent.isBlank()) {
            return List.of();
        }
        Set<String> variables = new LinkedHashSet<>();
        Matcher matcher = VARIABLE_PATTERN.matcher(templateContent);
        while (matcher.find()) {
            variables.add(matcher.group(1));
        }
        return List.copyOf(variables);
    }

    @Override
    public void validateSyntax(String templateContent) {
        if (templateContent == null || templateContent.isBlank()) {
            throw new TemplateProcessingException("O conteúdo do template não pode ser vazio.");
        }
        try {
            new Template("syntax-check", new StringReader(templateContent), htmlConfig);
        } catch (IOException ex) {
            throw new TemplateProcessingException("Sintaxe FreeMarker inválida: " + ex.getMessage(), ex);
        }
    }

    private Configuration createConfiguration(boolean html) {
        Configuration cfg = new Configuration(Configuration.VERSION_2_3_34);
        cfg.setDefaultEncoding("UTF-8");
        cfg.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        cfg.setLogTemplateExceptions(false);
        cfg.setWrapUncheckedExceptions(true);
        cfg.setNewBuiltinClassResolver(TemplateClassResolver.ALLOWS_NOTHING_RESOLVER);
        cfg.setAPIBuiltinEnabled(false);
        cfg.setOutputFormat(html ? HTMLOutputFormat.INSTANCE : PlainTextOutputFormat.INSTANCE);
        return cfg;
    }
}
