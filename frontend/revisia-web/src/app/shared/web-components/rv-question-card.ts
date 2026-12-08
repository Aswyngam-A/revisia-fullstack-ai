import { Component, ViewEncapsulation, computed, input, linkedSignal, output } from '@angular/core';

export interface CardChoice {
  id: string | number;
  text: string;
  correct?: boolean | null; // only known to the teacher (mode "review")
}

export interface CardQuestion {
  id: string | number;
  text: string;
  explanation?: string | null;
  choices: CardChoice[];
}

export type CardMode = 'answer' | 'review' | 'result';

/**
 * <rv-question-card> shows one question in three ways (property `mode`):
 *  - "answer": the student picks a choice -> event "choiceSelected" with detail { questionId, choiceId }
 *  - "review": the teacher sees the correct choice and the explanation (choice.correct must be set)
 *  - "result": after grading, shows the student's choice against the correct one (chosenChoiceId, correctChoiceId)
 * `question` is an object: set it as a property (el.question = {...}), not as an attribute.
 */
@Component({
  selector: 'rv-question-card',
  encapsulation: ViewEncapsulation.ShadowDom,
  template: `
    @if (question(); as q) {
      <div class="card" [class.right]="mode() === 'result' && isRight()" [class.wrong]="mode() === 'result' && !isRight()">
        <div class="title">
          @if (index() > 0) {
            <span class="num">Question {{ index() }}</span>
          }
          @if (mode() === 'result') {
            <span class="verdict">{{ isRight() ? 'Correct' : chosen() === null ? 'Sans réponse' : 'Incorrect' }}</span>
          }
        </div>
        <p class="text">{{ q.text }}</p>

        <div class="choices">
          @for (c of q.choices; track c.id) {
            @if (mode() === 'answer') {
              <label class="choice" [class.picked]="isChosen(c)">
                <input type="radio" [name]="'q' + q.id" [checked]="isChosen(c)" (change)="pick(q, c)" />
                <span>{{ c.text }}</span>
              </label>
            } @else {
              <div class="choice" [class.good]="isCorrect(c)" [class.bad]="mode() === 'result' && isChosen(c) && !isCorrect(c)">
                <span class="mark">{{ isCorrect(c) ? '✓' : mode() === 'result' && isChosen(c) ? '✗' : '' }}</span>
                <span>{{ c.text }}</span>
                @if (mode() === 'result' && isChosen(c)) {
                  <em>(votre réponse)</em>
                }
              </div>
            }
          }
        </div>

        @if (mode() !== 'answer' && q.explanation) {
          <p class="explanation"><strong>Explication :</strong> {{ q.explanation }}</p>
        }
      </div>
    }
  `,
  styles: `
    /* The page theme reaches into the shadow DOM through CSS variables (they inherit); the value after
       the comma is the fallback, so the component also works alone on a page without the theme. */
    :host { display: block; font-family: Roboto, sans-serif; color: var(--mat-sys-on-surface, #1b1b1f); }
    .card { border: 1px solid var(--mat-sys-outline-variant, #c4c7c5); border-radius: 16px; padding: 20px;
            background: var(--mat-sys-surface, #fff); }
    .card.right { border-color: #2e7d32; border-width: 2px; }
    .card.wrong { border-color: var(--mat-sys-error, #c62828); border-width: 2px; }
    .title { display: flex; justify-content: space-between; align-items: center; font-size: 13px; letter-spacing: .04em;
             text-transform: uppercase; color: var(--mat-sys-on-surface-variant, #666); }
    .verdict { font-weight: 500; padding: 2px 10px; border-radius: 999px; text-transform: none; letter-spacing: 0; }
    .right .verdict { color: #1b5e20; background: #c8e6c9; }
    .wrong .verdict { color: var(--mat-sys-on-error-container, #8c1d18); background: var(--mat-sys-error-container, #f9dedc); }
    .text { font-size: 18px; font-weight: 500; line-height: 1.4; margin: 10px 0 16px; }
    .choices { display: flex; flex-direction: column; gap: 10px; }
    .choice { display: flex; align-items: center; gap: 12px; padding: 12px 14px; border: 1px solid var(--mat-sys-outline-variant, #c4c7c5);
              border-radius: 12px; transition: background .15s, border-color .15s; }
    label.choice { cursor: pointer; }
    label.choice:hover { background: var(--mat-sys-surface-container, #f0f0f0); }
    label.choice input { accent-color: var(--mat-sys-primary, #1565c0); width: 18px; height: 18px; margin: 0; }
    .choice.picked { border-color: var(--mat-sys-primary, #1565c0); background: var(--mat-sys-primary-container, #e3f2fd);
                     color: var(--mat-sys-on-primary-container, inherit); }
    .choice.good { border-color: #2e7d32; background: #e8f5e9; color: #1b3d1e; }
    .choice.bad { border-color: var(--mat-sys-error, #c62828); background: var(--mat-sys-error-container, #ffebee); color: var(--mat-sys-on-error-container, #410e0b); }
    .mark { width: 18px; font-weight: 700; text-align: center; }
    .good .mark { color: #2e7d32; }
    .bad .mark { color: var(--mat-sys-error, #c62828); }
    em { margin-left: auto; font-size: 13px; opacity: .75; }
    .explanation { margin: 16px 0 0; padding: 12px 14px; background: var(--mat-sys-surface-container, #f5f5f5); border-radius: 12px;
                   font-size: 14px; line-height: 1.5; }
  `,
})
export class RvQuestionCard {
  question = input<CardQuestion | null>(null);
  mode = input<CardMode>('answer');
  index = input(0, { transform: Number }); // question number shown in the title (0 = hidden)
  chosenChoiceId = input<string | number | null>(null);
  correctChoiceId = input<string | number | null>(null);

  // output = DOM event "choiceSelected" (value in event.detail)
  choiceSelected = output<{ questionId: string; choiceId: string }>();

  // the student's pick: starts from the chosenChoiceId input, then follows the clicks
  chosen = linkedSignal<string | null>(() => this.toKey(this.chosenChoiceId()));

  // ids are compared as text: GraphQL ids are strings, gRPC/REST ids are numbers
  private correctKey = computed(() => this.toKey(this.correctChoiceId()));

  isChosen = (c: CardChoice) => this.chosen() === String(c.id);

  isCorrect = (c: CardChoice) =>
    this.mode() === 'review' ? c.correct === true : this.correctKey() === String(c.id);

  isRight = () => this.chosen() !== null && this.chosen() === this.correctKey();

  pick(q: CardQuestion, c: CardChoice) {
    this.chosen.set(String(c.id));
    this.choiceSelected.emit({ questionId: String(q.id), choiceId: String(c.id) });
  }

  private toKey(id: string | number | null): string | null {
    return id === null || id === undefined ? null : String(id);
  }
}
