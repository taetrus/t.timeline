package com.kk.timeline.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kk.timeline.service.ModelService;
import com.kk.timeline.service.TimelineService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A view command must reach the UI as the config tool built it, whatever the model writes.
 * The mocked ChatModel plays the real tool loop: it calls the tool with the request's
 * ToolContext, then answers with text, as a free model did on 2026-12-04.
 */
class TimelineAIServiceConfigTest {

    /** The flattened block a free model actually wrote (display keys at the top level). */
    private static final String MALFORMED_REPLY = """
        EM434 is now highlighted on the timeline.

        CONFIG_START
        {"emHeight":30,"smHeight":20,"cmHeight":14,"emColor":"#4a90d9","smColor":"#7fb069","cmColor":"#e07b53",\
        "showLabels":true,"showTicks":true,"tickMode":"auto","zoomEnabled":true,"filterEnabled":true,\
        "highlight":{"emIds":[434],"smIds":[],"cmIds":[],"highlightColor":"#FF6B6B","dimOpacity":0.3}}
        CONFIG_END""";

    private static final String VALID_REPLY = """
        Zoomed in.
        CONFIG_START
        {"zoom":{"level":2.0,"centerTime":null,"timeRange":null}}
        CONFIG_END""";

    private ChatModel chatModel;
    private TimelineConfigTools configTools;
    private TimelineAIService service;

    @BeforeEach
    void setUp() {
        chatModel = mock(ChatModel.class);
        ModelService modelService = mock(ModelService.class);
        when(modelService.getCurrentModel()).thenReturn("test-model");
        configTools = new TimelineConfigTools(mock(TimelineService.class));
        var provider = MethodToolCallbackProvider.builder().toolObjects(configTools).build();

        service = new TimelineAIService(chatModel, provider, new ObjectMapper(), modelService);
        ReflectionTestUtils.setField(service, "systemPrompt", "test prompt");
        ReflectionTestUtils.setField(service, "temperature", 0.3);
        ReflectionTestUtils.setField(service, "maxTokens", 500);
    }

    /** The model calls {@code toolName} with {@code toolInput}, then replies with {@code reply}. */
    private void modelCallsToolThenReplies(String toolName, String toolInput, String reply) {
        when(chatModel.call(any(Prompt.class))).thenAnswer(invocation -> {
            Prompt prompt = invocation.getArgument(0);
            var options = (ToolCallingChatOptions) prompt.getOptions();
            if (toolName != null) {
                ToolCallback tool = options.getToolCallbacks().stream()
                    .filter(t -> t.getToolDefinition().name().equals(toolName))
                    .findFirst().orElseThrow();
                var context = options.getToolContext();
                tool.call(toolInput, context == null || context.isEmpty() ? null : new ToolContext(context));
            }
            return new ChatResponse(List.of(new Generation(new AssistantMessage(reply))));
        });
    }

    @Test
    void toolResultReachesUiEvenWhenModelRetypesConfigBadly() {
        modelCallsToolThenReplies("highlightTimelineElements", "{\"emIds\":[434]}", MALFORMED_REPLY);

        var result = service.chat("highlight EM434", null);

        assertThat(result.config()).isNotNull();
        assertThat(result.config().highlight().emIds()).containsExactly(434L);
        assertThat(result.response()).doesNotContain("CONFIG_START").contains("EM434 is now highlighted");
    }

    @Test
    void replyThatIsOnlyAConfigBlockGetsAPlainSentence() {
        modelCallsToolThenReplies("highlightTimelineElements", "{\"emIds\":[434]}",
            "CONFIG_START\n{\"emIds\":[434]}\nCONFIG_END");

        var result = service.chat("highlight EM434", null);

        assertThat(result.config()).isNotNull();
        assertThat(result.response()).isEqualTo("The timeline view is updated.");
    }

    @Test
    void validBlockWithoutToolCallStillParses() {
        modelCallsToolThenReplies(null, null, VALID_REPLY);

        var result = service.chat("zoom in", null);

        assertThat(result.config()).isNotNull();
        assertThat(result.config().zoom().level()).isEqualTo(2.0);
        assertThat(result.response()).isEqualTo("Zoomed in.");
    }

    @Test
    void malformedBlockWithoutToolCallIsStrippedFromReply() {
        modelCallsToolThenReplies(null, null, MALFORMED_REPLY);

        var result = service.chat("highlight EM434", null);

        assertThat(result.config()).isNull();
        assertThat(result.response()).doesNotContain("CONFIG_START").doesNotContain("emHeight");
    }

    @Test
    void ordinaryReplyIsUnchanged() {
        modelCallsToolThenReplies(null, null, "There are 3 EMs.");

        var result = service.chat("how many EMs?", null);

        assertThat(result.config()).isNull();
        assertThat(result.response()).isEqualTo("There are 3 EMs.");
    }

    @Test
    void configToolsWorkWithMcpStyleContextThatHasNoCapture() {
        // The MCP server passes a non-empty ToolContext holding only its exchange
        var mcpContext = new ToolContext(java.util.Map.of("exchange", new Object()));
        ToolCallback tool = Arrays.stream(MethodToolCallbackProvider.builder().toolObjects(configTools).build()
                .getToolCallbacks())
            .filter(t -> t.getToolDefinition().name().equals("highlightTimelineElements"))
            .findFirst().orElseThrow();

        String json = tool.call("{\"emIds\":[7]}", mcpContext);

        assertThat(json).contains("\"emIds\":[7]");
    }
}
