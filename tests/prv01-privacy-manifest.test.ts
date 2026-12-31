import assert from 'node:assert/strict';
import fs from 'node:fs';
import test from 'node:test';
import { evaluateLiveQuery } from '../src/core/lilithTools.ts';

test('PRV-01: PRIVACY.md documents every permission declared in AndroidManifest.xml', () => {
  const manifest = fs.readFileSync('app/src/main/AndroidManifest.xml', 'utf8');
  const privacy = fs.readFileSync('PRIVACY.md', 'utf8');

  const matches = [...manifest.matchAll(/<uses-permission[\s\S]*?android:name="([^"]+)"/g)];
  assert.ok(matches.length > 0, 'Expected declared permissions in AndroidManifest.xml');

  const declared = new Set(matches.map((m) => m[1]));
  assert.equal(declared.has('android.permission.RECORD_AUDIO'), false, 'RECORD_AUDIO must not be declared');

  const missing: string[] = [];
  for (const fullName of declared) {
    const shortName = fullName.startsWith('android.permission.')
      ? fullName.replace('android.permission.', '')
      : fullName;
    if (!privacy.includes(shortName)) {
      missing.push(shortName);
    }
  }
  assert.deepEqual(missing, [], `Permissions missing from PRIVACY.md: ${missing.join(', ')}`);
  assert.match(privacy, /v4\.4\.0/);
  assert.match(privacy, /sin inicio de sesión con Google/i);
  assert.match(privacy, /raw\.githubusercontent\.com/);
  assert.match(privacy, /api\.github\.com/);
});

test('PRV-01: dead external AI client files are deleted', () => {
  assert.equal(fs.existsSync('app/src/main/java/com/atlascore/android/core/ai/GeminiAgentClient.kt'), false);
  assert.equal(fs.existsSync('app/src/main/java/com/atlascore/android/core/security/AiApiKeyStore.kt'), false);
  assert.equal(fs.existsSync('src/core/aiProviders.ts'), false);
});

test('PRV-01: offline live-query fallback never promises external Gemini AI', () => {
  const weather = evaluateLiveQuery({
    userPrompt: '¿Cómo está el clima hoy en Madrid?',
    hasGeminiSearchGrounding: false,
    hasLocationPermission: false,
  });
  assert.ok(weather.honestFallbackMessage);
  assert.doesNotMatch(weather.honestFallbackMessage, /Gemini|OpenAI|Groq/i);
  assert.match(weather.honestFallbackMessage, /sin conexión|local/i);

  const live = evaluateLiveQuery({
    userPrompt: '¿Quién ganó el partido hoy?',
    hasGeminiSearchGrounding: false,
    hasLocationPermission: false,
  });
  assert.ok(live.honestFallbackMessage);
  assert.doesNotMatch(live.honestFallbackMessage, /Gemini|OpenAI|Groq/i);
});
