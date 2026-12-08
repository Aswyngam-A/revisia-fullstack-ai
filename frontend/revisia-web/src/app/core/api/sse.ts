/**
 * Reads a Server-Sent Events response body and calls onEvent(name, data) for each event.
 *
 * Why not the browser's EventSource? It cannot send an Authorization header, so it cannot carry our JWT.
 * With fetch() we get the body as a stream of bytes and parse the SSE format ourselves:
 *   event: chunk
 *   data: {"text":"..."}
 *   <empty line = end of the event>
 * Used for the teacher notifications and for the streamed explanation.
 */
export async function readSse(body: ReadableStream<Uint8Array>, onEvent: (name: string, data: string) => void) {
  const reader = body.getReader();
  const decoder = new TextDecoder(); // stream: true keeps a split multi-byte character (é, à...) for the next chunk
  let buffer = '';
  while (true) {
    const { done, value } = await reader.read();
    if (done) return;
    buffer += decoder.decode(value, { stream: true });
    // a network chunk may hold half an event or several: we cut on the blank line and keep the rest
    const events = buffer.split('\n\n');
    buffer = events.pop() ?? '';
    for (const block of events) {
      const lines = block.split('\n');
      const name = lines.find((l) => l.startsWith('event:'))?.slice(6).trim() ?? 'message';
      const data = lines.filter((l) => l.startsWith('data:')).map((l) => l.slice(5).trim()).join('\n');
      onEvent(name, data);
    }
  }
}
