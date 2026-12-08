import { Component, ViewEncapsulation, computed, input } from '@angular/core';

/**
 * <rv-score score="7" max="10"></rv-score>
 * Shows a score and a bar. ShadowDom encapsulation = the component gets its own #shadow-root, so the
 * page styles cannot leak in and its styles cannot leak out: that is what makes it a real web component.
 */
@Component({
  selector: 'rv-score',
  encapsulation: ViewEncapsulation.ShadowDom,
  template: `
    <div class="score">
      <span class="value">{{ score() }}</span><span class="max"> / {{ max() }}</span>
    </div>
    <div class="bar" role="progressbar" [attr.aria-valuenow]="score()" aria-valuemin="0" [attr.aria-valuemax]="max()">
      <div class="fill" [style.width.%]="percent()"></div>
    </div>
    <div class="percent">{{ percent() }} %</div>
  `,
  styles: `
    :host { display: inline-block; font-family: Roboto, sans-serif; text-align: center; min-width: 200px;
            color: var(--mat-sys-on-surface, #1b1b1f); }
    .value { font-size: 56px; font-weight: 500; line-height: 1.1; color: var(--mat-sys-primary, #1565c0); }
    .max { font-size: 24px; color: var(--mat-sys-on-surface-variant, #666); }
    .bar { height: 12px; background: var(--mat-sys-surface-container-highest, #e0e0e0); border-radius: 6px; overflow: hidden; margin: 12px 0 6px; }
    .fill { height: 100%; background: var(--mat-sys-primary, #1565c0); border-radius: 6px; transition: width .6s ease; }
    .percent { color: var(--mat-sys-on-surface-variant, #666); font-size: 14px; }
  `,
})
export class RvScore {
  // inputs become attributes/properties of the custom element (score="7" or element.score = 7)
  score = input(0, { transform: Number });
  max = input(0, { transform: Number });

  percent = computed(() => (this.max() > 0 ? Math.round((this.score() / this.max()) * 100) : 0));
}
