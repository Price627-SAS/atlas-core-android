import express from 'express';
import path from 'path';
import fs from 'fs';
import dotenv from 'dotenv';
import { GoogleGenAI } from '@google/genai';

dotenv.config();

const app = express();
const PORT = Number(process.env.PORT || 3000);
const isProd = process.env.NODE_ENV === 'production';

app.use(express.json({ limit: '512kb' }));

function getGeminiClient(): GoogleGenAI | null {
  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) return null;
  return new GoogleGenAI({
    apiKey,
    httpOptions: { headers: { 'User-Agent': 'aistudio-build' } },
  });
}

app.get('/api/health', (_req, res) => {
  res.json({
    ok: true,
    app: 'Atlas Core',
    package: 'com.atlascore.android',
    onlineAdvisorAvailable: Boolean(process.env.GEMINI_API_KEY),
  });
});

/**
 * Optional online technical advisor.
 * Receives ONLY redacted technical telemetry summary — never personal identifiers or DNS hostnames.
 * Output is advice only; nothing is auto-applied.
 */
app.post('/api/advisor', async (req, res) => {
  const ai = getGeminiClient();
  if (!ai) {
    res.status(503).json({
      error: 'El servicio de IA en línea no está disponible en este entorno. Usa la IA local anticipatoria.',
    });
    return;
  }

  const { question, redactedSummary, locale } = req.body ?? {};
  if (typeof question !== 'string' || !question.trim()) {
    res.status(400).json({ error: 'Pregunta vacía.' });
    return;
  }

  const sanitizedSummary = typeof redactedSummary === 'string'
    ? redactedSummary.slice(0, 4000)
    : '';
  const lang = locale === 'en' ? 'English' : 'Spanish';

  try {
    const interaction = await ai.interactions.create({
      model: 'gemini-helium',
      system_instruction: `You are an honest, concise Android system engineering advisor embedded as an optional online consultant inside Atlas Core (com.atlascore.android).
Respond strictly in ${lang}.
Principles:
- Never claim to have applied changes. Your output is advice only; the user decides.
- Always recommend P-S-E-V-J (Pre-check, Snapshot, Execute, Verify, Journal) and thermal guards (Normal ≤38 °C, Precaución 39-41 °C, Crítico ≥42 °C).
- Be honest about UID 2000/Shizuku limits and mark OEM-dependent tweaks (LMKd, global audio, GPU driver) as experimental/read-only.
- Keep your response clear, structured, under 180 words, without markdown code fences or fluff.`,
      input: `Technical redacted summary:\n${sanitizedSummary}\n\nUser question:\n${question.trim().slice(0, 1200)}`,
      generation_config: { thinking_level: 'low' },
      store: false,
    });

    res.json({
      advice: interaction.output_text ?? 'Sin respuesta generada.',
      model: 'gemini-helium',
    });
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : 'Error inesperado al consultar la IA en línea.';
    res.status(502).json({ error: msg });
  }
});

/**
 * Optional server-side translator used by the Universal Translator tool after explicit confirmation.
 */
app.post('/api/translate', async (req, res) => {
  const ai = getGeminiClient();
  if (!ai) {
    res.status(503).json({
      error: 'Traducción en línea no disponible. Usa el diccionario local integrado.',
    });
    return;
  }

  const { text, targetLang } = req.body ?? {};
  if (typeof text !== 'string' || !text.trim()) {
    res.status(400).json({ error: 'Texto vacío.' });
    return;
  }

  const langLabel = targetLang === 'en' ? 'English' : targetLang === 'pt' ? 'Portuguese' : targetLang === 'fr' ? 'French' : 'Spanish';

  try {
    const interaction = await ai.interactions.create({
      model: 'gemini-helium',
      system_instruction: `Translate the user's text faithfully into ${langLabel}. Preserve technical Android identifiers (package names, UID 2000, P-S-E-V-J, DNS, fstrim, Shizuku, Doze). Output ONLY the translated text.`,
      input: text.trim().slice(0, 2000),
      generation_config: { thinking_level: 'minimal' },
      store: false,
    });

    res.json({ translated: interaction.output_text ?? '' });
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : 'Error al traducir.';
    res.status(502).json({ error: msg });
  }
});

async function startServer() {
  if (!isProd) {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distPath = path.resolve(process.cwd(), 'dist');
    if (fs.existsSync(distPath)) {
      app.use(express.static(distPath));
      app.get('*', (_req, res) => {
        res.sendFile(path.join(distPath, 'index.html'));
      });
    }
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`Atlas Core server listening on http://localhost:${PORT}`);
  });
}

startServer();
