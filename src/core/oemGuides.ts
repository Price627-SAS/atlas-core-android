/**
 * Atlas Core — Módulo G: Guías OEM accionables con lenguaje llano para Principiante
 * y detalle técnico opcional solo para Avanzado.
 */

export type OemId = 'honor' | 'xiaomi' | 'samsung' | 'oppo_realme_oneplus' | 'vivo_iqoo' | 'pixel' | 'motorola' | 'generic';

export type CriticalPermissionId = 'battery' | 'autostart' | 'overlay' | 'accessibility';

export interface OemPermissionGuide {
  id: CriticalPermissionId;
  titleBeginner: string;
  titleAdvanced: string;
  plainReason: string;
  steps: string[];
  manualFallback: string;
  techHint: string;
}

export interface OemGuideProfile {
  id: OemId;
  vendor: string;
  skin: string;
  beginnerSummary: string;
  guides: OemPermissionGuide[];
}

export const OEM_GUIDES: OemGuideProfile[] = [
  {
    id: 'honor',
    vendor: 'Honor',
    skin: 'MagicOS',
    beginnerSummary: 'MagicOS suele cerrar apps en segundo plano para ahorrar batería. Revisa estos 4 pasos para que Atlas Core funcione estable.',
    guides: [
      {
        id: 'battery',
        titleBeginner: 'Permitir uso sin límites de batería',
        titleAdvanced: 'Ignorar optimizaciones de batería (Doze)',
        plainReason: 'Tu teléfono puede cerrar la app para ahorrar energía; toca aquí para permitirlo.',
        steps: [
          'Abre Ajustes → Aplicaciones → Atlas Core → Batería.',
          'Desactiva «Administrar automáticamente».',
          'Activa «Ejecutar en segundo plano».',
        ],
        manualFallback: 'Si el botón no abre la pantalla exacta, busca «Inicio de aplicaciones» en Ajustes de MagicOS.',
        techHint: 'ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS · com.huawei.systemmanager/.startupmgr',
      },
      {
        id: 'autostart',
        titleBeginner: 'Permitir inicio automático',
        titleAdvanced: 'Auto-inicio y lanzamiento secundario (MagicOS)',
        plainReason: 'Sirve para que el cuidado del equipo siga funcionando tras reiniciar el teléfono.',
        steps: [
          'Abre Gestor del sistema → Inicio de aplicaciones.',
          'Busca Atlas Core y el asistente de permisos.',
          'Activa inicio automático y ejecución en segundo plano.',
        ],
        manualFallback: 'MagicOS no permite comprobar este permiso automáticamente; revísalo tú mismo en Ajustes.',
        techHint: 'Honor OEM intent blocked in some MagicOS builds; probe reports UNAVAILABLE honestly.',
      },
      {
        id: 'overlay',
        titleBeginner: 'Permitir ventana flotante encima de apps',
        titleAdvanced: 'SYSTEM_ALERT_WINDOW (HUD flotante)',
        plainReason: 'Necesario solo si quieres ver el pequeño panel flotante mientras juegas.',
        steps: [
          'Abre la lista «Mostrar sobre otras aplicaciones».',
          'Elige Atlas Core y activa el interruptor.',
        ],
        manualFallback: 'En Ajustes → Aplicaciones → Acceso especial → Mostrar sobre otras apps.',
        techHint: 'Settings.ACTION_MANAGE_OVERLAY_PERMISSION · Settings.canDrawOverlays()',
      },
      {
        id: 'accessibility',
        titleBeginner: 'Detectar cuando abres un juego',
        titleAdvanced: 'Servicio de Accesibilidad (canRetrieveWindowContent=false)',
        plainReason: 'Permite reconocer qué juego abres sin leer mensajes ni contenido de tu pantalla.',
        steps: [
          'Abre Ajustes → Accesibilidad → Aplicaciones instaladas.',
          'Activa Atlas Core solo si usas el modo automático de juegos.',
        ],
        manualFallback: 'Desactívalo en cualquier momento o usa el Modo Banco temporal.',
        techHint: 'Settings.ACTION_ACCESSIBILITY_SETTINGS · ENABLED_ACCESSIBILITY_SERVICES',
      },
    ],
  },
  {
    id: 'xiaomi',
    vendor: 'Xiaomi / Redmi / POCO',
    skin: 'HyperOS / MIUI',
    beginnerSummary: 'HyperOS pide un paso extra para mantener el asistente de permisos y evitar cierres automáticos.',
    guides: [
      {
        id: 'battery',
        titleBeginner: 'Batería sin restricciones',
        titleAdvanced: 'Sin restricciones de energía (MIUI/HyperOS)',
        plainReason: 'Tu teléfono puede cerrar la app; toca aquí para permitirlo.',
        steps: [
          'Ajustes → Aplicaciones → Gestionar aplicaciones → Atlas Core.',
          'Toca Ahorro de batería → Sin restricciones.',
        ],
        manualFallback: 'Fija también la app con candado en la vista de apps recientes.',
        techHint: 'ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS · PowerKeeper',
      },
      {
        id: 'autostart',
        titleBeginner: 'Permitir inicio automático',
        titleAdvanced: 'Inicio automático (HyperOS/MIUI)',
        plainReason: 'Evita que el sistema detenga las comprobaciones tras reiniciar.',
        steps: [
          'Ajustes → Aplicaciones → Permisos → Inicio automático en segundo plano.',
          'Activa Atlas Core.',
        ],
        manualFallback: 'Estado no verificable por API estándar de Android; se muestra como manual.',
        techHint: 'com.miui.securitycenter/.permcenter.autostart.AutoStartManagementActivity',
      },
      {
        id: 'overlay',
        titleBeginner: 'Mostrar panel flotante',
        titleAdvanced: 'SYSTEM_ALERT_WINDOW',
        plainReason: 'Permite ver el panel compacto sobre tus juegos.',
        steps: ['Ajustes → Aplicaciones → Otros permisos → Mostrar ventanas emergentes.'],
        manualFallback: 'Si HyperOS pide confirmar 10 s, acepta la advertencia estándar.',
        techHint: 'Settings.ACTION_MANAGE_OVERLAY_PERMISSION',
      },
      {
        id: 'accessibility',
        titleBeginner: 'Detectar juegos al abrirlos',
        titleAdvanced: 'Accesibilidad (solo nombre de paquete)',
        plainReason: 'Opcional para activar ajustes al iniciar un juego.',
        steps: ['Ajustes → Ajustes adicionales → Accesibilidad → Apps descargadas → Atlas Core.'],
        manualFallback: 'Se puede suspender temporalmente con Modo Banco.',
        techHint: 'Settings.ACTION_ACCESSIBILITY_SETTINGS',
      },
    ],
  },
  {
    id: 'samsung',
    vendor: 'Samsung',
    skin: 'One UI',
    beginnerSummary: 'One UI funciona muy bien; solo conviene sacar a Atlas Core de las apps suspendidas.',
    guides: [
      {
        id: 'battery',
        titleBeginner: 'Marcar batería como «No restringida»',
        titleAdvanced: 'Exclusión de suspensión One UI / Doze',
        plainReason: 'Tu teléfono puede cerrar la app; toca aquí para permitirlo.',
        steps: ['Ajustes → Aplicaciones → Atlas Core → Batería → No restringida.'],
        manualFallback: 'En Cuidado del dispositivo → Batería → Límites de uso en segundo plano.',
        techHint: 'ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS',
      },
      {
        id: 'autostart',
        titleBeginner: 'Apps que nunca se suspenden',
        titleAdvanced: 'Never sleeping apps (One UI)',
        plainReason: 'Evita que One UI duerma la app después de unos días sin abrirla.',
        steps: ['Cuidado del dispositivo → Batería → Límites de uso → Apps que nunca se suspenden → Añadir Atlas Core.'],
        manualFallback: 'One UI no expone lectura directa de esa lista.',
        techHint: 'Manual verification required (no public Android API).',
      },
      {
        id: 'overlay',
        titleBeginner: 'Permitir panel flotante',
        titleAdvanced: 'SYSTEM_ALERT_WINDOW',
        plainReason: 'Necesario únicamente para el panel flotante de juegos.',
        steps: ['Ajustes → Aplicaciones → Acceso especial → Aparecer encima.'],
        manualFallback: 'Actívalo solo cuando quieras usar el HUD.',
        techHint: 'Settings.ACTION_MANAGE_OVERLAY_PERMISSION',
      },
      {
        id: 'accessibility',
        titleBeginner: 'Detectar juegos abiertos',
        titleAdvanced: 'Servicio de Accesibilidad One UI',
        plainReason: 'Opcional; nunca lee contenido de pantalla.',
        steps: ['Ajustes → Accesibilidad → Aplicaciones instaladas → Atlas Core.'],
        manualFallback: 'Desactívalo o usa Modo Banco antes de abrir apps bancarias.',
        techHint: 'Settings.ACTION_ACCESSIBILITY_SETTINGS',
      },
    ],
  },
  {
    id: 'generic',
    vendor: 'Otro Android',
    skin: 'Estándar / OEM',
    beginnerSummary: 'Usa estos ajustes estándar de Android para evitar que el teléfono cierre Atlas Core por error.',
    guides: [
      {
        id: 'battery',
        titleBeginner: 'Batería sin restricciones',
        titleAdvanced: 'Ignorar optimizaciones de batería',
        plainReason: 'Tu teléfono puede cerrar la app; toca aquí para permitirlo.',
        steps: ['Ajustes → Aplicaciones → Atlas Core → Batería → Sin restricciones.'],
        manualFallback: 'Si tu fabricante usa un menú propio, busca «Ahorro de batería».',
        techHint: 'ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS',
      },
      {
        id: 'autostart',
        titleBeginner: 'Permitir inicio automático',
        titleAdvanced: 'Auto-inicio del fabricante',
        plainReason: 'Mantiene tus recordatorios y protecciones activas tras reiniciar.',
        steps: ['Revisa en Ajustes → Aplicaciones si tu marca tiene una opción de inicio automático.'],
        manualFallback: 'No todos los fabricantes muestran esta opción ni permiten verificarla.',
        techHint: 'OEM-specific; no universal Android intent.',
      },
      {
        id: 'overlay',
        titleBeginner: 'Mostrar panel flotante',
        titleAdvanced: 'SYSTEM_ALERT_WINDOW',
        plainReason: 'Solo si quieres ver el HUD sobre tus juegos.',
        steps: ['Ajustes → Aplicaciones → Acceso especial → Mostrar sobre otras apps.'],
        manualFallback: 'Puedes usar Atlas Core sin activar este permiso.',
        techHint: 'Settings.ACTION_MANAGE_OVERLAY_PERMISSION',
      },
      {
        id: 'accessibility',
        titleBeginner: 'Detectar juegos al abrirlos',
        titleAdvanced: 'Accesibilidad (sin leer pantalla)',
        plainReason: 'Opcional para cambiar de perfil al abrir un juego.',
        steps: ['Ajustes → Accesibilidad → Atlas Core.'],
        manualFallback: 'Puedes suspenderlo cuando quieras con Modo Banco.',
        techHint: 'Settings.ACTION_ACCESSIBILITY_SETTINGS',
      },
    ],
  },
];

export function getOemGuide(id: OemId): OemGuideProfile {
  return OEM_GUIDES.find((g) => g.id === id) ?? OEM_GUIDES[OEM_GUIDES.length - 1];
}
