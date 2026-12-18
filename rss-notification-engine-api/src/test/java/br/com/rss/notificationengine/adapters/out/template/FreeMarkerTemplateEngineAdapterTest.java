package br.com.rss.notificationengine.adapters.out.template;

import br.com.rss.notificationengine.core.exception.TemplateProcessingException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FreeMarkerTemplateEngineAdapterTest {

    private final FreeMarkerTemplateEngineAdapter adapter = new FreeMarkerTemplateEngineAdapter();

    @Test
    void shouldRenderHtmlWithAutoEscapingAndPlainTextWithoutEscaping() {
        String htmlResult = adapter.render(
                "<p>Olá ${name}</p>",
                Map.of("name", "<script>alert(1)</script>"),
                true
        );
        assertThat(htmlResult).isEqualTo("<p>Olá &lt;script&gt;alert(1)&lt;/script&gt;</p>");

        String plainResult = adapter.render(
                "Código: ${code}",
                Map.of("code", "A&B"),
                false
        );
        assertThat(plainResult).isEqualTo("Código: A&B");
        assertThat(adapter.render(null, Map.of(), false)).isNull();
    }

    @Test
    void shouldExtractVariablesAndValidateSyntax() {
        List<String> vars = adapter.extractVariables("Olá ${name}, pedido ${orderId!''} de ${name}");
        assertThat(vars).containsExactly("name", "orderId");
        assertThat(adapter.extractVariables(" ")).isEmpty();
        assertThat(adapter.extractVariables(null)).isEmpty();

        assertThatCode(() -> adapter.validateSyntax("Oi ${user}")).doesNotThrowAnyException();
        assertThatThrownBy(() -> adapter.validateSyntax(" ")).isInstanceOf(TemplateProcessingException.class);
        assertThatThrownBy(() -> adapter.validateSyntax("${unclosed"))
                .isInstanceOf(TemplateProcessingException.class);
        assertThatThrownBy(() -> adapter.render("Oi ${missingVar}", Map.of(), false))
                .isInstanceOf(TemplateProcessingException.class);
    }
}
