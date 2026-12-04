package com.kk.timeline.ai;

import com.kk.timeline.dto.TimelineConfigDTO;
import org.springframework.ai.chat.model.ToolContext;

/**
 * Holds the display config that config tools build during one chat request.
 *
 * <p>The chat service puts one instance into the request's {@link ToolContext}. Each config tool
 * records its result here, so the UI gets the config exactly as the tool built it. Before this,
 * the model had to retype the JSON between CONFIG_START/CONFIG_END markers, and free models often
 * retyped it in the wrong shape.
 *
 * <p>Each config tool returns a complete config, so the last one recorded wins. MCP calls carry a
 * ToolContext without this key; the tools then skip the capture.
 */
public final class ConfigCapture {

    /** ToolContext key of the capture for the current chat request. */
    public static final String KEY = "timeline.configCapture";

    private volatile TimelineConfigDTO latest;

    public void record(TimelineConfigDTO config) {
        this.latest = config;
    }

    /** The last config a tool built in this request, or null if no config tool ran. */
    public TimelineConfigDTO latest() {
        return latest;
    }

    /** Records {@code config} in the request's capture, if the context has one. Returns {@code config}. */
    static TimelineConfigDTO capture(ToolContext toolContext, TimelineConfigDTO config) {
        if (toolContext != null && toolContext.getContext().get(KEY) instanceof ConfigCapture capture) {
            capture.record(config);
        }
        return config;
    }
}
