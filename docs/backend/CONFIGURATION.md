# Backend Configuration Design

## Configuration Files

- `src/main/resources/application.yml`: base settings (H2, logging, profiles).
- `src/main/resources/application-openrouter.yml`: OpenRouter profile settings.
- `src/main/resources/application-lmstudio.yml`: LMStudio profile settings.

The default profile is `openrouter`. Override with:

```bash
SPRING_PROFILES_ACTIVE=lmstudio
```

## application.yml

Key settings:

- `spring.datasource.*`: H2 in-memory configuration.
- `spring.jpa.hibernate.ddl-auto: create-drop`: schema recreated on each run.
- `spring.h2.console.enabled: true`: H2 console at `/h2-console`.
- `spring.profiles.default: openrouter`: default AI profile.
- `spring.jackson.time-zone: UTC`: consistent serialization.

## OpenRouter Profile

File: `application-openrouter.yml`

```yaml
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
    enabled: true
    referer: https://github.com/timeline-viewer
    title: Timeline Viewer
  ai:
    system-prompt-path: classpath:prompts/system-prompt-openrouter.txt
```

## LMStudio Profile

File: `application-lmstudio.yml`

```yaml
spring:
  ai:
    openai:
      api-key: "dummy"
      base-url: http://127.0.0.1:1234
      chat:
        options:
          model: ${LMSTUDIO_MODEL:liquid/lfm2.5-1.2b}
          temperature: 0.3
          max-tokens: 5000

app:
  openrouter:
    enabled: false
    referer: ""
    title: ""
  ai:
    system-prompt-path: classpath:prompts/system-prompt-lmstudio.txt
```

## Environment Variables

- `OPENAI_API_KEY`: API key for OpenRouter or other OpenAI-compatible endpoint.
- `OPENAI_BASE_URL`: Base URL for the model API (OpenRouter or internal gateway).
- `OPENAI_MODEL`: Model name (defaults to `xiaomi/mimo-v2-flash:free`).
- `LMSTUDIO_MODEL`: Model name when using the LMStudio profile.
- `SPRING_PROFILES_ACTIVE`: `openrouter` or `lmstudio`.

## OpenRouter Headers

OpenRouter requires HTTP-Referer and X-Title headers:

- `ChatClientConfiguration` installs a `RestClientCustomizer` when `app.openrouter.enabled=true`.
- Headers are set only when non-empty values are provided.

## Seed Data

`DataInitializer` is a `CommandLineRunner` that seeds data at startup with repeatable values (seed 42).

Enable it with:

```
APP_DATA_INIT_SAMPLE_DATA=true
```

or by adding:

```yaml
app:
  data:
    init-sample-data: true
```

## Timezone Handling

- `TimelineApplication` sets JVM timezone to UTC before and after context init.
- `JacksonConfig` registers JavaTimeModule, disables timestamps, and forces UTC.
- `application.yml` sets `spring.jackson.time-zone: UTC`.

## Scheduling

`@EnableScheduling` in `TimelineApplication` allows the `TimelineAIService` session cleanup to run every 5 minutes.
