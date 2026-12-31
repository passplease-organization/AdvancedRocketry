import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { buildPlan, dailyVersion, explicitVersion, versionLabel } from './version.mjs';
import { modInfo, publish, releaseBody, syncDescription } from './release.mjs';

const properties = readFileSync('gradle.properties', 'utf8');
const jar = Buffer.from('test artifact');
const env = {
  GITHUB_REPOSITORY: 'example/mod', MOD_VERSION: '1.0.0', GH_TOKEN: 'test-only',
  MODRINTH_PROJECT_ID: 'myMod', MODRINTH_TOKEN: 'test-only',
  CURSEFORGE_PROJECT_ID: '123', CURSEFORGE_TOKEN: 'test-only'
};

test('preserve hand-written text without repeating the generated section', () => {
  const info = modInfo(properties, '1.0.0', 'release');
  const text = '手写说明 / Notes\n\n- Keep this';
  const first = releaseBody(info, text, 'PR #1');
  assert.equal(releaseBody(info, first, 'PR #1'), first);
  assert.equal(releaseBody(info, first, 'PR #2'), releaseBody(info, text, 'PR #2'));
  assert.throws(() => modInfo(properties, '../bad', 'release'));
});

for (const prerelease of [false, true]) {
  test('title overrides the GitHub checkbox and publishes identical bytes, beta=' + prerelease, async t => {
    const release = { id: 42, tag_name: 'v9.9.9', name: prerelease ? 'beta 1.0.0' : 'release 1.0.0', prerelease: !prerelease, body: '手写 / Manual', assets: [] };
    const event = { action: 'published', release: structuredClone(release) };
    const info = modInfo(properties, env.MOD_VERSION, prerelease ? 'beta' : 'release');
    const uploaded = [];
    const run = (target, config = env) => publish(target, config, event, properties, name => {
      assert.equal(name, info.filename);
      return jar;
    });
    t.mock.method(globalThis, 'fetch', async (url, options) => {
      const { hostname, pathname, searchParams } = new URL(url);
      if (hostname === 'api.github.com') {
        if (pathname.endsWith('/generate-notes')) {
          assert.equal(JSON.parse(options.body).tag_name, release.tag_name);
          return Response.json({ body: 'PR #7' });
        }
        assert.equal(pathname, '/repos/example/mod/releases/42');
        if (options.method === 'PATCH') Object.assign(release, JSON.parse(options.body));
        return Response.json(release);
      }
      uploaded.push(hostname);
      if (hostname === 'uploads.github.com') {
        assert.equal(searchParams.get('name'), info.filename);
        assert.deepEqual(options.body, jar);
        release.assets.push({ name: info.filename, state: 'uploaded',
          digest: 'sha256:' + createHash('sha256').update(jar).digest('hex') });
      } else {
        const file = options.body.get('file');
        assert.equal(file.name, info.filename);
        assert.deepEqual(Buffer.from(await file.arrayBuffer()), jar);
        const mr = hostname === 'api.modrinth.com';
        const data = JSON.parse(options.body.get(mr ? 'data' : 'metadata'));
        assert.equal(mr ? data.version_type : data.releaseType, prerelease ? 'beta' : 'release');
        assert.match(data.changelog, /手写 \/ Manual/);
        assert.match(data.changelog, /PR #7/);
        if (mr) {
          assert.equal(data.version_number, info.version);
          assert.deepEqual(data.dependencies.map(d => d.project_id), ['LNytGWDc','u6dRKJwZ','fRiHVvU7','oWaK0Q19','Ce6I4WUE']);
          assert.ok(data.dependencies.every(d => d.dependency_type === 'optional'));
          assert.deepEqual(data.loaders, ['neoforge']);
          assert.deepEqual(data.game_versions, [info.mc]);
        } else {
          assert.equal(pathname, '/api/projects/123/upload-file');
          assert.deepEqual(data.gameVersionNames, [info.mc, 'NeoForge']);
          assert.deepEqual(data.relations.projects.map(p => p.slug), ['create','jei','emi','create-aeronautics','mekanism']);
          assert.ok(data.relations.projects.every(p => p.type === 'optionalDependency'));
        }
      }
      return Response.json({ id: 1 });
    });
    await run('github');
    await run('github');
    assert.equal(release.name, info.title);
    assert.equal(release.prerelease, prerelease);
    assert.equal(release.make_latest, String(!prerelease));
    assert.match(release.body, /Create, JEI, EMI, Create: Aeronautics, Mekanism/);
    assert.ok(!release.name.includes(release.tag_name));
    assert.deepEqual(release.body.split("## 简体中文").map(section => section.match(/PR #7/g)?.length), [1, 1]);
    await assert.rejects(run('modrinth', { ...env, MODRINTH_TOKEN: '' }), /MODRINTH_TOKEN/);
    await run('modrinth');
    await run('curseforge');
    assert.deepEqual(uploaded, ['uploads.github.com', 'api.modrinth.com', 'minecraft.curseforge.com']);
    release.name = 'release 2.0.0';
    await assert.rejects(run('github'), /Release changed/);
    release.name = info.title;
    release.assets[0].digest = 'sha256:wrong';
    await assert.rejects(run('github'), /Refusing to overwrite/);
    release.draft = true;
    await assert.rejects(run('github'), /Release changed/);
  });
}

test('sync the shared description, upload Modrinth gallery images and accept empty responses', async t => {
  const text = readFileSync('MOD_DESCRIPTION.md', 'utf8');
  const gallery = [];
  const files = new Map();
  const bodies = [];
  let curseforgeBody;
  let uploads = 0;
  let deletes = 0;
  const changed = Buffer.from('changed image');
  let liftoffOverride;
  const mock = t.mock.method(globalThis, 'fetch', async (url, options = {}) => {
    const target = new URL(url);
    if (target.hostname === 'cdn.modrinth.com') {
      const bytes = files.get(target.href);
      return new Response(bytes ?? null, { status: bytes ? 200 : 404 });
    }
    if (target.hostname === 'api.modrinth.com') {
      assert.equal(target.pathname, '/v2/project/myMod' +
        (options.method === 'POST' || options.method === 'DELETE' ? '/gallery' : ''));
      assert.equal(options.headers.Authorization, 'test-only');
      if (options.method === 'GET' || !options.method) {
        assert.equal(options.method ?? 'GET', 'GET');
        return Response.json({ gallery });
      }
      if (options.method === 'PATCH') {
        assert.equal(options.headers['Content-Type'], 'application/json');
        bodies.push(JSON.parse(options.body).body);
        return new Response(null, { status: 204 });
      }
      if (options.method === 'DELETE') {
        const index = gallery.findIndex(item => item.url === target.searchParams.get('url'));
        assert.ok(index >= 0);
        files.delete(gallery[index].url);
        gallery.splice(index, 1);
        deletes++;
        return new Response(null, { status: 204 });
      }
      assert.equal(options.method, 'POST');
      assert.equal(options.headers['Content-Type'], 'image/png');
      const path = target.searchParams.get('description');
      assert.equal(target.searchParams.get('ext'), 'png');
      assert.equal(target.searchParams.get('featured'), 'false');
      assert.equal(target.searchParams.get('title'), path.split('/').pop());
      const bytes = Buffer.from(options.body);
      assert.deepEqual(bytes, path.endsWith('/liftoff.png') && liftoffOverride ? liftoffOverride : readFileSync(path));
      const itemUrl = 'https://cdn.modrinth.com/data/myMod/images/' + uploads + '-' + target.searchParams.get('title');
      uploads++;
      files.set(itemUrl, bytes);
      gallery.push({ url: itemUrl, title: target.searchParams.get('title'), description: path,
        ordering: Number(target.searchParams.get('ordering')) });
      return new Response(null, { status: 204 });
    }
    assert.equal(target.hostname, 'minecraft.curseforge.com');
    assert.equal(target.pathname, '/api/projects/123/update-project');
    assert.equal(options.method, 'POST');
    curseforgeBody = JSON.parse(options.body.get('metadata'));
    return new Response(null, { status: 204 });
  });
  for (const platform of ['modrinth', 'curseforge'])
    await assert.rejects(syncDescription(platform, env, '  '), /empty/);
  await syncDescription('modrinth', env, text);
  assert.equal(uploads, 4);
  assert.deepEqual(gallery.map(item => item.description), [
    'docs/images/advanced-rocketry/liftoff.png',
    'docs/images/advanced-rocketry/lathe.png',
    'docs/images/advanced-rocketry/moon.png',
    'docs/images/advanced-rocketry/orbit.png'
  ]);
  assert.equal((bodies[0].match(/https:\/\/cdn\.modrinth\.com\/data\/myMod\/images\//g) ?? []).length, 8);
  assert.ok(!bodies[0].includes('docs/images/advanced-rocketry/'));
  await syncDescription('modrinth', env, text);
  assert.equal(uploads, 4);
  assert.equal(deletes, 0);
  assert.equal(bodies[1], bodies[0]);
  liftoffOverride = changed;
  await syncDescription('modrinth', env, text, path =>
    path.endsWith('/liftoff.png') ? changed : readFileSync(path));
  assert.equal(uploads, 5);
  assert.equal(deletes, 1);
  assert.equal(gallery.length, 4);
  assert.equal(gallery.find(item => item.description.endsWith('/liftoff.png')).url,
    'https://cdn.modrinth.com/data/myMod/images/4-liftoff.png');
  assert.ok(bodies[2].includes('https://cdn.modrinth.com/data/myMod/images/4-liftoff.png'));
  await syncDescription('curseforge', env, text);
  assert.deepEqual(curseforgeBody, { description: text, descriptionType: 'markdown' });
  mock.mock.mockImplementation(async () => new Response(null, { status: 403 }));
  await assert.rejects(syncDescription('modrinth', env, text), /HTTP 403/);
});

test('only the original title supplies a version', () => {
  for (const tag of ['release 1.0.0', 'Release-v1.0.0', 'release/1.0.0', 'release_1.0.0'])
    assert.deepEqual(versionLabel(tag), { version: '1.0.0', channel: 'release' });
  for (const tag of ['1.0.0','v1.0.0','beta-1.0.0','beta 1.0.0'])
    assert.deepEqual(versionLabel(tag), { version: '1.0.0', channel: 'beta' });
  assert.equal(versionLabel('v2.3.1-beta.2').version, '2.3.1-beta.2');
  assert.deepEqual(explicitVersion({ tag_name: 'release', name: '1.0.0' }), { version: '1.0.0', channel: 'release' });
  assert.equal(explicitVersion({ tag_name: 'snapshot', name: 'release 1.0.0' }).channel, 'release');
  assert.deepEqual(explicitVersion({ tag_name: 'v1.0.0', name: 'release 2.0.0' }), { version: '2.0.0', channel: 'release' });
  assert.equal(explicitVersion({ tag_name: 'release', name: 'beta 1.0.0' }).channel, 'beta');
  assert.equal(explicitVersion({ tag_name: 'release-1.0.0', name: '' }), null);
  for (const tag of ['beta', 'test/$(echo hi)', 'testing-1.0.0', '../1.0.0', 'release-1.2.3\nextra=1'])
    assert.equal(versionLabel(tag), null);
});

test('CI has its own workflow version and never publishes', async () => {
  for (const GITHUB_EVENT_NAME of ['push', 'pull_request', 'workflow_dispatch'])
    assert.deepEqual(await buildPlan({}, { GITHUB_EVENT_NAME, GITHUB_RUN_NUMBER: '42' }, 'advancedrocketry'),
      { version: '0.0.0-ci.42', channel: 'beta', external: false });
});

test('numbered releases use no history and enable both platforms', async () => {
  for (const channel of ['release','beta']) {
    const event = { action: 'published', release: { id: 3, tag_name: channel, name: '1.0.0' } };
    const plan = await buildPlan(event, { GITHUB_EVENT_NAME: 'release' }, 'advancedrocketry');
    assert.deepEqual(plan, { version: '1.0.0', channel, external: true });
    assert.equal(modInfo(properties, plan.version, channel).filename, 'advancedrocketry-1.0.0.jar');
  }
});

test('automatic numbers reset at midnight in China and survive retries, gaps and concurrent releases', () => {
  const current = { id: 4, tag_name: 'nightly', published_at: '2026-12-31T16:00:00Z' };
  const number = rows => dailyVersion(current, rows, 'advancedrocketry');
  const asset = n => [{ name: 'advancedrocketry-2027-01-01-' + n + '.jar' }];
  assert.equal(number([]), '2027-01-01-1');
  assert.equal(number([{...current,id:1,published_at:'2026-12-31T15:59:59Z'}, {...current,id:2,name:'1.0.0'},
    {...current,id:3}, current, {...current,id:5}, {...current,id:6,draft:true}]), '2027-01-01-2');
  assert.equal(number([{...current,id:2,assets:asset(4)}]), '2027-01-01-5');
  assert.equal(number([{...current,id:3}, {...current,id:2,assets:asset(4)}]), '2027-01-01-6');
  assert.equal(number([{...current,assets:asset(4)}]), '2027-01-01-4');
});

test('unversioned beta paginates releases, patches GitHub and refuses external uploads', async t => {
  const live = { id: 52, tag_name: 'v9.9.9', published_at: '2026-06-01T01:02:03Z', assets: [], prerelease: false };
  const event = { action: 'published', release: structuredClone(live) };
  const cfg = { ...env, GITHUB_EVENT_NAME:'release' };
  const mock = t.mock.method(globalThis, 'fetch', async (url, opts) => {
    const u = new URL(url);
    if (u.hostname === 'uploads.github.com') {
      assert.equal(u.searchParams.get('name'), 'advancedrocketry-2026-06-01-2.jar');
      return new Response(null, { status: 201 });
    }
    assert.equal(u.hostname, 'api.github.com');
    if (u.searchParams.has('page'))
      return Response.json(u.searchParams.get('page') === '1' ? Array(100).fill({ draft: true }) : [{ ...live, id: 51 }]);
    if (u.pathname.endsWith('/generate-notes')) return Response.json({ body: 'Test' });
    if (opts.method === 'PATCH') Object.assign(live, JSON.parse(opts.body));
    return Response.json(live);
  });
  const plan = await buildPlan(event, cfg, 'advancedrocketry');
  assert.deepEqual(plan, {version:'2026-06-01-2',channel:'beta',external:false});
  cfg.MOD_VERSION = plan.version;
  await publish('github', cfg, event, properties, () => jar);
  assert.equal(live.name, modInfo(properties, plan.version, 'beta').title);
  assert.equal(live.make_latest, 'false');
  assert.equal(live.prerelease, true);
  const calls = mock.mock.callCount();
  for (const platform of ['modrinth','curseforge'])
    await assert.rejects(publish(platform, cfg, event, properties, () => jar), /GitHub-only/);
  assert.equal(mock.mock.callCount(), calls);
});

test('English precedes Chinese in release titles, instructions and changelogs', () => {
  for (const channel of ['beta', 'release']) {
    const info = modInfo(properties, '1.0.0', channel);
    assert.match(info.title, /^AdvancedRocket.*1\.0\.0 .* \/ 高级火箭/);
    const notes = "## What's Changed\n### Bug fixes / 错误修复\n* Fix #7\n**Full Changelog**: https://example.com/log";
    const body = releaseBody(info, '', notes);
    const [en, zh] = body.split('## 简体中文');
    assert.match(en, /## English.*Installation.*Bug fixes.*Fix #7.*Full changelog/s);
    assert.doesNotMatch(en, /错误修复/);
    assert.match(zh, /安装说明.*更新记录.*错误修复.*Fix #7.*完整更新记录/s);
    assert.equal(releaseBody(info, body, notes), body);
  }
});
