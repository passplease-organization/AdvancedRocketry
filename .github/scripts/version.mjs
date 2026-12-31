import { appendFileSync, readFileSync } from 'node:fs';

// A whole tag or title must match. Never infer a version from a branch name or changelog.
export function versionLabel(label) {
  const match = /^(?:(release|beta)[\s/_-]*)?v?(\d+(?:\.\d+){1,3}(?:-[a-z0-9]+(?:[.-][a-z0-9]+)*)?(?:\+[a-z0-9]+(?:[.-][a-z0-9]+)*)?)$/i.exec(label?.trim() ?? '');
  if (!match) return null;
  return { version: match[2], channel: match[1]?.toLowerCase() === 'release' ? 'release' : 'beta' };
}

export function explicitVersion(release) {
  const tag = versionLabel(release.tag_name);
  if (tag) return tag;
  const title = versionLabel(release.name);
  if (title && /^release$/i.test(release.tag_name)) return { ...title, channel: 'release' };
  return title;
}

function day(timestamp) {
  return new Date(Date.parse(timestamp) + 8 * 3600000).toISOString().slice(0, 10);
}

// Count earlier unnumbered publications, including those still building. Reuse a
// previously uploaded version on retries, even if an older release was deleted.
export function dailyVersion(release, releases, modId) {
  const date = day(release.published_at);
  const prefix = modId + '-' + date + '-';
  const earlier = [];
  for (const item of releases) {
    if (item.draft || !item.published_at || day(item.published_at) !== date) continue;
    const asset = item.assets?.find(a => a.name.startsWith(prefix) && /^\d+\.jar$/.test(a.name.slice(prefix.length)));
    if (asset && item.id === release.id) return asset.name.slice(modId.length + 1, -4);
    if (item.published_at > release.published_at ||
        (item.published_at === release.published_at && item.id >= release.id)) continue;

    // The workflow replaces the original title after uploading a numbered jar.
    if (asset || (!explicitVersion(item) && !item.assets?.some(a => a.name.startsWith(modId + '-') && a.name.endsWith('.jar'))))
      earlier.push({ ...item, number: asset ? Number.parseInt(asset.name.slice(prefix.length), 10) : 0 });
  }
  // Reserve a slot for every pending build even after a gap in the uploaded numbers.
  earlier.sort((a, b) => Date.parse(a.published_at) - Date.parse(b.published_at) || a.id - b.id);
  const last = earlier.reduce((n, item) => Math.max(n + 1, item.number), 0);
  return date + '-' + (last + 1);
}

async function releaseHistory(env) {
  const releases = [];
  for (let page = 1; ; page++) {
    const response = await fetch('https://api.github.com/repos/' + env.GITHUB_REPOSITORY +
      '/releases?per_page=100&page=' + page, {
      headers: { Authorization: 'Bearer ' + env.GH_TOKEN, 'User-Agent': env.GITHUB_REPOSITORY },
      redirect: 'error', signal: AbortSignal.timeout(30000)
    });
    if (!response.ok) throw new Error('Cannot allocate a daily version: GitHub HTTP ' + response.status);
    const batch = await response.json();
    releases.push(...batch);
    if (batch.length < 100) return releases;
  }
}

export async function buildPlan(event, env, modId) {
  if (env.GITHUB_EVENT_NAME !== 'release') {
    if (!/^\d+$/.test(env.GITHUB_RUN_NUMBER)) throw new Error('Missing workflow run number');
    return { version: '0.0.0-ci.' + env.GITHUB_RUN_NUMBER, channel: 'beta', external: false };
  }
  const release = event.release;
  if (event.action !== 'published' || !release?.id || release.draft) throw new Error('Expected a published release');
  const explicit = explicitVersion(release);
  if (explicit) return { ...explicit, external: true };
  const version = dailyVersion(release, await releaseHistory(env), modId);
  return { version, channel: 'beta', external: false };
}

if (import.meta.main) {
  const event = JSON.parse(readFileSync(process.env.GITHUB_EVENT_PATH, 'utf8'));
  const modId = /^mod_id=(\w+)$/m.exec(readFileSync('gradle.properties', 'utf8'))[1];
  const plan = await buildPlan(event, process.env, modId);
  for (const [key, value] of Object.entries(plan)) appendFileSync(process.env.GITHUB_OUTPUT, key + '=' + value + '\n');
  console.log('Build version %s (%s), external publication: %s', plan.version, plan.channel, plan.external);
}
