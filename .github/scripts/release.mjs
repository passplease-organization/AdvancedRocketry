import { archive, isRolling, permanentTag, releaseTag } from './rolling.mjs';
import { createHash } from 'node:crypto';
import { appendFileSync, readFileSync } from 'node:fs';
import { explicitVersion } from './version.mjs';

const recommended = [
  { name: 'Create', slug: 'create', cf: 328085, id: 'LNytGWDc' },
  { name: 'JEI', slug: 'jei', cf: 238222, id: 'u6dRKJwZ' },
  { name: 'EMI', slug: 'emi', cf: 580555, id: 'fRiHVvU7' },
  { name: 'Create: Aeronautics', slug: 'create-aeronautics', cf: 676721, id: 'oWaK0Q19' },
  { name: 'Mekanism', slug: 'mekanism', cf: 268560, id: 'Ce6I4WUE' }
];

const start = '<!-- advancedrocketry:generated -->';
const end = '<!-- /advancedrocketry:generated -->';

export function modInfo(properties, version, channel) {
  const fields = Object.fromEntries(properties.split(/\r?\n/).flatMap(line => {
    const match = /^\s*(\w+)\s*=\s*(.*?)\s*$/.exec(line);
    return match ? [[match[1], match[2]]] : [];
  }));
  const { mod_id: id, mod_name: name, minecraft_version: mc, neo_version: neo } = fields;
  if (!name || ![id, version, mc, neo].every(v => v && /^[a-zA-Z0-9_.+-]+$/.test(v)))
    throw new Error('Missing or invalid mod metadata in gradle.properties');
  if (!['release', 'beta'].includes(channel)) throw new Error('Invalid release channel');
  const prerelease = channel === 'beta';
  const title = name + ' ' + version + (prerelease ? ' Beta / 高级火箭 预发布版' : ' Release / 高级火箭 正式版');
  return { title, version, mc, neo, channel, filename: id + '-' + version + '.jar' };
}

export function releaseBody(info, current, notes) {
  const before = current.indexOf(start);
  const after = current.indexOf(end);
  if ((before >= 0 || after >= 0) && (before < 0 || after < before))
    throw new Error('Incomplete generated release section. Check the release body.');
  const manual = (before < 0 ? current : current.slice(0, before) + current.slice(after + end.length)).trim();
  const changes = notes.replace(/<!-- Release notes generated using configuration .*?-->/g, '').trim();
  const localized = (zh) => {
    if (!changes) return zh ? '本次没有自动生成的更新条目。' : 'No changes were listed automatically.';
    return changes
      .replace(/^#{1,3} (.+)$/gm, (_, heading) => {
        const parts = heading.split(' / ');
        const label = parts.length === 2 ? parts[zh ? 1 : 0] : heading;
        const translated = new Map([["What's Changed", '更新内容'], ['New Contributors', '首次贡献者']]);
        return '#### ' + (zh ? translated.get(label) ?? label : label);
      })
      .replace(/^\*\*Full Changelog\*\*:\s*(https:\/\/\S+)$/gm, zh ? '[完整更新记录]($1)' : '[Full changelog]($1)');
  };
  const jar = '`' + info.filename + '`';
  const runtime = 'Minecraft ' + info.mc + ' · NeoForge ' + info.neo + ' · Java 21';
  return [
    start, '## English', '### Installation', runtime,
    'Download ' + jar + ' and place it in your `mods` folder.',
    'No additional mods are required. Recommended integrations include ' + recommended.map(mod => mod.name).join(', ') + '.',
    '### Changelog', localized(false),
    '---', '## 简体中文', '### 安装说明', runtime,
    '下载 ' + jar + '，放入游戏的 `mods` 文件夹。',
    '无需额外安装前置模组。推荐选装机械动力、JEI 或 EMI、机械动力航空学和通用机械（Mekanism）。',
    '### 更新记录', localized(true), end, manual
  ].filter(Boolean).join('\n\n');
}

function required(env, key) {
  if (!env[key]?.trim()) throw new Error('Missing Actions configuration: ' + key);
  return env[key].trim();
}

async function errorDetails(response, url, options) {
  const endpoint = new URL(url);
  const parts = [options.method ?? 'GET', endpoint.pathname, response.headers.get('content-type') ?? 'unknown content type'];
  for (const key of ['cf-ray', 'x-request-id', 'x-correlation-id']) {
    const value = response.headers.get(key);
    if (value) parts.push(key + '=' + value);
  }
  const raw = await response.text().catch(() => '[unreadable response]');
  let reason = raw;
  try {
    reason = JSON.stringify(JSON.parse(raw), (key, value) =>
      /token|authorization|password|secret|cookie|api[-_]?key/i.test(key) ? '[redacted]' : value);
  } catch {
    reason = raw.replace(/<(script|style)\b[^>]*>[\s\S]*?<\/\1>/gi, ' ').replace(/<[^>]*>/g, ' ');
  }
  parts.push('Response: ' + (reason.trim() || '[empty body]'));
  let text = parts.join(' | ');
  for (const key of ['Authorization', 'X-Api-Token']) {
    const value = options.headers?.[key]?.replace(/^Bearer /i, '');
    if (value) {
      for (const secret of [value, encodeURIComponent(value), JSON.stringify(value).slice(1,-1)])
        text = text.replaceAll(secret, '[redacted]');
    }
  }
  return text.replace(/[\x00-\x1f\x7f]+/g, ' ').replace(/\s+/g, ' ').slice(0, 2400);
}

async function request(url, options, parseJson = false) {
  const response = await fetch(url, { ...options, redirect: 'error', signal: AbortSignal.timeout(120000) });
  if (!response.ok) {
    const host = new URL(url).host;
    const details = [host + ' returned HTTP ' + response.status];
    if (host === 'api.modrinth.com' && response.status === 401)
      details.push('Check MODRINTH_TOKEN validity and scopes (VERSION_CREATE for new versions, VERSION_WRITE for replacements, PROJECT_WRITE for descriptions)');
    if (host === 'minecraft.curseforge.com' && response.status === 403)
      details.push('Check the author API token, numeric project ID and project upload permissions');
    if (response.headers.get('cf-mitigated') === 'challenge') details.push('Cloudflare challenge');
    else if (response.headers.get('content-type')?.includes('text/html')) details.push('HTML response, check gateway restrictions');
    if (host === 'minecraft.curseforge.com' || response.status === 400)
      details.push(await errorDetails(response, url, options));
    const error = new Error(details.join(' | '));
    error.challenge = response.headers.get('cf-mitigated') === 'challenge';
    throw error;
  }
  if (parseJson) return response.json();
}

const imageTypes = {
  png: 'image/png', jpg: 'image/jpeg', jpeg: 'image/jpeg', bmp: 'image/bmp',
  gif: 'image/gif', webp: 'image/webp', svg: 'image/svg+xml', svgz: 'image/svg+xml', rgb: 'image/x-rgb'
};
const imagePattern = /!\[([^\]]*)\]\(([^)\s]+)(\s+"[^"]*")?\)/g;

function descriptionImages(description) {
  const paths = [];
  for (const match of description.matchAll(imagePattern)) {
    const target = match[2];
    if (/^[a-z][a-z0-9+.-]*:/i.test(target) || target.startsWith('//')) continue;
    let path;
    try { path = decodeURIComponent(target); } catch { throw new Error('Invalid description image path: ' + target); }
    if (path.startsWith('/') || path.includes('\\') || path.split('/').includes('..'))
      throw new Error('Invalid description image path: ' + target);
    if (!paths.includes(path)) paths.push(path);
  }
  return paths;
}

function imageType(path) {
  const slash = path.lastIndexOf('/');
  const name = path.slice(slash + 1);
  const dot = name.lastIndexOf('.');
  const ext = dot < 0 ? '' : name.slice(dot + 1).toLowerCase();
  const mime = imageTypes[ext];
  if (!mime) throw new Error('Unsupported description image type: ' + path);
  return { ext, mime, name };
}

// Gallery previews can be resized or converted. Compare and embed the original when available.
const galleryImage = item => item.raw_url || item.url;

async function syncModrinthDescription(env, description, readAsset) {
  const project = encodeURIComponent(required(env, 'MODRINTH_PROJECT_ID'));
  const token = required(env, 'MODRINTH_TOKEN');
  const agent = required(env, 'GITHUB_REPOSITORY') + ' (GitHub Actions)';
  const url = 'https://api.modrinth.com/v2/project/' + project;
  const headers = { Authorization: token, 'User-Agent': agent };
  const images = descriptionImages(description);
  let body = description;
  if (images.length) {
    const listed = await request(url, { headers }, true);
    const gallery = Array.isArray(listed.gallery) ? listed.gallery : [];
    const known = new Map(gallery.filter(item => item.description).map(item => [item.description, item]));
    let changed = false;
    for (let ordering = 0; ordering < images.length; ordering++) {
      const path = images[ordering];
      const { ext, mime, name } = imageType(path);
      const bytes = readAsset(path);
      if (!bytes?.length) throw new Error('Empty description image: ' + path);
      if (bytes.length > 5 * 1024 * 1024) throw new Error('Description image exceeds 5 MiB: ' + path);
      let item = known.get(path);
      if (item) {
        const response = await fetch(galleryImage(item), { signal: AbortSignal.timeout(120000) });
        if (!response.ok) throw new Error('Cannot verify existing Modrinth gallery image: HTTP ' + response.status);
        if (Buffer.from(await response.arrayBuffer()).equals(bytes)) continue;
        await request(url + '/gallery?' + new URLSearchParams({ url: item.url }), { method: 'DELETE', headers });
        known.delete(path);
        changed = true;
      } else changed = true;
      const query = new URLSearchParams({
        ext, featured: 'false', title: name, description: path, ordering: String(ordering)
      });
      await request(url + '/gallery?' + query, {
        method: 'POST', headers: { ...headers, 'Content-Type': mime }, body: bytes
      });
    }
    let links = new Map([...known].map(([path, item]) => [path, galleryImage(item)]));
    if (changed) {
      const updated = await request(url, { headers }, true);
      links = new Map((updated.gallery ?? []).filter(item => item.description)
        .map(item => [item.description, galleryImage(item)]));
    }
    body = description.replace(imagePattern, (match, alt, target, suffix = '') => {
      if (/^[a-z][a-z0-9+.-]*:/i.test(target) || target.startsWith('//')) return match;
      const link = links.get(decodeURIComponent(target));
      if (!link) throw new Error('Modrinth gallery did not return an image for ' + target);
      return '![' + alt + '](' + link + suffix + ')';
    });
  }
  await request(url, {
    method: 'PATCH', headers: { ...headers, 'Content-Type': 'application/json' },
    // The v2 project endpoint applies these sides to existing versions as well.
    body: JSON.stringify({ body, client_side: 'required', server_side: 'required' })
  });
}

export async function syncDescription(platform, env, description, readAsset = path => readFileSync(path)) {
  if (!description.trim()) throw new Error('Refusing to publish an empty project description');
  const agent = required(env, 'GITHUB_REPOSITORY') + ' (GitHub Actions)';
  if (platform === 'modrinth') {
    await syncModrinthDescription(env, description, readAsset);
  } else if (platform === 'curseforge') {
    const project = required(env, 'CURSEFORGE_PROJECT_ID');
    if (!/^\d+$/.test(project)) throw new Error('CURSEFORGE_PROJECT_ID must be numeric');
    const form = new FormData();
    if (env.BUILD_SHA) {
      const root = 'https://raw.githubusercontent.com/' + env.GITHUB_REPOSITORY + '/' + env.BUILD_SHA + '/';
      description = description.replace(imagePattern, (match, alt, target, suffix = '') =>
        target.startsWith('docs/images/') ? '![' + alt + '](' + root + target + suffix + ')' : match);
    }
    form.append('metadata', JSON.stringify({ description, descriptionType: 'markdown' }));
    await request('https://minecraft.curseforge.com/api/projects/' + project + '/update-project', {
      method: 'POST', headers: { 'X-Api-Token': required(env, 'CURSEFORGE_TOKEN'), 'User-Agent': agent }, body: form
    });
  } else {
    throw new Error('Unknown description destination');
  }
}

async function publishModrinth(env, agent, info, changelog, file, bytes) {
  const project = required(env, 'MODRINTH_PROJECT_ID');
  const headers = { Authorization: required(env, 'MODRINTH_TOKEN'), 'User-Agent': agent };
  const api = 'https://api.modrinth.com/v2';
  const versions = await request(api + '/project/' + encodeURIComponent(project) + '/version', { headers }, true);
  const matches = versions.filter(v => v.version_number === info.version &&
    v.game_versions.includes(info.mc) && v.loaders.includes('neoforge'));
  if (matches.length > 1) throw new Error('Multiple matching Modrinth versions. Refusing an ambiguous update.');
  const metadata = {
    name: info.title, version_type: info.channel, changelog,
    dependencies: recommended.map(mod => ({ project_id: mod.id, dependency_type: 'optional' }))
  };
  const form = new FormData();
  const existing = matches[0];
  if (!existing) {
    form.append('data', JSON.stringify({
      ...metadata, project_id: project, version_number: info.version, game_versions: [info.mc],
      loaders: ['neoforge'], environment: 'client_and_server', featured: false, file_parts: ['file'], primary_file: 'file'
    }));
    form.append('file', file, info.filename);
    await request(api + '/version', { method: 'POST', headers, body: form });
    return;
  }
  const url = api + '/version/' + encodeURIComponent(existing.id);
  const hash = createHash('sha512').update(bytes).digest('hex');
  const found = existing.files.find(f => f.hashes.sha512 === hash);
  if (!found) {
    // Keep the previous primary usable until the replacement has uploaded successfully.
    form.append('data', '{}');
    form.append('file', file, info.filename.replace(/\.jar$/, '-' + hash.slice(0, 12) + '.jar'));
    await request(url + '/file', { method: 'POST', headers, body: form });
  }
  if (!found?.primary) metadata.primary_file = ['sha512', hash];
  await request(url, { method: 'PATCH', headers: { ...headers, 'Content-Type': 'application/json' },
    body: JSON.stringify(metadata) });
}

const receiptPattern = /<!-- ar-curseforge (\d+) (sha256:[a-f0-9]{64}) (\d+) -->/g;

async function publishCurseForge(env, agent, info, changelog, file, digest, gh, live) {
  const project = required(env, 'CURSEFORGE_PROJECT_ID');
  if (!/^\d+$/.test(project)) throw new Error('CURSEFORGE_PROJECT_ID must be numeric');
  const headers = { 'X-Api-Token': required(env, 'CURSEFORGE_TOKEN'), 'User-Agent': agent };
  const api = 'https://minecraft.curseforge.com/api';
  const names = [info.mc, 'NeoForge', 'Client', 'Server'];
  const versions = await request(api + '/game/versions', { headers }, true).catch(error => {
    if (!error.challenge) throw error;
    console.warn('CurseForge version lookup received a Cloudflare challenge. Using gameVersionNames.');
    return null;
  });
  const gameVersions = versions && names.map(name => {
    const match = versions.find(v => v.name.toLowerCase() === name.toLowerCase());
    if (!Number.isInteger(match?.id)) throw new Error('Unknown CurseForge game version ' + name);
    return match.id;
  });
  // The author upload API returns a file ID but has no file-list endpoint.
  // Match only receipts backed by the exact uploaded GitHub JAR.
  let fileID, previousBuild = false;
  for (let page = 1; !fileID; page++) {
    const releases = await gh('?per_page=100&page=' + page);
    for (const r of releases) {
      const asset = r.assets.find(a => a.name === info.filename);
      if (!asset) continue;
      if (asset.digest !== digest) { previousBuild = true; continue; }
      const receipt = [...(r.body ?? '').matchAll(receiptPattern)].find(m => m[1] === project && m[2] === digest);
      if (receipt) { fileID = Number(receipt[3]); break; }
    }
    if (releases.length < 100) break;
  }
  const form = new FormData();
  form.append('metadata', JSON.stringify({
    fileID, displayName: info.title, changelog, changelogType: 'markdown',
    ...(gameVersions ? { gameVersions } : { gameVersionNames: names }), releaseType: info.channel,
    relations: { projects: recommended.map(mod => ({ slug: mod.slug, projectID: mod.cf, type: 'optionalDependency' })) }
  }));
  if (!fileID) form.append('file', file, previousBuild
    ? info.filename.replace(/\.jar$/, '-' + digest.slice(7,19) + '.jar') : info.filename);
  const { changelog: notes, ...metadata } = JSON.parse(form.get('metadata'));
  console.log('CurseForge request', JSON.stringify({
    operation: fileID ? 'update-file' : 'upload-file', project, metadata,
    changelogBytes: Buffer.byteLength(notes), filename: form.get('file')?.name, bytes: file.size, digest
  }));
  const result = await request(api + '/projects/' + project + (fileID ? '/update-file' : '/upload-file'),
    { method: 'POST', headers, body: form }, !fileID);
  if (!fileID) {
    if (!Number.isSafeInteger(result.id)) throw new Error('Missing CurseForge file ID. Verify upload before retrying.');
    const receipt = '<!-- ar-curseforge ' + project + ' ' + digest + ' ' + result.id + ' -->';
    console.log('CurseForge file ID', result.id);
    const latest = await gh('/' + live.id);
    await gh('/' + live.id, 'PATCH', { body: latest.body + '\n\n' + receipt });
  }
}

function githubReleases(env) {
  const repo = required(env, 'GITHUB_REPOSITORY');
  const api = 'https://api.github.com/repos/' + repo + '/releases';
  const headers = { Authorization: 'Bearer ' + required(env, 'GH_TOKEN'), 'User-Agent': repo + ' (GitHub Actions)' };
  return (suffix, method = 'GET', payload) => request(api + suffix, {
    headers: { ...headers, 'Content-Type': 'application/json' }, method, body: JSON.stringify(payload)
  }, true);
}

async function isRetryPush(event, env) {
  if (env.GITHUB_EVENT_NAME !== 'push' || event.ref !== 'refs/heads/1.21.1' ||
      event.created || event.deleted || event.forced || event.after !== env.GITHUB_SHA) return false;
  const repo = required(env, 'GITHUB_REPOSITORY');
  const diff = await request('https://api.github.com/repos/' + repo + '/compare/' + event.before + '...' + event.after,
    {headers: {Authorization: 'Bearer ' + required(env, 'GH_TOKEN'), 'User-Agent': repo}}, true);
  const script = path => /^\.github\/scripts\/(?:release|release\.test|rolling|version|modrinth-notes|curseforge-local\.test)\.mjs$/.test(path);
  const allowed = path => script(path) || /^\.github\/workflows\/(?:release-tests|retry-curseforge)\.yml$/.test(path);
  const files = diff.files ?? [];
  return diff.status === 'ahead' && files.length < 300 && files.some(f => script(f.filename)) &&
    files.every(f => allowed(f.filename) && (!f.previous_filename || allowed(f.previous_filename)));
}

export async function selectRetry(event, env) {
  if (env.GITHUB_EVENT_NAME === 'workflow_dispatch') {
    if (env.GITHUB_REF !== 'refs/heads/1.21.1') return null;
  } else if (!await isRetryPush(event, env)) return null;

  // GitHub's /latest omits prereleases. Select once for both platform jobs.
  const gh = githubReleases(env);
  let latest;
  for (let page = 1; ; page++) {
    const releases = await gh('?per_page=100&page=' + page);
    for (const r of releases) {
      if (r.draft || !r.published_at) continue;
      if (!latest || r.published_at > latest.published_at ||
          (r.published_at === latest.published_at && r.id > latest.id)) latest = r;
    }
    if (releases.length < 100) break;
  }
  if (!latest?.body?.includes(start)) return null;
  const jars = latest.assets.filter(a => a.name.endsWith('.jar'));
  const asset = jars[0];
  if (jars.length !== 1 || asset.state !== 'uploaded' || asset.uploader?.login !== 'github-actions[bot]' ||
      !/^sha256:[a-f0-9]{64}$/.test(asset.digest)) return null;
  const version = jarVersion(asset);
  return version ? {id:latest.id, version, digest:asset.digest} : null;
}

function jarVersion(asset) {
  return asset.name.match(/^advancedrocketry-(\d+(?:\.\d+){1,3}(?:[-+][a-zA-Z0-9.+-]+)?)\.jar$/)?.[1];
}

export async function retryRelease(platform, env, properties) {
  if (!['modrinth','curseforge'].includes(platform)) throw new Error('Unknown retry destination');
  const id = required(env, 'RELEASE_ID');
  if (!/^[1-9]\d*$/.test(id)) throw new Error('Expected a numeric GitHub release ID');
  const gh = githubReleases(env);
  const live = await gh('/' + id);
  const jars = live.assets.filter(a => a.name.endsWith('.jar') && a.state === 'uploaded');
  if (live.draft || String(live.id) !== id || jars.length !== 1 || !live.body?.includes(start))
    throw new Error('Expected a published release with one tested JAR');
  const asset = jars[0];
  if (env.EXPECTED_DIGEST && env.EXPECTED_DIGEST !== asset.digest)
    throw new Error('Release attachment changed after selection');
  const version = jarVersion(asset);
  if (!version) throw new Error('Only explicitly versioned Advanced Rocketry JARs can be published externally');
  const info = modInfo(properties, version, live.prerelease ? 'beta' : 'release');
  if (asset.name !== info.filename || !asset.digest?.startsWith('sha256:'))
    throw new Error('Cannot verify release JAR');
  const download = await fetch(asset.browser_download_url, { signal: AbortSignal.timeout(120000) });
  if (!download.ok) throw new Error('GitHub JAR download returned HTTP ' + download.status);
  const bytes = Buffer.from(await download.arrayBuffer());
  const digest = 'sha256:' + createHash('sha256').update(bytes).digest('hex');
  if (asset.digest !== digest) throw new Error('GitHub JAR digest mismatch');
  const changelog = live.body.replace(receiptPattern, '').replace(start, '').replace(end, '').trim();
  const file = new Blob([bytes], { type: 'application/java-archive' });
  const agent = env.GITHUB_REPOSITORY + ' (GitHub Actions)';
  if (platform === 'modrinth') return publishModrinth(env, agent, info, changelog, file, bytes);
  return publishCurseForge(env, agent, info, changelog, file, digest, gh, live);
}

export async function publish(platform, env, event, properties, readJar, gitApi) {
  const { release } = event;
  if (event.action !== 'published' || !release?.id || release.draft) throw new Error('Expected a published release');
  const explicit = explicitVersion(release);
  const version = required(env, 'MOD_VERSION');
  if (explicit ? version !== explicit.version : !/^\d{4}-\d{2}-\d{2}-[1-9]\d*$/.test(version))
    throw new Error('Workflow version does not match the release');
  if (!explicit && platform !== 'github') throw new Error('Unnumbered betas are GitHub-only');
  const info = modInfo(properties, version, explicit?.channel ?? 'beta');
  const repo = required(env, 'GITHUB_REPOSITORY');
  const agent = repo + ' (GitHub Actions)';
  const gh = githubReleases(env);
  const path = '/' + release.id;
  const live = await gh(path);
  const alreadyUpdated = live.name === info.title && live.body?.includes(start) && live.body.includes(end);
  const rolling = isRolling(release.tag_name);
  const base = permanentTag(version, info.channel);
  let tag = rolling ? base : release.tag_name;
  if (rolling && alreadyUpdated && live.tag_name === base + '-r' + release.id) tag = live.tag_name;
  const expectedTag = alreadyUpdated ? tag : release.tag_name;
  if (live.tag_name !== expectedTag || live.draft || (live.name !== release.name && !alreadyUpdated))
    throw new Error('Release changed since the event. Check the release before retrying.');
  const bytes = readJar(info.filename);
  const digest = 'sha256:' + createHash('sha256').update(bytes).digest('hex');
  const asset = live.assets.find(a => a.name === info.filename);
  if (asset && (asset.state !== 'uploaded' || asset.digest !== digest))
    throw new Error('Existing GitHub asset differs or is incomplete. Refusing to overwrite ' + info.filename);

  if (platform === 'github') {
    if (rolling && !alreadyUpdated) tag = releaseTag(base, release.id, required(env, 'BUILD_SHA'), gitApi);
    const channel = rolling ? archive(release.tag_name, tag, required(env, 'BUILD_SHA'), gitApi) : null;
    if (channel && alreadyUpdated) {
      if (!asset) throw new Error('Archived release is missing its tested JAR');
      // Never delete a channel reused by a later publication on a retry.
      if (channel.original && channel.original === env.GITHUB_SHA)
        channel.cleanup(release.id, info.filename);
      return;
    }
    if (channel && (!channel.original || (env.GITHUB_SHA && channel.original !== env.GITHUB_SHA)))
      throw new Error('Channel tag changed during the build');
    channel?.save();
    const notes = await gh('/generate-notes', 'POST', { tag_name: tag });
    const body = releaseBody(info, live.body ?? '', notes.body);
    if (!asset) {
      const url = new URL('https://uploads.github.com/repos/' + repo + '/releases' + path + '/assets');
      url.searchParams.set('name', info.filename);
      const headers = { Authorization: 'Bearer ' + required(env, 'GH_TOKEN'), 'User-Agent': agent };
      await request(url, { method: 'POST', headers: { ...headers, 'Content-Type': 'application/java-archive' }, body: bytes });
    }
    const stable = info.channel === 'release';
    await gh(path, 'PATCH', { tag_name: tag, name: info.title, body, prerelease: !stable, make_latest: String(stable) });
    channel?.cleanup(release.id, info.filename);
    return;
  }

  if (!asset || !live.body?.includes(start)) throw new Error('GitHub release not ready');
  const changelog = live.body.replace(receiptPattern, '').replace(start, '').replace(end, '').trim();
  const file = new Blob([bytes], { type: 'application/java-archive' });
  if (platform === 'modrinth') return publishModrinth(env, agent, info, changelog, file, bytes);
  if (platform === 'curseforge') return publishCurseForge(env, agent, info, changelog, file, digest, gh, live);
  throw new Error('Unknown release destination');
}

export const retryCurseForge = (env, properties) => retryRelease('curseforge', env, properties);

if (import.meta.main && process.argv[2] === '--select-retry') {
  const plan = await selectRetry(JSON.parse(readFileSync(process.env.GITHUB_EVENT_PATH, 'utf8')), process.env);
  if (plan) {
    console.log('Reusing tested GitHub release', plan.id, plan.version, plan.digest);
    for (const [key,value] of Object.entries(plan)) appendFileSync(process.env.GITHUB_OUTPUT, key + '=' + value + '\n');
  } else if (process.env.GITHUB_EVENT_NAME === 'workflow_dispatch') {
    throw new Error('Manual retry requires branch 1.21.1 and a verified, explicitly versioned latest release');
  } else console.log('No eligible release changes or versioned release. Skipping publication.');
} else if (import.meta.main && process.argv[3] === '--retry') {
  await retryRelease(process.argv[2], process.env, readFileSync('gradle.properties', 'utf8'));
} else if (import.meta.main && process.argv[3] === '--description') {
  await syncDescription(process.argv[2], process.env, readFileSync('MOD_DESCRIPTION.md', 'utf8'));
} else if (import.meta.main) {
  const event = JSON.parse(readFileSync(process.env.GITHUB_EVENT_PATH, 'utf8'));
  await publish(process.argv[2], process.env, event, readFileSync('gradle.properties', 'utf8'),
    filename => readFileSync('dist/' + filename));
}
