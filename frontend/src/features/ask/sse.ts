/**
 * A small parser for server-sent events (WHATWG HTML §9.2), for fetch() streams.
 * EventSource cannot POST or send an Authorization header, and it reconnects on its own,
 * which for /api/ask would ask the same question twice; so the app reads the stream itself.
 */

export interface SseEvent {
  readonly event: string
  readonly data: string
}

export interface SseParser {
  /** Feeds decoded text; may hold back an incomplete line until the next call. */
  push(text: string): void
  /** The stream ended: an event without its closing blank line is dropped, as the spec says. */
  end(): void
}

export function createSseParser(onEvent: (event: SseEvent) => void): SseParser {
  let buffer = ''
  let eventName = ''
  let data: string[] = []

  const dispatch = () => {
    if (data.length > 0) {
      onEvent({ event: eventName || 'message', data: data.join('\n') })
    }
    eventName = ''
    data = []
  }

  const processLine = (line: string) => {
    if (line === '') {
      dispatch()
      return
    }
    if (line.startsWith(':')) return // comment, e.g. a keep-alive
    const colon = line.indexOf(':')
    const field = colon === -1 ? line : line.slice(0, colon)
    let value = colon === -1 ? '' : line.slice(colon + 1)
    if (value.startsWith(' ')) value = value.slice(1)
    if (field === 'event') eventName = value
    else if (field === 'data') data.push(value)
    // "id" and "retry" are for reconnecting, which this client never does.
  }

  return {
    push(text) {
      buffer += text
      for (;;) {
        const match = /\r\n|\r|\n/.exec(buffer)
        if (!match) break
        // A lone \r at the very end may be the first half of \r\n: wait for more text.
        if (match[0] === '\r' && match.index === buffer.length - 1) break
        processLine(buffer.slice(0, match.index))
        buffer = buffer.slice(match.index + match[0].length)
      }
    },
    end() {
      // The stream is over, so a held-back \r can only be a line ending.
      if (buffer.endsWith('\r')) processLine(buffer.slice(0, -1))
      buffer = ''
      eventName = ''
      data = []
    },
  }
}

/** Reads a fetch() body to the end, calling onEvent for each event. */
export async function readSse(
  body: ReadableStream<Uint8Array>,
  onEvent: (event: SseEvent) => void,
): Promise<void> {
  const parser = createSseParser(onEvent)
  const decoder = new TextDecoder()
  const reader = body.getReader()
  try {
    for (;;) {
      const { done, value } = await reader.read()
      if (done) break
      parser.push(decoder.decode(value, { stream: true }))
    }
    parser.push(decoder.decode())
    parser.end()
  } finally {
    reader.releaseLock()
  }
}
