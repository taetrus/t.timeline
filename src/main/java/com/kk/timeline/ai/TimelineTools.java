package com.kk.timeline.ai;

import com.kk.timeline.ai.AIResponseDTO.CMDTO;
import com.kk.timeline.ai.AIResponseDTO.EMDTO;
import com.kk.timeline.ai.AIResponseDTO.SMDTO;
import com.kk.timeline.domain.CM;
import com.kk.timeline.domain.EM;
import com.kk.timeline.domain.SM;
import com.kk.timeline.service.TimelineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class TimelineTools {

    private final TimelineService timelineService;

    // ============ System Tools ============

    @Tool(
        name = "getCurrentDateTime",
        description = "Get the current server date and time in local timezone. Use this to know what the current date is. The year 2026 is correct - this is the actual current year."
    )
    public String getCurrentDateTime() {
        log.info("Tool invoked: getCurrentDateTime");
        Instant now = Instant.now();
        java.time.ZoneId localZone = java.time.ZoneId.systemDefault();
        String humanReadable = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy 'at' HH:mm:ss")
            .withZone(localZone)
            .format(now);
        String timeOnly = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(localZone)
            .format(now);
        String result = "Current local time: " + timeOnly + " (" + humanReadable + ")";
        log.info("getCurrentDateTime returning: {}", result);
        return result;
    }

    // ============ EM Query Tools ============

    @Tool(
        name = "getAllEMs",
        description = "Get all EMs in the timeline system. All timestamps are in UTC."
    )
    public List<EMDTO> getAllEMs() {
        log.info("Tool invoked: getAllEMs");
        List<EM> ems = timelineService.getAllEMs();
        log.info("getAllEMs returning {} EMs", ems.size());
        return EMDTO.fromList(ems);
    }

    @Tool(
        name = "getEMById",
        description = "Get a specific EM by its database ID. Use this only when the user explicitly mentions 'id'. All timestamps are in UTC."
    )
    public EMDTO getEMById(
        @ToolParam(required = true, description = "The database ID of the EM to retrieve")
        Long id
    ) {
        log.info("Tool invoked: getEMById(id={})", id);
        EM em = timelineService.getEMById(id)
            .orElseThrow(() -> new IllegalArgumentException("EM not found with ID: " + id));
        log.info("getEMById returning EM: {}", em.getName());
        return EMDTO.from(em);
    }

    @Tool(
        name = "getEMByName",
        description = "Find an EM by its name. Use this when the user says something like 'EM1', 'E1', 'EM5' etc. - these refer to the name field. All timestamps are in UTC."
    )
    public EMDTO getEMByName(
        @ToolParam(required = true, description = "The name of the EM to find (e.g., 'E1', 'EM1', 'E5')")
        String name
    ) {
        log.info("Tool invoked: getEMByName(name={})", name);
        EM em = timelineService.getEMByName(name)
            .orElseThrow(() -> new IllegalArgumentException("EM not found with name: " + name));
        log.info("getEMByName returning EM with id={}", em.getId());
        return EMDTO.from(em);
    }

    @Tool(
        name = "countEMs",
        description = "Get the total count of EMs in the system"
    )
    public long countEMs() {
        log.info("Tool invoked: countEMs");
        long result = timelineService.countEMs();
        log.info("countEMs returning {}", result);
        return result;
    }

    // ============ SM Query Tools ============

    @Tool(
        name = "getSMById",
        description = "Get a specific SM by its database ID. Use this only when the user explicitly mentions 'id'. All timestamps are in UTC."
    )
    public SMDTO getSMById(
        @ToolParam(required = true, description = "The database ID of the SM to retrieve")
        Long id
    ) {
        log.info("Tool invoked: getSMById(id={})", id);
        SM sm = timelineService.getSMById(id)
            .orElseThrow(() -> new IllegalArgumentException("SM not found with ID: " + id));
        log.info("getSMById returning SM: {}", sm.getName());
        return SMDTO.from(sm);
    }

    @Tool(
        name = "getSMByName",
        description = "Find an SM by its name. Use this when the user says something like 'SM1', 'SM5', 'SM10' etc. - these refer to the name field. All timestamps are in UTC."
    )
    public SMDTO getSMByName(
        @ToolParam(required = true, description = "The name of the SM to find (e.g., 'SM1', 'SM5', 'SM10')")
        String name
    ) {
        log.info("Tool invoked: getSMByName(name={})", name);
        SM sm = timelineService.getSMByName(name)
            .orElseThrow(() -> new IllegalArgumentException("SM not found with name: " + name));
        log.info("getSMByName returning SM with id={}", sm.getId());
        return SMDTO.from(sm);
    }

    @Tool(
        name = "getSMsForEM",
        description = "Get all SMs for a specific EM. All timestamps are in UTC."
    )
    public List<SMDTO> getSMsForEM(
        @ToolParam(required = true, description = "The database ID of the EM whose SMs to retrieve")
        Long emId
    ) {
        log.info("Tool invoked: getSMsForEM(emId={})", emId);
        List<SM> sms = timelineService.getSMsForEM(emId);
        log.info("getSMsForEM returning {} SMs", sms.size());
        return SMDTO.fromList(sms);
    }

    @Tool(
        name = "getSMsForEMByName",
        description = "Get all SMs for an EM specified by name. Use when user asks about SMs in 'E1', 'EM5' etc. All timestamps are in UTC."
    )
    public List<SMDTO> getSMsForEMByName(
        @ToolParam(required = true, description = "The name of the EM (e.g., 'E1', 'EM1', 'E5')")
        String emName
    ) {
        log.info("Tool invoked: getSMsForEMByName(emName={})", emName);
        EM em = timelineService.getEMByName(emName)
            .orElseThrow(() -> new IllegalArgumentException("EM not found with name: " + emName));
        List<SM> sms = timelineService.getSMsForEM(em.getId());
        log.info("getSMsForEMByName returning {} SMs", sms.size());
        return SMDTO.fromList(sms);
    }

    @Tool(
        name = "getAllSMs",
        description = "Get all SMs across all EMs. All timestamps are in UTC."
    )
    public List<SMDTO> getAllSMs() {
        log.info("Tool invoked: getAllSMs");
        List<SM> sms = timelineService.getAllSMs();
        log.info("getAllSMs returning {} SMs", sms.size());
        return SMDTO.fromList(sms);
    }

    @Tool(
        name = "getActiveSMsAt",
        description = "Get SMs that are active at a specific timestamp for an EM. All timestamps are in UTC."
    )
    public List<SMDTO> getActiveSMsAt(
        @ToolParam(required = true, description = "The ID of the EM")
        Long emId,
        @ToolParam(required = true, description = "The timestamp in ISO-8601 UTC format (e.g., 2024-01-01T10:05:00Z)")
        String timestamp
    ) {
        log.info("Tool invoked: getActiveSMsAt(emId={}, timestamp={})", emId, timestamp);
        List<SM> sms = timelineService.getActiveSMsAt(emId, Instant.parse(timestamp));
        log.info("getActiveSMsAt returning {} SMs", sms.size());
        return SMDTO.fromList(sms);
    }

    @Tool(
        name = "countSMs",
        description = "Get the total count of SMs in the system"
    )
    public long countSMs() {
        log.info("Tool invoked: countSMs");
        long result = timelineService.countSMs();
        log.info("countSMs returning {}", result);
        return result;
    }

    // ============ CM Query Tools ============

    @Tool(
        name = "getCMById",
        description = "Get a specific CM by its database ID. Use this only when the user explicitly mentions 'id'. All timestamps are in UTC."
    )
    public CMDTO getCMById(
        @ToolParam(required = true, description = "The database ID of the CM to retrieve")
        Long id
    ) {
        log.info("Tool invoked: getCMById(id={})", id);
        CM cm = timelineService.getCMById(id)
            .orElseThrow(() -> new IllegalArgumentException("CM not found with ID: " + id));
        log.info("getCMById returning CM: {}", cm.getName());
        return CMDTO.from(cm);
    }

    @Tool(
        name = "getCMByName",
        description = "Find a CM by its name. Use this when the user says something like 'CM1', 'CM5', 'CM10' etc. - these refer to the name field. All timestamps are in UTC."
    )
    public CMDTO getCMByName(
        @ToolParam(required = true, description = "The name of the CM to find (e.g., 'CM1', 'CM5', 'CM10')")
        String name
    ) {
        log.info("Tool invoked: getCMByName(name={})", name);
        CM cm = timelineService.getCMByName(name)
            .orElseThrow(() -> new IllegalArgumentException("CM not found with name: " + name));
        log.info("getCMByName returning CM with id={}", cm.getId());
        return CMDTO.from(cm);
    }

    @Tool(
        name = "getCMsForSM",
        description = "Get all CMs for a specific SM. All timestamps are in UTC."
    )
    public List<CMDTO> getCMsForSM(
        @ToolParam(required = true, description = "The database ID of the SM whose CMs to retrieve")
        Long smId
    ) {
        log.info("Tool invoked: getCMsForSM(smId={})", smId);
        List<CM> cms = timelineService.getCMsForSM(smId);
        log.info("getCMsForSM returning {} CMs", cms.size());
        return CMDTO.fromList(cms);
    }

    @Tool(
        name = "getCMsForSMByName",
        description = "Get all CMs for an SM specified by name. Use when user asks about CMs in 'SM1', 'SM5' etc. All timestamps are in UTC."
    )
    public List<CMDTO> getCMsForSMByName(
        @ToolParam(required = true, description = "The name of the SM (e.g., 'SM1', 'SM5', 'SM10')")
        String smName
    ) {
        log.info("Tool invoked: getCMsForSMByName(smName={})", smName);
        SM sm = timelineService.getSMByName(smName)
            .orElseThrow(() -> new IllegalArgumentException("SM not found with name: " + smName));
        List<CM> cms = timelineService.getCMsForSM(sm.getId());
        log.info("getCMsForSMByName returning {} CMs", cms.size());
        return CMDTO.fromList(cms);
    }

    @Tool(
        name = "getAllCMs",
        description = "Get all CMs across all SMs. All timestamps are in UTC."
    )
    public List<CMDTO> getAllCMs() {
        log.info("Tool invoked: getAllCMs");
        List<CM> cms = timelineService.getAllCMs();
        log.info("getAllCMs returning {} CMs", cms.size());
        return CMDTO.fromList(cms);
    }

    @Tool(
        name = "getActiveCMsAt",
        description = "Get CMs that are active at a specific timestamp for an SM. All timestamps are in UTC."
    )
    public List<CMDTO> getActiveCMsAt(
        @ToolParam(required = true, description = "The ID of the SM")
        Long smId,
        @ToolParam(required = true, description = "The timestamp in ISO-8601 UTC format (e.g., 2024-01-01T10:05:00Z)")
        String timestamp
    ) {
        log.info("Tool invoked: getActiveCMsAt(smId={}, timestamp={})", smId, timestamp);
        List<CM> cms = timelineService.getActiveCMsAt(smId, Instant.parse(timestamp));
        log.info("getActiveCMsAt returning {} CMs", cms.size());
        return CMDTO.fromList(cms);
    }

    @Tool(
        name = "countCMs",
        description = "Get the total count of CMs in the system"
    )
    public long countCMs() {
        log.info("Tool invoked: countCMs");
        long result = timelineService.countCMs();
        log.info("countCMs returning {}", result);
        return result;
    }

    // ============ EM Create Tools ============

    @Tool(
        name = "createEM",
        description = "Create a new EM in the timeline system. Optionally specify time bounds in UTC. If SMs are added later, EM bounds will auto-expand to cover them."
    )
    public EMDTO createEM(
        @ToolParam(required = true, description = "The name of the EM to create")
        String name,
        @ToolParam(required = false, description = "Start time in ISO-8601 UTC format (optional, will auto-set from first SM)")
        String startTime,
        @ToolParam(required = false, description = "End time in ISO-8601 UTC format (optional, will auto-set from last SM)")
        String endTime
    ) {
        log.info("Tool invoked: createEM(name={}, startTime={}, endTime={})", name, startTime, endTime);
        EM em;
        if (startTime != null || endTime != null) {
            em = timelineService.createEM(
                name,
                startTime != null ? Instant.parse(startTime) : null,
                endTime != null ? Instant.parse(endTime) : null
            );
        } else {
            em = timelineService.createEM(name);
        }
        log.info("createEM created EM with id={}, name={}", em.getId(), em.getName());
        return EMDTO.from(em);
    }

    // ============ SM Create Tools ============

    @Tool(
        name = "createSM",
        description = "Create a new SM for an EM. SMs must be non-overlapping and contiguous within an EM. Time format: ISO-8601 UTC (e.g., 2024-01-01T10:00:00Z)"
    )
    public SMDTO createSM(
        @ToolParam(required = true, description = "The database ID of the EM to create the SM for")
        Long emId,
        @ToolParam(required = true, description = "The name of the SM")
        String name,
        @ToolParam(required = true, description = "Start time in ISO-8601 UTC format (e.g., 2024-01-01T10:00:00Z)")
        String startTime,
        @ToolParam(required = true, description = "End time in ISO-8601 UTC format (e.g., 2024-01-01T10:15:00Z)")
        String endTime
    ) {
        log.info("Tool invoked: createSM(emId={}, name={}, startTime={}, endTime={})",
            emId, name, startTime, endTime);
        SM sm = timelineService.createSM(
            emId,
            name,
            Instant.parse(startTime),
            Instant.parse(endTime)
        );
        log.info("createSM created SM with id={}, name={}", sm.getId(), sm.getName());
        return SMDTO.from(sm);
    }

    // ============ CM Create Tools ============

    @Tool(
        name = "createCM",
        description = "Create a new CM within an SM. CMs must start at or after the SM start time but may extend beyond SM end time. Time format: ISO-8601 UTC (e.g., 2024-01-01T10:00:00Z)"
    )
    public CMDTO createCM(
        @ToolParam(required = true, description = "The database ID of the SM to create the CM within")
        Long smId,
        @ToolParam(required = true, description = "The name of the CM")
        String name,
        @ToolParam(required = true, description = "Start time in ISO-8601 UTC format, must be >= parent SM start time")
        String startTime,
        @ToolParam(required = true, description = "End time in ISO-8601 UTC format, may extend beyond parent SM end time")
        String endTime
    ) {
        log.info("Tool invoked: createCM(smId={}, name={}, startTime={}, endTime={})",
            smId, name, startTime, endTime);
        CM cm = timelineService.createCM(
            smId,
            name,
            Instant.parse(startTime),
            Instant.parse(endTime)
        );
        log.info("createCM created CM with id={}, name={}", cm.getId(), cm.getName());
        return CMDTO.from(cm);
    }

    // ============ EM Update Tools ============

    @Tool(
        name = "updateEM",
        description = "Update an EM's name and/or time bounds. Time bounds must contain all SMs. All timestamps are in UTC."
    )
    public EMDTO updateEM(
        @ToolParam(required = true, description = "The database ID of the EM to update")
        Long id,
        @ToolParam(required = false, description = "The new name for the EM (null to keep current)")
        String name,
        @ToolParam(required = false, description = "New start time in ISO-8601 UTC format (null to keep current)")
        String startTime,
        @ToolParam(required = false, description = "New end time in ISO-8601 UTC format (null to keep current)")
        String endTime
    ) {
        log.info("Tool invoked: updateEM(id={}, name={}, startTime={}, endTime={})", id, name, startTime, endTime);
        EM em;
        if (startTime != null || endTime != null) {
            em = timelineService.updateEM(
                id,
                name,
                startTime != null ? Instant.parse(startTime) : null,
                endTime != null ? Instant.parse(endTime) : null
            );
        } else {
            em = timelineService.updateEM(id, name);
        }
        log.info("updateEM updated EM: id={}, name={}", em.getId(), em.getName());
        return EMDTO.from(em);
    }

    // ============ SM Update Tools ============

    @Tool(
        name = "updateSM",
        description = "Update an SM's name and/or time range. All timestamps are in UTC."
    )
    public SMDTO updateSM(
        @ToolParam(required = true, description = "The database ID of the SM to update")
        Long id,
        @ToolParam(required = false, description = "The new name (null to keep current)")
        String name,
        @ToolParam(required = false, description = "New start time in ISO-8601 UTC format (null to keep current)")
        String startTime,
        @ToolParam(required = false, description = "New end time in ISO-8601 UTC format (null to keep current)")
        String endTime
    ) {
        log.info("Tool invoked: updateSM(id={}, name={}, startTime={}, endTime={})", id, name, startTime, endTime);
        SM sm = timelineService.updateSM(
            id,
            name,
            startTime != null ? Instant.parse(startTime) : null,
            endTime != null ? Instant.parse(endTime) : null
        );
        log.info("updateSM updated SM: id={}, name={}", sm.getId(), sm.getName());
        return SMDTO.from(sm);
    }

    // ============ CM Update Tools ============

    @Tool(
        name = "updateCM",
        description = "Update a CM's name and/or time range. All timestamps are in UTC."
    )
    public CMDTO updateCM(
        @ToolParam(required = true, description = "The database ID of the CM to update")
        Long id,
        @ToolParam(required = false, description = "The new name (null to keep current)")
        String name,
        @ToolParam(required = false, description = "New start time in ISO-8601 UTC format (null to keep current)")
        String startTime,
        @ToolParam(required = false, description = "New end time in ISO-8601 UTC format (null to keep current)")
        String endTime
    ) {
        log.info("Tool invoked: updateCM(id={}, name={}, startTime={}, endTime={})", id, name, startTime, endTime);
        CM cm = timelineService.updateCM(
            id,
            name,
            startTime != null ? Instant.parse(startTime) : null,
            endTime != null ? Instant.parse(endTime) : null
        );
        log.info("updateCM updated CM: id={}, name={}", cm.getId(), cm.getName());
        return CMDTO.from(cm);
    }

    // ============ Delete Tools ============

    @Tool(
        name = "deleteEM",
        description = "Delete an EM and all its SMs and CMs"
    )
    public String deleteEM(
        @ToolParam(required = true, description = "The database ID of the EM to delete")
        Long id
    ) {
        log.info("Tool invoked: deleteEM(id={})", id);
        timelineService.deleteEM(id);
        log.info("deleteEM deleted EM with id={}", id);
        return "EM " + id + " and all its SMs and CMs have been deleted successfully";
    }

    @Tool(
        name = "deleteSM",
        description = "Delete an SM and all its CMs"
    )
    public String deleteSM(
        @ToolParam(required = true, description = "The database ID of the SM to delete")
        Long id
    ) {
        log.info("Tool invoked: deleteSM(id={})", id);
        timelineService.deleteSM(id);
        log.info("deleteSM deleted SM with id={}", id);
        return "SM " + id + " and all its CMs have been deleted successfully";
    }

    @Tool(
        name = "deleteCM",
        description = "Delete a CM"
    )
    public String deleteCM(
        @ToolParam(required = true, description = "The database ID of the CM to delete")
        Long id
    ) {
        log.info("Tool invoked: deleteCM(id={})", id);
        timelineService.deleteCM(id);
        log.info("deleteCM deleted CM with id={}", id);
        return "CM " + id + " has been deleted successfully";
    }

    // ============ Utility Tools ============

    @Tool(
        name = "getTimelineStats",
        description = "Get statistics about the timeline system including counts of EMs, SMs, and CMs"
    )
    public TimelineStats getTimelineStats() {
        log.info("Tool invoked: getTimelineStats");
        long emCount = timelineService.countEMs();
        long smCount = timelineService.countSMs();
        long cmCount = timelineService.countCMs();
        TimelineStats stats = new TimelineStats(emCount, smCount, cmCount);
        log.info("getTimelineStats returning: {}", stats);
        return stats;
    }

    @Tool(
        name = "getServerInfo",
        description = "Get information about the Timeline MCP server"
    )
    public ServerInfo getServerInfo() {
        log.info("Tool invoked: getServerInfo");
        return new ServerInfo(
            "timeline-mcp-server",
            "1.0.0",
            "2024-11-05",
            31,  // tool count
            12,  // resource count
            8    // prompt count
        );
    }

    // DTO records for utility tools
    public record TimelineStats(long emCount, long smCount, long cmCount) {}
    public record ServerInfo(String name, String version, String protocolVersion, int toolCount, int resourceCount, int promptCount) {}
}
