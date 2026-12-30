import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

/**
 * Avatar de iniciales con matiz estable derivado del nombre: cada persona
 * conserva su color en toda la interfaz sin necesidad de imágenes.
 */
@Component({
  selector: 'app-avatar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <span
      class="avatar"
      [style.width.px]="tamano()"
      [style.height.px]="tamano()"
      [style.font-size.px]="tamano() * 0.38"
      [style.background]="fondo()"
      [style.color]="tinta()"
      aria-hidden="true"
    >
      {{ iniciales() }}
    </span>
  `,
  styles: `
    :host {
      display: inline-flex;
      line-height: 0;
      flex-shrink: 0;
    }

    .avatar {
      display: grid;
      place-items: center;
      border-radius: 50%;
      font-weight: 700;
      letter-spacing: 0.02em;
      user-select: none;
    }
  `,
})
export class Avatar {
  readonly nombre = input.required<string>();
  readonly tamano = input(30);

  protected readonly iniciales = computed(() => {
    const partes = this.nombre().trim().split(/\s+/);
    const primera = partes[0]?.[0] ?? '';
    const segunda = partes.length > 1 ? (partes[partes.length - 1][0] ?? '') : '';
    return (primera + segunda).toUpperCase();
  });

  private readonly matiz = computed(() => {
    let hash = 0;
    for (const ch of this.nombre()) {
      hash = (hash * 31 + ch.charCodeAt(0)) % 360;
    }
    return hash;
  });

  protected readonly fondo = computed(() => `hsl(${this.matiz()} 82% 92%)`);
  protected readonly tinta = computed(() => `hsl(${this.matiz()} 55% 34%)`);
}
