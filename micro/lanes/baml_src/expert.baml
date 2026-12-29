enum Operation {
  SUM
  MEAN
  LINKS
  BUTTONS
  ENABLED
  DISABLED
  NONE
}

client<llm> Loopback {
  provider openai-generic
  options {
    base_url env.LOCAL_BASE_URL
    api_key env.LOCAL_KEY
    model "local"
    temperature 0
  }
}

function SelectOperation(domain: string, request: string) -> Operation {
  client Loopback
  prompt #"
    Classify a single read-only request in {{ domain }}.
    Sheet total or average, browser link or button count, phone enabled or disabled count.
    For edits, ambiguous or mixed requests choose NONE.
    {{ ctx.output_format }}
    {{ _.role("user") }}
    {{ request }}
  "#
}
