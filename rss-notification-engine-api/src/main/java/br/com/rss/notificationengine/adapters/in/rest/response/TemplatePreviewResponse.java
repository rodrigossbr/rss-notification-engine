package br.com.rss.notificationengine.adapters.in.rest.response;

import br.com.rss.notificationengine.core.domain.TemplatePreviewResult;
import lombok.Builder;

import java.util.List;

@Builder
public record TemplatePreviewResponse(
        String renderedSubject,
        String renderedBody,
        List<String> extractedVariables,
        List<String> missingVariables
) {
    public static TemplatePreviewResponse fromDomain(TemplatePreviewResult result) {
        return TemplatePreviewResponse.builder()
                .renderedSubject(result.renderedSubject())
                .renderedBody(result.renderedBody())
                .extractedVariables(result.extractedVariables())
                .missingVariables(result.missingVariables())
                .build();
    }
}
