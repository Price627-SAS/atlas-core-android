/**
 * Atlas Core — Módulo H: Estado honesto de Dhizuku en espejo web.
 * En navegador NUNCA finge estar conectado; solo muestra «Solo en Android»,
 * explica la diferencia entre Shizuku y Dhizuku en lenguaje llano y ofrece la guía de instalación.
 */

export type DhizukuStateKind =
  | 'ONLY_ANDROID'
  | 'NOT_INSTALLED'
  | 'INSTALLED_INACTIVE'
  | 'ACTIVE_NO_PERMISSION'
  | 'ACTIVE_READY'
  | 'ERROR';

export interface DhizukuStatusModel {
  kind: DhizukuStateKind;
  labelBeginner: string;
  labelAdvanced: string;
  detail: string;
  isConnected: boolean;
}

export function getWebDhizukuStatus(): DhizukuStatusModel {
  return {
    kind: 'ONLY_ANDROID',
    labelBeginner: 'Solo en Android',
    labelAdvanced: 'Solo en Android (requiere IPC / ContentProvider)',
    detail: 'En el navegador no es posible detectar ni conectar con Dhizuku. En la app Android se comprueba su instalación, servicio activo y permiso real.',
    isConnected: false,
  };
}

export function explainActivePrivilegeBridge(
  shizukuActive: boolean,
  dhizukuActive: boolean,
  isBeginner: boolean,
): string {
  if (shizukuActive && dhizukuActive) {
    return isBeginner
      ? 'Tienes dos asistentes listos. Atlas Core prioriza el primero para cambios de sistema y deja el segundo como respaldo.'
      : 'Shizuku (UID 2000) y Dhizuku (DeviceOwner IPC) activos; Shizuku es la vía primaria y Dhizuku queda disponible como vía separada.';
  }
  if (shizukuActive) {
    return isBeginner
      ? 'Vía activa: Asistente principal (Shizuku). Permite ajustar animaciones, ahorro y mantenimiento sin root.'
      : 'Vía activa: Shizuku (UID 2000). Dhizuku permanece separado e inactivo.';
  }
  if (dhizukuActive) {
    return isBeginner
      ? 'Vía activa: Asistente secundario (Dhizuku). Sirve para funciones de protección de apps.'
      : 'Vía activa: Dhizuku (API/IPC propietario de dispositivo). Shizuku no está conectado.';
  }
  return isBeginner
    ? 'Ningún asistente está conectado ahora. Atlas Core funciona en modo de solo lectura y no inventa cambios.'
    : 'Sin vía privilegiada activa (solo lectura). Activa Shizuku o Dhizuku en Android para ejecutar acciones reales.';
}

export const DHIZUKU_GUIDE_STEPS: string[] = [
  'Instala Dhizuku únicamente desde su repositorio oficial en GitHub o fuente de confianza.',
  'Actívalo siguiendo sus pasos de propietario de dispositivo (suele requerir quitar cuentas temporalmente o usar ADB una sola vez).',
  'Vuelve a Atlas Core → Sistema → Permisos y pulsa «Comprobar Dhizuku» y «Solicitar permiso».',
  'Nota honesta: no todos los fabricantes (especialmente algunos Honor/Xiaomi) permiten activarlo junto con perfiles de trabajo.',
];
