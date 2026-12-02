package com.shanyangcode.infinitechatagent;

import com.shanyangcode.infinitechatagent.ai.AiChat;
import com.shanyangcode.infinitechatagent.ai.AiChatService;
import com.shanyangcode.infinitechatagent.tool.EmailTool;
import com.shanyangcode.infinitechatagent.tool.RagTool;
import dev.langchain4j.community.store.memory.chat.redis.RedisChatMemoryStore;
import dev.langchain4j.mcp.McpToolProvider;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

// Builds the real AiServices bean using inert test doubles; never sends a model request.
class AiChatWiringTests {
    private ApplicationContextRunner contextRunner() {
        return new ApplicationContextRunner()
                .withUserConfiguration(AiChatService.class)
                .withBean("chatModel", ChatModel.class, () -> mock(ChatModel.class))
                .withBean("streamingChatModel", StreamingChatModel.class, () -> mock(StreamingChatModel.class))
                .withBean("redisChatMemoryStore", RedisChatMemoryStore.class,
                        () -> mock(RedisChatMemoryStore.class))
                .withBean("contentRetriever", ContentRetriever.class, () -> mock(ContentRetriever.class));
    }

    @Test
    void coreChatCanBeAssembledWithoutOptionalToolBeans() {
        contextRunner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(AiChat.class);
        });
    }

    @Test
    void optionalToolsCanBeInjectedUsingTheirExistingBeanNames() {
        contextRunner()
                .withBean("ragTool", RagTool.class, () -> mock(RagTool.class))
                .withBean("emailTool", EmailTool.class, () -> mock(EmailTool.class))
                .withBean("mcpToolProvider", McpToolProvider.class, () -> mock(McpToolProvider.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(AiChat.class);
                });
    }
}
