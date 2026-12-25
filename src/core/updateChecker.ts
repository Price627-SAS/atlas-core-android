export type WebUpdateCheckResult =
  | {
      status: 'update_available';
      latestVersion: string;
      releaseName: string;
      releaseUrl: string;
      publishedAt: string;
      notesPreview: string;
    }
  | {
      status: 'up_to_date';
      currentVersion: string;
      latestVersion: string;
      releaseUrl: string;
    }
  | {
      status: 'no_releases';
      repoUrl: string;
    }
  | {
      status: 'error';
      message: string;
    };

export const APP_VERSION = '4.2.3';
export const APP_VERSION_CODE = 4203;
export const GITHUB_RELEASES_API =
  'https://api.github.com/repos/Price627-SAS/atlas-core-android/releases/latest';
export const GITHUB_RELEASES_PAGE =
  'https://github.com/Price627-SAS/atlas-core-android/releases';

export function normalizeVersion(raw: string): string {
  return raw.trim().replace(/^v/i, '').split(/[-+]/)[0] || '';
}

export function isNewerVersion(candidate: string, current: string): boolean {
  const cParts = normalizeVersion(candidate).split('.').map((n) => parseInt(n, 10) || 0);
  const curParts = normalizeVersion(current).split('.').map((n) => parseInt(n, 10) || 0);
  const maxLen = Math.max(cParts.length, curParts.length);
  for (let i = 0; i < maxLen; i += 1) {
    const c = cParts[i] ?? 0;
    const cur = curParts[i] ?? 0;
    if (c !== cur) return c > cur;
  }
  return false;
}

export async function checkLatestGitHubRelease(
  currentVersion: string = APP_VERSION,
): Promise<WebUpdateCheckResult> {
  if (typeof navigator !== 'undefined' && navigator.onLine === false) {
    return {
      status: 'error',
      message: 'Sin conexión a internet. Verifica tu red e inténtalo de nuevo.',
    };
  }

  const controller = new AbortController();
  const timeoutId = window.setTimeout(() => controller.abort(), 8000);
  try {
    const resp = await fetch(GITHUB_RELEASES_API, {
      method: 'GET',
      headers: { Accept: 'application/vnd.github+json' },
      signal: controller.signal,
    });
    if (resp.status === 404) {
      return { status: 'no_releases', repoUrl: GITHUB_RELEASES_PAGE };
    }
    if (resp.status === 403 || resp.status === 429) {
      return {
        status: 'error',
        message: 'Límite temporal de API de GitHub alcanzado. Intenta más tarde.',
      };
    }
    if (!resp.ok) {
      return {
        status: 'error',
        message: `No se pudo comprobar versión (HTTP ${resp.status}).`,
      };
    }
    const dto = (await resp.json()) as {
      tag_name?: string;
      name?: string;
      html_url?: string;
      body?: string;
      published_at?: string;
    };
    const latest = normalizeVersion(dto.tag_name || dto.name || '');
    if (!latest) {
      return { status: 'no_releases', repoUrl: GITHUB_RELEASES_PAGE };
    }
    const safeUrl =
      typeof dto.html_url === 'string' && dto.html_url.startsWith('https://github.com/')
        ? dto.html_url
        : GITHUB_RELEASES_PAGE;
    if (isNewerVersion(latest, currentVersion)) {
      return {
        status: 'update_available',
        latestVersion: latest,
        releaseName: dto.name || `v${latest}`,
        releaseUrl: safeUrl,
        publishedAt: dto.published_at || '',
        notesPreview: (dto.body || '').trim().slice(0, 280),
      };
    }
    return {
      status: 'up_to_date',
      currentVersion: normalizeVersion(currentVersion),
      latestVersion: latest,
      releaseUrl: safeUrl,
    };
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') {
      return {
        status: 'error',
        message: 'Tiempo de espera agotado al consultar GitHub Releases.',
      };
    }
    return {
      status: 'error',
      message: 'Sin red o bloqueo CORS al consultar GitHub Releases.',
    };
  } finally {
    window.clearTimeout(timeoutId);
  }
}
