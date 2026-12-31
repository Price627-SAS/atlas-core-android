import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

function hexToRgb(hex: string): [number, number, number] {
  const clean = hex.replace('#', '').trim();
  const full = clean.length === 3 ? clean.split('').map((c) => c + c).join('') : clean;
  const n = parseInt(full, 16);
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}

function relativeLuminance(hex: string): number {
  const [r, g, b] = hexToRgb(hex).map((v) => {
    const s = v / 255;
    return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function contrastRatio(hexA: string, hexB: string): number {
  const l1 = relativeLuminance(hexA);
  const l2 = relativeLuminance(hexB);
  const lighter = Math.max(l1, l2);
  const darker = Math.min(l1, l2);
  return (lighter + 0.05) / (darker + 0.05);
}

function extractCssBlock(css: string, selector: string): string {
  const escaped = selector.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const match = css.match(new RegExp(`(?:^|\\n)${escaped}\\s*\\{([\\s\\S]*?)\\n\\}`));
  assert.ok(match, `Missing CSS block for selector: ${selector}`);
  return match[1];
}

function extractVar(block: string, varName: string): string {
  const match = block.match(new RegExp(`${varName}\\s*:\\s*(#[0-9a-fA-F]{3,6})`));
  assert.ok(match, `Missing hex variable ${varName} in block`);
  return match[1];
}

test('AtlasStorageCleaner walkSafTree matches caller signature and enforces per-folder timeout', () => {
  const filePath = path.resolve(
    process.cwd(),
    'app/src/main/java/com/atlascore/android/core/system/AtlasStorageCleaner.kt',
  );
  const src = fs.readFileSync(filePath, 'utf8');

  const sigMatch = src.match(/private fun walkSafTree\(([\s\S]*?)\)\s*\{/);
  assert.ok(sigMatch, 'walkSafTree definition not found');
  const signature = sigMatch[1];
  assert.match(signature, /folderTimeoutMs:\s*Long\s*=\s*8_000L/);
  assert.match(signature, /onSafProgress:\s*\(String\)\s*->\s*Unit\s*=\s*\{\}/);

  const fnStart = src.indexOf('private fun walkSafTree(');
  const fnEnd = src.indexOf('private fun buildReport(', fnStart);
  assert.ok(fnStart >= 0 && fnEnd > fnStart, 'walkSafTree body bounds not found');
  const body = src.slice(fnStart, fnEnd);

  assert.match(body, /val folderDeadlineMs\s*=/);
  assert.match(body, /System\.currentTimeMillis\(\)\s*>\s*folderDeadlineMs/);
  assert.match(body, /folderTimeoutMs\s*=\s*folderTimeoutMs/);
  assert.match(body, /onSafProgress\s*=\s*onSafProgress/);
  assert.match(body, /onSafProgress\(folderName\)/);

  // Caller keeps folderTimeoutMs and typed activeFolder lambda
  assert.match(src, /folderTimeoutMs\s*=\s*8_000L/);
  assert.match(src, /onSafProgress\s*=\s*\{\s*activeFolder\s*->/);
});

test('AtlasStorageCleaner provides all helpers referenced by V440ScannerCancellationTest', () => {
  const filePath = path.resolve(
    process.cwd(),
    'app/src/main/java/com/atlascore/android/core/system/AtlasStorageCleaner.kt',
  );
  const src = fs.readFileSync(filePath, 'utf8');
  const cleanerEnd = src.indexOf('\nenum class RamCleanLevel');
  assert.ok(cleanerEnd > 0);
  const cleanerObjectBody = src.slice(src.indexOf('object AtlasStorageCleaner'), cleanerEnd);

  for (const symbol of [
    'suspend fun <T> runCancellableFolderScan(',
    'fun computeTrashExpiryMs(',
    'fun groupItemsBySafety(',
    'fun groupItemsByOrigin(',
  ]) {
    assert.ok(cleanerObjectBody.includes(symbol), `Missing inside object AtlasStorageCleaner: ${symbol}`);
  }
  assert.match(cleanerObjectBody, /withTimeoutOrNull\(/);
  assert.match(cleanerObjectBody, /ensureActive\(\)/);
  assert.match(cleanerObjectBody, /finally\s*\{\s*onCleanup\(\)/);
});

test('src/index.css prevents dark-mode white fallback and maintains WCAG AA contrast', () => {
  const css = fs.readFileSync(path.resolve(process.cwd(), 'src/index.css'), 'utf8');

  // Light themes must be scoped out of .dark
  for (const lightTheme of ['claro', 'lab', 'candy']) {
    assert.ok(
      css.includes(`html:not(.dark)[data-theme="${lightTheme}"]`),
      `Light theme ${lightTheme} must be scoped to html:not(.dark)`,
    );
  }

  // .dark must appear before .dark[data-theme=*] and carry dark fallback surface/ink tokens
  const darkIdx = css.indexOf('\n.dark {');
  const carbonIdx = css.indexOf('.dark[data-theme="carbon"]');
  assert.ok(darkIdx > 0 && carbonIdx > darkIdx, '.dark fallback must precede .dark[data-theme="carbon"]');

  const darkBlock = extractCssBlock(css, '.dark');
  assert.match(darkBlock, /color-scheme:\s*dark/);

  // Explicit foreground pairing on core surface/button classes
  for (const cls of ['.ac-surface', '.ac-card-expressive', '.ac-hero-glow', '.ac-surface-muted', '.ac-btn-secondary']) {
    const blk = extractCssBlock(css, cls);
    assert.match(blk, /color:\s*var\(--ac-ink\)/, `${cls} must explicitly set color: var(--ac-ink)`);
  }

  // Contrast verification across light, dark fallback, dark themes, and v4 dark palettes
  const selectors = [
    ':root',
    '.dark',
    '.dark[data-theme="carbon"]',
    '.dark[data-theme="amoled"]',
    '.dark[data-theme="bosque"]',
    '.dark[data-theme="grafito"]',
    '.dark[data-v4-palette="apex_cyber"]',
    '.dark[data-v4-palette="emerald_pulse"]',
    '.dark[data-v4-palette="solar_flare"]',
    '.dark[data-v4-palette="monochrome_pro"]',
  ];

  for (const sel of selectors) {
    const blk = extractCssBlock(css, sel);
    const surface = extractVar(blk, '--ac-surface');
    const surface2 = extractVar(blk, '--ac-surface-2');
    const ink = extractVar(blk, '--ac-ink');
    const inkMuted = extractVar(blk, '--ac-ink-muted');
    const accent = extractVar(blk, '--ac-accent');
    const accentInk = extractVar(blk, '--ac-accent-ink');

    assert.ok(
      contrastRatio(ink, surface) >= 7,
      `${sel}: --ac-ink (${ink}) on --ac-surface (${surface}) must be >= 7:1`,
    );
    assert.ok(
      contrastRatio(ink, surface2) >= 7,
      `${sel}: --ac-ink (${ink}) on --ac-surface-2 (${surface2}) must be >= 7:1`,
    );
    assert.ok(
      contrastRatio(inkMuted, surface) >= 4.5,
      `${sel}: --ac-ink-muted (${inkMuted}) on --ac-surface (${surface}) must be >= 4.5:1`,
    );
    assert.ok(
      contrastRatio(inkMuted, surface2) >= 4.5,
      `${sel}: --ac-ink-muted (${inkMuted}) on --ac-surface-2 (${surface2}) must be >= 4.5:1`,
    );
    assert.ok(
      contrastRatio(accentInk, accent) >= 4.5,
      `${sel}: --ac-accent-ink (${accentInk}) on --ac-accent (${accent}) must be >= 4.5:1`,
    );

    if (sel !== ':root') {
      assert.ok(relativeLuminance(surface) < 0.08, `${sel}: dark --ac-surface (${surface}) must stay dark`);
      assert.ok(relativeLuminance(surface2) < 0.12, `${sel}: dark --ac-surface-2 (${surface2}) must stay dark`);
    }
  }
});

test('InicioView explicitly pairs ink and surface colors on Liberar card and Catálogo button', () => {
  const src = fs.readFileSync(path.resolve(process.cwd(), 'src/components/InicioView.tsx'), 'utf8');
  assert.doesNotMatch(src, /\bbg-white\b|\btext-white\b/);
  assert.match(src, /className="ac-btn-secondary bg-\[var\(--ac-surface-2\)\] text-\[var\(--ac-ink\)\]/);
  assert.match(src, /bg-\[var\(--ac-surface\)\] text-\[var\(--ac-ink\)\]/);
});
