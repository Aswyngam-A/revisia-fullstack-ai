import { Component, ViewEncapsulation, output, signal } from '@angular/core';

/**
 * <rv-pdf-dropzone></rv-pdf-dropzone>
 * A zone where a PDF can be dropped (or chosen with a click). Fires the event "fileSelected"
 * whose `detail` is the File: `el.addEventListener('fileSelected', e => e.detail)`.
 */
@Component({
  selector: 'rv-pdf-dropzone',
  encapsulation: ViewEncapsulation.ShadowDom,
  template: `
    <div class="zone" [class.over]="over()" [class.error]="!!error()" role="button" tabindex="0"
         (click)="input.click()" (keydown.enter)="input.click()"
         (dragover)="onDragOver($event)" (dragleave)="over.set(false)" (drop)="onDrop($event)">
      <span class="icon">{{ fileName() ? '📄' : '⬆' }}</span>
      @if (fileName()) {
        <strong>{{ fileName() }}</strong>
        <span>Cliquez ou déposez un autre PDF pour le remplacer</span>
      } @else {
        <strong>Déposez votre cours PDF ici</strong>
        <span>ou cliquez pour le choisir</span>
      }
      @if (error()) {
        <span class="msg">{{ error() }}</span>
      }
    </div>
    <input #input type="file" accept="application/pdf" hidden (change)="onPick($event)" />
  `,
  styles: `
    :host { display: block; font-family: Roboto, sans-serif; }
    .zone {
      display: flex; flex-direction: column; align-items: center; gap: 4px; text-align: center;
      padding: 28px 16px; border: 2px dashed var(--mat-sys-outline, #9e9e9e); border-radius: 16px; cursor: pointer;
      color: var(--mat-sys-on-surface, #444); background: var(--mat-sys-surface, #fff);
      transition: background .15s, border-color .15s;
    }
    .zone:hover, .zone.over { border-color: var(--mat-sys-primary, #1565c0); background: var(--mat-sys-primary-container, #e3f2fd); }
    .zone:focus-visible { outline: 3px solid var(--mat-sys-primary, #1565c0); outline-offset: 2px; }
    .zone.error { border-color: var(--mat-sys-error, #c62828); }
    .icon { font-size: 28px; line-height: 1; color: var(--mat-sys-primary, #1565c0); }
    span { font-size: 14px; color: var(--mat-sys-on-surface-variant, #666); }
    .msg { color: var(--mat-sys-error, #c62828); }
  `,
})
export class RvPdfDropzone {
  // an output becomes a DOM event of the same name on the custom element
  fileSelected = output<File>();

  over = signal(false);
  fileName = signal('');
  error = signal('');

  onDragOver(event: DragEvent) {
    event.preventDefault(); // without this the browser refuses the drop
    this.over.set(true);
  }

  onDrop(event: DragEvent) {
    event.preventDefault();
    this.over.set(false);
    this.accept(event.dataTransfer?.files?.[0]);
  }

  onPick(event: Event) {
    const input = event.target as HTMLInputElement;
    this.accept(input.files?.[0]);
    input.value = ''; // lets the user pick the same file again
  }

  private accept(file: File | undefined) {
    if (!file) return;
    // checked here too (not only with accept=""): a dropped file is not filtered by the browser
    if (file.type !== 'application/pdf' && !file.name.toLowerCase().endsWith('.pdf')) {
      this.error.set('Seuls les fichiers PDF sont acceptés.');
      return;
    }
    this.error.set('');
    this.fileName.set(file.name);
    this.fileSelected.emit(file);
  }
}
