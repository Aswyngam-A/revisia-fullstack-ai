import { Injector, Type } from '@angular/core';
import { createCustomElement } from '@angular/elements';
import { RvPdfDropzone } from './rv-pdf-dropzone';
import { RvQuestionCard } from './rv-question-card';
import { RvScore } from './rv-score';
import { RvStreamingText } from './rv-streaming-text';

// tag name -> Angular component. To add a web component: write it, then add one line here.
const COMPONENTS: Record<string, Type<unknown>> = {
  'rv-pdf-dropzone': RvPdfDropzone,
  'rv-question-card': RvQuestionCard,
  'rv-score': RvScore,
  'rv-streaming-text': RvStreamingText,
};

/**
 * Turns each Angular component into a Custom Element (the browser's native web component API)
 * and registers it with customElements.define. Called once at startup, see main.ts.
 */
export function registerWebComponents(injector: Injector) {
  for (const [tag, component] of Object.entries(COMPONENTS)) {
    if (!customElements.get(tag)) {
      customElements.define(tag, createCustomElement(component, { injector }));
    }
  }
}
