import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Bloque de carga. El pulso respeta prefers-reduced-motion (regla global). */
@Component({
  selector: 'app-skeleton',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span class="skel" [style.width]="ancho()" [style.height]="alto()"></span>`,
  styles: `
    :host {
      display: block;
      line-height: 0;
    }

    .skel {
      display: inline-block;
      width: 100%;
      background: var(--ink-100);
      border-radius: var(--radius-1);
      animation: pulso 1.4s ease-in-out infinite;
    }

    @keyframes pulso {
      0%,
      100% {
        opacity: 1;
      }
      50% {
        opacity: 0.55;
      }
    }
  `,
})
export class Skeleton {
  readonly ancho = input('100%');
  readonly alto = input('14px');
}
