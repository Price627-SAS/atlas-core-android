/**
 * Banco local de frases diarias, consejos y datos curiosos en español simple (Fase 8).
 * Sin red ni servicios externos; desactivable desde Ajustes.
 */

export type DailyPhraseKind = 'frase' | 'consejo' | 'dato';

export interface DailyPhraseItem {
  id: string;
  kind: DailyPhraseKind;
  kindLabel: string;
  text: string;
}

export const DAILY_PHRASES: readonly DailyPhraseItem[] = [
  { id: 'f1', kind: 'frase', kindLabel: 'Frase', text: 'Un teléfono ordenado responde mejor y te distrae menos.' },
  { id: 'f2', kind: 'frase', kindLabel: 'Frase', text: 'La mejor optimización es la que puedes deshacer en un toque.' },
  { id: 'f3', kind: 'frase', kindLabel: 'Frase', text: 'Menos ruido en segundo plano significa más batería para lo que importa.' },
  { id: 'f4', kind: 'frase', kindLabel: 'Frase', text: 'Cada pequeño ajuste suma cuando está medido con honestidad.' },
  { id: 'f5', kind: 'frase', kindLabel: 'Frase', text: 'Tu dispositivo trabaja para ti, no al revés.' },
  { id: 'f6', kind: 'frase', kindLabel: 'Frase', text: 'Mantener calma térmica alarga la vida de tu batería.' },
  { id: 'f7', kind: 'frase', kindLabel: 'Frase', text: 'La simplicidad también es velocidad.' },
  { id: 'f8', kind: 'frase', kindLabel: 'Frase', text: 'Primero revisa, después decide: siempre tienes el control.' },
  { id: 'c1', kind: 'consejo', kindLabel: 'Consejo', text: 'Si tu pantalla baja a 60 Hz al estar quieto, suele ser ahorro automático del sistema.' },
  { id: 'c2', kind: 'consejo', kindLabel: 'Consejo', text: 'Revisa la papelera antes de vaciarla: siempre puedes restaurar un archivo por error.' },
  { id: 'c3', kind: 'consejo', kindLabel: 'Consejo', text: 'En juegos largos, bajar un poco el brillo evita que el teléfono se caliente rápido.' },
  { id: 'c4', kind: 'consejo', kindLabel: 'Consejo', text: 'Usa el modo «Sin restricciones» en batería para evitar que el sistema cierre tus perfiles.' },
  { id: 'c5', kind: 'consejo', kindLabel: 'Consejo', text: 'Antes de un cambio fuerte en pantalla, recuerda que puedes pulsar «Restaurar anterior».' },
  { id: 'c6', kind: 'consejo', kindLabel: 'Consejo', text: 'El HUD en modo píldora mínima ocupa casi nada y se pega solo al borde con imán.' },
  { id: 'c7', kind: 'consejo', kindLabel: 'Consejo', text: 'Mantén al menos un 15 % de espacio libre para que las apps abran con soltura.' },
  { id: 'c8', kind: 'consejo', kindLabel: 'Consejo', text: 'En modo Principiante todo el diario se muestra en palabras claras, sin códigos técnicos.' },
  { id: 'd1', kind: 'dato', kindLabel: 'Dato curioso', text: 'Las pantallas AMOLED apagan por completo los píxeles negros y consumen menos energía.' },
  { id: 'd2', kind: 'dato', kindLabel: 'Dato curioso', text: 'Cerrar apps una y otra vez no siempre ahorra batería: Android gestiona muchas en pausa.' },
  { id: 'd3', kind: 'dato', kindLabel: 'Dato curioso', text: 'Un grado menos de temperatura en carga rápida ayuda a cuidar la salud de la batería.' },
  { id: 'd4', kind: 'dato', kindLabel: 'Dato curioso', text: 'Los iconos con variantes permiten cambiar el aspecto del lanzador sin reinstalar nada.' },
  { id: 'd5', kind: 'dato', kindLabel: 'Dato curioso', text: 'La escala de animaciones cambia cómo sientes la fluidez aunque el procesador sea el mismo.' },
  { id: 'd6', kind: 'dato', kindLabel: 'Dato curioso', text: 'Mover el HUD unos píxeles de vez en cuando ayuda a evitar marcas fijas en pantallas OLED.' },
  { id: 'd7', kind: 'dato', kindLabel: 'Dato curioso', text: 'Las carpetas protegidas de Android existen para evitar que una app borre datos de otra.' },
  { id: 'd8', kind: 'dato', kindLabel: 'Dato curioso', text: 'En pantallas modernas, 120 Hz dibuja el doble de cuadros por segundo que 60 Hz.' },
];

export function getDaySeed(date: Date = new Date()): number {
  return date.getFullYear() * 10000 + (date.getMonth() + 1) * 100 + date.getDate();
}

export function pickDailyPhrase(routeKey: string, daySeed: number = getDaySeed()): DailyPhraseItem {
  let hash = daySeed;
  for (let i = 0; i < routeKey.length; i += 1) {
    hash = (hash * 31 + routeKey.charCodeAt(i)) | 0;
  }
  const idx = Math.abs(hash) % DAILY_PHRASES.length;
  return DAILY_PHRASES[idx];
}

export function pickNextRandomPhrase(currentId?: string): DailyPhraseItem {
  const candidates = DAILY_PHRASES.filter((item) => item.id !== currentId);
  const pool = candidates.length > 0 ? candidates : DAILY_PHRASES;
  return pool[Math.floor(Math.random() * pool.length)];
}
