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
import io.modelcontextprotocol.spec.McpSchema.ResourceContents;
import io.modelcontextprotocol.spec.McpSchema.TextResourceContents;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Spring AI MCP Resources for Timeline data.
 * Exposes timeline data as MCP resources that can be read by MCP clients.
 *
 * These beans are automatically discovered by Spring AI MCP Server Boot Starter
 * and registered with the MCP server.
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class TimelineMcpResources {

    private final TimelineService timelineService;
    private final ObjectMapper objectMapper;

    // URI patterns for resource templates
    private static final Pattern EM_BY_ID_PATTERN = Pattern.compile("timeline://em/id/(\\d+)");
    private static final Pattern EM_BY_NAME_PATTERN = Pattern.compile("timeline://em/name/(.+)");
    private static final Pattern SM_BY_ID_PATTERN = Pattern.compile("timeline://sm/id/(\\d+)");
    private static final Pattern SM_BY_NAME_PATTERN = Pattern.compile("timeline://sm/name/(.+)");
    private static final Pattern CM_BY_ID_PATTERN = Pattern.compile("timeline://cm/id/(\\d+)");
    private static final Pattern CM_BY_NAME_PATTERN = Pattern.compile("timeline://cm/name/(.+)");
    private static final Pattern SMS_FOR_EM_PATTERN = Pattern.compile("timeline://em/(\\d+)/sms");
    private static final Pattern CMS_FOR_SM_PATTERN = Pattern.compile("timeline://sm/(\\d+)/cms");

    /**
     * Resource: All EMs in the system
     */
    @Bean
    public SyncResourceSpecification allEmsResource() {
        return new SyncResourceSpecification(
            new Resource("timeline://ems", "All EMs", "Get all EMs (Execution Modules) in the timeline system", "application/json", null),
            (exchange, request) -> {
                log.info("MCP Resource: reading all EMs");
                List<EM> ems = timelineService.getAllEMs();
                List<EMDTO> dtos = EMDTO.fromList(ems);
                return new ReadResourceResult(List.of(
                    new TextResourceContents(request.uri(), "application/json", toJson(dtos))
                ));
            }
        );
    }

    /**
     * Resource: All SMs in the system
     */
    @Bean
    public SyncResourceSpecification allSmsResource() {
        return new SyncResourceSpecification(
            new Resource("timeline://sms", "All SMs", "Get all SMs (State Machines) across all EMs", "application/json", null),
            (exchange, request) -> {
                log.info("MCP Resource: reading all SMs");
                List<SM> sms = timelineService.getAllSMs();
                List<SMDTO> dtos = SMDTO.fromList(sms);
                return new ReadResourceResult(List.of(
                    new TextResourceContents(request.uri(), "application/json", toJson(dtos))
                ));
            }
        );
    }

    /**
     * Resource: All CMs in the system
     */
    @Bean
    public SyncResourceSpecification allCmsResource() {
        return new SyncResourceSpecification(
            new Resource("timeline://cms", "All CMs", "Get all CMs (Concurrent Modes) across all SMs", "application/json", null),
            (exchange, request) -> {
                log.info("MCP Resource: reading all CMs");
                List<CM> cms = timelineService.getAllCMs();
                List<CMDTO> dtos = CMDTO.fromList(cms);
                return new ReadResourceResult(List.of(
                    new TextResourceContents(request.uri(), "application/json", toJson(dtos))
                ));
            }
        );
    }

    /**
     * Resource: Timeline statistics/summary
     */
    @Bean
    public SyncResourceSpecification timelineStatsResource() {
        return new SyncResourceSpecification(
            new Resource("timeline://stats", "Timeline Statistics", "Get summary statistics for the timeline (counts of EMs, SMs, CMs)", "application/json", null),
            (exchange, request) -> {
                log.info("MCP Resource: reading timeline statistics");
                long emCount = timelineService.countEMs();
                long smCount = timelineService.countSMs();
                long cmCount = timelineService.countCMs();
                TimelineStats stats = new TimelineStats(emCount, smCount, cmCount);
                return new ReadResourceResult(List.of(
                    new TextResourceContents(request.uri(), "application/json", toJson(stats))
                ));
            }
        );
    }

    /**
     * Resource Template: EM by ID - timeline://em/id/{id}
     */
    @Bean
    public SyncResourceSpecification emByIdResourceTemplate() {
        return new SyncResourceSpecification(
            new Resource("timeline://em/id/{id}", "EM by ID", "Get a specific EM by its database ID", "application/json", null),
            (exchange, request) -> {
                Matcher matcher = EM_BY_ID_PATTERN.matcher(request.uri());
                if (!matcher.matches()) {
                    throw new IllegalArgumentException("Invalid URI: " + request.uri());
                }
                Long id = Long.parseLong(matcher.group(1));
                log.info("MCP Resource: reading EM by ID {}", id);
                EM em = timelineService.getEMById(id)
                    .orElseThrow(() -> new IllegalArgumentException("EM not found with ID: " + id));
                return new ReadResourceResult(List.of(
                    new TextResourceContents(request.uri(), "application/json", toJson(EMDTO.from(em)))
                ));
            }
        );
    }

    /**
     * Resource Template: EM by name - timeline://em/name/{name}
     */
    @Bean
    public SyncResourceSpecification emByNameResourceTemplate() {
        return new SyncResourceSpecification(
            new Resource("timeline://em/name/{name}", "EM by Name", "Get a specific EM by its name (e.g., EM1, E1)", "application/json", null),
            (exchange, request) -> {
                Matcher matcher = EM_BY_NAME_PATTERN.matcher(request.uri());
                if (!matcher.matches()) {
                    throw new IllegalArgumentException("Invalid URI: " + request.uri());
                }
                String name = matcher.group(1);
                log.info("MCP Resource: reading EM by name {}", name);
                EM em = timelineService.getEMByName(name)
                    .orElseThrow(() -> new IllegalArgumentException("EM not found with name: " + name));
                return new ReadResourceResult(List.of(
                    new TextResourceContents(request.uri(), "application/json", toJson(EMDTO.from(em)))
                ));
            }
        );
    }

    /**
     * Resource Template: SM by ID - timeline://sm/id/{id}
     */
    @Bean
    public SyncResourceSpecification smByIdResourceTemplate() {
        return new SyncResourceSpecification(
            new Resource("timeline://sm/id/{id}", "SM by ID", "Get a specific SM by its database ID", "application/json", null),
            (exchange, request) -> {
                Matcher matcher = SM_BY_ID_PATTERN.matcher(request.uri());
                if (!matcher.matches()) {
                    throw new IllegalArgumentException("Invalid URI: " + request.uri());
                }
                Long id = Long.parseLong(matcher.group(1));
                log.info("MCP Resource: reading SM by ID {}", id);
                SM sm = timelineService.getSMById(id)
                    .orElseThrow(() -> new IllegalArgumentException("SM not found with ID: " + id));
                return new ReadResourceResult(List.of(
                    new TextResourceContents(request.uri(), "application/json", toJson(SMDTO.from(sm)))
                ));
            }
        );
    }

    /**
     * Resource Template: SM by name - timeline://sm/name/{name}
     */
    @Bean
    public SyncResourceSpecification smByNameResourceTemplate() {
        return new SyncResourceSpecification(
            new Resource("timeline://sm/name/{name}", "SM by Name", "Get a specific SM by its name (e.g., SM1, SM5)", "application/json", null),
            (exchange, request) -> {
                Matcher matcher = SM_BY_NAME_PATTERN.matcher(request.uri());
                if (!matcher.matches()) {
                    throw new IllegalArgumentException("Invalid URI: " + request.uri());
                }
                String name = matcher.group(1);
                log.info("MCP Resource: reading SM by name {}", name);
                SM sm = timelineService.getSMByName(name)
                    .orElseThrow(() -> new IllegalArgumentException("SM not found with name: " + name));
                return new ReadResourceResult(List.of(
                    new TextResourceContents(request.uri(), "application/json", toJson(SMDTO.from(sm)))
                ));
            }
        );
    }

    /**
     * Resource Template: CM by ID - timeline://cm/id/{id}
     */
    @Bean
    public SyncResourceSpecification cmByIdResourceTemplate() {
        return new SyncResourceSpecification(
            new Resource("timeline://cm/id/{id}", "CM by ID", "Get a specific CM by its database ID", "application/json", null),
            (exchange, request) -> {
                Matcher matcher = CM_BY_ID_PATTERN.matcher(request.uri());
                if (!matcher.matches()) {
                    throw new IllegalArgumentException("Invalid URI: " + request.uri());
                }
                Long id = Long.parseLong(matcher.group(1));
                log.info("MCP Resource: reading CM by ID {}", id);
                CM cm = timelineService.getCMById(id)
                    .orElseThrow(() -> new IllegalArgumentException("CM not found with ID: " + id));
                return new ReadResourceResult(List.of(
                    new TextResourceContents(request.uri(), "application/json", toJson(CMDTO.from(cm)))
                ));
            }
        );
    }

    /**
     * Resource Template: CM by name - timeline://cm/name/{name}
     */
    @Bean
    public SyncResourceSpecification cmByNameResourceTemplate() {
        return new SyncResourceSpecification(
            new Resource("timeline://cm/name/{name}", "CM by Name", "Get a specific CM by its name (e.g., CM1, CM5)", "application/json", null),
            (exchange, request) -> {
                Matcher matcher = CM_BY_NAME_PATTERN.matcher(request.uri());
                if (!matcher.matches()) {
                    throw new IllegalArgumentException("Invalid URI: " + request.uri());
                }
                String name = matcher.group(1);
                log.info("MCP Resource: reading CM by name {}", name);
                CM cm = timelineService.getCMByName(name)
                    .orElseThrow(() -> new IllegalArgumentException("CM not found with name: " + name));
                return new ReadResourceResult(List.of(
                    new TextResourceContents(request.uri(), "application/json", toJson(CMDTO.from(cm)))
                ));
            }
        );
    }

    /**
     * Resource Template: SMs for an EM - timeline://em/{emId}/sms
     */
    @Bean
    public SyncResourceSpecification smsForEmResourceTemplate() {
        return new SyncResourceSpecification(
            new Resource("timeline://em/{emId}/sms", "SMs for EM", "Get all SMs belonging to a specific EM", "application/json", null),
            (exchange, request) -> {
                Matcher matcher = SMS_FOR_EM_PATTERN.matcher(request.uri());
                if (!matcher.matches()) {
                    throw new IllegalArgumentException("Invalid URI: " + request.uri());
                }
                Long emId = Long.parseLong(matcher.group(1));
                log.info("MCP Resource: reading SMs for EM {}", emId);
                List<SM> sms = timelineService.getSMsForEM(emId);
                return new ReadResourceResult(List.of(
                    new TextResourceContents(request.uri(), "application/json", toJson(SMDTO.fromList(sms)))
                ));
            }
        );
    }

    /**
     * Resource Template: CMs for an SM - timeline://sm/{smId}/cms
     */
    @Bean
    public SyncResourceSpecification cmsForSmResourceTemplate() {
        return new SyncResourceSpecification(
            new Resource("timeline://sm/{smId}/cms", "CMs for SM", "Get all CMs belonging to a specific SM", "application/json", null),
            (exchange, request) -> {
                Matcher matcher = CMS_FOR_SM_PATTERN.matcher(request.uri());
                if (!matcher.matches()) {
                    throw new IllegalArgumentException("Invalid URI: " + request.uri());
                }
                Long smId = Long.parseLong(matcher.group(1));
                log.info("MCP Resource: reading CMs for SM {}", smId);
                List<CM> cms = timelineService.getCMsForSM(smId);
                return new ReadResourceResult(List.of(
                    new TextResourceContents(request.uri(), "application/json", toJson(CMDTO.fromList(cms)))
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

    // DTO for timeline statistics
    public record TimelineStats(long emCount, long smCount, long cmCount) {}
}
