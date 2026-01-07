# Backend Configuration Design

## application.yml

File: `src/main/resources/application.yml`

Key settings:

- `spring.datasource.*`: H2 in-memory configuration.
- `spring.jpa.hibernate.ddl-auto: create-drop`: schema recreated on each run.
- `spring.h2.console.enabled: true`: H2 console at `/h2-console`.
- `spring.ai.openai.*`: model configuration for Spring AI OpenAI starter.
- `app.openrouter.*`: default headers for OpenRouter requests.

Example:

```
spring:
  ai:
    openai:
      api-key: ${OPENAI_API_KEY:your-api-key-here}
      base-url: ${OPENAI_BASE_URL:https://openrouter.ai/api}
      chat:
        options:
          model: ${OPENAI_MODEL:xiaomi/mimo-v2-flash:free}
          temperature: 0.3
          max-tokens: 5000

app:
  openrouter:
    referer: https://github.com/timeline-viewer
    title: Timeline Viewer
```

## Environment Variables

- `OPENAI_API_KEY`: API key for the OpenAI-compatible endpoint.
- `OPENAI_BASE_URL`: Base URL for the model API (OpenRouter or internal gateway).
- `OPENAI_MODEL`: Model name (defaults to `xiaomi/mimo-v2-flash:free`).

## OpenRouter Headers

There are two integrations to supply headers:

- `ChatClientConfiguration` uses `RestClientCustomizer` to add `HTTP-Referer` and `X-Title` from `app.openrouter.*`.
- `RestClientConfig` installs `OpenRouterHeaderInterceptor` for `RestTemplate` clients with fixed header values.

Spring AI uses `RestClient` internally, so `ChatClientConfiguration` is the primary path.

## Timezone Handling

- `TimelineApplication` sets JVM timezone to UTC before and after context init.
- `JacksonConfig` registers JavaTimeModule, disables timestamps, and forces UTC.
- `application.yml` sets `spring.jackson.time-zone: UTC`.

## Scheduling

`@EnableScheduling` in `TimelineApplication` allows the `TimelineAIService` session cleanup to run every 5 minutes.

## Seed Data

`DataInitializer` is a `CommandLineRunner` that seeds data at startup with repeatable random values (seed 42).
