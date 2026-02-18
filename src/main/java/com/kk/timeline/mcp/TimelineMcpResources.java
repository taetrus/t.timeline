package com.kk.timeline.mcp;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kk.timeline.ai.AIResponseDTO.CMDTO;
import com.kk.timeline.ai.AIResponseDTO.EMDTO;
import com.kk.timeline.ai.AIResponseDTO.SMDTO;
import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.EM;
import com.kk.timeline.domain.SM;
import com.kk.timeline.service.TimelineService;
import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification;
import io.modelcontextprotocol.spec.McpSchema.ReadResourceResult;
import io.modelcontextprotocol.spec.McpSchema.Resource;
import io.modelcontextprotocol.spec.McpSchema.ResourceTemplate;
import io.modelcontextprotocol.spec.McpSchema.TextResourceContents;
import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceTemplateSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * MCP Resources for Timeline data.
 *
 * Returns List beans so the Spring AI MCP autoconfigure can discover them
 * (it injects ObjectProvider<List<SyncResourceSpecification>>).
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class TimelineMcpResources {

    private final TimelineService timelineService;
    private final ObjectMapper objectMapper;

    private static final Pattern EM_BY_ID_PATTERN = Pattern.compile("timeline://em/id/(\\d+)");
    private static final Pattern EM_BY_NAME_PATTERN = Pattern.compile("timeline://em/name/(.+)");
    private static final Pattern SM_BY_ID_PATTERN = Pattern.compile("timeline://sm/id/(\\d+)");
    private static final Pattern SM_BY_NAME_PATTERN = Pattern.compile("timeline://sm/name/(.+)");
    private static final Pattern CM_BY_ID_PATTERN = Pattern.compile("timeline://cm/id/(\\d+)");
    private static final Pattern CM_BY_NAME_PATTERN = Pattern.compile("timeline://cm/name/(.+)");
    private static final Pattern SMS_FOR_EM_PATTERN = Pattern.compile("timeline://em/(\\d+)/sms");
    private static final Pattern CMS_FOR_SM_PATTERN = Pattern.compile("timeline://sm/(\\d+)/cms");

    /**
     * Static resources with fixed URIs.
     */
    @Bean
    public List<SyncResourceSpecification> timelineResources() {
        return List.of(
            new SyncResourceSpecification(
                new Resource("timeline://ems", "All EMs", "Get all EMs in the timeline system", "application/json", null),
                (exchange, request) -> {
                    List<EM> ems = timelineService.getAllEMs();
                    return new ReadResourceResult(List.of(
                        new TextResourceContents(request.uri(), "application/json", toJson(EMDTO.fromList(ems)))
                    ));
                }
            ),
            new SyncResourceSpecification(
                new Resource("timeline://sms", "All SMs", "Get all SMs across all EMs", "application/json", null),
                (exchange, request) -> {
                    List<SM> sms = timelineService.getAllSMs();
                    return new ReadResourceResult(List.of(
                        new TextResourceContents(request.uri(), "application/json", toJson(SMDTO.fromList(sms)))
                    ));
                }
            ),
            new SyncResourceSpecification(
                new Resource("timeline://cms", "All CMs", "Get all CMs across all SMs", "application/json", null),
                (exchange, request) -> {
                    List<CM> cms = timelineService.getAllCMs();
                    return new ReadResourceResult(List.of(
                        new TextResourceContents(request.uri(), "application/json", toJson(CMDTO.fromList(cms)))
                    ));
                }
            ),
            new SyncResourceSpecification(
                new Resource("timeline://stats", "Timeline Statistics", "Counts of EMs, SMs, CMs", "application/json", null),
                (exchange, request) -> {
                    var stats = new TimelineStats(
                        timelineService.countEMs(), timelineService.countSMs(), timelineService.countCMs());
                    return new ReadResourceResult(List.of(
                        new TextResourceContents(request.uri(), "application/json", toJson(stats))
                    ));
                }
            )
        );
    }

    /**
     * Resource templates with URI parameters (e.g., timeline://em/id/{id}).
     */
    @Bean
    public List<SyncResourceTemplateSpecification> timelineResourceTemplates() {
        return List.of(
            resourceTemplate("timeline://em/id/{id}", "EM by ID", "Get EM by database ID",
                EM_BY_ID_PATTERN, id -> toJson(EMDTO.from(
                    timelineService.getEMById(Long.parseLong(id)).orElseThrow(() -> new IllegalArgumentException("EM not found: " + id))))),
            resourceTemplate("timeline://em/name/{name}", "EM by Name", "Get EM by name (e.g., EM1)",
                EM_BY_NAME_PATTERN, name -> toJson(EMDTO.from(
                    timelineService.getEMByName(name).orElseThrow(() -> new IllegalArgumentException("EM not found: " + name))))),
            resourceTemplate("timeline://sm/id/{id}", "SM by ID", "Get SM by database ID",
                SM_BY_ID_PATTERN, id -> toJson(SMDTO.from(
                    timelineService.getSMById(Long.parseLong(id)).orElseThrow(() -> new IllegalArgumentException("SM not found: " + id))))),
            resourceTemplate("timeline://sm/name/{name}", "SM by Name", "Get SM by name (e.g., SM1)",
                SM_BY_NAME_PATTERN, name -> toJson(SMDTO.from(
                    timelineService.getSMByName(name).orElseThrow(() -> new IllegalArgumentException("SM not found: " + name))))),
            resourceTemplate("timeline://cm/id/{id}", "CM by ID", "Get CM by database ID",
                CM_BY_ID_PATTERN, id -> toJson(CMDTO.from(
                    timelineService.getCMById(Long.parseLong(id)).orElseThrow(() -> new IllegalArgumentException("CM not found: " + id))))),
            resourceTemplate("timeline://cm/name/{name}", "CM by Name", "Get CM by name (e.g., CM1)",
                CM_BY_NAME_PATTERN, name -> toJson(CMDTO.from(
                    timelineService.getCMByName(name).orElseThrow(() -> new IllegalArgumentException("CM not found: " + name))))),
            resourceTemplate("timeline://em/{emId}/sms", "SMs for EM", "Get all SMs for an EM",
                SMS_FOR_EM_PATTERN, emId -> toJson(SMDTO.fromList(
                    timelineService.getSMsForEM(Long.parseLong(emId))))),
            resourceTemplate("timeline://sm/{smId}/cms", "CMs for SM", "Get all CMs for an SM",
                CMS_FOR_SM_PATTERN, smId -> toJson(CMDTO.fromList(
                    timelineService.getCMsForSM(Long.parseLong(smId)))))
        );
    }

    private SyncResourceTemplateSpecification resourceTemplate(
            String uriTemplate, String name, String description,
            Pattern pattern, java.util.function.Function<String, String> handler) {
        return new SyncResourceTemplateSpecification(
            new ResourceTemplate(uriTemplate, name, description, "application/json", null),
            (exchange, request) -> {
                Matcher matcher = pattern.matcher(request.uri());
                if (!matcher.matches()) {
                    throw new IllegalArgumentException("Invalid URI: " + request.uri());
                }
                String value = matcher.group(1);
                return new ReadResourceResult(List.of(
                    new TextResourceContents(request.uri(), "application/json", handler.apply(value))
                ));
            }
        );
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize to JSON", e);
        }
    }

    public record TimelineStats(long emCount, long smCount, long cmCount) {}
}
