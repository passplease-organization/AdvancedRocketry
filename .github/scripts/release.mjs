import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';

const start = '<!-- advancedrocketry:generated -->';
const end = '<!-- /advancedrocketry:generated -->';

export function modInfo(properties, prerelease) {
  const fields = Object.fromEntries(properties.split(/\r?\n/).flatMap(line => {
    const match = /^\s*(\w+)\s*=\s*(.*?)\s*$/.exec(line);
    return match ? [[match[1], match[2]]] : [];
  }));
  const { mod_id: id, mod_name: name, mod_version: version, minecraft_version: mc, neo_version: neo } = fields;
  if (!name || ![id, version, mc, neo].every(v => v && /^[a-zA-Z0-9_.+-]+$/.test(v)))
    throw new Error('Missing or invalid mod metadata in gradle.properties');
  const channel = prerelease ? 'beta' : 'release';
  const title = '高级火箭 / ' + name + ' ' + version + (prerelease ? ' · 预发布 / Beta' : ' · 正式版 / Release');
  return { title, version, mc, neo, channel, filename: id + '-' + version + '.jar' };
}

export function releaseBody(info, current, notes) {
  const before = current.indexOf(start);
  const after = current.indexOf(end);
  if ((before >= 0 || after >= 0) && (before < 0 || after < before))
    throw new Error('Incomplete generated release section. Check the release body.');
  const manual = (before < 0 ? current : current.slice(0, before) + current.slice(after + end.length)).trim();
  const changes = notes.trim() || '本次没有自动生成的条目。 / No automatically generated entries for this release.';
  return [
    manual, start,
    '## 安装说明 / Installation',
    '- 游戏版本 / Minecraft ' + info.mc + '\n- 加载器 / Loader: NeoForge ' + info.neo + ' + Java 21',
    '下载 `' + info.filename + '`，放入游戏的 `mods` 文件夹。\n\nDownload `' + info.filename + '` and place it in your `mods` folder.',
    '## 更新记录 / Changelog', changes, end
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

export async function syncDescription(platform, env, description) {
  if (!description.trim()) throw new Error('Refusing to publish an empty project description');
  const agent = required(env, 'GITHUB_REPOSITORY') + ' (GitHub Actions)';
  if (platform === 'modrinth') {
    const project = encodeURIComponent(required(env, 'MODRINTH_PROJECT_ID'));
    await request('https://api.modrinth.com/v2/project/' + project, {
      method: 'PATCH', headers: { Authorization: required(env, 'MODRINTH_TOKEN'),
        'Content-Type': 'application/json', 'User-Agent': agent },
      body: JSON.stringify({ body: description })
    });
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
  const repo = required(env, 'GITHUB_REPOSITORY');
  const api = 'https://api.github.com/repos/' + repo + '/releases';
  const agent = repo + ' (GitHub Actions)';
  const headers = { Authorization: 'Bearer ' + required(env, 'GH_TOKEN'), 'User-Agent': agent };
  const gh = (suffix, method = 'GET', payload) => request(api + suffix, {
    headers: { ...headers, 'Content-Type': 'application/json' }, method, body: JSON.stringify(payload)
  }, true);
  const path = '/' + release.id;
  const live = await gh(path);
  if (live.tag_name !== release.tag_name || live.draft || live.prerelease !== release.prerelease)
    throw new Error('Release changed since the event. Check the release before retrying.');
  const info = modInfo(properties, live.prerelease);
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
    await gh(path, 'PATCH', { name: info.title, body });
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
      game_versions: [info.mc], loaders: ['neoforge'], changelog, dependencies: [],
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
      gameVersionNames: [info.mc, 'NeoForge'], releaseType: info.channel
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
