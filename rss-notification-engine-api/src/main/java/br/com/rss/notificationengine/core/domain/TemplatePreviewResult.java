package br.com.rss.notificationengine.core.domain;

import lombok.Builder;

import java.util.List;

@Builder
public record TemplatePreviewResult(
        String renderedSubject,
        String renderedBody,
        List<String> extractedVariables,
        List<String> missingVariables
) {
}
