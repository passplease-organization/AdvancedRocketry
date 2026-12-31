import { readFileSync } from 'node:fs';
import { modInfo, releaseBody } from './release.mjs';

// Only migrate our old generated template. Leave other authors' notes alone.
export function legacyNotes(version, properties) {
  const text = (version.changelog ?? '').replaceAll('\r\n', '\n');
  const marker = '## 安装说明 / Installation\n';
  if (!text.includes(marker)) return null;
  const [manual, section] = text.split(marker);
  const split = section.indexOf('## 更新记录 / Changelog\n');
  const installation = section.slice(0, split);
  const changes = section.slice(split + '## 更新记录 / Changelog\n'.length);
  const runtime = installation.match(/Minecraft ([\d.]+)\n- 加载器 \/ Loader: NeoForge ([\d.]+) \+ Java 21/);
  const info = modInfo(properties, version.version_number, version.version_type);
  const expected = [
    '- 游戏版本 / Minecraft ' + runtime?.[1] + '\n- 加载器 / Loader: NeoForge ' + runtime?.[2] + ' + Java 21',
    '下载 `' + info.filename + '`，放入游戏的 `mods` 文件夹。',
    'Download `' + info.filename + '` and place it in your `mods` folder.',
    '推荐选装 / Recommended, optional: Create, JEI, EMI, Create: Aeronautics, Mekanism'
  ].join('\n\n');
  if (!runtime || split < 0 || installation.trim() !== expected ||
      !version.loaders.includes('neoforge') || !version.game_versions.includes(runtime[1]) ||
      text.split(marker).length !== 2)
    throw new Error('Unrecognized legacy notes. Refusing to overwrite custom content.');
  info.mc = runtime[1];
  info.neo = runtime[2];
  const notes = changes.replace(/^### (错误修复|新功能与改进|其他更新) \/ (.+)$/gm, '### $2 / $1');
  const changelog = releaseBody(info, manual, notes)
    .replace(/<!-- \/?advancedrocketry:generated -->/g, '').trim();
  return { name: info.title, changelog };
}

export async function updateNotes(env, properties) {
  if (!env.MODRINTH_TOKEN || !env.MODRINTH_PROJECT_ID || !/^[a-zA-Z0-9]+$/.test(env.VERSION_ID ?? ''))
    throw new Error('Missing Modrinth settings or invalid version ID');
  const headers = { Authorization: env.MODRINTH_TOKEN, 'User-Agent': env.GITHUB_REPOSITORY + ' (GitHub Actions)' };
  const url = 'https://api.modrinth.com/v2/project/' + encodeURIComponent(env.MODRINTH_PROJECT_ID) + '/version';
  const response = await fetch(url, { headers, redirect: 'error' });
  if (!response.ok) throw new Error('List versions HTTP ' + response.status);
  const version = (await response.json()).find(v => v.id === env.VERSION_ID);
  if (!version) throw new Error('Version ID does not belong to this project');
  const patch = legacyNotes(version, properties);
  if (!patch) return console.log('No legacy template found. Nothing changed.');
  const result = await fetch('https://api.modrinth.com/v2/version/' + version.id, {
    method: 'PATCH', headers: { ...headers, 'Content-Type': 'application/json' },
    redirect: 'error', body: JSON.stringify(patch)
  });
  if (!result.ok) throw new Error('Update version notes HTTP ' + result.status);
  console.log('Updated version notes for ' + version.id);
}

if (import.meta.main) await updateNotes(process.env, readFileSync('gradle.properties', 'utf8'));
