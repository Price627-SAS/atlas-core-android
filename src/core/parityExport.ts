export interface ParityRowSpec {
  phase: string;
  item: string;
  where: string;
  web: string;
  android: string;
  realPhone: string;
}

export function parityMatrixToMarkdown(rows: ParityRowSpec[], version: string): string {
  const header = [
    `# Matriz de Paridad Web / APK — Atlas Core v${version}`,
    '',
    'Exportación sin datos sensibles ni identificadores personales.',
    '',
    '| Fase | Función | Dónde | Web | APK | Teléfono real |',
    '| --- | --- | --- | --- | --- | --- |',
  ];
  const body = rows.map((r) => {
    const esc = (s: string) => s.replace(/\|/g, '\\|').replace(/\r?\n/g, ' ');
    return `| ${esc(r.phase)} | ${esc(r.item)} | ${esc(r.where)} | ${esc(r.web)} | ${esc(r.android)} | ${esc(r.realPhone)} |`;
  });
  return [...header, ...body].join('\n');
}

export function parityMatrixToCsv(rows: ParityRowSpec[]): string {
  const esc = (s: string) => `"${s.replace(/"/g, '""').replace(/\r?\n/g, ' ')}"`;
  const lines = ['fase,funcion,donde,web,apk,telefono_real'];
  for (const r of rows) {
    lines.push([r.phase, r.item, r.where, r.web, r.android, r.realPhone].map(esc).join(','));
  }
  return lines.join('\n');
}

export function downloadTextFile(filename: string, content: string, mime: string) {
  const blob = new Blob([content], { type: mime });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}
