import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { explicitVersion } from './version.mjs';

const recommended = [
  { name: 'Create', slug: 'create', id: 'LNytGWDc' },
  { name: 'JEI', slug: 'jei', id: 'u6dRKJwZ' },
  { name: 'EMI', slug: 'emi', id: 'fRiHVvU7' },
  { name: 'Create: Aeronautics', slug: 'create-aeronautics', id: 'oWaK0Q19' },
  { name: 'Mekanism', slug: 'mekanism', id: 'Ce6I4WUE' }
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

async function request(url, options, parseJson = false) {
  const response = await fetch(url, { ...options, redirect: 'error', signal: AbortSignal.timeout(120000) });
  if (!response.ok) throw new Error(new URL(url).host + ' returned HTTP ' + response.status);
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
        const response = await fetch(item.url, { signal: AbortSignal.timeout(120000) });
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
    let links = new Map([...known].map(([path, item]) => [path, item.url]));
    if (changed) {
      const updated = await request(url, { headers }, true);
      links = new Map((updated.gallery ?? []).filter(item => item.description)
        .map(item => [item.description, item.url]));
    }
    body = description.replace(imagePattern, (match, alt, target, suffix) => {
      if (/^[a-z][a-z0-9+.-]*:/i.test(target) || target.startsWith('//')) return match;
      const link = links.get(decodeURIComponent(target));
      if (!link) throw new Error('Modrinth gallery did not return an image for ' + target);
      return '![' + alt + '](' + link + suffix + ')';
    });
  }
  await request(url, {
    method: 'PATCH', headers: { ...headers, 'Content-Type': 'application/json' },
    body: JSON.stringify({ body })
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
    form.append('metadata', JSON.stringify({ description, descriptionType: 'markdown' }));
    await request('https://minecraft.curseforge.com/api/projects/' + project + '/update-project', {
      method: 'POST', headers: { 'X-Api-Token': required(env, 'CURSEFORGE_TOKEN'), 'User-Agent': agent }, body: form
    });
  } else {
    throw new Error('Unknown description destination');
  }
}

export async function publish(platform, env, event, properties, readJar) {
  const { release } = event;
  if (event.action !== 'published' || !release?.id || release.draft) throw new Error('Expected a published release');
  const explicit = explicitVersion(release);
  const version = required(env, 'MOD_VERSION');
  if (explicit ? version !== explicit.version : !/^\d{4}-\d{2}-\d{2}-[1-9]\d*$/.test(version))
    throw new Error('Workflow version does not match the release');
  if (!explicit && platform !== 'github') throw new Error('Unnumbered betas are GitHub-only');
  const info = modInfo(properties, version, explicit?.channel ?? 'beta');
  const repo = required(env, 'GITHUB_REPOSITORY');
  const api = 'https://api.github.com/repos/' + repo + '/releases';
  const agent = repo + ' (GitHub Actions)';
  const headers = { Authorization: 'Bearer ' + required(env, 'GH_TOKEN'), 'User-Agent': agent };
  const gh = (suffix, method = 'GET', payload) => request(api + suffix, {
    headers: { ...headers, 'Content-Type': 'application/json' }, method, body: JSON.stringify(payload)
  }, true);
  const path = '/' + release.id;
  const live = await gh(path);
  const alreadyUpdated = live.name === info.title && live.body?.includes(start) && live.body.includes(end);
  if (live.tag_name !== release.tag_name || live.draft || (live.name !== release.name && !alreadyUpdated))
    throw new Error('Release changed since the event. Check the release before retrying.');
  const bytes = readJar(info.filename);
  const digest = 'sha256:' + createHash('sha256').update(bytes).digest('hex');
  const asset = live.assets.find(a => a.name === info.filename);
  if (asset && (asset.state !== 'uploaded' || asset.digest !== digest))
    throw new Error('Existing GitHub asset differs or is incomplete. Refusing to overwrite ' + info.filename);

  if (platform === 'github') {
    const notes = await gh('/generate-notes', 'POST', { tag_name: live.tag_name });
    const body = releaseBody(info, live.body ?? '', notes.body);
    if (!asset) {
      const url = new URL('https://uploads.github.com/repos/' + repo + '/releases' + path + '/assets');
      url.searchParams.set('name', info.filename);
      await request(url, { method: 'POST', headers: { ...headers, 'Content-Type': 'application/java-archive' }, body: bytes });
    }
    const stable = info.channel === 'release';
    await gh(path, 'PATCH', { name: info.title, body, prerelease: !stable, make_latest: String(stable) });
    return;
  }

  if (!asset || !live.body?.includes(start)) throw new Error('GitHub release not ready');
  const changelog = live.body.replace(start, '').replace(end, '').trim();
  const form = new FormData();
  const file = new Blob([bytes], { type: 'application/java-archive' });
  if (platform === 'modrinth') {
    const project = required(env, 'MODRINTH_PROJECT_ID');
    const token = required(env, 'MODRINTH_TOKEN');
    form.append('data', JSON.stringify({
      project_id: project, name: info.title, version_number: info.version, version_type: info.channel,
      game_versions: [info.mc], loaders: ['neoforge'], changelog,
      dependencies: recommended.map(mod => ({ project_id: mod.id, dependency_type: 'optional' })),
      featured: false, file_parts: ['file'], primary_file: 'file'
    }));
    form.append('file', file, info.filename);
    await request('https://api.modrinth.com/v2/version', {
      method: 'POST', headers: { Authorization: token, 'User-Agent': agent }, body: form
    });
  } else if (platform === 'curseforge') {
    const project = required(env, 'CURSEFORGE_PROJECT_ID');
    if (!/^\d+$/.test(project)) throw new Error('CURSEFORGE_PROJECT_ID must be numeric');
    const token = required(env, 'CURSEFORGE_TOKEN');
    form.append('metadata', JSON.stringify({
      displayName: info.title, changelog, changelogType: 'markdown',
      gameVersionNames: [info.mc, 'NeoForge'], releaseType: info.channel,
      relations: { projects: recommended.map(mod => ({ slug: mod.slug, type: 'optionalDependency' })) }
    }));
    form.append('file', file, info.filename);
    await request('https://minecraft.curseforge.com/api/projects/' + project + '/upload-file', {
      method: 'POST', headers: { 'X-Api-Token': token, 'User-Agent': agent }, body: form
    });
  } else {
    throw new Error('Unknown release destination');
  }
}

if (import.meta.main && process.argv[3] === '--description') {
  await syncDescription(process.argv[2], process.env, readFileSync('MOD_DESCRIPTION.md', 'utf8'));
} else if (import.meta.main) {
  const event = JSON.parse(readFileSync(process.env.GITHUB_EVENT_PATH, 'utf8'));
  await publish(process.argv[2], process.env, event, readFileSync('gradle.properties', 'utf8'),
    filename => readFileSync('dist/' + filename));
}
