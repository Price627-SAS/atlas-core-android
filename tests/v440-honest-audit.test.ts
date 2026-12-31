import assert from 'node:assert/strict';
import fs from 'node:fs';
import test from 'node:test';
import { createInitialState } from '../src/core/defaults.ts';
import { isSecondaryRoute, normalizeRoute } from '../src/core/navigation.ts';

test('v4.4.0 audit: initial web state has zero seeded installed games, DNS filter, or journal entries', () => {
  const initial = createInitialState();
  assert.equal(initial.journal.length, 0, 'Journal must start empty');
  assert.equal(
    initial.games.filter((g) => g.installed).length,
    0,
    'Web preview cannot detect installed games — all DEFAULT_GAMES must start installed: false',
  );
  assert.equal(initial.settings.privateDnsProtected, false, 'DNS filter must not start marked active');
  assert.equal(initial.settings.privateDnsHost, '', 'DNS host must start empty');
  assert.equal(initial.telemetry.ramUsedGb, null);
  assert.equal(initial.telemetry.storageUsedGb, null);
  assert.equal(initial.telemetry.tempC, null);
  assert.equal(initial.telemetry.batteryPct, null);
});

test('v4.4.0 audit: InicioView never disguises browser estimates or seeded states as real phone data', () => {
  const src = fs.readFileSync('src/components/InicioView.tsx', 'utf8');
  assert.doesNotMatch(src, /~?\$\{state\.telemetry\.ramTotalGb\}\s*GB/);
  assert.doesNotMatch(src, /GB libres/);
  assert.doesNotMatch(src, /Filtro activo/);
  assert.doesNotMatch(src, />\s*Activo\s*</);
  assert.match(src, /Selección local/);
  assert.match(src, /ConfirmModal/);
  assert.match(src, /Solo en la app/);
  assert.match(src, /allClearVerified/);
});

test('v4.4.0 audit: JuegosView does not claim installed games or actionable badges on web', () => {
  const src = fs.readFileSync('src/components/JuegosView.tsx', 'utf8');
  assert.doesNotMatch(src, /Instalados en este equipo/);
  assert.doesNotMatch(src, />Accionables</);
  assert.match(src, /No disponible en web/);
  assert.match(src, /Catálogo de referencia/);
});

test('v4.4.0 audit: primary destinations hide Back button and Sistema opens category index by default', () => {
  assert.equal(normalizeRoute('sistema').sistemaTab, 'indice');
  assert.equal(isSecondaryRoute(normalizeRoute('inicio')), false);
  assert.equal(isSecondaryRoute(normalizeRoute('limpiar')), false);
  assert.equal(isSecondaryRoute({ section: 'limpiar', limpiarTab: 'archivos' }), false);
  assert.equal(isSecondaryRoute(normalizeRoute('juegos')), false);
  assert.equal(isSecondaryRoute(normalizeRoute('sistema')), false);
  assert.equal(isSecondaryRoute({ section: 'sistema', sistemaTab: 'temas' }), true);
  assert.equal(isSecondaryRoute({ section: 'sistema', sistemaTab: 'permisos' }), true);
  assert.equal(isSecondaryRoute(normalizeRoute('modulos')), true);
  assert.equal(isSecondaryRoute(normalizeRoute('diario')), true);

  const scaffold = fs.readFileSync(
    'app/src/main/java/com/atlascore/android/ui/AtlasCoreScaffold.kt',
    'utf8',
  );
  assert.match(
    scaffold,
    /val isPrimaryRoot = currentTab in setOf\(AtlasTab\.INICIO,\s*AtlasTab\.JUEGOS,\s*AtlasTab\.LIMPIAR,\s*AtlasTab\.SISTEMA\)/,
  );
});

test('v4.4.0 audit: Beginner UI surfaces contain zero banned jargon', () => {
  const files = [
    'src/components/InicioView.tsx',
    'src/components/JuegosView.tsx',
    'src/components/RamCleanerPanel.tsx',
    'src/components/SistemaView.tsx',
    'app/src/main/java/com/atlascore/android/ui/components/V4SingularityComponents.kt',
  ];
  const banned = /ActivityManager|activity-alias|#000000|Solo simulación|Boost agresivo/;
  for (const file of files) {
    const content = fs.readFileSync(file, 'utf8');
    assert.doesNotMatch(content, banned, `Found banned jargon in ${file}`);
  }
  const scaffold = fs.readFileSync(
    'app/src/main/java/com/atlascore/android/ui/AtlasCoreScaffold.kt',
    'utf8',
  );
  assert.doesNotMatch(scaffold, /Boost agresivo|ActivityManager/);
});

test('v4.4.0 audit: SistemaView index defaults to categories with Material You switches and honest web flags', () => {
  const src = fs.readFileSync('src/components/SistemaView.tsx', 'utf8');
  assert.match(src, /useState<SistemaSubTab>\(initialTab \?\? 'indice'\)/);
  assert.match(src, /AtlasSwitch/);
  assert.match(src, /Solo en la app/);
  assert.match(src, /Rendimiento/);
  assert.match(src, /Pantalla/);
  assert.match(src, /Red y filtro local/);
  assert.match(src, /Batería/);
  assert.match(src, /Privacidad y claridad/);
  assert.match(src, /Apariencia y temas/);
});
