# Backend Design Documentation

This folder contains detailed backend design documentation, with AI integration and live feed behavior as primary focus areas.

## Document Index

- `AI_INTEGRATION.md`: AI tool-calling architecture, session model, config extraction, and prompt rules.
- `ARCHITECTURE.md`: Backend package layout, runtime flow, and live feed SSE sequence.
- `DATA_MODEL.md`: Entity schemas, invariants, time semantics, and JPA indexes.
- `SERVICE_LAYER.md`: Business rules, validation paths, and lifecycle operations.
- `REPOSITORIES.md`: Query methods and how they support the service rules.
- `API.md`: REST endpoints (timeline, live feed, AI, MCP) and examples.
- `CONFIGURATION.md`: application.yml profiles, environment variables, timezone handling, and OpenRouter headers.
- `MCP.md`: In-process MCP server, JSON-RPC methods, tool registry, and client examples.
