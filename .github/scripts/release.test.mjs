import { legacyNotes, updateNotes } from './modrinth-notes.mjs';
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { buildPlan, dailyVersion, explicitVersion, versionLabel } from './version.mjs';
import { selectRetry, retryRelease, modInfo, publish, releaseBody, retryCurseForge, syncDescription } from './release.mjs';

import { prepare, permanentTag, archive, releaseTag } from './rolling.mjs';

const properties = readFileSync('gradle.properties', 'utf8');
const curseVersions = [
  {name:'1.21.1',id:11779}, {name:'NeoForge',id:10150},
  {name:'Server',id:44}, {name:'Client',id:33}
];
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
      if (pathname === '/v2/project/myMod/version') return Response.json([]);
      if (pathname === '/api/game/versions') return Response.json(curseVersions);
      if (pathname === '/repos/example/mod/releases') return Response.json([release]);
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
          assert.equal(data.environment, 'client_and_server');
          assert.deepEqual(data.dependencies.map(d => d.project_id), ['LNytGWDc','u6dRKJwZ','fRiHVvU7','oWaK0Q19','Ce6I4WUE']);
          assert.ok(data.dependencies.every(d => d.dependency_type === 'optional'));
          assert.deepEqual(data.loaders, ['neoforge']);
          assert.deepEqual(data.game_versions, [info.mc]);
        } else {
          assert.equal(pathname, '/api/projects/123/upload-file');
          assert.deepEqual(data.gameVersions, [11779, 10150, 33, 44]);
          assert.deepEqual(data.relations.projects.map(p => p.slug), ['create','jei','emi','create-aeronautics','mekanism']);
          assert.deepEqual(data.relations.projects.map(p => p.projectID), [328085, 238222, 580555, 676721, 268560]);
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
    assert.match(release.body, /ar-curseforge 123 sha256:/);
    const handler = globalThis.fetch.mock;
    let update;
    handler.mockImplementation(async (url, options) => {
      const path = new URL(url).pathname;
      if (path === '/repos/example/mod/releases/42') return Response.json(release);
      if (path === '/repos/example/mod/releases') return Response.json([release]);
      if (path === '/api/game/versions') return Response.json(curseVersions);
      assert.equal(path, '/api/projects/123/update-file');
      assert.equal(options.body.has('file'), false);
      update = JSON.parse(options.body.get('metadata'));
      return new Response(null, {status:204});
    });
    await run('curseforge');
    assert.equal(update.fileID,1);
    assert.deepEqual(update.gameVersions, [11779, 10150, 33, 44]);
    assert.deepEqual(update.relations.projects.map(p => p.projectID), [328085, 238222, 580555, 676721, 268560]);
    assert.doesNotMatch(update.changelog,/ar-curseforge/);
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
        const data = JSON.parse(options.body);
        assert.equal(data.client_side, 'required');
        assert.equal(data.server_side, 'required');
        bodies.push(data.body);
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
  assert.doesNotMatch(bodies[0], /undefined/);
  const lathe = gallery[1];
  lathe.raw_url = lathe.url;
  lathe.url = 'https://cdn.modrinth.com/data/myMod/images/lathe_350.webp';
  files.set(lathe.url, Buffer.from('resized'));
  assert.equal(bodies[0].split('](' + lathe.raw_url + ')').length - 1, 2);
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
  await syncDescription('curseforge', {...env,BUILD_SHA:'tested'}, text);
  assert.ok(curseforgeBody.description.includes('https://raw.githubusercontent.com/example/mod/tested/docs/images/'));
  assert.doesNotMatch(curseforgeBody.description, /undefined/);
  const sample = '![Lathe](docs/images/advanced-rocketry/lathe.png "Machine")';
  await syncDescription('modrinth', env, sample);
  assert.equal(bodies.at(-1), '![Lathe](' + lathe.raw_url + ' "Machine")');
  await syncDescription('curseforge', {...env,BUILD_SHA:'tested'}, sample);
  assert.ok(curseforgeBody.description.endsWith('lathe.png "Machine")'));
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


function repository() {
  const old = 'a'.repeat(40), sha = 'b'.repeat(40);
  const refs = new Map([['beta', old], ['release', old]]);
  const live = { id: 22, tag_name: 'beta', name: '0.0.2', prerelease: true, assets: [] };
  function call(path, method, data) {
    if (path.startsWith('git/ref/tags/')) return { object: { type: 'commit', sha: refs.get(path.split('/').pop()) } };
    if (path.startsWith('git/matching-refs/')) return [...refs].map(([tag, sha]) => ({ref:'refs/tags/'+tag, object:{sha,type:"commit"}}));
    if (path === 'git/refs') {
      assert.equal(method, 'POST');
      const name = data.ref.split('/').pop();
      assert.ok(!refs.has(name));
      return refs.set(name, data.sha);
    }
    if (path === 'compare/' + old + '...' + sha) return { status:'ahead' };
    if (path.startsWith('git/refs/tags/')) {
      assert.equal(method, 'DELETE');
      return refs.delete(path.split('/').pop());
    }
    if (path === 'releases/tags/v0.0.1') return {id:11};
    if (path === 'releases/tags/beta') return live.tag_name === 'beta' ? live : null;
    if (path === 'releases/22') return Object.assign(live, data);
    assert.fail(path);
  }
  return { old, sha, refs, live, call };
}

test('migrate legacy release without moving its JAR or rewriting its commit', () => {
  const {old,sha,refs,live,call} = repository();
  live.assets.push({name:'advancedrocketry-0.0.1.jar',state:'uploaded'});
  prepare('beta',sha,call);
  assert.equal(live.tag_name,'beta-0.0.1');
  assert.equal(refs.get(live.tag_name),old);
  assert.equal(refs.has('beta'),false);
  assert.equal(live.assets.length,1);
  prepare('beta',sha,call);
  assert.equal(refs.has('beta'),false);
  assert.equal(refs.get('beta-0.0.1'),old);
  const stable = permanentTag('0.0.1','release');
  assert.equal(stable,'v0.0.1');
  refs.set(stable,old);
  assert.equal(releaseTag(stable,22,sha,call),'v0.0.1-r22');
  assert.equal(releaseTag(stable,22,old,call),'v0.0.1-r22');
  assert.throws(() => archive('release',stable,sha,call).save(), /overwrite/);
  assert.equal(refs.get('release'),old);
});

test('rolling release pins tag and uploaded bytes across retries and platform jobs', async t => {
  const {sha,refs,live,call} = repository();
  const event = {action:'published', release:structuredClone(live)};
  const config = {...env, BUILD_SHA:sha, MOD_VERSION:'0.0.2'};
  let uploads = 0;
  t.mock.method(globalThis,'fetch',async (url, opts) => {
    const u = new URL(url);
    if (u.hostname === 'uploads.github.com') {
      uploads++;
      live.assets.push({name:u.searchParams.get('name'),state:'uploaded',digest:'sha256:'+createHash('sha256').update(jar).digest('hex')});
    } else if (u.pathname.endsWith('/generate-notes')) {
      assert.equal(JSON.parse(opts.body).tag_name,'beta-0.0.2');
      return Response.json({body:'Notes'});
    } else if (opts.method === 'PATCH') Object.assign(live,JSON.parse(opts.body));
    if (u.hostname === 'api.modrinth.com') return new Response(null,{status:401});
    if (u.hostname === 'api.github.com' && u.searchParams.has('per_page')) return Response.json([live]);
    if (u.hostname === 'minecraft.curseforge.com') {
      if (u.pathname.endsWith('/upload-file')) {
        const data = JSON.parse(opts.body.get('metadata'));
        assert.deepEqual(data.gameVersionNames, ['1.21.1','NeoForge','Client','Server']);
        assert.ok(!('gameVersions' in data));
        return Response.json({errorMessage:'Upload validation failed'}, {status:400});
      }
      return new Response(null,{status:403,headers:{'cf-mitigated':'challenge'}});
    }
    return Response.json(live);
  });
  const run = target => publish(target,config,event,properties,()=>jar,call);
  await run('github');
  await run('github');
  assert.equal(uploads,1);
  assert.equal(live.tag_name,'beta-0.0.2');
  assert.equal(refs.get(live.tag_name),sha);
  assert.equal(refs.has('beta'),false);
  await assert.rejects(run('modrinth'), /401.*VERSION_CREATE/);
  await assert.rejects(run('curseforge'), /400.*Upload validation failed/);
});

test('same Modrinth version replaces its primary only after a successful upload', async t => {
  const info = modInfo(properties, '1.0.0','beta');
  const release = {id:91, tag_name:'test', name:'1.0.0', assets:[{name:info.filename,state:'uploaded',
    digest:'sha256:'+createHash('sha256').update(jar).digest('hex')}], body:releaseBody(info,'','Test')};
  const hash = createHash('sha512').update(jar).digest('hex');
  const version = { id:'abc',version_number:'1.0.0',game_versions:['1.21.1'],loaders:['neoforge'],files:[] };
  const writes = [];
  let fail = true;
  t.mock.method(globalThis,'fetch',async (url,opts) => {
    const u = new URL(url);
    if (u.hostname === 'api.github.com') return Response.json(release);
    if (u.pathname === '/v2/project/myMod/version') return Response.json([version]);
    if (u.pathname === '/v2/version/abc/file') {
      if (fail) return Response.json({errorMessage:'Invalid field test-only'}, {status:400});
      assert.deepEqual(Buffer.from(await opts.body.get('file').arrayBuffer()),jar);
      version.files.push({hashes:{sha512:hash},primary:false});
      writes.push('file');
    } else {
      assert.equal(u.pathname,'/v2/version/abc');
      assert.equal(opts.method,'PATCH');
      const data = JSON.parse(opts.body);
      if (!version.files[0].primary) assert.deepEqual(data.primary_file,['sha512',hash]);
      else assert.equal(data.primary_file,undefined);
      version.files[0].primary = true;
      writes.push('patch');
    }
    return new Response(null,{status:204});
  });
  const run = () => publish('modrinth',env,{action:'published',release},properties,()=>jar);
  await assert.rejects(run(), /Invalid field \[redacted\]/);
  assert.deepEqual(writes,[]);
  fail = false;
  await run();
  await run();
  assert.deepEqual(writes,['file','patch','patch']);
});

test('cleanup preserves the entry if the release, asset or permanent tag is unverified', () => {
  const {old,sha,refs,live,call} = repository();
  const history = archive('beta','beta-1.0.0',sha,call);
  const cleanup = () => history.cleanup(live.id,'mod.jar');
  history.save();
  assert.throws(cleanup,/verification failed/);
  live.tag_name = 'beta-1.0.0';
  assert.throws(cleanup,/verification failed/);
  live.assets.push({name:'mod.jar',state:'uploaded'});
  refs.set(live.tag_name, old);
  assert.throws(cleanup,/verification failed/);
  assert.equal(refs.get('beta'),old);
  refs.set(live.tag_name,sha);
  refs.set('beta',sha);
  assert.throws(cleanup,/Channel changed/);
  assert.equal(refs.get('beta'),sha);
  assert.equal(refs.get('release'),old);
});

test('cleanup never deletes a reused entry attached to another release', () => {
  const {old,sha,refs,live,call} = repository();
  const history = archive('release','v1.0.0',sha,(path,...args) =>
    path === 'releases/tags/release' ? {id:23} : call(path,...args));
  history.save();
  live.tag_name = 'v1.0.0';
  live.assets.push({name:'mod.jar',state:'uploaded'});
  assert.throws(() => history.cleanup(live.id,'mod.jar'),/still in use/);
  assert.equal(refs.get('release'),old);
  assert.equal(refs.get('v1.0.0'),sha);
});

test('retry uses the verified legacy asset and exposes sanitized CurseForge validation failures', async t => {
  const cfg = {...env, RELEASE_ID:'505404076'};
  const asset = {name:'advancedrocketry-0.0.1.jar',state:'uploaded',digest:'sha256:wrong',
    browser_download_url:'https://github.com/example/mod/releases/download/beta/example.jar'};
  const live = {id:505404076,prerelease:true,assets:[asset],body:'<!-- advancedrocketry:generated -->'};
  let error;
  t.mock.method(globalThis,'fetch',async (url,opts) => {
    const u = new URL(url);
    if (u.hostname === 'api.github.com') return Response.json(u.search ? [live] : live);
    if (u.hostname === 'github.com') return new Response(jar);
    assert.equal(u.hostname,'minecraft.curseforge.com');
    if (u.pathname === '/api/game/versions') return Response.json(curseVersions);
    assert.equal(u.pathname,'/api/projects/123/upload-file');
    assert.equal(opts.body.get('file').name,asset.name);
    return new Response(error,{status:400,headers:{'cf-ray':'trace123'}});
  });
  const retry = () => retryCurseForge(cfg,properties);
  await assert.rejects(retry(),/digest mismatch/);
  asset.digest = 'sha256:'+createHash('sha256').update(jar).digest('hex');
  for (const [body,expected] of [
    ['{"errors":{"gameVersions":["invalid"]},"token":"private"}','gameVersions'],
    ['invalid field test-only','invalid field [redacted]'],
    ['<html><script>private</script><p>bad metadata</p></html>','bad metadata'],
    ['', '[empty body]']
  ]) {
    error = body;
    await assert.rejects(retry(), e => {
      assert.match(e.message,/400.*POST .*upload-file.*trace123/);
      assert.ok(e.message.includes(expected));
      assert.doesNotMatch(e.message,/test-only|private/);
      return true;
    });
  }
});

test('reformat only the selected old Modrinth title and notes, keeping manual text and files', async t => {
  const version = {id:'v123',version_number:'0.0.1',version_type:'beta',loaders:['neoforge'],game_versions:['1.21.1'],
    changelog:[
      'Handwritten notes', '## 安装说明 / Installation',
      '- 游戏版本 / Minecraft 1.21.1\n- 加载器 / Loader: NeoForge 21.1.252 + Java 21',
      '下载 `advancedrocketry-0.0.1.jar`，放入游戏的 `mods` 文件夹。',
      'Download `advancedrocketry-0.0.1.jar` and place it in your `mods` folder.',
      '推荐选装 / Recommended, optional: Create, JEI, EMI, Create: Aeronautics, Mekanism',
      '## 更新记录 / Changelog', '### 错误修复 / Bug fixes', '* #7'
    ].join('\n\n')};
  assert.throws(() => legacyNotes({...version,changelog:version.changelog.replace('下载','Custom 下载')},properties),/Unrecognized/);
  let writes = 0;
  t.mock.method(globalThis,'fetch',async (url,opts)=>{
    if (url.endsWith('/project/myMod/version')) return Response.json([version]);
    assert.equal(url,'https://api.modrinth.com/v2/version/v123');
    assert.equal(opts.method,'PATCH');
    const patch = JSON.parse(opts.body);
    assert.deepEqual(Object.keys(patch).sort(),['changelog','name']);
    assert.match(patch.name,/^AdvancedRocket 0.0.1 Beta/);
    assert.match(patch.changelog,/^## English.*Bug fixes.*---.*## 简体中文.*错误修复.*Handwritten notes/s);
    Object.assign(version,patch);
    writes++;
    return new Response(null,{status:204});
  });
  await assert.rejects(updateNotes({...env,VERSION_ID:'other'},properties),/does not belong/);
  await updateNotes({...env,VERSION_ID:'v123'},properties);
  await updateNotes({...env,VERSION_ID:'v123'},properties);
  assert.equal(writes,1);
});

test('manual runs and eligible release script pushes republish the latest numbered release, including beta', async t => {
  const cfg = {...env, GITHUB_EVENT_NAME:'push',GITHUB_SHA:'new'};
  const event = {before:'old',after:'new',ref:'refs/heads/1.21.1'};
  const files = [{filename:'.github/scripts/release.mjs'}];
  const digest = 'sha256:' + createHash('sha256').update(jar).digest('hex');
  const asset = {name:'advancedrocketry-0.0.1.jar',state:'uploaded',digest,uploader:{login:'github-actions[bot]'},
    browser_download_url:'https://github.com/example/mod/test.jar'};
  const live = {id:42,prerelease:true,published_at:'2026-12-31T10:00:00Z',assets:[asset],body:'<!-- advancedrocketry:generated -->'};
  let uploads = 0;
  t.mock.method(globalThis,'fetch',async (url,opts)=>{
    const u = new URL(url);
    if (u.pathname.endsWith('/compare/old...new')) return Response.json({status:'ahead',files});
    if (u.pathname.endsWith('/releases')) return Response.json([
      {...live,id:3,prerelease:false,published_at:'2026-12-30T10:00:00Z'},live,{...live,id:44,draft:true}]);
    if (u.pathname.endsWith('/releases/42')) return Response.json(live);
    if (url === asset.browser_download_url) return new Response(jar);
    if (u.pathname.endsWith('/project/myMod/version')) return Response.json([]);
    assert.equal(u.hostname,'api.modrinth.com');
    assert.deepEqual(Buffer.from(await opts.body.get('file').arrayBuffer()),jar);
    uploads++;
    return Response.json({id:1});
  });
  const plan = await selectRetry(event,cfg);
  assert.deepEqual(plan,{id:42,version:'0.0.1',digest});
  const manual = {...cfg,GITHUB_EVENT_NAME:'workflow_dispatch',GITHUB_REF:event.ref};
  assert.deepEqual(await selectRetry({},manual),plan);
  assert.equal(await selectRetry({},{...manual,GITHUB_REF:'refs/heads/test'}),null);
  files.push({filename:'.github/workflows/release-tests.yml'}, {filename:'.github/workflows/retry-curseforge.yml'});
  assert.deepEqual(await selectRetry(event,cfg),plan);
  const script = files.shift();
  assert.equal(await selectRetry(event,cfg),null);
  files.unshift({...script,previous_filename:'src/main/renamed.java'});
  assert.equal(await selectRetry(event,cfg),null);
  files[0] = script;
  for (const override of [{forced:true},{created:true},{ref:'refs/heads/test'}])
    assert.equal(await selectRetry({...event,...override},cfg),null);
  assert.equal(await selectRetry(event,{...cfg,GITHUB_EVENT_NAME:'pull_request'}),null);
  for (const filename of ['build.gradle','src/main/java/Mod.java','.github/workflows/mod.yml','README.md']){
    files.push({filename});
    assert.equal(await selectRetry(event,cfg),null);
    files.pop();
  }
  const run = () => retryRelease('modrinth',{...env,RELEASE_ID:String(plan.id),EXPECTED_DIGEST:plan.digest},properties);
  await run();
  asset.name='advancedrocketry-2026-12-31-1.jar';
  assert.equal(await selectRetry(event,cfg),null);
  asset.digest = 'sha256:wrong';
  await assert.rejects(run(), /attachment changed/);
  assert.equal(uploads,1);
});
