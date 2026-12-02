package com.shanyangcode.infinitechatagent;

import com.shanyangcode.infinitechatagent.config.RagConfig;
import com.shanyangcode.infinitechatagent.job.RagDataLoader;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

// Exercises actual loading, splitting, metadata and retrieval wiring with synthetic vectors.
// This does not test DashScope's semantic quality or a real pgvector/Redis deployment.
class RagPipelineTests {

    @TempDir
    Path knowledgeDirectory;

    private ApplicationContextRunner contextRunner() {
        return new ApplicationContextRunner()
                .withUserConfiguration(RagConfig.class, RagDataLoader.class, OfflineEmbeddingConfig.class)
                .withPropertyValues("rag.docs-path=" + knowledgeDirectory);
    }

    @Test
    void publicationSampleCanBeLoadedAndRetrievedWithItsSourceMetadata() throws Exception {
        try (var sample = getClass().getResourceAsStream("/docs/demo.md")) {
            assertThat(sample).isNotNull();
            Files.copy(sample, knowledgeDirectory.resolve("demo.md"));
        }
        contextRunner().withPropertyValues("rag.load-on-startup=true").run(context -> {
            assertThat(context).hasNotFailed();
            context.getBean(RagDataLoader.class).run();
            var results = context.getBean(ContentRetriever.class).retrieve(Query.from("project"));
            assertThat(results).isNotEmpty();
            assertThat(results).anySatisfy(content ->
                    assertThat(content.textSegment().text()).contains("Java 17"));
            assertThat(results.get(0).textSegment().metadata().getString("file_name"))
                    .isEqualTo("demo.md");
        });
    }

    @Test
    void loadsMarkdownAndRetrievesTheMatchingDocumentWithSourceMetadata() throws Exception {
        Files.writeString(knowledgeDirectory.resolve("orchard.md"),
                "The orchard demo identifier is ORCHARD-47.", StandardCharsets.UTF_8);
        Files.writeString(knowledgeDirectory.resolve("harbor.md"),
                "The harbor demo opens on Friday.", StandardCharsets.UTF_8);

        contextRunner().withPropertyValues("rag.load-on-startup=true").run(context -> {
            assertThat(context).hasNotFailed();
            context.getBean(RagDataLoader.class).run();
            var results = context.getBean(ContentRetriever.class).retrieve(Query.from("orchard"));
            assertThat(results).isNotEmpty();
            assertThat(results.get(0).textSegment().text()).contains("ORCHARD-47");
            assertThat(results.get(0).textSegment().metadata().getString("file_name"))
                    .isEqualTo("orchard.md");
        });
    }

    @Test
    void documentIngestionRequiresAnExplicitOptIn() {
        contextRunner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(RagDataLoader.class);
        });
    }

    @Configuration(proxyBeanMethods = false)
    static class OfflineEmbeddingConfig {
        @Bean
        EmbeddingModel embeddingModel() {
            return segments -> Response.from(segments.stream()
                    .map(segment -> Embedding.from(segment.text().toLowerCase(Locale.ROOT).contains("orchard")
                            ? new float[]{1f, 0f} : new float[]{0f, 1f}))
                    .toList());
        }

        @Bean
        EmbeddingStore<TextSegment> embeddingStore() {
            return new InMemoryEmbeddingStore<>();
        }
    }
}
