import { Pipe, PipeTransform } from '@angular/core';

/** Presenta el año de un proyecto sin exponer su identificador técnico. */
@Pipe({
  name: 'anoProyecto',
  standalone: true,
})
export class AnoProyectoPipe implements PipeTransform {
  transform(valor: number | string | null | undefined): string {
    if (typeof valor === 'number') {
      return Number.isInteger(valor) && valor >= 1900 && valor <= 2099 ? String(valor) : '';
    }

    if (!valor) {
      return '';
    }

    return valor.match(/(?:^|\D)((?:19|20)\d{2})(?:\D|$)/)?.[1] ?? '';
  }
}
