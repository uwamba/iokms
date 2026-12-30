import { describe, expect, it } from 'vitest'

import { createSseParser, readSse, type SseEvent } from './sse'

function parse(chunks: string[]): SseEvent[] {
  const events: SseEvent[] = []
  const parser = createSseParser((event) => events.push(event))
  chunks.forEach((chunk) => {
    parser.push(chunk)
  })
  parser.end()
  return events
}

describe('createSseParser', () => {
  it('reads named events and their data', () => {
    expect(parse(['event: token\ndata: {"text":"Hi"}\n\n'])).toEqual([
      { event: 'token', data: '{"text":"Hi"}' },
    ])
  })

  it('joins several data lines with a newline and defaults the name to "message"', () => {
    expect(parse(['data: a\ndata: b\n\n'])).toEqual([{ event: 'message', data: 'a\nb' }])
  })

  it('handles an event split anywhere across network chunks', () => {
    const text = 'event: sources\ndata: {"passages":[]}\n\nevent: done\ndata: {}\n\n'
    for (let cut = 1; cut < text.length; cut++) {
      expect(parse([text.slice(0, cut), text.slice(cut)])).toEqual([
        { event: 'sources', data: '{"passages":[]}' },
        { event: 'done', data: '{}' },
      ])
    }
  })

  it('accepts CRLF and CR line endings, also when \\r\\n is split', () => {
    expect(parse(['event: a\r\ndata: 1\r', '\n\r\n'])).toEqual([{ event: 'a', data: '1' }])
    expect(parse(['event: b\rdata: 2\r\r'])).toEqual([{ event: 'b', data: '2' }])
  })

  it('ignores comments, unknown fields, id and retry', () => {
    expect(parse([': keep-alive\n\nid: 7\nretry: 100\nfoo: bar\ndata: x\n\n'])).toEqual([
      { event: 'message', data: 'x' },
    ])
  })

  it('keeps a value without the optional space, and a field without a colon', () => {
    expect(parse(['data:no-space\ndata\n\n'])).toEqual([{ event: 'message', data: 'no-space\n' }])
  })

  it('sends no event for a block without data, and drops an unfinished last event', () => {
    expect(parse(['event: lonely\n\n', 'data: never ended'])).toEqual([])
  })
})

describe('readSse', () => {
  it('reads a byte stream, including a multi-byte character split between chunks', async () => {
    const bytes = new TextEncoder().encode('data: Murakoze ✓\n\n')
    const cut = bytes.length - 4 // inside the 3-byte "✓"
    const body = new ReadableStream<Uint8Array>({
      start(controller) {
        controller.enqueue(bytes.slice(0, cut))
        controller.enqueue(bytes.slice(cut))
        controller.close()
      },
    })
    const events: SseEvent[] = []
    await readSse(body, (event) => events.push(event))
    expect(events).toEqual([{ event: 'message', data: 'Murakoze ✓' }])
  })
})
