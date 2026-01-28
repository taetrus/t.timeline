# Timeline Viewer Documentation

This directory contains detailed documentation for the Timeline Viewer application.

## Documentation Index

| Document | Description |
|----------|-------------|
| [LIVE_TIMELINE_GENERATION.md](./LIVE_TIMELINE_GENERATION.md) | Comprehensive documentation for the real-time timeline generation system |
| [MCP_INTEGRATION.md](./MCP_INTEGRATION.md) | Model Context Protocol server integration and AI tool calling |
| [FOR[kerem].md](./FOR[kerem].md) | Plain-language project explanation with lessons learned |

## Quick Links

### Live Timeline Generation
- [Architecture Overview](./LIVE_TIMELINE_GENERATION.md#architecture-overview)
- [Generation Flow](./LIVE_TIMELINE_GENERATION.md#generation-flow)
- [SSE Streaming](./LIVE_TIMELINE_GENERATION.md#sse-real-time-streaming)
- [PlantUML Diagrams](./LIVE_TIMELINE_GENERATION.md#plantuml-diagrams)

### MCP Integration
- [Tool Calling System](./MCP_INTEGRATION.md#tool-calling-system)
- [Session Management](./MCP_INTEGRATION.md#session-management)
- [OpenRouter Integration](./MCP_INTEGRATION.md#openrouter-integration)
- [PlantUML Diagrams](./MCP_INTEGRATION.md#plantuml-diagrams)

---

## PlantUML Diagrams

Both documentation files include PlantUML diagrams. To render them:

### Option 1: Online PlantUML Server

Copy the diagram code (between `@startuml` and `@enduml`) and paste it at:
- https://www.plantuml.com/plantuml/uml

### Option 2: VS Code Extension

Install the "PlantUML" extension by jebbs:
1. Open Extensions (Ctrl+Shift+X)
2. Search "PlantUML"
3. Install "PlantUML" by jebbs
4. Open a `.puml` file or markdown with PlantUML code
5. Press Alt+D to preview

### Option 3: IntelliJ IDEA

1. Install the PlantUML Integration plugin
2. Create a `.puml` file
3. Right-click → Preview

### Option 4: Export to Images

Use PlantUML CLI:
```bash
# Install (macOS)
brew install plantuml

# Generate PNG
plantuml diagram.puml

# Generate SVG
plantuml -tsvg diagram.puml
```

---

## Diagram Summary

### Live Timeline Generation Diagrams

| Diagram | Type | Description |
|---------|------|-------------|
| `live_generation_sequence` | Sequence | Complete flow from start to event broadcast |
| `generation_context_state` | State | Generation context lifecycle states |
| `live_generation_components` | Component | System component relationships |
| `frontend_event_handling` | Activity | Frontend event processing flow |

### MCP Integration Diagrams

| Diagram | Type | Description |
|---------|------|-------------|
| `mcp_chat_flow` | Sequence | Complete chat flow with tool calling |
| `mcp_protocol_flow` | Sequence | MCP protocol message exchange |
| `mcp_components` | Component | MCP integration architecture |
| `tool_resolution` | Activity | Tool resolution and execution |
| `session_lifecycle` | State | Chat session states |
| `mcp_classes` | Class | Core MCP classes |

---

## Related Documentation

See also the root-level documentation:

| Document | Description |
|----------|-------------|
| [../CLAUDE.md](../CLAUDE.md) | AI assistant guide and project overview |
| [../README.md](../README.md) | Project README |
| [../QUICKSTART.md](../QUICKSTART.md) | Quick start guide |
| [../AI_FUNCTION_CALLING.md](../AI_FUNCTION_CALLING.md) | AI function calling details |
| [../AI_INTEGRATION_GUIDE.md](../AI_INTEGRATION_GUIDE.md) | AI integration architecture |

---

**Last Updated:** 2026-01-27
