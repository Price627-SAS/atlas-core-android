import assert from 'node:assert/strict';
import fs from 'node:fs';
import test from 'node:test';
import { buildLauncherIconSvgDataUri, LAUNCHER_ICON_VARIANTS } from '../src/core/launcherIcons.ts';

test('v4.4.1 visual redesign: index.html has zero external font CDNs and embeds Orbital Core SVG favicon', () => {
  const html = fs.readFileSync('index.html', 'utf8');
  assert.doesNotMatch(html, /fonts\.googleapis\.com/i);
  assert.doesNotMatch(html, /fonts\.gstatic\.com/i);
  assert.match(html, /rel="icon"/);
  assert.match(html, /rotate\(-28 32 32\)/);
  assert.doesNotMatch(html, /M32 14\.5L48 46/);
});

test('v4.4.1 visual redesign: Orbital Core logo replaces legacy triangle in web AtlasIcons and launcher icon variants', () => {
  const iconsSrc = fs.readFileSync('src/components/AtlasIcons.tsx', 'utf8');
  assert.match(iconsSrc, /AtlasMark/);
  assert.match(iconsSrc, /rotate\(-28 32 32\)/);
  assert.doesNotMatch(iconsSrc, /M32 14\.5L48 46/);

  const launcherSrc = fs.readFileSync('src/core/launcherIcons.ts', 'utf8');
  assert.match(launcherSrc, /rotate\(-28 32 32\)/);
  assert.doesNotMatch(launcherSrc, /M32 14\.5L48 46/);

  assert.equal(LAUNCHER_ICON_VARIANTS.length, 6);
  for (const variant of LAUNCHER_ICON_VARIANTS) {
    const uri = buildLauncherIconSvgDataUri(variant);
    assert.ok(uri.startsWith('data:image/svg+xml,'), `${variant.id} should return SVG data URI`);
    assert.ok(decodeURIComponent(uri).includes('rotate(-28 32 32)'), `${variant.id} should render Orbital Core geometry`);
  }
});

test('v4.4.1 visual redesign: CSS integrates offline typography, living backdrop, sculpted geometry, and reduced-motion budget', () => {
  const css = fs.readFileSync('src/index.css', 'utf8');
  assert.doesNotMatch(css, /@import\s+url\(['"]?https?:\/\//i);
  assert.match(css, /\.font-editorial/);
  assert.match(css, /font-variant-numeric:\s*tabular-nums/);
  assert.match(css, /\.ac-living-backdrop/);
  assert.match(css, /\.ac-hero-orbital/);
  assert.match(css, /\.ac-bento-sculpted/);
  assert.match(css, /\.ac-btn-sculpted/);
  assert.match(css, /\.ac-nav-dock/);
  assert.match(css, /\.ac-nav-pill-indicator/);
  assert.match(css, /@media\s*\(prefers-reduced-motion:\s*reduce\)/);
  assert.match(css, /\.ac-motion-paused/);
});

test('v4.4.1 visual redesign: App shell, Inicio Bento Hero, and Appearance live stage use new visual system', () => {
  const appSrc = fs.readFileSync('src/App.tsx', 'utf8');
  assert.match(appSrc, /AtlasLivingBackdrop/);
  assert.match(appSrc, /AtlasMark/);
  assert.match(appSrc, /ac-nav-dock/);
  assert.match(appSrc, /ac-nav-pill-indicator/);

  const backdropSrc = fs.readFileSync('src/components/AtlasLivingBackdrop.tsx', 'utf8');
  assert.match(backdropSrc, /visibilitychange/);
  assert.match(backdropSrc, /ac-motion-paused/);

  const inicioSrc = fs.readFileSync('src/components/InicioView.tsx', 'utf8');
  assert.match(inicioSrc, /ac-hero-orbital/);
  assert.match(inicioSrc, /OrbitalStatusGauge/);
  assert.match(inicioSrc, /ac-bento-sculpted/);
  assert.match(inicioSrc, /AtlasSkeleton/);
  assert.match(inicioSrc, /font-editorial/);

  const sistemaSrc = fs.readFileSync('src/components/SistemaView.tsx', 'utf8');
  assert.match(sistemaSrc, /data-testid="theme-live-stage"/);
  assert.match(sistemaSrc, /Escenario en vivo/);
  assert.match(sistemaSrc, /<AtlasMark[\s\S]*size=\{48\}/);
  // Variant titles/subtitles inside the icon gallery must remain untruncated
  assert.doesNotMatch(sistemaSrc, /variant\.subtitle[\s\S]{0,80}truncate/);
});
