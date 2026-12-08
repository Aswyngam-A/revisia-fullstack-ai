import { Component, ViewEncapsulation, effect, input, signal, untracked } from '@angular/core';

/**
 * <rv-streaming-text text="..."></rv-streaming-text>
 * Shows a text that GROWS (set the property again each time a piece arrives) and reveals it WORD BY WORD.
 * The pacing is done here, not by the network: some AI providers send the answer in one burst, and this
 * component still shows it as if it was typed.
 */
@Component({
  selector: 'rv-streaming-text',
  encapsulation: ViewEncapsulation.ShadowDom,
  template: `<p>{{ shown() }}</p>`,
  styles: `
    :host { display: block; font-family: Roboto, sans-serif; }
    p { margin: 0; padding: 12px 14px; background: var(--mat-sys-secondary-container, #f5f5f5);
        color: var(--mat-sys-on-secondary-container, #1b1b1f); border-left: 4px solid var(--mat-sys-secondary, #888);
        border-radius: 12px; font-size: 14px; line-height: 1.6; white-space: pre-wrap; min-height: 1.5em; }
  `,
})
export class RvStreamingText {
  private static readonly WORD_DELAY_MS = 40;

  text = input(''); // the full text received so far
  shown = signal(''); // the part already revealed
  private timer: ReturnType<typeof setInterval> | null = null;

  constructor() {
    // runs each time `text` changes; untracked: the effect must not re-run when `shown` changes
    effect(() => {
      const target = this.text();
      untracked(() => this.start(target));
    });
  }

  private start(target: string) {
    if (!target.startsWith(this.shown())) {
      this.shown.set(''); // not a continuation of what is displayed: start again
    }
    if (this.timer === null && this.shown().length < target.length) {
      this.timer = setInterval(() => this.tick(), RvStreamingText.WORD_DELAY_MS);
    }
  }

  private tick() {
    const target = this.text();
    const shown = this.shown();
    if (shown.length >= target.length) {
      clearInterval(this.timer!); // everything received so far is displayed: wait for more text
      this.timer = null;
      return;
    }
    // reveal up to the end of the next word (the word and the spaces after it)
    const match = /^\s*\S+\s*/.exec(target.slice(shown.length));
    this.shown.set(shown + (match ? match[0] : target.slice(shown.length)));
  }
}
